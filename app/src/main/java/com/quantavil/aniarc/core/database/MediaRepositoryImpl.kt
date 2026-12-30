package com.quantavil.aniarc.core.database

import androidx.room.withTransaction
import com.quantavil.aniarc.core.database.entity.EnrichmentEntity
import com.quantavil.aniarc.core.database.entity.MediaEntity
import com.quantavil.aniarc.core.database.entity.RelationEntity
import com.quantavil.aniarc.core.database.entity.UserEntryEntity
import com.quantavil.aniarc.core.domain.fake.SeedFixtures
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.BackupRestoreSummary
import com.quantavil.aniarc.core.domain.model.GenreStat
import com.quantavil.aniarc.core.domain.model.LabeledStat
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaType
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    private val syncMutex = Mutex()

    override fun observeLibrary(type: MediaType?): Flow<List<LibraryItem>> {
        val entriesFlow = if (type != null) {
            userEntryDao.observeVisibleByType(type)
        } else {
            userEntryDao.observeVisibleAll()
        }
        val mediaFlow = if (type != null) mediaDao.observeByType(type) else mediaDao.observeAll()
        return combine(entriesFlow, mediaFlow, enrichmentDao.observeAll(), ::combineLibraryItems)
            .flowOn(Dispatchers.Default)
    }

    override fun observeContinueTracking(type: MediaType?, limit: Int): Flow<List<LibraryItem>> {
        val entriesFlow = if (type != null) {
            userEntryDao.observeCurrentByType(type, limit)
        } else {
            userEntryDao.observeCurrentAll(limit)
        }
        val mediaFlow = if (type != null) mediaDao.observeByType(type) else mediaDao.observeAll()
        return combine(entriesFlow, mediaFlow, enrichmentDao.observeAll(), ::combineLibraryItems)
            .flowOn(Dispatchers.Default)
    }

    private fun combineLibraryItems(
        entries: List<UserEntryEntity>,
        media: List<MediaEntity>,
        enrichments: List<EnrichmentEntity>,
    ): List<LibraryItem> {
        val mediaMap = media.associateBy { it.malId to it.mediaType }
        val enrichMap = enrichments.associateBy { it.malId to it.mediaType }
        return entries.mapNotNull { entry ->
            val mediaEntity = mediaMap[entry.malId to entry.mediaType] ?: return@mapNotNull null
            LibraryItem(
                media = mediaEntity.toDomain(),
                entry = entry.toDomain(),
                enrichment = enrichMap[entry.malId to entry.mediaType]?.toDomain(),
            )
        }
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
                    val mergedRecs = detail.recommendations.map { rec ->
                        val existingRec = mediaDao.getById(rec.malId, rec.mediaType)?.toDomain()
                        MediaEntity.fromDomain(mergeMediaPreservingRichFields(existingRec, rec))
                    }
                    mediaDao.upsertAll(mergedRecs)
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
        val prefs = preferencesRepository.preferences.first()
        val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val result = database.withTransaction {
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
            )
            userEntryDao.upsert(UserEntryEntity.fromDomain(updated))
            ProgressUpdateResult(
                updatedEntry = updated,
                previousEntry = previous,
                autoCompleted = autoCompleted,
                movedToCurrent = movedToCurrent,
            )
        } ?: return Result.failure(NoSuchElementException("Entry ($type, $malId) not found"))

        val syncedEntry = pushEntryImmediate(result.updatedEntry)
        widgetRefresher.refreshContinueWidget()
        return Result.success(result.copy(updatedEntry = syncedEntry))
    }

    override suspend fun restoreEntry(entry: UserEntry): Result<Unit> {
        val restored = entry.copy(
            updatedAtEpochMs = System.currentTimeMillis(),
            syncState = SyncState.PENDING_UPDATE,
        )
        userEntryDao.upsert(UserEntryEntity.fromDomain(restored))
        pushEntryImmediate(restored)
        widgetRefresher.refreshContinueWidget()
        return Result.success(Unit)
    }

    override suspend fun saveEntry(entry: UserEntry): Result<UserEntry> {
        val pending = entry.copy(
            updatedAtEpochMs = System.currentTimeMillis(),
            syncState = SyncState.PENDING_UPDATE,
        )
        userEntryDao.upsert(UserEntryEntity.fromDomain(pending))
        val syncedEntry = pushEntryImmediate(pending)
        widgetRefresher.refreshContinueWidget()
        return Result.success(syncedEntry)
    }

    override suspend fun addToLibrary(media: MediaItem, status: ListStatus): Result<UserEntry> {
        val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val prefs = preferencesRepository.preferences.first()
        var insertedNew = false
        val resultingEntry = database.withTransaction {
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
            )
            userEntryDao.upsert(UserEntryEntity.fromDomain(entry))
            entry
        }
        val finalEntry = if (insertedNew) {
            val synced = pushEntryImmediate(resultingEntry)
            widgetRefresher.refreshContinueWidget()
            synced
        } else {
            resultingEntry
        }
        return Result.success(finalEntry)
    }

    override suspend fun markForDeletion(malId: Int, type: MediaType): Result<Unit> {
        val deletedAtMs = System.currentTimeMillis()
        userEntryDao.markPendingDelete(malId, type, deletedAtMs)
        deleteEntryImmediate(malId, type, deletedAtMs)
        widgetRefresher.refreshContinueWidget()
        return Result.success(Unit)
    }

    private suspend fun pushEntryImmediate(pending: UserEntry): UserEntry {
        val push = try {
            trackerRepository.pushEntryUpdate(pending)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
        return if (push.isSuccess) {
            val remoteEntry = push.getOrThrow().copy(syncState = SyncState.SYNCED)
            database.withTransaction {
                val current = userEntryDao.getByIdIncludingPending(pending.malId, pending.mediaType)
                if (current != null &&
                    current.syncState == SyncState.PENDING_UPDATE &&
                    current.updatedAtEpochMs == pending.updatedAtEpochMs
                ) {
                    userEntryDao.upsert(UserEntryEntity.fromDomain(remoteEntry))
                    remoteEntry
                } else {
                    pending
                }
            }
        } else {
            syncScheduler.enqueuePendingSync()
            pending
        }
    }

    private suspend fun deleteEntryImmediate(malId: Int, type: MediaType, deletedAtMs: Long) {
        val del = try {
            trackerRepository.deleteEntry(malId, type)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
        if (del.isSuccess) {
            database.withTransaction {
                val current = userEntryDao.getByIdIncludingPending(malId, type)
                if (current != null &&
                    current.syncState == SyncState.PENDING_DELETE &&
                    current.updatedAtEpochMs == deletedAtMs
                ) {
                    userEntryDao.hardDelete(malId, type)
                }
            }
        } else {
            syncScheduler.enqueuePendingSync()
        }
    }

    override suspend fun upsertMediaItems(items: List<MediaItem>) {
        if (items.isEmpty()) return
        database.withTransaction {
            val merged = items.map { incoming ->
                val existing = mediaDao.getById(incoming.malId, incoming.mediaType)?.toDomain()
                MediaEntity.fromDomain(mergeMediaPreservingRichFields(existing, incoming))
            }
            mediaDao.upsertAll(merged)
        }
    }

    override suspend fun upsertEnrichments(enrichments: List<AiringEnrichment>) {
        if (enrichments.isEmpty()) return
        database.withTransaction {
            val merged = enrichments.mapNotNull { incoming ->
                val existing = enrichmentDao.getById(incoming.malId, incoming.mediaType)?.toDomain()
                val chosen = pickFresherEnrichment(existing, incoming) ?: return@mapNotNull null
                EnrichmentEntity.fromDomain(chosen)
            }
            if (merged.isNotEmpty()) {
                enrichmentDao.upsertAll(merged)
            }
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
        val keys = entries.map { it.malId to it.mediaType }.toSet()
        return mediaDao.getAllSnapshot()
            .filter { (it.malId to it.mediaType) in keys }
            .map { it.toDomain() }
    }

    override suspend fun getEnrichmentsSnapshot(entries: List<UserEntry>): List<AiringEnrichment> {
        if (entries.isEmpty()) return emptyList()
        val keys = entries.map { it.malId to it.mediaType }.toSet()
        return enrichmentDao.getAllSnapshot()
            .filter { (it.malId to it.mediaType) in keys }
            .map { it.toDomain() }
    }

    override suspend fun restoreBackupAtomic(
        media: List<MediaItem>,
        enrichments: List<AiringEnrichment>,
        entries: List<UserEntry>,
        onBeforeApplyPreferences: (suspend () -> Unit)?,
    ): Result<BackupRestoreSummary> {
        val now = System.currentTimeMillis()
        return try {
            val summary = database.withTransaction {
                if (media.isNotEmpty()) {
                    val mergedMedia = media.map { incoming ->
                        val existing = mediaDao.getById(incoming.malId, incoming.mediaType)?.toDomain()
                        MediaEntity.fromDomain(mergeMediaPreservingRichFields(existing, incoming))
                    }
                    mediaDao.upsertAll(mergedMedia)
                }
                if (enrichments.isNotEmpty()) {
                    val mergedEnrich = enrichments.mapNotNull { incoming ->
                        val existing = enrichmentDao.getById(incoming.malId, incoming.mediaType)?.toDomain()
                        pickFresherEnrichment(existing, incoming)?.let(EnrichmentEntity::fromDomain)
                    }
                    if (mergedEnrich.isNotEmpty()) {
                        enrichmentDao.upsertAll(mergedEnrich)
                    }
                }
                var restoredCount = 0
                val failed = mutableListOf<String>()
                for (entry in entries) {
                    if (entry.malId <= 0) {
                        failed.add("invalid:${entry.mediaType}:${entry.malId}")
                        continue
                    }
                    val normalized = entry.copy(
                        progress = entry.progress.coerceAtLeast(0),
                        volumesProgress = if (entry.mediaType == MediaType.MANGA) entry.volumesProgress.coerceAtLeast(0) else 0,
                        score = entry.score.coerceIn(0, 10),
                        repeatCount = entry.repeatCount.coerceAtLeast(0),
                        updatedAtEpochMs = if (entry.updatedAtEpochMs > 0L) entry.updatedAtEpochMs else now,
                        syncState = SyncState.PENDING_UPDATE,
                    )
                    userEntryDao.upsert(UserEntryEntity.fromDomain(normalized))
                    restoredCount += 1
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
        // 1. Drain outgoing queue before pulling remote lists so local edits are never overwritten.
        var failedPushCount = 0
        var failedDeleteCount = 0
        var lastDrainError: Throwable? = null

        val pending = userEntryDao.getPendingSyncEntries()
        for (entity in pending) {
            when (entity.syncState) {
                SyncState.PENDING_UPDATE -> {
                    val push = trackerRepository.pushEntryUpdate(entity.toDomain())
                    if (push.isSuccess) {
                        val remoteEntry = push.getOrThrow().copy(syncState = SyncState.SYNCED)
                        database.withTransaction {
                            val current = userEntryDao.getByIdIncludingPending(entity.malId, entity.mediaType)
                            // Only mark SYNCED if the user hasn't made a newer edit while the push was in flight.
                            if (current != null &&
                                current.syncState == SyncState.PENDING_UPDATE &&
                                current.updatedAtEpochMs == entity.updatedAtEpochMs
                            ) {
                                userEntryDao.upsert(UserEntryEntity.fromDomain(remoteEntry))
                            }
                        }
                    } else {
                        failedPushCount += 1
                        lastDrainError = push.exceptionOrNull()
                    }
                }

                SyncState.PENDING_DELETE -> {
                    val del = trackerRepository.deleteEntry(entity.malId, entity.mediaType)
                    if (del.isSuccess) {
                        database.withTransaction {
                            val current = userEntryDao.getByIdIncludingPending(entity.malId, entity.mediaType)
                            if (current != null &&
                                current.syncState == SyncState.PENDING_DELETE &&
                                current.updatedAtEpochMs == entity.updatedAtEpochMs
                            ) {
                                userEntryDao.hardDelete(entity.malId, entity.mediaType)
                            }
                        }
                    } else {
                        failedDeleteCount += 1
                        lastDrainError = del.exceptionOrNull()
                    }
                }

                SyncState.SYNCED -> Unit
            }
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

        val animePairs = animePull.getOrThrow()
        val mangaPairs = mangaPull.getOrThrow()
        val allPairs = animePairs + mangaPairs

        // 3. Reconcile inside one transaction: preserve any pending rows, remove SYNCED rows deleted remotely.
        database.withTransaction {
            val mergedMedia = allPairs.map { (item, _) ->
                val existing = mediaDao.getById(item.malId, item.mediaType)?.toDomain()
                MediaEntity.fromDomain(mergeMediaPreservingRichFields(existing, item))
            }
            if (mergedMedia.isNotEmpty()) {
                mediaDao.upsertAll(mergedMedia)
            }
            for ((_, remoteEntry) in allPairs) {
                val local = userEntryDao.getByIdIncludingPending(remoteEntry.malId, remoteEntry.mediaType)
                if (local == null || local.syncState == SyncState.SYNCED) {
                    userEntryDao.upsert(UserEntryEntity.fromDomain(remoteEntry.copy(syncState = SyncState.SYNCED)))
                }
            }

            reconcileDeletedRemoteEntries(MediaType.ANIME, animePairs.map { it.second.malId })
            reconcileDeletedRemoteEntries(MediaType.MANGA, mangaPairs.map { it.second.malId })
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
    }

    private suspend fun reconcileDeletedRemoteEntries(type: MediaType, remoteIds: List<Int>) {
        if (remoteIds.isEmpty()) {
            userEntryDao.deleteAllSyncedForType(type)
            return
        }
        // Guard against SQLite's bind parameter limit (999) for large lists.
        if (remoteIds.size <= SQLITE_IN_LIMIT) {
            userEntryDao.deleteSyncedNotIn(type, remoteIds)
        } else {
            val remoteSet = remoteIds.toHashSet()
            val localRows = userEntryDao.getVisibleByTypeSnapshot(type)
            for (row in localRows) {
                if (row.syncState == SyncState.SYNCED && row.malId !in remoteSet) {
                    userEntryDao.hardDelete(row.malId, type)
                }
            }
        }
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
