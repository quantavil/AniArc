package com.quantavil.aniarc.core.database

import androidx.room.withTransaction
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.database.entity.UserEntryEntity
import com.quantavil.aniarc.core.domain.model.AuthRequiredException
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncPartialFailureException
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.domain.repository.SyncScheduler
import com.quantavil.aniarc.core.domain.repository.TrackerRepository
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
    private val trackerRepository: TrackerRepository,
    private val preferencesRepository: PreferencesRepository,
    private val syncScheduler: SyncScheduler,
    private val widgetRefresher: WidgetRefresher,
) {
    private val userEntryDao = database.userEntryDao()
    private val syncMutex = Mutex()
    private val entryMutexes = Array(ENTRY_MUTEX_STRIPES) { Mutex() }
    private val sessionEpoch = AtomicLong(0L)
    private val syncGenerationSeq = AtomicLong(System.currentTimeMillis())

    @Volatile
    private var deletedKeysDuringSync: MutableSet<Pair<Int, MediaType>>? = null

    @Volatile
    private var mutatedKeysDuringSync: MutableSet<Pair<Int, MediaType>>? = null

    fun currentSessionEpoch(): Long = sessionEpoch.get()

    fun nextSessionEpoch(): Long = sessionEpoch.incrementAndGet()

    fun recordDeletedKeyDuringSync(malId: Int, type: MediaType) {
        deletedKeysDuringSync?.add(malId to type)
    }

    fun recordMutatedKeyDuringSync(malId: Int, type: MediaType) {
        mutatedKeysDuringSync?.add(malId to type)
    }

    suspend fun <T> withSyncLock(block: suspend () -> T): T = syncMutex.withLock { block() }

    suspend fun <T> withEntryLock(
        malId: Int,
        type: MediaType,
        block: suspend () -> T,
    ): T {
        val index = ((malId * 31) + type.ordinal).and(Int.MAX_VALUE) % ENTRY_MUTEX_STRIPES
        return entryMutexes[index].withLock { block() }
    }

    suspend fun pushEntryImmediate(pending: UserEntry, capturedEpoch: Long): UserEntry = withEntryLock(pending.malId, pending.mediaType) {
        when (val outcome = pushUpdateInternal(pending, capturedEpoch)) {
            is EntryDrainOutcome.Updated -> outcome.entry

            EntryDrainOutcome.Skipped, is EntryDrainOutcome.AuthRequired -> pending

            EntryDrainOutcome.DeadLettered -> pending.copy(
                retryCount = pending.retryCount + 1,
                syncState = SyncState.SYNC_FAILED,
            )

            is EntryDrainOutcome.RetryableFailure -> {
                syncScheduler.enqueuePendingSync()
                pending.copy(
                    retryCount = pending.retryCount + 1,
                    lastSyncError = outcome.error?.message?.take(MediaMergePolicy.MAX_SYNC_ERROR_LEN),
                    syncState = SyncState.PENDING_UPDATE,
                )
            }

            EntryDrainOutcome.Succeeded -> pending
        }
    }

    suspend fun deleteEntryImmediate(
        malId: Int,
        type: MediaType,
        deletedVersion: Long,
        capturedEpoch: Long,
    ) = withEntryLock(malId, type) {
        val currentRetryCount = userEntryDao.getByIdIncludingPending(malId, type)?.retryCount ?: 0
        val outcome = pushDeleteInternal(
            malId = malId,
            type = type,
            mutationVersion = deletedVersion,
            previousRetryCount = currentRetryCount,
            capturedEpoch = capturedEpoch,
        )
        if (outcome is EntryDrainOutcome.RetryableFailure) {
            syncScheduler.enqueuePendingSync()
        }
    }

    suspend fun syncWithTracker(): Result<Unit> = syncMutex.withLock {
        val capturedEpoch = sessionEpoch.get()
        val deletedKeys = ConcurrentHashMap.newKeySet<Pair<Int, MediaType>>()
        val mutatedKeys = ConcurrentHashMap.newKeySet<Pair<Int, MediaType>>()
        deletedKeysDuringSync = deletedKeys
        mutatedKeysDuringSync = mutatedKeys
        try {
            // 1. Drain outgoing queue before pulling remote lists so local edits are never overwritten.
            val drain = drainPendingQueue(capturedEpoch)
            drain.authError?.let { return@withLock Result.failure(it) }

            if (sessionEpoch.get() != capturedEpoch) {
                return@withLock Result.failure(AuthRequiredException("Session changed"))
            }

            // 2. Pull full remote lists.
            val animePull = trackerRepository.syncFullUserList(MediaType.ANIME)
            if (animePull.isFailure) {
                return@withLock Result.failure(
                    animePull.exceptionOrNull() ?: IllegalStateException("Anime sync failed"),
                )
            }
            val mangaPull = trackerRepository.syncFullUserList(MediaType.MANGA)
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

    private suspend fun drainPendingQueue(capturedEpoch: Long): DrainResult {
        var failedPushCount = 0
        var failedDeleteCount = 0
        var lastDrainError: Throwable? = null

        val pending = userEntryDao.getPendingSyncEntries()
        for (entity in pending) {
            if (sessionEpoch.get() != capturedEpoch) {
                return DrainResult(failedPushCount, failedDeleteCount, lastDrainError, AuthRequiredException("Session changed"))
            }
            var authError: AuthRequiredException? = null
            withEntryLock(entity.malId, entity.mediaType) {
                val fresh = userEntryDao.getByIdIncludingPending(entity.malId, entity.mediaType)
                    ?: return@withEntryLock
                when (fresh.syncState) {
                    SyncState.PENDING_UPDATE -> {
                        val result = pushUpdateInternal(fresh.toDomain(), capturedEpoch)
                        if (result is EntryDrainOutcome.AuthRequired) {
                            authError = result.error
                        } else if (result is EntryDrainOutcome.RetryableFailure) {
                            failedPushCount += 1
                            lastDrainError = result.error
                        }
                    }

                    SyncState.PENDING_DELETE -> {
                        val result = pushDeleteInternal(
                            malId = fresh.malId,
                            type = fresh.mediaType,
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
        pending: UserEntry,
        capturedEpoch: Long,
    ): EntryDrainOutcome {
        if (sessionEpoch.get() != capturedEpoch) return EntryDrainOutcome.Skipped
        recordMutatedKeyDuringSync(pending.malId, pending.mediaType)
        val push = runCatchingNonCancel { trackerRepository.pushEntryUpdate(pending) }
            .getOrElse { Result.failure(it) }
        if (sessionEpoch.get() != capturedEpoch) return EntryDrainOutcome.Skipped
        if (push.isSuccess) {
            val remoteRaw = push.getOrThrow()
            val resolved = database.withTransaction {
                val current = userEntryDao.getByIdIncludingPending(pending.malId, pending.mediaType)
                // Only mark SYNCED if the user hasn't made a newer edit while the push was in flight.
                if (current != null &&
                    current.syncState == SyncState.PENDING_UPDATE &&
                    current.mutationVersion == pending.mutationVersion
                ) {
                    val merged = remoteRaw.copy(
                        isFavorite = current.isFavorite,
                        scoreRaw = remoteRaw.scoreRaw ?: current.scoreRaw,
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
            return EntryDrainOutcome.Updated(resolved)
        }
        val err = push.exceptionOrNull()
        if (err is AuthRequiredException) return EntryDrainOutcome.AuthRequired(err)
        val deadLettered = recordEntrySyncFailure(
            malId = pending.malId,
            type = pending.mediaType,
            mutationVersion = pending.mutationVersion,
            previousRetryCount = pending.retryCount,
            pendingState = SyncState.PENDING_UPDATE,
            error = err,
        )
        return if (deadLettered) EntryDrainOutcome.DeadLettered else EntryDrainOutcome.RetryableFailure(err)
    }

    private suspend fun pushDeleteInternal(
        malId: Int,
        type: MediaType,
        mutationVersion: Long,
        previousRetryCount: Int,
        capturedEpoch: Long,
    ): EntryDrainOutcome {
        if (sessionEpoch.get() != capturedEpoch) return EntryDrainOutcome.Skipped
        val del = runCatchingNonCancel { trackerRepository.deleteEntry(malId, type) }
            .getOrElse { Result.failure(it) }
        if (sessionEpoch.get() != capturedEpoch) return EntryDrainOutcome.Skipped
        if (del.isSuccess) {
            database.withTransaction {
                val current = userEntryDao.getByIdIncludingPending(malId, type)
                if (current != null &&
                    current.syncState == SyncState.PENDING_DELETE &&
                    current.mutationVersion == mutationVersion
                ) {
                    userEntryDao.hardDelete(malId, type)
                }
            }
            return EntryDrainOutcome.Succeeded
        }
        val err = del.exceptionOrNull()
        if (err is AuthRequiredException) return EntryDrainOutcome.AuthRequired(err)
        val deadLettered = recordEntrySyncFailure(
            malId = malId,
            type = type,
            mutationVersion = mutationVersion,
            previousRetryCount = previousRetryCount,
            pendingState = SyncState.PENDING_DELETE,
            error = err,
        )
        return if (deadLettered) EntryDrainOutcome.DeadLettered else EntryDrainOutcome.RetryableFailure(err)
    }

    private suspend fun reconcileRemoteLists(
        animePairs: List<Pair<MediaItem, UserEntry>>,
        mangaPairs: List<Pair<MediaItem, UserEntry>>,
        deletedKeys: Set<Pair<Int, MediaType>>,
        mutatedKeys: Set<Pair<Int, MediaType>>,
        capturedEpoch: Long,
    ) {
        val allPairs = animePairs + mangaPairs
        val generationId = syncGenerationSeq.incrementAndGet()
        database.withTransaction {
            if (sessionEpoch.get() != capturedEpoch) return@withTransaction
            chunkedStore.mergeAndUpsertMedia(allPairs.map { it.first })
            val existingEntries = chunkedStore.loadUserEntryMapByKeys(
                allPairs.map { (_, remoteEntry) -> remoteEntry.malId to remoteEntry.mediaType },
            )
            val entriesToUpsert = ArrayList<UserEntryEntity>(allPairs.size)
            for ((_, remoteEntry) in allPairs) {
                val key = remoteEntry.malId to remoteEntry.mediaType
                val local = existingEntries[key]
                resolveReconciledEntry(
                    key = key,
                    local = local,
                    remoteEntry = remoteEntry,
                    deletedKeys = deletedKeys,
                    mutatedKeys = mutatedKeys,
                    generationId = generationId,
                )?.let(entriesToUpsert::add)
            }
            val missingMutatedKeys = mutatedKeys.filter { it !in existingEntries && it !in deletedKeys }
            if (missingMutatedKeys.isNotEmpty()) {
                val missingEntries = chunkedStore.loadUserEntryMapByKeys(missingMutatedKeys)
                for (local in missingEntries.values) {
                    if (local.syncState == SyncState.SYNCED) {
                        entriesToUpsert.add(local.copy(syncGenerationId = generationId))
                    }
                }
            }
            if (entriesToUpsert.isNotEmpty()) {
                userEntryDao.upsertAll(entriesToUpsert)
            }

            reconcileDeletedRemoteEntries(MediaType.ANIME, animePairs.isEmpty(), generationId)
            reconcileDeletedRemoteEntries(MediaType.MANGA, mangaPairs.isEmpty(), generationId)
        }
    }

    private fun resolveReconciledEntry(
        key: Pair<Int, MediaType>,
        local: UserEntryEntity?,
        remoteEntry: UserEntry,
        deletedKeys: Set<Pair<Int, MediaType>>,
        mutatedKeys: Set<Pair<Int, MediaType>>,
        generationId: Long,
    ): UserEntryEntity? = when {
        key in deletedKeys -> null

        key in mutatedKeys -> local?.takeIf { it.syncState == SyncState.SYNCED }
            ?.copy(syncGenerationId = generationId)

        local == null || local.syncState == SyncState.SYNCED -> UserEntryEntity.fromDomain(
            remoteEntry.copy(
                isFavorite = local?.isFavorite ?: remoteEntry.isFavorite,
                scoreRaw = remoteEntry.scoreRaw ?: local?.scoreRaw,
                syncState = SyncState.SYNCED,
                mutationVersion = local?.mutationVersion ?: 0L,
                retryCount = 0,
                lastSyncError = null,
            ),
            syncGenerationId = generationId,
        )

        else -> null
    }

    private suspend fun reconcileDeletedRemoteEntries(
        type: MediaType,
        remoteIsEmpty: Boolean,
        generationId: Long,
    ) {
        if (remoteIsEmpty) {
            val localSyncedCount = userEntryDao.countSyncedByType(type)
            if (MediaMergePolicy.shouldDeleteAllSyncedOnEmptyRemote(localSyncedCount)) {
                userEntryDao.deleteAllSyncedForType(type)
            }
            return
        }
        userEntryDao.deleteSyncedNotInGeneration(type, generationId)
    }

    private suspend fun recordEntrySyncFailure(
        malId: Int,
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
        userEntryDao.recordSyncFailure(
            malId = malId,
            mediaType = type,
            mutationVersion = mutationVersion,
            retryCount = nextRetry,
            error = error?.message?.take(MediaMergePolicy.MAX_SYNC_ERROR_LEN),
            syncState = nextState,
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
