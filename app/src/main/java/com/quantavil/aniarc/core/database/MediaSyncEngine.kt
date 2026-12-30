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

    fun currentSessionEpoch(): Long = sessionEpoch.get()

    fun nextSessionEpoch(): Long = sessionEpoch.incrementAndGet()

    fun recordDeletedKeyDuringSync(malId: Int, type: MediaType) {
        deletedKeysDuringSync?.add(malId to type)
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

    suspend fun pushEntryImmediate(pending: UserEntry, capturedEpoch: Long): UserEntry =
        withEntryLock(pending.malId, pending.mediaType) {
            if (sessionEpoch.get() != capturedEpoch) return@withEntryLock pending
            val push = runCatchingNonCancel { trackerRepository.pushEntryUpdate(pending) }
                .getOrElse { Result.failure(it) }
            if (sessionEpoch.get() != capturedEpoch) return@withEntryLock pending
            if (push.isSuccess) {
                val remoteEntry = push.getOrThrow().copy(
                    syncState = SyncState.SYNCED,
                    mutationVersion = pending.mutationVersion,
                    retryCount = 0,
                    lastSyncError = null,
                )
                database.withTransaction {
                    val current = userEntryDao.getByIdIncludingPending(pending.malId, pending.mediaType)
                    if (current != null &&
                        current.syncState == SyncState.PENDING_UPDATE &&
                        current.mutationVersion == pending.mutationVersion
                    ) {
                        userEntryDao.upsert(UserEntryEntity.fromDomain(remoteEntry))
                        remoteEntry
                    } else {
                        current?.toDomain() ?: pending
                    }
                }
            } else {
                val error = push.exceptionOrNull()
                if (error is AuthRequiredException) {
                    return@withEntryLock pending
                }
                val deadLettered = recordEntrySyncFailure(
                    malId = pending.malId,
                    type = pending.mediaType,
                    mutationVersion = pending.mutationVersion,
                    previousRetryCount = pending.retryCount,
                    pendingState = SyncState.PENDING_UPDATE,
                    error = error,
                )
                if (!deadLettered) {
                    syncScheduler.enqueuePendingSync()
                }
                pending.copy(
                    retryCount = pending.retryCount + 1,
                    lastSyncError = error?.message?.take(MediaMergePolicy.MAX_SYNC_ERROR_LEN),
                    syncState = if (deadLettered) SyncState.SYNC_FAILED else SyncState.PENDING_UPDATE,
                )
            }
        }

    suspend fun deleteEntryImmediate(
        malId: Int,
        type: MediaType,
        deletedVersion: Long,
        capturedEpoch: Long,
    ) = withEntryLock(malId, type) {
        if (sessionEpoch.get() != capturedEpoch) return@withEntryLock
        val del = runCatchingNonCancel { trackerRepository.deleteEntry(malId, type) }
            .getOrElse { Result.failure(it) }
        if (sessionEpoch.get() != capturedEpoch) return@withEntryLock
        if (del.isSuccess) {
            database.withTransaction {
                val current = userEntryDao.getByIdIncludingPending(malId, type)
                if (current != null &&
                    current.syncState == SyncState.PENDING_DELETE &&
                    current.mutationVersion == deletedVersion
                ) {
                    userEntryDao.hardDelete(malId, type)
                }
            }
        } else {
            val error = del.exceptionOrNull()
            if (error is AuthRequiredException) return@withEntryLock
            val currentRetryCount = userEntryDao.getByIdIncludingPending(malId, type)?.retryCount ?: 0
            val deadLettered = recordEntrySyncFailure(
                malId = malId,
                type = type,
                mutationVersion = deletedVersion,
                previousRetryCount = currentRetryCount,
                pendingState = SyncState.PENDING_DELETE,
                error = error,
            )
            if (!deadLettered) {
                syncScheduler.enqueuePendingSync()
            }
        }
    }

    suspend fun syncWithTracker(): Result<Unit> = syncMutex.withLock {
        val capturedEpoch = sessionEpoch.get()
        val deletedKeys = ConcurrentHashMap.newKeySet<Pair<Int, MediaType>>()
        deletedKeysDuringSync = deletedKeys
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

            // 3. Reconcile inside one transaction: preserve pending/failed rows, never resurrect in-flight deletes.
            reconcileRemoteLists(
                animePairs = animePull.getOrThrow(),
                mangaPairs = mangaPull.getOrThrow(),
                deletedKeys = deletedKeys,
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
                        val result = pushPendingUpdate(fresh, capturedEpoch)
                        if (result is EntryDrainOutcome.AuthRequired) {
                            authError = result.error
                        } else if (result is EntryDrainOutcome.RetryableFailure) {
                            failedPushCount += 1
                            lastDrainError = result.error
                        }
                    }

                    SyncState.PENDING_DELETE -> {
                        val result = pushPendingDelete(fresh, capturedEpoch)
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

    private suspend fun pushPendingUpdate(
        fresh: UserEntryEntity,
        capturedEpoch: Long,
    ): EntryDrainOutcome {
        val push = trackerRepository.pushEntryUpdate(fresh.toDomain())
        if (sessionEpoch.get() != capturedEpoch) return EntryDrainOutcome.Skipped
        if (push.isSuccess) {
            val remoteEntry = push.getOrThrow().copy(
                syncState = SyncState.SYNCED,
                mutationVersion = fresh.mutationVersion,
                retryCount = 0,
                lastSyncError = null,
            )
            database.withTransaction {
                val current = userEntryDao.getByIdIncludingPending(fresh.malId, fresh.mediaType)
                // Only mark SYNCED if the user hasn't made a newer edit while the push was in flight.
                if (current != null &&
                    current.syncState == SyncState.PENDING_UPDATE &&
                    current.mutationVersion == fresh.mutationVersion
                ) {
                    userEntryDao.upsert(UserEntryEntity.fromDomain(remoteEntry))
                }
            }
            return EntryDrainOutcome.Succeeded
        }
        val err = push.exceptionOrNull()
        if (err is AuthRequiredException) return EntryDrainOutcome.AuthRequired(err)
        val deadLettered = recordEntrySyncFailure(
            malId = fresh.malId,
            type = fresh.mediaType,
            mutationVersion = fresh.mutationVersion,
            previousRetryCount = fresh.retryCount,
            pendingState = SyncState.PENDING_UPDATE,
            error = err,
        )
        return if (deadLettered) EntryDrainOutcome.DeadLettered else EntryDrainOutcome.RetryableFailure(err)
    }

    private suspend fun pushPendingDelete(
        fresh: UserEntryEntity,
        capturedEpoch: Long,
    ): EntryDrainOutcome {
        val del = trackerRepository.deleteEntry(fresh.malId, fresh.mediaType)
        if (sessionEpoch.get() != capturedEpoch) return EntryDrainOutcome.Skipped
        if (del.isSuccess) {
            database.withTransaction {
                val current = userEntryDao.getByIdIncludingPending(fresh.malId, fresh.mediaType)
                if (current != null &&
                    current.syncState == SyncState.PENDING_DELETE &&
                    current.mutationVersion == fresh.mutationVersion
                ) {
                    userEntryDao.hardDelete(fresh.malId, fresh.mediaType)
                }
            }
            return EntryDrainOutcome.Succeeded
        }
        val err = del.exceptionOrNull()
        if (err is AuthRequiredException) return EntryDrainOutcome.AuthRequired(err)
        val deadLettered = recordEntrySyncFailure(
            malId = fresh.malId,
            type = fresh.mediaType,
            mutationVersion = fresh.mutationVersion,
            previousRetryCount = fresh.retryCount,
            pendingState = SyncState.PENDING_DELETE,
            error = err,
        )
        return if (deadLettered) EntryDrainOutcome.DeadLettered else EntryDrainOutcome.RetryableFailure(err)
    }

    private suspend fun reconcileRemoteLists(
        animePairs: List<Pair<MediaItem, UserEntry>>,
        mangaPairs: List<Pair<MediaItem, UserEntry>>,
        deletedKeys: Set<Pair<Int, MediaType>>,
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
                if (key in deletedKeys) continue
                val local = existingEntries[key]
                if (local == null || local.syncState == SyncState.SYNCED) {
                    val syncedEntry = remoteEntry.copy(
                        syncState = SyncState.SYNCED,
                        mutationVersion = local?.mutationVersion ?: 0L,
                        retryCount = 0,
                        lastSyncError = null,
                    )
                    entriesToUpsert.add(
                        UserEntryEntity.fromDomain(syncedEntry, syncGenerationId = generationId),
                    )
                }
            }
            if (entriesToUpsert.isNotEmpty()) {
                userEntryDao.upsertAll(entriesToUpsert)
            }

            reconcileDeletedRemoteEntries(MediaType.ANIME, animePairs.isEmpty(), generationId)
            reconcileDeletedRemoteEntries(MediaType.MANGA, mangaPairs.isEmpty(), generationId)
        }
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
        data object Skipped : EntryDrainOutcome
        data object DeadLettered : EntryDrainOutcome
        data class RetryableFailure(val error: Throwable?) : EntryDrainOutcome
        data class AuthRequired(val error: AuthRequiredException) : EntryDrainOutcome
    }

    companion object {
        private const val ENTRY_MUTEX_STRIPES = 64
    }
}
