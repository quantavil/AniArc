package com.quantavil.aniarc.core.database

import androidx.room.withTransaction
import com.quantavil.aniarc.core.database.entity.EnrichmentEntity
import com.quantavil.aniarc.core.database.entity.MediaEntity
import com.quantavil.aniarc.core.database.entity.RelationEntity
import com.quantavil.aniarc.core.database.entity.UserEntryEntity
import com.quantavil.aniarc.core.domain.fake.SeedFixtures
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AuthRequiredException
import com.quantavil.aniarc.core.domain.model.BackupRestoreSummary
import com.quantavil.aniarc.core.domain.model.GenreStat
import com.quantavil.aniarc.core.domain.model.LabeledStat
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.PermanentSyncException
import com.quantavil.aniarc.core.domain.model.ProgressUpdateResult
import com.quantavil.aniarc.core.domain.model.RatingDeltaItem
import com.quantavil.aniarc.core.domain.model.StatsSnapshot
import com.quantavil.aniarc.core.domain.model.SyncPartialFailureException
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.domain.repository.SyncScheduler
import com.quantavil.aniarc.core.domain.repository.TrackerRepository
import com.quantavil.aniarc.core.domain.repository.WidgetRefresher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val trackerRepository: TrackerRepository,
    private val preferencesRepository: PreferencesRepository,
    private val syncScheduler: SyncScheduler,
    private val widgetRefresher: WidgetRefresher,
) : MediaRepository {
    private val mediaDao = database.mediaDao()
    private val userEntryDao = database.userEntryDao()
    private val enrichmentDao = database.enrichmentDao()
    private val relationDao = database.relationDao()
    private val syncMutex = Mutex()
    private val entryMutexes = Array(ENTRY_MUTEX_STRIPES) { Mutex() }
    private val sessionEpoch = AtomicLong(0L)
    private val syncGenerationSeq = AtomicLong(System.currentTimeMillis())

    @Volatile
    private var deletedKeysDuringSync: MutableSet<Pair<Int, MediaType>>? = null

    private suspend inline fun <T> withEntryLock(
        malId: Int,
        type: MediaType,
        crossinline block: suspend () -> T,
    ): T {
        val index = ((malId * 31) + type.ordinal).and(Int.MAX_VALUE) % ENTRY_MUTEX_STRIPES
        return entryMutexes[index].withLock { block() }
    }

    override fun observeLibrary(type: MediaType?): Flow<List<LibraryItem>> {
        val joinFlow = if (type != null) {
            userEntryDao.observeLibraryJoinByType(type)
        } else {
            userEntryDao.observeLibraryJoinAll()
        }
        return joinFlow
            .map { rows -> rows.map { it.toDomain() } }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
    }

    override fun observeContinueTracking(type: MediaType?, limit: Int): Flow<List<LibraryItem>> {
        val joinFlow = if (type != null) {
            userEntryDao.observeContinueJoinByType(type, limit)
        } else {
            userEntryDao.observeContinueJoinAll(limit)
        }
        return joinFlow
            .map { rows -> rows.map { it.toDomain() } }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
    }

    override fun observeAiringThisWeek(limit: Int): Flow<List<LibraryItem>> =
        observeLibrary(MediaType.ANIME).map { items ->
            val nowSec = System.currentTimeMillis() / 1_000L
            items.filter { item ->
                item.media.airingStatus == "currently_airing" ||
                    (item.enrichment?.nextAiringAtEpochSec ?: 0L) > nowSec
            }.sortedWith(
                compareBy<LibraryItem> {
                    when (it.entry.status) {
                        ListStatus.CURRENT -> 0
                        ListStatus.PLANNING -> 1
                        else -> 2
                    }
                }.thenBy {
                    val airingAt = it.enrichment?.nextAiringAtEpochSec
                    if (airingAt != null && airingAt > nowSec) 0 else 1
                }.thenBy {
                    val airingAt = it.enrichment?.nextAiringAtEpochSec
                    if (airingAt != null && airingAt > nowSec) airingAt else Long.MAX_VALUE
                },
            ).take(limit)
        }

    override fun observeUpcomingAiringCandidates(
        nowEpochSec: Long,
        horizonEpochSec: Long,
        limit: Int,
    ): Flow<List<LibraryItem>> = combine(
        enrichmentDao.observeUpcomingAiringIds(nowEpochSec + 1L, horizonEpochSec, limit),
        observeLibrary(MediaType.ANIME),
    ) { upcomingIds, libraryItems ->
        if (upcomingIds.isEmpty()) return@combine emptyList()
        val idSet = upcomingIds.toSet()
        val itemMap = libraryItems.associateBy { it.media.malId }
        upcomingIds.mapNotNull { id ->
            if (id in idSet) itemMap[id] else null
        }
    }

    override fun observeEntry(malId: Int, type: MediaType): Flow<UserEntry?> =
        userEntryDao.observeVisibleById(malId, type).map { it?.toDomain() }

    override fun observeMediaItem(malId: Int, type: MediaType): Flow<MediaItem?> =
        mediaDao.observeById(malId, type).map { it?.toDomain() }

    override fun observeEnrichment(malId: Int, type: MediaType): Flow<AiringEnrichment?> =
        enrichmentDao.observeById(malId, type).map { it?.toDomain() }

    override fun observeAllEnrichmentsMap(): Flow<Map<Pair<Int, MediaType>, AiringEnrichment>> =
        enrichmentDao.observeAll().map { rows ->
            rows.associate { (it.malId to it.mediaType) to it.toDomain() }
        }

    override fun observeRelations(malId: Int, type: MediaType): Flow<List<MediaRelation>> =
        relationDao.observeForMedia(malId, type).map { list -> list.map { it.toDomain() } }

    override fun observeAllEntriesMap(type: MediaType): Flow<Map<Int, UserEntry>> =
        userEntryDao.observeVisibleByType(type).map { list ->
            list.associate { it.malId to it.toDomain() }
        }

    override fun observePendingSyncCount(): Flow<Int> =
        userEntryDao.observePendingSyncCount()

    override fun observeStats(type: MediaType?): Flow<StatsSnapshot> =
        observeLibrary(type)
            .map { computeStats(it) }
            .flowOn(Dispatchers.Default)

    override suspend fun getMediaDetail(malId: Int, type: MediaType): Result<MediaDetail> {
        val remote = trackerRepository.fetchMediaDetail(malId, type)
        if (remote.isSuccess) {
            val detail = remote.getOrThrow()
            val existingEnrich = enrichmentDao.getById(malId, type)?.toDomain()
            val effectiveEnrich = pickFresherEnrichment(existingEnrich, detail.enrichment)
            val mergedMedia = database.withTransaction {
                val existingMedia = mediaDao.getById(malId, type)?.toDomain()
                val merged = mergeMediaPreservingRichFields(existingMedia, detail.media)
                mediaDao.upsert(MediaEntity.fromDomain(merged))
                if (effectiveEnrich != null && effectiveEnrich !== existingEnrich) {
                    enrichmentDao.upsertAll(listOf(EnrichmentEntity.fromDomain(effectiveEnrich)))
                }
                if (detail.relations.isNotEmpty()) {
                    relationDao.upsertAll(detail.relations.map { RelationEntity.fromDomain(it) })
                }
                if (detail.recommendations.isNotEmpty()) {
                    mergeAndUpsertMedia(detail.recommendations)
                }
                merged
            }
            return Result.success(detail.copy(media = mergedMedia, enrichment = effectiveEnrich))
        }
        val localMedia = mediaDao.getById(malId, type)?.toDomain()
            ?: return Result.failure(remote.exceptionOrNull() ?: NoSuchElementException("Detail unavailable offline"))
        val localEnrich = enrichmentDao.getById(malId, type)?.toDomain()
        val localRelations = relationDao.getForMedia(malId, type).map { it.toDomain() }
        return Result.success(
            MediaDetail(
                media = localMedia,
                enrichment = localEnrich,
                relations = localRelations,
            ),
        )
    }

    override suspend fun incrementProgress(malId: Int, type: MediaType): Result<ProgressUpdateResult> {
        val capturedEpoch = sessionEpoch.get()
        val prefs = preferencesRepository.preferences.first()
        if (sessionEpoch.get() != capturedEpoch) {
            return Result.failure(AuthRequiredException("Session changed"))
        }
        val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val result = database.withTransaction {
            if (sessionEpoch.get() != capturedEpoch) {
                return@withTransaction null
            }
            val existingEntity = userEntryDao.getByIdIncludingPending(malId, type)
                ?: return@withTransaction null
            if (existingEntity.syncState == SyncState.PENDING_DELETE) {
                return@withTransaction null
            }
            val previous = existingEntity.toDomain()
            val media = mediaDao.getById(malId, type)
            val totalUnits = media?.totalUnits?.takeIf { it > 0 }
            val nextProgressRaw = previous.progress + 1
            val nextProgress = if (totalUnits != null) nextProgressRaw.coerceAtMost(totalUnits) else nextProgressRaw

            var nextStatus = previous.status
            var startDate = previous.startDate
            var finishDate = previous.finishDate
            var movedToCurrent = false
            var autoCompleted = false

            if (previous.status == ListStatus.PLANNING && nextProgress == 1) {
                nextStatus = ListStatus.CURRENT
                movedToCurrent = true
                if (prefs.autoStartDate && startDate.isNullOrBlank()) {
                    startDate = today
                }
            }
            if (prefs.autoComplete && totalUnits != null && nextProgress >= totalUnits && previous.status != ListStatus.COMPLETED) {
                nextStatus = ListStatus.COMPLETED
                autoCompleted = true
                if (finishDate.isNullOrBlank()) {
                    finishDate = today
                }
            }

            val updated = previous.copy(
                status = nextStatus,
                progress = nextProgress,
                startDate = startDate,
                finishDate = finishDate,
                updatedAtEpochMs = System.currentTimeMillis(),
                syncState = SyncState.PENDING_UPDATE,
                mutationVersion = existingEntity.mutationVersion + 1L,
                retryCount = 0,
                lastSyncError = null,
            )
            userEntryDao.upsert(UserEntryEntity.fromDomain(updated))
            ProgressUpdateResult(
                updatedEntry = updated,
                previousEntry = previous,
                autoCompleted = autoCompleted,
                movedToCurrent = movedToCurrent,
            )
        } ?: return Result.failure(NoSuchElementException("Entry ($type, $malId) not found"))

        widgetRefresher.refreshContinueWidget()
        val syncedEntry = pushEntryImmediate(result.updatedEntry, capturedEpoch)
        return Result.success(result.copy(updatedEntry = syncedEntry))
    }

    override suspend fun restoreEntry(entry: UserEntry): Result<Unit> {
        val capturedEpoch = sessionEpoch.get()
        val restored = database.withTransaction {
            if (sessionEpoch.get() != capturedEpoch) return@withTransaction null
            val existing = userEntryDao.getByIdIncludingPending(entry.malId, entry.mediaType)
            val updated = entry.copy(
                updatedAtEpochMs = System.currentTimeMillis(),
                syncState = SyncState.PENDING_UPDATE,
                mutationVersion = (existing?.mutationVersion ?: entry.mutationVersion) + 1L,
                retryCount = 0,
                lastSyncError = null,
            )
            userEntryDao.upsert(UserEntryEntity.fromDomain(updated))
            updated
        } ?: return Result.failure(AuthRequiredException("Session changed"))
        widgetRefresher.refreshContinueWidget()
        pushEntryImmediate(restored, capturedEpoch)
        return Result.success(Unit)
    }

    override suspend fun saveEntry(entry: UserEntry): Result<UserEntry> {
        val capturedEpoch = sessionEpoch.get()
        val pending = database.withTransaction {
            if (sessionEpoch.get() != capturedEpoch) return@withTransaction null
            val existing = userEntryDao.getByIdIncludingPending(entry.malId, entry.mediaType)
            val updated = entry.copy(
                updatedAtEpochMs = System.currentTimeMillis(),
                syncState = SyncState.PENDING_UPDATE,
                mutationVersion = (existing?.mutationVersion ?: entry.mutationVersion) + 1L,
                retryCount = 0,
                lastSyncError = null,
            )
            userEntryDao.upsert(UserEntryEntity.fromDomain(updated))
            updated
        } ?: return Result.failure(AuthRequiredException("Session changed"))
        widgetRefresher.refreshContinueWidget()
        val syncedEntry = pushEntryImmediate(pending, capturedEpoch)
        return Result.success(syncedEntry)
    }

    override suspend fun addToLibrary(media: MediaItem, status: ListStatus): Result<UserEntry> {
        val capturedEpoch = sessionEpoch.get()
        val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val prefs = preferencesRepository.preferences.first()
        if (sessionEpoch.get() != capturedEpoch) {
            return Result.failure(AuthRequiredException("Session changed"))
        }
        var insertedNew = false
        val resultingEntry = database.withTransaction {
            if (sessionEpoch.get() != capturedEpoch) return@withTransaction null
            val existingMedia = mediaDao.getById(media.malId, media.mediaType)?.toDomain()
            mediaDao.upsert(MediaEntity.fromDomain(mergeMediaPreservingRichFields(existingMedia, media)))

            val existing = userEntryDao.getByIdIncludingPending(media.malId, media.mediaType)
            if (existing != null && existing.syncState != SyncState.PENDING_DELETE) {
                return@withTransaction existing.toDomain()
            }

            insertedNew = true
            val entry = UserEntry(
                malId = media.malId,
                mediaType = media.mediaType,
                status = status,
                progress = 0,
                volumesProgress = 0,
                score = 0,
                startDate = if (status == ListStatus.CURRENT && prefs.autoStartDate) today else null,
                updatedAtEpochMs = System.currentTimeMillis(),
                syncState = SyncState.PENDING_UPDATE,
                mutationVersion = (existing?.mutationVersion ?: 0L) + 1L,
                retryCount = 0,
                lastSyncError = null,
            )
            userEntryDao.upsert(UserEntryEntity.fromDomain(entry))
            entry
        } ?: return Result.failure(AuthRequiredException("Session changed"))
        val finalEntry = if (insertedNew) {
            widgetRefresher.refreshContinueWidget()
            pushEntryImmediate(resultingEntry, capturedEpoch)
        } else {
            resultingEntry
        }
        return Result.success(finalEntry)
    }

    override suspend fun markForDeletion(malId: Int, type: MediaType): Result<Unit> {
        val capturedEpoch = sessionEpoch.get()
        val deletedVersion = withEntryLock(malId, type) {
            if (sessionEpoch.get() != capturedEpoch) return@withEntryLock null
            deletedKeysDuringSync?.add(malId to type)
            val deletedAtMs = System.currentTimeMillis()
            database.withTransaction {
                if (sessionEpoch.get() != capturedEpoch) return@withTransaction null
                val existing = userEntryDao.getByIdIncludingPending(malId, type) ?: return@withTransaction null
                userEntryDao.markPendingDelete(malId, type, deletedAtMs)
                existing.mutationVersion + 1L
            }
        }
        if (deletedVersion != null) {
            widgetRefresher.refreshContinueWidget()
            deleteEntryImmediate(malId, type, deletedVersion, capturedEpoch)
        }
        return Result.success(Unit)
    }

    private suspend fun pushEntryImmediate(pending: UserEntry, capturedEpoch: Long): UserEntry =
        withEntryLock(pending.malId, pending.mediaType) {
            if (sessionEpoch.get() != capturedEpoch) return@withEntryLock pending
            val push = try {
                trackerRepository.pushEntryUpdate(pending)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(t)
            }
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
                    lastSyncError = error?.message?.take(MAX_SYNC_ERROR_LEN),
                    syncState = if (deadLettered) SyncState.SYNC_FAILED else SyncState.PENDING_UPDATE,
                )
            }
        }

    private suspend fun deleteEntryImmediate(
        malId: Int,
        type: MediaType,
        deletedVersion: Long,
        capturedEpoch: Long,
    ) = withEntryLock(malId, type) {
        if (sessionEpoch.get() != capturedEpoch) return@withEntryLock
        val del = try {
            trackerRepository.deleteEntry(malId, type)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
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

    private suspend fun recordEntrySyncFailure(
        malId: Int,
        type: MediaType,
        mutationVersion: Long,
        previousRetryCount: Int,
        pendingState: SyncState,
        error: Throwable?,
    ): Boolean {
        val (nextRetry, nextState) = computeNextSyncFailure(
            previousRetryCount = previousRetryCount,
            pendingState = pendingState,
            error = error,
        )
        userEntryDao.recordSyncFailure(
            malId = malId,
            mediaType = type,
            mutationVersion = mutationVersion,
            retryCount = nextRetry,
            error = error?.message?.take(MAX_SYNC_ERROR_LEN),
            syncState = nextState,
        )
        return nextState == SyncState.SYNC_FAILED
    }

    private suspend fun loadMediaMapByKeys(
        keys: List<Pair<Int, MediaType>>,
    ): Map<Pair<Int, MediaType>, MediaItem> {
        if (keys.isEmpty()) return emptyMap()
        val result = HashMap<Pair<Int, MediaType>, MediaItem>(keys.size)
        keys.groupBy({ it.second }, { it.first }).forEach { (mediaType, ids) ->
            ids.distinct().chunked(SQLITE_IN_LIMIT).forEach { chunk ->
                mediaDao.getByIds(mediaType, chunk).forEach { entity ->
                    result[entity.malId to entity.mediaType] = entity.toDomain()
                }
            }
        }
        return result
    }

    private suspend fun loadEnrichmentMapByKeys(
        keys: List<Pair<Int, MediaType>>,
    ): Map<Pair<Int, MediaType>, AiringEnrichment> {
        if (keys.isEmpty()) return emptyMap()
        val result = HashMap<Pair<Int, MediaType>, AiringEnrichment>(keys.size)
        keys.groupBy({ it.second }, { it.first }).forEach { (mediaType, ids) ->
            ids.distinct().chunked(SQLITE_IN_LIMIT).forEach { chunk ->
                enrichmentDao.getByIds(mediaType, chunk).forEach { entity ->
                    result[entity.malId to entity.mediaType] = entity.toDomain()
                }
            }
        }
        return result
    }

    private suspend fun loadUserEntryMapByKeys(
        keys: List<Pair<Int, MediaType>>,
    ): Map<Pair<Int, MediaType>, UserEntryEntity> {
        if (keys.isEmpty()) return emptyMap()
        val result = HashMap<Pair<Int, MediaType>, UserEntryEntity>(keys.size)
        keys.groupBy({ it.second }, { it.first }).forEach { (mediaType, ids) ->
            ids.distinct().chunked(SQLITE_IN_LIMIT).forEach { chunk ->
                userEntryDao.getByIdsIncludingPending(mediaType, chunk).forEach { entity ->
                    result[entity.malId to entity.mediaType] = entity
                }
            }
        }
        return result
    }

    private suspend fun mergeAndUpsertMedia(items: List<MediaItem>) {
        if (items.isEmpty()) return
        val existingMap = loadMediaMapByKeys(items.map { it.malId to it.mediaType }).toMutableMap()
        val mergedByKey = LinkedHashMap<Pair<Int, MediaType>, MediaEntity>(items.size)
        for (incoming in items) {
            val key = incoming.malId to incoming.mediaType
            val merged = mergeMediaPreservingRichFields(existingMap[key], incoming)
            existingMap[key] = merged
            mergedByKey[key] = MediaEntity.fromDomain(merged)
        }
        mediaDao.upsertAll(mergedByKey.values.toList())
    }

    private suspend fun mergeAndUpsertEnrichments(enrichments: List<AiringEnrichment>) {
        if (enrichments.isEmpty()) return
        val existingMap = loadEnrichmentMapByKeys(enrichments.map { it.malId to it.mediaType }).toMutableMap()
        val mergedByKey = LinkedHashMap<Pair<Int, MediaType>, EnrichmentEntity>(enrichments.size)
        for (incoming in enrichments) {
            val key = incoming.malId to incoming.mediaType
            val chosen = pickFresherEnrichment(existingMap[key], incoming) ?: continue
            existingMap[key] = chosen
            mergedByKey[key] = EnrichmentEntity.fromDomain(chosen)
        }
        if (mergedByKey.isNotEmpty()) {
            enrichmentDao.upsertAll(mergedByKey.values.toList())
        }
    }

    override suspend fun upsertMediaItems(items: List<MediaItem>) {
        if (items.isEmpty()) return
        database.withTransaction {
            mergeAndUpsertMedia(items)
        }
    }

    override suspend fun upsertEnrichments(enrichments: List<AiringEnrichment>) {
        if (enrichments.isEmpty()) return
        database.withTransaction {
            mergeAndUpsertEnrichments(enrichments)
        }
    }

    override suspend fun getEntriesSnapshot(type: MediaType?): List<UserEntry> =
        if (type != null) {
            userEntryDao.getVisibleByTypeSnapshot(type).map { it.toDomain() }
        } else {
            userEntryDao.getVisibleAllSnapshot().map { it.toDomain() }
        }

    override suspend fun getMediaSnapshot(entries: List<UserEntry>): List<MediaItem> {
        if (entries.isEmpty()) return emptyList()
        return loadMediaMapByKeys(entries.map { it.malId to it.mediaType }).values.toList()
    }

    override suspend fun getEnrichmentsSnapshot(entries: List<UserEntry>): List<AiringEnrichment> {
        if (entries.isEmpty()) return emptyList()
        return loadEnrichmentMapByKeys(entries.map { it.malId to it.mediaType }).values.toList()
    }

    override suspend fun restoreBackupAtomic(
        media: List<MediaItem>,
        enrichments: List<AiringEnrichment>,
        entries: List<UserEntry>,
        onBeforeApplyPreferences: (suspend () -> Unit)?,
    ): Result<BackupRestoreSummary> = syncMutex.withLock {
        val now = System.currentTimeMillis()
        try {
            val summary = database.withTransaction {
                mergeAndUpsertMedia(media)
                mergeAndUpsertEnrichments(enrichments)
                val validEntries = entries.filter { it.malId > 0 }
                val existingEntries = loadUserEntryMapByKeys(
                    validEntries.map { it.malId to it.mediaType },
                ).toMutableMap()
                val toUpsert = ArrayList<UserEntryEntity>(validEntries.size)
                var restoredCount = 0
                val failed = mutableListOf<String>()
                for (entry in entries) {
                    if (entry.malId <= 0) {
                        failed.add("invalid:${entry.mediaType}:${entry.malId}")
                        continue
                    }
                    val key = entry.malId to entry.mediaType
                    val existing = existingEntries[key]
                    val normalized = entry.copy(
                        progress = entry.progress.coerceAtLeast(0),
                        volumesProgress = if (entry.mediaType == MediaType.MANGA) entry.volumesProgress.coerceAtLeast(0) else 0,
                        score = entry.score.coerceIn(0, 10),
                        repeatCount = entry.repeatCount.coerceAtLeast(0),
                        updatedAtEpochMs = if (entry.updatedAtEpochMs > 0L) entry.updatedAtEpochMs else now,
                        syncState = SyncState.PENDING_UPDATE,
                        mutationVersion = (existing?.mutationVersion ?: 0L) + 1L,
                        retryCount = 0,
                        lastSyncError = null,
                    )
                    val entity = UserEntryEntity.fromDomain(normalized)
                    existingEntries[key] = entity
                    toUpsert.add(entity)
                    restoredCount += 1
                }
                if (toUpsert.isNotEmpty()) {
                    userEntryDao.upsertAll(toUpsert)
                }
                BackupRestoreSummary(
                    restoredCount = restoredCount,
                    skippedCount = failed.size,
                    failedEntries = failed,
                )
            }

            // Apply preferences only after the Room transaction has committed cleanly.
            onBeforeApplyPreferences?.invoke()

            if (summary.restoredCount > 0) {
                syncScheduler.enqueuePendingSync()
            }
            widgetRefresher.refreshContinueWidget()
            Result.success(summary)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    override suspend fun getMediaIdsNeedingEnrichment(
        type: MediaType,
        staleBeforeMs: Long,
        limit: Int,
    ): List<Int> = enrichmentDao.getStaleMediaIds(type, staleBeforeMs, limit)

    override suspend fun getReleasingAnimeIdsNeedingAiring(
        staleBeforeMs: Long,
        limit: Int,
    ): List<Int> = enrichmentDao.getStaleReleasingAnimeIds(staleBeforeMs, limit)

    override suspend fun seedDemoDataIfEmpty() {
        database.withTransaction {
            if (userEntryDao.countAll() == 0) {
                mediaDao.upsertAll(SeedFixtures.seedMediaItems().map { MediaEntity.fromDomain(it) })
                userEntryDao.upsertAll(SeedFixtures.seedUserEntries().map { UserEntryEntity.fromDomain(it) })
                enrichmentDao.upsertAll(SeedFixtures.seedEnrichments().map { EnrichmentEntity.fromDomain(it) })
                relationDao.upsertAll(SeedFixtures.seedRelations().map { RelationEntity.fromDomain(it) })
            }
        }
        widgetRefresher.refreshContinueWidget()
    }

    override suspend fun clearUserEntries() {
        userEntryDao.clearAll()
        widgetRefresher.refreshContinueWidget()
    }

    override suspend fun cancelAndClearSession(clearAuthPrefs: suspend () -> Unit) {
        sessionEpoch.incrementAndGet()
        syncScheduler.cancelAllSyncWork()
        syncMutex.withLock {
            database.withTransaction {
                userEntryDao.clearAll()
            }
            clearAuthPrefs()
        }
        widgetRefresher.refreshContinueWidget()
    }

    override suspend fun syncWithTracker(): Result<Unit> = syncMutex.withLock {
        val capturedEpoch = sessionEpoch.get()
        val deletedKeys = ConcurrentHashMap.newKeySet<Pair<Int, MediaType>>()
        deletedKeysDuringSync = deletedKeys
        try {
            // 1. Drain outgoing queue before pulling remote lists so local edits are never overwritten.
            var failedPushCount = 0
            var failedDeleteCount = 0
            var lastDrainError: Throwable? = null

            val pending = userEntryDao.getPendingSyncEntries()
            for (entity in pending) {
                if (sessionEpoch.get() != capturedEpoch) {
                    return@withLock Result.failure(AuthRequiredException("Session changed"))
                }
                var authError: AuthRequiredException? = null
                withEntryLock(entity.malId, entity.mediaType) {
                    val fresh = userEntryDao.getByIdIncludingPending(entity.malId, entity.mediaType)
                        ?: return@withEntryLock
                    when (fresh.syncState) {
                        SyncState.PENDING_UPDATE -> {
                            val push = trackerRepository.pushEntryUpdate(fresh.toDomain())
                            if (sessionEpoch.get() != capturedEpoch) return@withEntryLock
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
                            } else {
                                val err = push.exceptionOrNull()
                                if (err is AuthRequiredException) {
                                    authError = err
                                    return@withEntryLock
                                }
                                val deadLettered = recordEntrySyncFailure(
                                    malId = fresh.malId,
                                    type = fresh.mediaType,
                                    mutationVersion = fresh.mutationVersion,
                                    previousRetryCount = fresh.retryCount,
                                    pendingState = SyncState.PENDING_UPDATE,
                                    error = err,
                                )
                                if (!deadLettered) {
                                    failedPushCount += 1
                                    lastDrainError = err
                                }
                            }
                        }

                        SyncState.PENDING_DELETE -> {
                            val del = trackerRepository.deleteEntry(fresh.malId, fresh.mediaType)
                            if (sessionEpoch.get() != capturedEpoch) return@withEntryLock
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
                            } else {
                                val err = del.exceptionOrNull()
                                if (err is AuthRequiredException) {
                                    authError = err
                                    return@withEntryLock
                                }
                                val deadLettered = recordEntrySyncFailure(
                                    malId = fresh.malId,
                                    type = fresh.mediaType,
                                    mutationVersion = fresh.mutationVersion,
                                    previousRetryCount = fresh.retryCount,
                                    pendingState = SyncState.PENDING_DELETE,
                                    error = err,
                                )
                                if (!deadLettered) {
                                    failedDeleteCount += 1
                                    lastDrainError = err
                                }
                            }
                        }

                        SyncState.SYNCED, SyncState.SYNC_FAILED -> Unit
                    }
                }
                authError?.let { return@withLock Result.failure(it) }
            }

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

            val animePairs = animePull.getOrThrow()
            val mangaPairs = mangaPull.getOrThrow()
            val allPairs = animePairs + mangaPairs
            val generationId = syncGenerationSeq.incrementAndGet()

            // 3. Reconcile inside one transaction: preserve pending/failed rows, never resurrect in-flight deletes.
            database.withTransaction {
                if (sessionEpoch.get() != capturedEpoch) return@withTransaction
                mergeAndUpsertMedia(allPairs.map { it.first })
                val existingEntries = loadUserEntryMapByKeys(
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

            widgetRefresher.refreshContinueWidget()

            if (failedPushCount > 0 || failedDeleteCount > 0) {
                return@withLock Result.failure(
                    SyncPartialFailureException(
                        failedPushCount = failedPushCount,
                        failedDeleteCount = failedDeleteCount,
                        message = "Failed to sync $failedPushCount update(s) and $failedDeleteCount deletion(s).",
                        cause = lastDrainError,
                    ),
                )
            }

            preferencesRepository.setLastSyncedEpochMs(System.currentTimeMillis())
            Result.success(Unit)
        } finally {
            deletedKeysDuringSync = null
        }
    }

    private suspend fun reconcileDeletedRemoteEntries(
        type: MediaType,
        remoteIsEmpty: Boolean,
        generationId: Long,
    ) {
        if (remoteIsEmpty) {
            val localSyncedCount = userEntryDao.countSyncedByType(type)
            if (shouldDeleteAllSyncedOnEmptyRemote(localSyncedCount)) {
                userEntryDao.deleteAllSyncedForType(type)
            }
            return
        }
        userEntryDao.deleteSyncedNotInGeneration(type, generationId)
    }

    override suspend fun searchMedia(query: String, type: MediaType): Result<List<MediaItem>> =
        trackerRepository.searchMedia(query, type).onSuccess { items -> upsertMediaItems(items) }

    override suspend fun fetchSeasonalAnime(year: Int, season: String): Result<List<MediaItem>> =
        trackerRepository.fetchSeasonalAnime(year, season).onSuccess { items -> upsertMediaItems(items) }

    override suspend fun fetchSuggestions(limit: Int): Result<List<MediaItem>> =
        trackerRepository.fetchSuggestions(limit).onSuccess { items -> upsertMediaItems(items) }

    override suspend fun fetchRankings(type: MediaType, rankingType: String): Result<List<MediaItem>> =
        trackerRepository.fetchRankings(type, rankingType).onSuccess { items -> upsertMediaItems(items) }

    companion object {
        private const val SQLITE_IN_LIMIT = 900
        private const val ENTRY_MUTEX_STRIPES = 64
        private const val MAX_SYNC_ERROR_LEN = 250
        const val MAX_ENTRY_SYNC_RETRIES = 5

        internal fun shouldDeleteAllSyncedOnEmptyRemote(localSyncedCount: Int): Boolean =
            localSyncedCount <= 1

        internal fun computeNextSyncFailure(
            previousRetryCount: Int,
            pendingState: SyncState,
            error: Throwable?,
        ): Pair<Int, SyncState> {
            val nextRetry = previousRetryCount + 1
            val isPermanent = error is PermanentSyncException
            val nextState = if (isPermanent || nextRetry >= MAX_ENTRY_SYNC_RETRIES) {
                SyncState.SYNC_FAILED
            } else {
                pendingState
            }
            return nextRetry to nextState
        }

        fun computeStats(items: List<LibraryItem>): StatsSnapshot {
            var animeCount = 0
            var mangaCount = 0
            var episodesWatched = 0
            var minutesWatched = 0
            var chaptersRead = 0
            var volumesRead = 0
            var unratedCount = 0
            var rewatchCount = 0

            val ratedScores = ArrayList<Int>(items.size)
            val comparedCommunityScores = ArrayList<Float>(items.size)
            val scoreDeltas = ArrayList<Float>(items.size)

            val statusCounts = LinkedHashMap<ListStatus, Int>(ListStatus.entries.size).apply {
                ListStatus.entries.forEach { put(it, 0) }
            }
            val statusMinutes = LinkedHashMap<ListStatus, Int>(ListStatus.entries.size).apply {
                ListStatus.entries.forEach { put(it, 0) }
            }
            val scoreDistribution = LinkedHashMap<Int, Int>(10).apply {
                for (s in 1..10) put(s, 0)
            }

            val genreBuckets = mutableMapOf<String, MutableList<Int>>()
            val formatBuckets = mutableMapOf<String, MutableList<Int>>()
            val studioBuckets = mutableMapOf<String, MutableList<Int>>()
            val decadeBuckets = mutableMapOf<Int, MutableList<Int>>()

            val likedMore = ArrayList<RatingDeltaItem>()
            val likedLess = ArrayList<RatingDeltaItem>()

            for (item in items) {
                val entry = item.entry
                val media = item.media
                val isAnime = media.mediaType == MediaType.ANIME

                if (isAnime) {
                    animeCount += 1
                    val epMinutes = entry.progress * (media.averageDurationMin ?: 24)
                    episodesWatched += entry.progress
                    minutesWatched += epMinutes
                    statusMinutes[entry.status] = (statusMinutes[entry.status] ?: 0) + epMinutes
                } else {
                    mangaCount += 1
                    chaptersRead += entry.progress
                    volumesRead += entry.volumesProgress
                }

                rewatchCount += entry.repeatCount
                statusCounts[entry.status] = (statusCounts[entry.status] ?: 0) + 1

                // Mandatory rule: exclude score == 0 (unrated) from all mean score calculations.
                val score = entry.score
                if (score > 0) {
                    ratedScores.add(score)
                    scoreDistribution[score] = (scoreDistribution[score] ?: 0) + 1
                    val community = media.meanScore
                    if (community != null && community > 0f) {
                        val delta = score.toFloat() - community
                        comparedCommunityScores.add(community)
                        scoreDeltas.add(delta)
                        if (entry.status != ListStatus.PLANNING) {
                            if (delta >= 0.8f) {
                                likedMore.add(RatingDeltaItem(item, score, community, delta))
                            } else if (delta <= -0.8f) {
                                likedLess.add(RatingDeltaItem(item, score, community, delta))
                            }
                        }
                    }
                } else {
                    unratedCount += 1
                }

                for (genre in media.genres) {
                    val trimmed = genre.trim()
                    if (trimmed.isNotEmpty()) {
                        genreBuckets.getOrPut(trimmed) { mutableListOf() }.add(score)
                    }
                }
                val formatKey = media.format.trim()
                if (formatKey.isNotEmpty()) {
                    formatBuckets.getOrPut(formatKey) { mutableListOf() }.add(score)
                }
                for (creator in media.studiosOrAuthors) {
                    val trimmed = creator.trim()
                    if (trimmed.isNotEmpty()) {
                        studioBuckets.getOrPut(trimmed) { mutableListOf() }.add(score)
                    }
                }
                val year = media.releaseYear
                if (year != null && year in 1900..2100) {
                    val decade = (year / 10) * 10
                    decadeBuckets.getOrPut(decade) { mutableListOf() }.add(score)
                }
            }

            val meanScore = if (ratedScores.isNotEmpty()) ratedScores.average().toFloat() else 0f
            val communityMeanScore = if (comparedCommunityScores.isNotEmpty()) {
                comparedCommunityScores.average().toFloat()
            } else {
                0f
            }
            val scoreBias = if (scoreDeltas.isNotEmpty()) scoreDeltas.average().toFloat() else 0f
            val statusDays = statusMinutes.mapValues { (_, mins) -> mins / 1440f }

            val topGenres = genreBuckets.entries
                .map { (genre, scores) ->
                    val rated = scores.filter { it > 0 }
                    GenreStat(
                        genre = genre,
                        count = scores.size,
                        meanScore = if (rated.isNotEmpty()) rated.average().toFloat() else 0f,
                        ratedCount = rated.size,
                    )
                }
                .sortedWith(compareByDescending<GenreStat> { it.count }.thenByDescending { it.meanScore })
                .take(12)

            val formatStats = formatBuckets.entries
                .map { (format, scores) ->
                    val rated = scores.filter { it > 0 }
                    LabeledStat(
                        label = format,
                        count = scores.size,
                        meanScore = if (rated.isNotEmpty()) rated.average().toFloat() else 0f,
                        ratedCount = rated.size,
                    )
                }
                .sortedByDescending { it.count }
                .take(8)

            val studioOrAuthorStats = studioBuckets.entries
                .map { (creator, scores) ->
                    val rated = scores.filter { it > 0 }
                    LabeledStat(
                        label = creator,
                        count = scores.size,
                        meanScore = if (rated.isNotEmpty()) rated.average().toFloat() else 0f,
                        ratedCount = rated.size,
                    )
                }
                .sortedWith(compareByDescending<LabeledStat> { it.count }.thenByDescending { it.meanScore })
                .take(8)

            val decadeStats = decadeBuckets.entries
                .sortedByDescending { it.key }
                .map { (decade, scores) ->
                    val rated = scores.filter { it > 0 }
                    LabeledStat(
                        label = "${decade}s",
                        count = scores.size,
                        meanScore = if (rated.isNotEmpty()) rated.average().toFloat() else 0f,
                        ratedCount = rated.size,
                    )
                }

            val likedMoreSorted = likedMore
                .sortedByDescending { it.delta }
                .take(10)
            val likedLessSorted = likedLess
                .sortedBy { it.delta }
                .take(10)

            return StatsSnapshot(
                animeCount = animeCount,
                mangaCount = mangaCount,
                episodesWatched = episodesWatched,
                daysWatched = minutesWatched / 1440f,
                chaptersRead = chaptersRead,
                volumesRead = volumesRead,
                meanScore = meanScore,
                communityMeanScore = communityMeanScore,
                scoreBias = scoreBias,
                unratedCount = unratedCount,
                rewatchCount = rewatchCount,
                statusCounts = statusCounts,
                statusDays = statusDays,
                scoreDistribution = scoreDistribution,
                topGenres = topGenres,
                formatStats = formatStats,
                studioOrAuthorStats = studioOrAuthorStats,
                decadeStats = decadeStats,
                likedMoreThanMal = likedMoreSorted,
                likedLessThanMal = likedLessSorted,
            )
        }

        internal fun mergeMediaPreservingRichFields(
            existing: MediaItem?,
            incoming: MediaItem,
        ): MediaItem {
            if (existing == null) return incoming
            return incoming.copy(
                anilistId = incoming.anilistId ?: existing.anilistId,
                titleRomaji = incoming.titleRomaji.ifBlank { existing.titleRomaji },
                titleEnglish = incoming.titleEnglish?.takeIf { it.isNotBlank() } ?: existing.titleEnglish,
                titleNative = incoming.titleNative?.takeIf { it.isNotBlank() } ?: existing.titleNative,
                posterUrl = incoming.posterUrl?.takeIf { it.isNotBlank() } ?: existing.posterUrl,
                format = incoming.format.ifBlank { existing.format },
                airingStatus = incoming.airingStatus.ifBlank { existing.airingStatus },
                totalUnits = incoming.totalUnits ?: existing.totalUnits,
                totalVolumes = incoming.totalVolumes ?: existing.totalVolumes,
                averageDurationMin = incoming.averageDurationMin ?: existing.averageDurationMin,
                meanScore = incoming.meanScore ?: existing.meanScore,
                rank = incoming.rank ?: existing.rank,
                popularity = incoming.popularity ?: existing.popularity,
                memberCount = incoming.memberCount ?: existing.memberCount,
                releaseYear = incoming.releaseYear ?: existing.releaseYear,
                season = incoming.season?.takeIf { it.isNotBlank() } ?: existing.season,
                studiosOrAuthors = incoming.studiosOrAuthors.ifEmpty { existing.studiosOrAuthors },
                genres = incoming.genres.ifEmpty { existing.genres },
                synopsis = incoming.synopsis?.takeIf { it.isNotBlank() } ?: existing.synopsis,
                updatedAtEpochMs = maxOf(incoming.updatedAtEpochMs, existing.updatedAtEpochMs),
            )
        }
    }
}

private fun pickFresherEnrichment(
    existing: AiringEnrichment?,
    incoming: AiringEnrichment?,
): AiringEnrichment? {
    if (existing == null) return incoming
    if (incoming == null) return existing
    val existingHasArt = !existing.hdCoverUrl.isNullOrBlank() || !existing.bannerUrl.isNullOrBlank()
    val incomingHasArt = !incoming.hdCoverUrl.isNullOrBlank() || !incoming.bannerUrl.isNullOrBlank()
    return when {
        existingHasArt && !incomingHasArt -> existing
        incomingHasArt && !existingHasArt -> incoming
        incoming.fetchedAtEpochMs >= existing.fetchedAtEpochMs -> incoming
        else -> existing
    }
}
