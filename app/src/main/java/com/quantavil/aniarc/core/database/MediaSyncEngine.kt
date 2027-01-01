package com.quantavil.aniarc.core.database

import androidx.room.withTransaction
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.data.TrackerRegistry
import com.quantavil.aniarc.core.database.entity.UserEntryEntity
import com.quantavil.aniarc.core.database.entity.resolveMediaKey
import com.quantavil.aniarc.core.domain.model.AuthRequiredException
import com.quantavil.aniarc.core.domain.model.ExternalIds
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaKey
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncPartialFailureException
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.domain.repository.SyncScheduler
import com.quantavil.aniarc.core.domain.repository.WidgetRefresher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Coordinates entry-level and full-list tracker synchronization, locking, session epoch guards,
 * and remote-deletion reconciliation for [MediaRepositoryImpl].
 */
internal class MediaSyncEngine(
    private val database: AppDatabase,
    private val chunkedStore: MediaChunkedStore,
    private val trackerRegistry: TrackerRegistry,
    private val preferencesRepository: PreferencesRepository,
    private val syncScheduler: SyncScheduler,
    private val widgetRefresher: WidgetRefresher,
) {
    private val mediaDao = database.mediaDao()
    private val userEntryDao = database.userEntryDao()
    private val syncMutex = Mutex()
    private val entryMutexes = Array(ENTRY_MUTEX_STRIPES) { Mutex() }
    private val sessionEpoch = AtomicLong(0L)
    private val syncGenerationSeq = AtomicLong(System.currentTimeMillis())

    @Volatile
    private var deletedKeysDuringSync: MutableSet<Triple<TrackerProvider, String, MediaType>>? = null

    @Volatile
    private var mutatedKeysDuringSync: MutableSet<Triple<TrackerProvider, String, MediaType>>? = null

    fun currentSessionEpoch(): Long = sessionEpoch.get()

    fun nextSessionEpoch(): Long = sessionEpoch.incrementAndGet()

    fun recordDeletedKeyDuringSync(
        provider: TrackerProvider,
        mediaKey: String,
        type: MediaType,
    ) {
        deletedKeysDuringSync?.add(Triple(provider, mediaKey, type))
    }

    fun recordMutatedKeyDuringSync(
        provider: TrackerProvider,
        mediaKey: String,
        type: MediaType,
    ) {
        mutatedKeysDuringSync?.add(Triple(provider, mediaKey, type))
    }

    suspend fun <T> withSyncLock(block: suspend () -> T): T = syncMutex.withLock { block() }

    suspend fun <T> withEntryLock(
        provider: TrackerProvider,
        mediaKey: String,
        type: MediaType,
        block: suspend () -> T,
    ): T {
        val index = (((provider.ordinal * 31) + mediaKey.hashCode()) * 31 + type.ordinal)
            .and(Int.MAX_VALUE) % ENTRY_MUTEX_STRIPES
        return entryMutexes[index].withLock { block() }
    }

    suspend fun pushEntryImmediate(
        pending: UserEntry,
        capturedEpoch: Long,
    ): UserEntry {
        val provider = pending.provider
        val mediaKey = resolveMediaKey(pending.mediaKey, pending.malId, null)
        val normalized = pending.copy(mediaKey = mediaKey)
        return withEntryLock(provider, mediaKey, normalized.mediaType) {
            when (val outcome = pushUpdateInternal(provider, normalized, capturedEpoch)) {
                is EntryDrainOutcome.Updated -> outcome.entry

                EntryDrainOutcome.Skipped, is EntryDrainOutcome.AuthRequired -> normalized

                EntryDrainOutcome.DeadLettered -> normalized.copy(
                    retryCount = normalized.retryCount + 1,
                    syncState = SyncState.SYNC_FAILED,
                )

                is EntryDrainOutcome.RetryableFailure -> {
                    syncScheduler.enqueuePendingSync()
                    normalized.copy(
                        retryCount = normalized.retryCount + 1,
                        lastSyncError = outcome.error?.message?.take(MediaMergePolicy.MAX_SYNC_ERROR_LEN),
                        syncState = SyncState.PENDING_UPDATE,
                    )
                }

                EntryDrainOutcome.Succeeded -> normalized
            }
        }
    }

    suspend fun deleteEntryImmediate(
        provider: TrackerProvider,
        mediaKey: String,
        malId: Int,
        type: MediaType,
        deletedVersion: Long,
        capturedEpoch: Long,
    ) = withEntryLock(provider, mediaKey, type) {
        val current = userEntryDao.getByKeyIncludingPending(provider, mediaKey, type)
        val outcome = pushDeleteInternal(
            provider = provider,
            mediaKey = mediaKey,
            malId = malId,
            type = type,
            remoteEntryId = current?.remoteEntryId,
            mutationVersion = deletedVersion,
            previousRetryCount = current?.retryCount ?: 0,
            capturedEpoch = capturedEpoch,
        )
        if (outcome is EntryDrainOutcome.RetryableFailure) {
            syncScheduler.enqueuePendingSync()
        }
    }

    suspend fun syncWithTracker(provider: TrackerProvider): Result<Unit> = syncMutex.withLock {
        val capturedEpoch = sessionEpoch.get()
        if (!trackerRegistry.isAuthenticated(provider)) {
            return@withLock Result.failure(
                AuthRequiredException("Please sign in to ${provider.displayName} to sync."),
            )
        }
        val service = trackerRegistry.requireService(provider)
        val deletedKeys = ConcurrentHashMap.newKeySet<Triple<TrackerProvider, String, MediaType>>()
        val mutatedKeys = ConcurrentHashMap.newKeySet<Triple<TrackerProvider, String, MediaType>>()
        deletedKeysDuringSync = deletedKeys
        mutatedKeysDuringSync = mutatedKeys
        try {
            // 1. Drain outgoing queue before pulling remote lists so local edits are never overwritten.
            val drain = drainPendingQueue(provider, capturedEpoch)
            drain.authError?.let { return@withLock Result.failure(it) }

            if (sessionEpoch.get() != capturedEpoch) {
                return@withLock Result.failure(AuthRequiredException("Session changed"))
            }

            // 2. Pull full remote lists.
            val animePull = service.syncFullUserList(MediaType.ANIME)
            if (animePull.isFailure) {
                return@withLock Result.failure(
                    animePull.exceptionOrNull() ?: IllegalStateException("Anime sync failed"),
                )
            }
            val mangaPull = service.syncFullUserList(MediaType.MANGA)
            if (mangaPull.isFailure) {
                return@withLock Result.failure(
                    mangaPull.exceptionOrNull() ?: IllegalStateException("Manga sync failed"),
                )
            }

            if (sessionEpoch.get() != capturedEpoch) {
                return@withLock Result.failure(AuthRequiredException("Session changed"))
            }

            // 3. Reconcile inside one transaction: preserve pending/failed rows, never resurrect in-flight deletes
            //    or overwrite entries mutated while the remote pull was in flight.
            reconcileRemoteLists(
                provider = provider,
                animePairs = animePull.getOrThrow(),
                mangaPairs = mangaPull.getOrThrow(),
                deletedKeys = deletedKeys,
                mutatedKeys = mutatedKeys,
                capturedEpoch = capturedEpoch,
            )

            widgetRefresher.refreshContinueWidget()

            if (drain.failedPushCount > 0 || drain.failedDeleteCount > 0) {
                return@withLock Result.failure(
                    SyncPartialFailureException(
                        failedPushCount = drain.failedPushCount,
                        failedDeleteCount = drain.failedDeleteCount,
                        message = "Failed to sync ${drain.failedPushCount} update(s) and ${drain.failedDeleteCount} deletion(s).",
                        cause = drain.lastError,
                    ),
                )
            }

            preferencesRepository.setLastSyncedEpochMs(System.currentTimeMillis())
            Result.success(Unit)
        } finally {
            deletedKeysDuringSync = null
            mutatedKeysDuringSync = null
        }
    }

    private suspend fun drainPendingQueue(
        provider: TrackerProvider,
        capturedEpoch: Long,
    ): DrainResult {
        var failedPushCount = 0
        var failedDeleteCount = 0
        var lastDrainError: Throwable? = null

        val pending = userEntryDao.getPendingSyncEntries(provider)
        for (entity in pending) {
            if (sessionEpoch.get() != capturedEpoch) {
                return DrainResult(failedPushCount, failedDeleteCount, lastDrainError, AuthRequiredException("Session changed"))
            }
            var authError: AuthRequiredException? = null
            withEntryLock(provider, entity.mediaKey, entity.mediaType) {
                val fresh = userEntryDao.getByKeyIncludingPending(provider, entity.mediaKey, entity.mediaType)
                    ?: return@withEntryLock
                when (fresh.syncState) {
                    SyncState.PENDING_UPDATE -> {
                        val result = pushUpdateInternal(provider, fresh.toDomain(), capturedEpoch)
                        if (result is EntryDrainOutcome.AuthRequired) {
                            authError = result.error
                        } else if (result is EntryDrainOutcome.RetryableFailure) {
                            failedPushCount += 1
                            lastDrainError = result.error
                        }
                    }

                    SyncState.PENDING_DELETE -> {
                        val result = pushDeleteInternal(
                            provider = provider,
                            mediaKey = fresh.mediaKey,
                            malId = fresh.malId ?: 0,
                            type = fresh.mediaType,
                            remoteEntryId = fresh.remoteEntryId,
                            mutationVersion = fresh.mutationVersion,
                            previousRetryCount = fresh.retryCount,
                            capturedEpoch = capturedEpoch,
                        )
                        if (result is EntryDrainOutcome.AuthRequired) {
                            authError = result.error
                        } else if (result is EntryDrainOutcome.RetryableFailure) {
                            failedDeleteCount += 1
                            lastDrainError = result.error
                        }
                    }

                    SyncState.SYNCED, SyncState.SYNC_FAILED -> Unit
                }
            }
            if (authError != null) {
                return DrainResult(failedPushCount, failedDeleteCount, lastDrainError, authError)
            }
        }
        return DrainResult(failedPushCount, failedDeleteCount, lastDrainError, null)
    }

    private suspend fun pushUpdateInternal(
        provider: TrackerProvider,
        pending: UserEntry,
        capturedEpoch: Long,
    ): EntryDrainOutcome {
        if (sessionEpoch.get() != capturedEpoch) return EntryDrainOutcome.Skipped
        val mediaKey = resolveMediaKey(pending.mediaKey, pending.malId, null)
        recordMutatedKeyDuringSync(provider, mediaKey, pending.mediaType)
        if (!trackerRegistry.isAuthenticated(provider)) {
            return EntryDrainOutcome.AuthRequired(
                AuthRequiredException("Please sign in to ${provider.displayName} to sync."),
            )
        }
        val service = trackerRegistry.requireService(provider)
        val media = mediaDao.getByKey(mediaKey, pending.mediaType)
        val externalIds = ExternalIds(
            malId = media?.malId ?: pending.malId.takeIf { it > 0 },
            anilistId = media?.anilistId,
        )
        val push = runCatchingNonCancel {
            service.pushEntryUpdate(MediaKey(mediaKey), externalIds, pending.copy(provider = provider, mediaKey = mediaKey))
        }.getOrElse { Result.failure(it) }
        if (sessionEpoch.get() != capturedEpoch) return EntryDrainOutcome.Skipped
        if (push.isSuccess) {
            return EntryDrainOutcome.Updated(
                persistSyncedPushResult(provider, mediaKey, pending, push.getOrThrow()),
            )
        }
        val err = push.exceptionOrNull()
        if (err is AuthRequiredException) return EntryDrainOutcome.AuthRequired(err)
        val deadLettered = recordEntrySyncFailure(
            provider = provider,
            mediaKey = mediaKey,
            type = pending.mediaType,
            mutationVersion = pending.mutationVersion,
            previousRetryCount = pending.retryCount,
            pendingState = SyncState.PENDING_UPDATE,
            error = err,
        )
        return if (deadLettered) EntryDrainOutcome.DeadLettered else EntryDrainOutcome.RetryableFailure(err)
    }

    private suspend fun persistSyncedPushResult(
        provider: TrackerProvider,
        mediaKey: String,
        pending: UserEntry,
        remoteRaw: UserEntry,
    ): UserEntry = database.withTransaction {
        val current = userEntryDao.getByKeyIncludingPending(provider, mediaKey, pending.mediaType)
        // Only mark SYNCED if the user hasn't made a newer edit while the push was in flight.
        if (current != null &&
            current.syncState == SyncState.PENDING_UPDATE &&
            current.mutationVersion == pending.mutationVersion
        ) {
            val isAniList = provider == TrackerProvider.ANILIST
            val merged = remoteRaw.copy(
                malId = remoteRaw.malId.takeIf { it > 0 } ?: (current.malId ?: 0),
                mediaKey = current.mediaKey,
                provider = provider,
                isFavorite = current.isFavorite,
                scoreRaw = if (isAniList) remoteRaw.scoreRaw else (remoteRaw.scoreRaw ?: current.scoreRaw),
                remoteEntryId = remoteRaw.remoteEntryId ?: current.remoteEntryId,
                isRepeating = if (isAniList) remoteRaw.isRepeating else current.isRepeating,
                isPrivate = if (isAniList) remoteRaw.isPrivate else current.isPrivate,
                syncState = SyncState.SYNCED,
                mutationVersion = pending.mutationVersion,
                retryCount = 0,
                lastSyncError = null,
            )
            userEntryDao.upsert(UserEntryEntity.fromDomain(merged))
            merged
        } else {
            current?.toDomain() ?: pending
        }
    }

    private suspend fun pushDeleteInternal(
        provider: TrackerProvider,
        mediaKey: String,
        malId: Int,
        type: MediaType,
        remoteEntryId: String?,
        mutationVersion: Long,
        previousRetryCount: Int,
        capturedEpoch: Long,
    ): EntryDrainOutcome {
        if (sessionEpoch.get() != capturedEpoch) return EntryDrainOutcome.Skipped
        if (!trackerRegistry.isAuthenticated(provider)) {
            return EntryDrainOutcome.AuthRequired(
                AuthRequiredException("Please sign in to ${provider.displayName} to sync."),
            )
        }
        val service = trackerRegistry.requireService(provider)
        val media = mediaDao.getByKey(mediaKey, type)
        val externalIds = ExternalIds(
            malId = media?.malId ?: malId.takeIf { it > 0 },
            anilistId = media?.anilistId,
        )
        val del = runCatchingNonCancel {
            service.deleteEntry(MediaKey(mediaKey), externalIds, remoteEntryId, type)
        }.getOrElse { Result.failure(it) }
        if (sessionEpoch.get() != capturedEpoch) return EntryDrainOutcome.Skipped
        if (del.isSuccess) {
            database.withTransaction {
                val current = userEntryDao.getByKeyIncludingPending(provider, mediaKey, type)
                if (current != null &&
                    current.syncState == SyncState.PENDING_DELETE &&
                    current.mutationVersion == mutationVersion
                ) {
                    userEntryDao.hardDeleteByKey(provider, mediaKey, type)
                }
            }
            return EntryDrainOutcome.Succeeded
        }
        val err = del.exceptionOrNull()
        if (err is AuthRequiredException) return EntryDrainOutcome.AuthRequired(err)
        val deadLettered = recordEntrySyncFailure(
            provider = provider,
            mediaKey = mediaKey,
            type = type,
            mutationVersion = mutationVersion,
            previousRetryCount = previousRetryCount,
            pendingState = SyncState.PENDING_DELETE,
            error = err,
        )
        return if (deadLettered) EntryDrainOutcome.DeadLettered else EntryDrainOutcome.RetryableFailure(err)
    }

    private suspend fun reconcileRemoteLists(
        provider: TrackerProvider,
        animePairs: List<Pair<MediaItem, UserEntry>>,
        mangaPairs: List<Pair<MediaItem, UserEntry>>,
        deletedKeys: Set<Triple<TrackerProvider, String, MediaType>>,
        mutatedKeys: Set<Triple<TrackerProvider, String, MediaType>>,
        capturedEpoch: Long,
    ) {
        val allPairs = animePairs + mangaPairs
        val generationId = syncGenerationSeq.incrementAndGet()
        database.withTransaction {
            if (sessionEpoch.get() != capturedEpoch) return@withTransaction
            chunkedStore.mergeAndUpsertMedia(allPairs.map { it.first })
            val keyedPairs = allPairs.map { (media, remoteEntry) ->
                val mediaKey = resolveMediaKey(remoteEntry.mediaKey, remoteEntry.malId, media.anilistId)
                mediaKey to remoteEntry.copy(provider = provider, mediaKey = mediaKey)
            }
            val existingEntries = chunkedStore.loadUserEntryMapByKeys(
                provider = provider,
                keys = keyedPairs.map { (mediaKey, remoteEntry) -> mediaKey to remoteEntry.mediaType },
            )
            val entriesToUpsert = ArrayList<UserEntryEntity>(keyedPairs.size)
            for ((mediaKey, remoteEntry) in keyedPairs) {
                val pairKey = mediaKey to remoteEntry.mediaType
                val tripleKey = Triple(provider, mediaKey, remoteEntry.mediaType)
                val local = existingEntries[pairKey]
                resolveReconciledEntry(
                    provider = provider,
                    key = tripleKey,
                    local = local,
                    remoteEntry = remoteEntry,
                    deletedKeys = deletedKeys,
                    mutatedKeys = mutatedKeys,
                    generationId = generationId,
                )?.let(entriesToUpsert::add)
            }
            val missingMutatedKeys = mutatedKeys
                .filter { it.first == provider && (it.second to it.third) !in existingEntries && it !in deletedKeys }
                .map { it.second to it.third }
            if (missingMutatedKeys.isNotEmpty()) {
                val missingEntries = chunkedStore.loadUserEntryMapByKeys(provider, missingMutatedKeys)
                for (local in missingEntries.values) {
                    if (local.syncState == SyncState.SYNCED) {
                        entriesToUpsert.add(local.copy(syncGenerationId = generationId))
                    }
                }
            }
            if (entriesToUpsert.isNotEmpty()) {
                userEntryDao.upsertAll(entriesToUpsert)
            }

            reconcileDeletedRemoteEntries(provider, MediaType.ANIME, animePairs.isEmpty(), generationId)
            reconcileDeletedRemoteEntries(provider, MediaType.MANGA, mangaPairs.isEmpty(), generationId)
        }
    }

    private fun resolveReconciledEntry(
        provider: TrackerProvider,
        key: Triple<TrackerProvider, String, MediaType>,
        local: UserEntryEntity?,
        remoteEntry: UserEntry,
        deletedKeys: Set<Triple<TrackerProvider, String, MediaType>>,
        mutatedKeys: Set<Triple<TrackerProvider, String, MediaType>>,
        generationId: Long,
    ): UserEntryEntity? = when {
        key in deletedKeys -> null

        key in mutatedKeys -> local?.takeIf { it.syncState == SyncState.SYNCED }
            ?.copy(syncGenerationId = generationId)

        local == null || local.syncState == SyncState.SYNCED -> UserEntryEntity.fromDomain(
            remoteEntry.copy(
                provider = provider,
                mediaKey = key.second,
                isFavorite = local?.isFavorite ?: remoteEntry.isFavorite,
                scoreRaw = if (provider == TrackerProvider.ANILIST) {
                    remoteEntry.scoreRaw
                } else {
                    remoteEntry.scoreRaw ?: local?.scoreRaw
                },
                remoteEntryId = remoteEntry.remoteEntryId ?: local?.remoteEntryId,
                isRepeating = resolveRemoteFlag(provider, remoteEntry.isRepeating, local?.isRepeating),
                isPrivate = resolveRemoteFlag(provider, remoteEntry.isPrivate, local?.isPrivate),
                syncState = SyncState.SYNCED,
                mutationVersion = local?.mutationVersion ?: 0L,
                retryCount = 0,
                lastSyncError = null,
            ),
            syncGenerationId = generationId,
        )

        else -> null
    }

    private fun resolveRemoteFlag(
        provider: TrackerProvider,
        remoteValue: Boolean,
        localValue: Boolean?,
    ): Boolean = if (provider == TrackerProvider.ANILIST) remoteValue else (localValue ?: remoteValue)

    private suspend fun reconcileDeletedRemoteEntries(
        provider: TrackerProvider,
        type: MediaType,
        remoteIsEmpty: Boolean,
        generationId: Long,
    ) {
        if (remoteIsEmpty) {
            val localSyncedCount = userEntryDao.countSyncedByType(provider, type)
            if (MediaMergePolicy.shouldDeleteAllSyncedOnEmptyRemote(localSyncedCount)) {
                userEntryDao.deleteAllSyncedForType(provider, type)
            }
            return
        }
        userEntryDao.deleteSyncedNotInGeneration(provider, type, generationId)
    }

    private suspend fun recordEntrySyncFailure(
        provider: TrackerProvider,
        mediaKey: String,
        type: MediaType,
        mutationVersion: Long,
        previousRetryCount: Int,
        pendingState: SyncState,
        error: Throwable?,
    ): Boolean {
        val (nextRetry, nextState) = MediaMergePolicy.computeNextSyncFailure(
            previousRetryCount = previousRetryCount,
            pendingState = pendingState,
            error = error,
        )
        userEntryDao.recordSyncFailureByKey(
            provider = provider,
            mediaKey = mediaKey,
            mediaType = type,
            mutationVersion = mutationVersion,
            retryCount = nextRetry,
            error = error?.message?.take(MediaMergePolicy.MAX_SYNC_ERROR_LEN),
            syncState = nextState,
            failedDelete = nextState == SyncState.SYNC_FAILED && pendingState == SyncState.PENDING_DELETE,
        )
        return nextState == SyncState.SYNC_FAILED
    }

    private data class DrainResult(
        val failedPushCount: Int,
        val failedDeleteCount: Int,
        val lastError: Throwable?,
        val authError: AuthRequiredException?,
    )

    private sealed interface EntryDrainOutcome {
        data object Succeeded : EntryDrainOutcome
        data class Updated(val entry: UserEntry) : EntryDrainOutcome
        data object Skipped : EntryDrainOutcome
        data object DeadLettered : EntryDrainOutcome
        data class RetryableFailure(val error: Throwable?) : EntryDrainOutcome
        data class AuthRequired(val error: AuthRequiredException) : EntryDrainOutcome
    }

    companion object {
        private const val ENTRY_MUTEX_STRIPES = 64
    }
}
