package com.quantavil.aniarc.core.database

import androidx.room.withTransaction
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.database.entity.EnrichmentEntity
import com.quantavil.aniarc.core.database.entity.MediaEntity
import com.quantavil.aniarc.core.database.entity.RelationEntity
import com.quantavil.aniarc.core.database.entity.UserEntryEntity
import com.quantavil.aniarc.core.domain.StatsCalculator
import com.quantavil.aniarc.core.domain.fake.SeedFixtures
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AuthRequiredException
import com.quantavil.aniarc.core.domain.model.BackupRestoreSummary
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.ProgressUpdateResult
import com.quantavil.aniarc.core.domain.model.StatsSnapshot
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.domain.repository.SyncScheduler
import com.quantavil.aniarc.core.domain.repository.TrackerRepository
import com.quantavil.aniarc.core.domain.repository.WidgetRefresher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.format.DateTimeFormatter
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
    private val chunkedStore = MediaChunkedStore(database)
    private val syncEngine = MediaSyncEngine(
        database = database,
        chunkedStore = chunkedStore,
        trackerRepository = trackerRepository,
        preferencesRepository = preferencesRepository,
        syncScheduler = syncScheduler,
        widgetRefresher = widgetRefresher,
    )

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
            .map { StatsCalculator.compute(it) }
            .flowOn(Dispatchers.Default)

    override suspend fun getMediaDetail(malId: Int, type: MediaType): Result<MediaDetail> {
        val remote = trackerRepository.fetchMediaDetail(malId, type)
        if (remote.isSuccess) {
            val detail = remote.getOrThrow()
            val existingEnrich = enrichmentDao.getById(malId, type)?.toDomain()
            val effectiveEnrich = MediaMergePolicy.pickFresherEnrichment(existingEnrich, detail.enrichment)
            val mergedMedia = database.withTransaction {
                val existingMedia = mediaDao.getById(malId, type)?.toDomain()
                val merged = MediaMergePolicy.mergeMediaPreservingRichFields(existingMedia, detail.media)
                mediaDao.upsert(MediaEntity.fromDomain(merged))
                if (effectiveEnrich != null && effectiveEnrich !== existingEnrich) {
                    enrichmentDao.upsertAll(listOf(EnrichmentEntity.fromDomain(effectiveEnrich)))
                }
                if (detail.relations.isNotEmpty()) {
                    relationDao.upsertAll(detail.relations.map { RelationEntity.fromDomain(it) })
                }
                if (detail.recommendations.isNotEmpty()) {
                    chunkedStore.mergeAndUpsertMedia(detail.recommendations)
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
        val capturedEpoch = syncEngine.currentSessionEpoch()
        val prefs = preferencesRepository.preferences.first()
        if (syncEngine.currentSessionEpoch() != capturedEpoch) {
            return Result.failure(AuthRequiredException("Session changed"))
        }
        val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val result = database.withTransaction {
            if (syncEngine.currentSessionEpoch() != capturedEpoch) {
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
        val syncedEntry = syncEngine.pushEntryImmediate(result.updatedEntry, capturedEpoch)
        return Result.success(result.copy(updatedEntry = syncedEntry))
    }

    override suspend fun restoreEntry(entry: UserEntry): Result<Unit> {
        val capturedEpoch = syncEngine.currentSessionEpoch()
        val restored = database.withTransaction {
            if (syncEngine.currentSessionEpoch() != capturedEpoch) return@withTransaction null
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
        syncEngine.pushEntryImmediate(restored, capturedEpoch)
        return Result.success(Unit)
    }

    override suspend fun saveEntry(entry: UserEntry): Result<UserEntry> {
        val capturedEpoch = syncEngine.currentSessionEpoch()
        val pending = database.withTransaction {
            if (syncEngine.currentSessionEpoch() != capturedEpoch) return@withTransaction null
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
        val syncedEntry = syncEngine.pushEntryImmediate(pending, capturedEpoch)
        return Result.success(syncedEntry)
    }

    override suspend fun addToLibrary(media: MediaItem, status: ListStatus): Result<UserEntry> {
        val capturedEpoch = syncEngine.currentSessionEpoch()
        val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val prefs = preferencesRepository.preferences.first()
        if (syncEngine.currentSessionEpoch() != capturedEpoch) {
            return Result.failure(AuthRequiredException("Session changed"))
        }
        var insertedNew = false
        val resultingEntry = database.withTransaction {
            if (syncEngine.currentSessionEpoch() != capturedEpoch) return@withTransaction null
            val existingMedia = mediaDao.getById(media.malId, media.mediaType)?.toDomain()
            mediaDao.upsert(
                MediaEntity.fromDomain(MediaMergePolicy.mergeMediaPreservingRichFields(existingMedia, media)),
            )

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
            syncEngine.pushEntryImmediate(resultingEntry, capturedEpoch)
        } else {
            resultingEntry
        }
        return Result.success(finalEntry)
    }

    override suspend fun markForDeletion(malId: Int, type: MediaType): Result<Unit> {
        val capturedEpoch = syncEngine.currentSessionEpoch()
        val deletedVersion = syncEngine.withEntryLock(malId, type) {
            if (syncEngine.currentSessionEpoch() != capturedEpoch) return@withEntryLock null
            syncEngine.recordDeletedKeyDuringSync(malId, type)
            val deletedAtMs = System.currentTimeMillis()
            database.withTransaction {
                if (syncEngine.currentSessionEpoch() != capturedEpoch) return@withTransaction null
                val existing = userEntryDao.getByIdIncludingPending(malId, type) ?: return@withTransaction null
                userEntryDao.markPendingDelete(malId, type, deletedAtMs)
                existing.mutationVersion + 1L
            }
        }
        if (deletedVersion != null) {
            widgetRefresher.refreshContinueWidget()
            syncEngine.deleteEntryImmediate(malId, type, deletedVersion, capturedEpoch)
        }
        return Result.success(Unit)
    }

    override suspend fun upsertMediaItems(items: List<MediaItem>) {
        if (items.isEmpty()) return
        database.withTransaction {
            chunkedStore.mergeAndUpsertMedia(items)
        }
    }

    override suspend fun upsertEnrichments(enrichments: List<AiringEnrichment>) {
        if (enrichments.isEmpty()) return
        database.withTransaction {
            chunkedStore.mergeAndUpsertEnrichments(enrichments)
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
        return chunkedStore.loadMediaMapByKeys(entries.map { it.malId to it.mediaType }).values.toList()
    }

    override suspend fun getEnrichmentsSnapshot(entries: List<UserEntry>): List<AiringEnrichment> {
        if (entries.isEmpty()) return emptyList()
        return chunkedStore.loadEnrichmentMapByKeys(entries.map { it.malId to it.mediaType }).values.toList()
    }

    override suspend fun restoreBackupAtomic(
        media: List<MediaItem>,
        enrichments: List<AiringEnrichment>,
        entries: List<UserEntry>,
        onBeforeApplyPreferences: (suspend () -> Unit)?,
    ): Result<BackupRestoreSummary> = syncEngine.withSyncLock {
        val now = System.currentTimeMillis()
        runCatchingNonCancel {
            val summary = database.withTransaction {
                chunkedStore.mergeAndUpsertMedia(media)
                chunkedStore.mergeAndUpsertEnrichments(enrichments)
                val validEntries = entries.filter { it.malId > 0 }
                val existingEntries = chunkedStore.loadUserEntryMapByKeys(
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
            summary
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
        syncEngine.nextSessionEpoch()
        syncScheduler.cancelAllSyncWork()
        syncEngine.withSyncLock {
            database.withTransaction {
                userEntryDao.clearAll()
            }
            clearAuthPrefs()
        }
        widgetRefresher.refreshContinueWidget()
    }

    override suspend fun syncWithTracker(): Result<Unit> = syncEngine.syncWithTracker()

    override suspend fun searchMedia(query: String, type: MediaType): Result<List<MediaItem>> =
        trackerRepository.searchMedia(query, type).onSuccess { items -> upsertMediaItems(items) }

    override suspend fun fetchSeasonalAnime(year: Int, season: String): Result<List<MediaItem>> =
        trackerRepository.fetchSeasonalAnime(year, season).onSuccess { items -> upsertMediaItems(items) }

    override suspend fun fetchSuggestions(limit: Int): Result<List<MediaItem>> =
        trackerRepository.fetchSuggestions(limit).onSuccess { items -> upsertMediaItems(items) }

    override suspend fun fetchRankings(type: MediaType, rankingType: String): Result<List<MediaItem>> =
        trackerRepository.fetchRankings(type, rankingType).onSuccess { items -> upsertMediaItems(items) }

    companion object {
        const val MAX_ENTRY_SYNC_RETRIES = 5

        internal fun shouldDeleteAllSyncedOnEmptyRemote(localSyncedCount: Int): Boolean =
            MediaMergePolicy.shouldDeleteAllSyncedOnEmptyRemote(localSyncedCount)

        internal fun computeNextSyncFailure(
            previousRetryCount: Int,
            pendingState: SyncState,
            error: Throwable?,
        ): Pair<Int, SyncState> = MediaMergePolicy.computeNextSyncFailure(
            previousRetryCount = previousRetryCount,
            pendingState = pendingState,
            error = error,
        )

        internal fun mergeMediaPreservingRichFields(
            existing: MediaItem?,
            incoming: MediaItem,
        ): MediaItem = MediaMergePolicy.mergeMediaPreservingRichFields(existing, incoming)
    }
}
