package com.quantavil.aniarc.core.database

import androidx.room.withTransaction
import com.quantavil.aniarc.core.common.DateFormatters
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.data.TrackerRegistry
import com.quantavil.aniarc.core.database.entity.HomeFeedCacheEntity
import com.quantavil.aniarc.core.database.entity.MediaEntity
import com.quantavil.aniarc.core.database.entity.UserEntryEntity
import com.quantavil.aniarc.core.database.entity.resolveMediaKey
import com.quantavil.aniarc.core.database.entity.roomJson
import com.quantavil.aniarc.core.domain.StatsCalculator
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AuthRequiredException
import com.quantavil.aniarc.core.domain.model.BackupRestoreSummary
import com.quantavil.aniarc.core.domain.model.ExternalIds
import com.quantavil.aniarc.core.domain.model.HomeCatalogKey
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaDetailLoadResult
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaKey
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.NewsArticle
import com.quantavil.aniarc.core.domain.model.ProgressUpdateResult
import com.quantavil.aniarc.core.domain.model.StatsSnapshot
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.CachedHomeRail
import com.quantavil.aniarc.core.domain.repository.HomeCatalogBatchResponse
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.domain.repository.SyncScheduler
import com.quantavil.aniarc.core.domain.repository.WidgetRefresher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class MediaRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val trackerRegistry: TrackerRegistry,
    private val preferencesRepository: PreferencesRepository,
    private val syncScheduler: SyncScheduler,
    private val widgetRefresher: WidgetRefresher,
) : MediaRepository {
    private val mediaDao = database.mediaDao()
    private val mediaDetailDao = database.mediaDetailDao()
    private val userEntryDao = database.userEntryDao()
    private val enrichmentDao = database.enrichmentDao()
    private val relationDao = database.relationDao()
    private val homeFeedCacheDao = database.homeFeedCacheDao()
    private val chunkedStore = MediaChunkedStore(database)
    private val detailStore = MediaDetailStore(
        database = database,
        mediaDao = mediaDao,
        mediaDetailDao = mediaDetailDao,
        enrichmentDao = enrichmentDao,
        relationDao = relationDao,
        chunkedStore = chunkedStore,
    )
    private val syncEngine = MediaSyncEngine(
        database = database,
        chunkedStore = chunkedStore,
        trackerRegistry = trackerRegistry,
        preferencesRepository = preferencesRepository,
        syncScheduler = syncScheduler,
        widgetRefresher = widgetRefresher,
    )

    private fun activeProviderFlow(): Flow<TrackerProvider> = preferencesRepository.preferences
        .map { it.activeTracker }
        .distinctUntilChanged()

    private suspend fun activeProvider(): TrackerProvider = preferencesRepository.currentPreferences?.activeTracker
        ?: preferencesRepository.preferences.first().activeTracker

    override fun observeLibrary(type: MediaType?): Flow<List<LibraryItem>> = activeProviderFlow()
        .flatMapLatest { provider ->
            if (type != null) {
                userEntryDao.observeLibraryJoinByType(provider, type)
            } else {
                userEntryDao.observeLibraryJoinAll(provider)
            }
        }
        .map { rows -> rows.map { it.toDomain() } }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    override fun observeContinueTracking(type: MediaType?, limit: Int): Flow<List<LibraryItem>> = activeProviderFlow()
        .flatMapLatest { provider ->
            if (type != null) {
                userEntryDao.observeContinueJoinByType(provider, type, limit)
            } else {
                userEntryDao.observeContinueJoinAll(provider, limit)
            }
        }
        .map { rows -> rows.map { it.toDomain() } }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    override fun observeUpcomingAiringCandidates(nowEpochSec: Long, horizonEpochSec: Long, limit: Int): Flow<List<LibraryItem>> =
        activeProviderFlow().flatMapLatest { provider ->
            combine(
                enrichmentDao.observeUpcomingAiringIds(provider, nowEpochSec + 1L, horizonEpochSec, limit),
                userEntryDao.observeLibraryJoinByType(provider, MediaType.ANIME).map { rows -> rows.map { it.toDomain() } },
            ) { upcomingKeys, libraryItems ->
                if (upcomingKeys.isEmpty()) return@combine emptyList()
                val itemMap = libraryItems.associateBy { it.media.mediaKey }
                upcomingKeys.mapNotNull { key -> itemMap[key] }
            }
        }.flowOn(Dispatchers.Default)

    override fun observeEntry(malId: Int, type: MediaType): Flow<UserEntry?> = activeProviderFlow()
        .flatMapLatest { provider -> userEntryDao.observeVisibleById(provider, malId, type) }
        .map { it?.toDomain() }
        .flowOn(Dispatchers.Default)

    override fun observeEntryByKey(mediaKey: String, type: MediaType): Flow<UserEntry?> = activeProviderFlow()
        .flatMapLatest { provider -> userEntryDao.observeVisibleByKey(provider, mediaKey, type) }
        .map { it?.toDomain() }
        .flowOn(Dispatchers.Default)

    override fun observeMediaItem(malId: Int, type: MediaType): Flow<MediaItem?> = mediaDao
        .observeById(malId, type)
        .map { it?.toDomain() }
        .flowOn(Dispatchers.Default)

    override fun observeMediaItemByKey(mediaKey: String, type: MediaType): Flow<MediaItem?> = mediaDao
        .observeByKey(mediaKey, type)
        .map { it?.toDomain() }
        .flowOn(Dispatchers.Default)

    override fun observeEnrichment(malId: Int, type: MediaType): Flow<AiringEnrichment?> = enrichmentDao
        .observeById(malId, type)
        .map { it?.toDomain() }
        .flowOn(Dispatchers.Default)

    override fun observeEnrichmentByKey(mediaKey: String, type: MediaType): Flow<AiringEnrichment?> = enrichmentDao
        .observeByKey(mediaKey, type)
        .map { it?.toDomain() }
        .flowOn(Dispatchers.Default)

    override fun observeAllEnrichmentsMap(): Flow<Map<Pair<String, MediaType>, AiringEnrichment>> = enrichmentDao.observeAll().map { rows ->
        rows.associate { row ->
            (row.mediaKey to row.mediaType) to row.toDomain()
        }
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    override fun observeCachedArtworkPool(type: MediaType, limit: Int): Flow<List<MediaItem>> = mediaDao
        .observeCachedArtworkPool(type, limit)
        .map { rows -> rows.map { it.toDomain() } }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    override fun observeRelations(malId: Int, type: MediaType): Flow<List<MediaRelation>> = relationDao
        .observeForMedia(malId, type)
        .map { list -> list.map { it.toDomain() } }
        .flowOn(Dispatchers.Default)

    override fun observeRelationsByKey(mediaKey: String, type: MediaType): Flow<List<MediaRelation>> = relationDao
        .observeForMediaKey(mediaKey, type)
        .map { list -> list.map { it.toDomain() } }
        .flowOn(Dispatchers.Default)

    override fun observeAllEntriesMap(type: MediaType): Flow<Map<String, UserEntry>> = activeProviderFlow()
        .flatMapLatest { provider -> userEntryDao.observeVisibleByType(provider, type) }
        .map { list ->
            list.associate { it.mediaKey to it.toDomain() }
        }
        .flowOn(Dispatchers.Default)

    override fun observePendingSyncCount(): Flow<Int> = activeProviderFlow()
        .flatMapLatest { provider -> userEntryDao.observePendingSyncCount(provider) }

    override fun observeFailedSyncCount(): Flow<Int> = activeProviderFlow()
        .flatMapLatest { provider -> userEntryDao.observeFailedSyncCount(provider) }

    override suspend fun retryFailedEntries(): Result<Int> {
        val provider = activeProvider()
        val resetCount = userEntryDao.retryFailedByProvider(provider)
        if (resetCount > 0) {
            syncScheduler.enqueuePendingSync()
        }
        return Result.success(resetCount)
    }

    override fun observeStats(type: MediaType?): Flow<StatsSnapshot> = observeLibrary(type)
        .map { StatsCalculator.compute(it) }
        .flowOn(Dispatchers.Default)

    override suspend fun getMediaDetail(malId: Int, type: MediaType): Result<MediaDetail> {
        val existingMediaForIds = mediaDao.getById(malId, type)?.toDomain()
        val mediaKey = MediaKey.forMal(malId).value
        val externalIds = ExternalIds(
            malId = malId,
            anilistId = existingMediaForIds?.anilistId,
        )
        return getMediaDetailByKey(mediaKey = mediaKey, externalIds = externalIds, type = type)
    }

    override suspend fun getMediaDetailByKey(mediaKey: String, externalIds: ExternalIds, type: MediaType): Result<MediaDetail> =
        getMediaDetailResultByKey(mediaKey, externalIds, type).map { it.detail }

    override suspend fun getMediaDetailResultByKey(
        mediaKey: String,
        externalIds: ExternalIds,
        type: MediaType,
    ): Result<MediaDetailLoadResult> {
        val existingMediaForIds = mediaDao.getByKey(mediaKey, type)?.toDomain()
        val resolvedIds = detailStore.resolveExternalIds(mediaKey, externalIds, existingMediaForIds)
        val provider = detailStore.resolveProvider(activeProvider(), resolvedIds)
        val remote = trackerRegistry.requireService(provider).fetchMediaDetail(
            mediaKey = MediaKey(mediaKey),
            externalIds = resolvedIds,
            type = type,
        )
        if (remote.isSuccess) {
            return Result.success(
                MediaDetailLoadResult(
                    detail = detailStore.persistRemoteDetail(type, remote.getOrThrow()),
                    isStale = false,
                    remoteError = null,
                ),
            )
        }
        val cachedDetail = detailStore.loadCachedDetail(mediaKey, type)
            ?: return Result.failure(remote.exceptionOrNull() ?: NoSuchElementException("Detail unavailable offline"))
        return Result.success(
            MediaDetailLoadResult(
                detail = cachedDetail,
                isStale = true,
                remoteError = remote.exceptionOrNull(),
            ),
        )
    }

    override suspend fun incrementProgress(malId: Int, type: MediaType): Result<ProgressUpdateResult> {
        val provider = activeProvider()
        val mediaKey = userEntryDao.getByIdIncludingPending(provider, malId, type)?.mediaKey
            ?: MediaKey.forMal(malId).value
        return incrementProgressByKey(mediaKey = mediaKey, type = type)
    }

    override suspend fun incrementProgressByKey(mediaKey: String, type: MediaType): Result<ProgressUpdateResult> {
        val capturedEpoch = syncEngine.currentSessionEpoch()
        val prefs = preferencesRepository.preferences.first()
        val provider = prefs.activeTracker
        if (syncEngine.currentSessionEpoch() != capturedEpoch) {
            return Result.failure(AuthRequiredException("Session changed"))
        }
        val today = LocalDate.now().format(DateFormatters.STRICT_ISO_DATE)
        val result = syncEngine.withEntryLock(provider, mediaKey, type) {
            database.withTransaction {
                if (syncEngine.currentSessionEpoch() != capturedEpoch) {
                    return@withTransaction null
                }
                syncEngine.recordMutatedKeyDuringSync(provider, mediaKey, type)
                val existingEntity = userEntryDao.getByKeyIncludingPending(provider, mediaKey, type)
                    ?: return@withTransaction null
                if (existingEntity.syncState == SyncState.PENDING_DELETE) {
                    return@withTransaction null
                }
                val previous = existingEntity.toDomain()
                val media = mediaDao.getByKey(existingEntity.mediaKey, type)
                val progressResult = computeIncrementResult(
                    previous = previous,
                    existingEntity = existingEntity,
                    totalUnits = media?.totalUnits?.takeIf { it > 0 },
                    provider = provider,
                    today = today,
                    autoStartDate = prefs.autoStartDate,
                    autoCompleteEnabled = prefs.autoComplete,
                )
                userEntryDao.upsert(UserEntryEntity.fromDomain(progressResult.updatedEntry))
                progressResult
            }
        } ?: return Result.failure(NoSuchElementException("Entry ($type, $mediaKey) not found"))

        widgetRefresher.refreshContinueWidget()
        val syncedEntry = syncEngine.pushEntryImmediate(result.updatedEntry, capturedEpoch)
        return Result.success(result.copy(updatedEntry = syncedEntry))
    }

    private fun computeIncrementResult(
        previous: UserEntry,
        existingEntity: UserEntryEntity,
        totalUnits: Int?,
        provider: TrackerProvider,
        today: String,
        autoStartDate: Boolean,
        autoCompleteEnabled: Boolean,
    ): ProgressUpdateResult {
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
            if (autoStartDate && startDate.isNullOrBlank()) {
                startDate = today
            }
        }
        val shouldAutoComplete = autoCompleteEnabled && totalUnits != null && nextProgress >= totalUnits
        if (shouldAutoComplete && previous.status != ListStatus.COMPLETED) {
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
            provider = provider,
            remoteEntryId = previous.remoteEntryId,
            isRepeating = previous.isRepeating,
            isPrivate = previous.isPrivate,
            mediaKey = existingEntity.mediaKey,
        )
        return ProgressUpdateResult(
            updatedEntry = updated,
            previousEntry = previous,
            autoCompleted = autoCompleted,
            movedToCurrent = movedToCurrent,
        )
    }

    override suspend fun restoreEntry(entry: UserEntry): Result<Unit> {
        val capturedEpoch = syncEngine.currentSessionEpoch()
        val provider = entry.provider
        val mediaKey = resolveMediaKey(entry.mediaKey, entry.malId, null)
        val restored = syncEngine.withEntryLock(provider, mediaKey, entry.mediaType) {
            database.withTransaction {
                if (syncEngine.currentSessionEpoch() != capturedEpoch) return@withTransaction null
                syncEngine.recordMutatedKeyDuringSync(provider, mediaKey, entry.mediaType)
                val existing = userEntryDao.getByKeyIncludingPending(provider, mediaKey, entry.mediaType)
                val updated = entry.copy(
                    provider = provider,
                    mediaKey = mediaKey,
                    remoteEntryId = entry.remoteEntryId ?: existing?.remoteEntryId,
                    updatedAtEpochMs = System.currentTimeMillis(),
                    syncState = SyncState.PENDING_UPDATE,
                    mutationVersion = (existing?.mutationVersion ?: entry.mutationVersion) + 1L,
                    retryCount = 0,
                    lastSyncError = null,
                )
                userEntryDao.upsert(UserEntryEntity.fromDomain(updated))
                updated
            }
        } ?: return Result.failure(AuthRequiredException("Session changed"))
        widgetRefresher.refreshContinueWidget()
        val synced = syncEngine.pushEntryImmediate(restored, capturedEpoch)
        if (synced.syncState == SyncState.SYNC_FAILED) {
            return Result.failure(java.io.IOException(synced.lastSyncError ?: "Failed to restore entry"))
        }
        return Result.success(Unit)
    }

    override suspend fun saveEntry(entry: UserEntry): Result<UserEntry> {
        val capturedEpoch = syncEngine.currentSessionEpoch()
        val provider = entry.provider
        val mediaKey = resolveMediaKey(entry.mediaKey, entry.malId, null)
        val pending = syncEngine.withEntryLock(provider, mediaKey, entry.mediaType) {
            database.withTransaction {
                if (syncEngine.currentSessionEpoch() != capturedEpoch) return@withTransaction null
                syncEngine.recordMutatedKeyDuringSync(provider, mediaKey, entry.mediaType)
                val existing = userEntryDao.getByKeyIncludingPending(provider, mediaKey, entry.mediaType)
                val updated = entry.copy(
                    provider = provider,
                    mediaKey = mediaKey,
                    remoteEntryId = entry.remoteEntryId ?: existing?.remoteEntryId,
                    updatedAtEpochMs = System.currentTimeMillis(),
                    syncState = SyncState.PENDING_UPDATE,
                    mutationVersion = (existing?.mutationVersion ?: entry.mutationVersion) + 1L,
                    retryCount = 0,
                    lastSyncError = null,
                )
                userEntryDao.upsert(UserEntryEntity.fromDomain(updated))
                updated
            }
        } ?: return Result.failure(AuthRequiredException("Session changed"))
        widgetRefresher.refreshContinueWidget()
        val syncedEntry = syncEngine.pushEntryImmediate(pending, capturedEpoch)
        return Result.success(syncedEntry)
    }

    override suspend fun addToLibrary(media: MediaItem, status: ListStatus): Result<UserEntry> {
        val capturedEpoch = syncEngine.currentSessionEpoch()
        val today = LocalDate.now().format(DateFormatters.STRICT_ISO_DATE)
        val prefs = preferencesRepository.preferences.first()
        val provider = prefs.activeTracker
        val mediaKey = resolveMediaKey(media.mediaKey, media.malId, media.anilistId)
        if (syncEngine.currentSessionEpoch() != capturedEpoch) {
            return Result.failure(AuthRequiredException("Session changed"))
        }
        var insertedNew = false
        val resultingEntry = syncEngine.withEntryLock(provider, mediaKey, media.mediaType) {
            database.withTransaction {
                if (syncEngine.currentSessionEpoch() != capturedEpoch) return@withTransaction null
                val existingMedia = mediaDao.getByKey(mediaKey, media.mediaType)?.toDomain()
                mediaDao.upsert(
                    MediaEntity.fromDomain(
                        MediaMergePolicy.mergeMediaPreservingRichFields(existingMedia, media)
                            .copy(mediaKey = mediaKey),
                    ),
                )

                val existing = userEntryDao.getByKeyIncludingPending(provider, mediaKey, media.mediaType)
                if (existing != null && existing.syncState != SyncState.PENDING_DELETE) {
                    return@withTransaction existing.toDomain()
                }

                insertedNew = true
                syncEngine.recordMutatedKeyDuringSync(provider, mediaKey, media.mediaType)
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
                    provider = provider,
                    remoteEntryId = existing?.remoteEntryId,
                    mediaKey = mediaKey,
                )
                userEntryDao.upsert(UserEntryEntity.fromDomain(entry))
                entry
            }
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
        val provider = activeProvider()
        val preExisting = userEntryDao.getByIdIncludingPending(provider, malId, type)
            ?: return Result.success(Unit)
        return markForDeletionByKey(mediaKey = preExisting.mediaKey, type = type)
    }

    override suspend fun markForDeletionByKey(mediaKey: String, type: MediaType): Result<Unit> {
        val capturedEpoch = syncEngine.currentSessionEpoch()
        val provider = activeProvider()
        val preExisting = userEntryDao.getByKeyIncludingPending(provider, mediaKey, type)
            ?: return Result.success(Unit)
        val malId = preExisting.malId ?: 0
        val deletedVersion = syncEngine.withEntryLock(provider, mediaKey, type) {
            if (syncEngine.currentSessionEpoch() != capturedEpoch) return@withEntryLock null
            syncEngine.recordDeletedKeyDuringSync(provider, mediaKey, type)
            val deletedAtMs = System.currentTimeMillis()
            database.withTransaction {
                if (syncEngine.currentSessionEpoch() != capturedEpoch) return@withTransaction null
                val existing = userEntryDao.getByKeyIncludingPending(provider, mediaKey, type)
                    ?: return@withTransaction null
                userEntryDao.markPendingDeleteByKey(provider, mediaKey, type, deletedAtMs)
                existing.mutationVersion + 1L
            }
        }
        if (deletedVersion != null) {
            widgetRefresher.refreshContinueWidget()
            syncEngine.deleteEntryImmediate(provider, mediaKey, malId, type, deletedVersion, capturedEpoch)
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

    override suspend fun getEntriesSnapshot(type: MediaType?): List<UserEntry> {
        val provider = activeProvider()
        return if (type != null) {
            userEntryDao.getVisibleByTypeSnapshot(provider, type).map { it.toDomain() }
        } else {
            userEntryDao.getVisibleAllSnapshot(provider).map { it.toDomain() }
        }
    }

    override suspend fun getMediaSnapshot(entries: List<UserEntry>): List<MediaItem> {
        if (entries.isEmpty()) return emptyList()
        return chunkedStore.loadMediaMapByKeys(
            entries.map { resolveMediaKey(it.mediaKey, it.malId, null) to it.mediaType },
        ).values.toList()
    }

    override suspend fun getEnrichmentsSnapshot(entries: List<UserEntry>): List<AiringEnrichment> {
        if (entries.isEmpty()) return emptyList()
        return chunkedStore.loadEnrichmentMapByKeys(
            entries.map { resolveMediaKey(it.mediaKey, it.malId, null) to it.mediaType },
        ).values.toList()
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
                val validEntries = entries.filter { it.mediaKey.isNotBlank() || it.malId > 0 }
                val existingEntries = HashMap<Triple<TrackerProvider, String, MediaType>, UserEntryEntity>(validEntries.size)
                validEntries.groupBy { it.provider }.forEach { (provider, providerEntries) ->
                    val loaded = chunkedStore.loadUserEntryMapByKeys(
                        provider = provider,
                        keys = providerEntries.map { resolveMediaKey(it.mediaKey, it.malId, null) to it.mediaType },
                    )
                    loaded.forEach { (pairKey, entity) ->
                        existingEntries[Triple(provider, pairKey.first, pairKey.second)] = entity
                    }
                }
                val toUpsert = ArrayList<UserEntryEntity>(validEntries.size)
                var restoredCount = 0
                val failed = mutableListOf<String>()
                for (entry in entries) {
                    if (entry.mediaKey.isBlank() && entry.malId <= 0) {
                        failed.add("invalid:${entry.mediaType}:${entry.malId}")
                        continue
                    }
                    val mediaKey = resolveMediaKey(entry.mediaKey, entry.malId, null)
                    val key = Triple(entry.provider, mediaKey, entry.mediaType)
                    val existing = existingEntries[key]
                    val normalized = entry.copy(
                        mediaKey = mediaKey,
                        provider = entry.provider,
                        remoteEntryId = entry.remoteEntryId ?: existing?.remoteEntryId,
                        progress = entry.progress.coerceAtLeast(0),
                        volumesProgress = if (entry.mediaType == MediaType.MANGA) entry.volumesProgress.coerceAtLeast(0) else 0,
                        score = entry.score.coerceIn(0, 10),
                        repeatCount = entry.repeatCount.coerceAtLeast(0),
                        updatedAtEpochMs = if (entry.updatedAtEpochMs > 0L) entry.updatedAtEpochMs else now,
                        syncState = SyncState.SYNCED,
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

            // Imported entries are restored in SYNCED state and never pushed implicitly, so a backup
            // cannot overwrite the live tracker list without an explicit user edit.
            widgetRefresher.refreshContinueWidget()
            summary
        }
    }

    override suspend fun getMediaIdsNeedingEnrichment(type: MediaType, staleBeforeMs: Long, limit: Int): List<Int> =
        enrichmentDao.getStaleMediaIds(type, staleBeforeMs, limit)

    override suspend fun getReleasingAnimeIdsNeedingAiring(staleBeforeMs: Long, limit: Int): List<Int> =
        enrichmentDao.getStaleReleasingAnimeIds(staleBeforeMs, limit)

    override suspend fun cancelAndClearSession(clearAuthPrefs: suspend () -> Unit) {
        clearProviderSession(TrackerProvider.MAL, clearAuthPrefs)
    }

    override suspend fun clearProviderSession(provider: TrackerProvider, clearAuthPrefs: suspend () -> Unit) {
        syncEngine.nextSessionEpoch()
        syncScheduler.cancelAllSyncWork()
        syncEngine.withSyncLock {
            database.withTransaction {
                userEntryDao.clearByProvider(provider)
            }
            clearAuthPrefs()
        }
        widgetRefresher.refreshContinueWidget()
    }

    override suspend fun syncWithTracker(): Result<Unit> = syncEngine.syncWithTracker(activeProvider())
    override suspend fun syncWithTracker(provider: TrackerProvider): Result<Unit> = syncEngine.syncWithTracker(provider)

    override suspend fun searchMedia(query: String, type: MediaType): Result<List<MediaItem>> = fetchAndCacheMedia {
        trackerRegistry.requireService(activeProvider()).searchMedia(query, type)
    }

    override suspend fun fetchSeasonalAnime(year: Int, season: String): Result<List<MediaItem>> = fetchAndCacheMedia {
        trackerRegistry.requireService(activeProvider()).fetchSeasonalAnime(year, season)
    }

    override suspend fun fetchSuggestions(limit: Int): Result<List<MediaItem>> = fetchAndCacheMedia {
        trackerRegistry.requireService(activeProvider()).fetchSuggestions(limit)
    }

    override suspend fun fetchRankings(type: MediaType, rankingType: String): Result<List<MediaItem>> = fetchAndCacheMedia {
        trackerRegistry.requireService(activeProvider()).fetchRankings(type, rankingType)
    }

    override suspend fun fetchHomeCatalogBatch(
        groups: Set<HomeCatalogKey>,
        year: Int,
        season: String,
        limit: Int,
    ): HomeCatalogBatchResponse? {
        val batch = trackerRegistry.requireService(activeProvider()).fetchHomeCatalogBatch(
            groups = groups,
            year = year,
            season = season,
            limit = limit,
        ) ?: return null
        val dedupedResults = batch.results.mapValues { (_, result) ->
            result.map { items -> items.distinctBy { resolveMediaKey(it.mediaKey, it.malId, it.anilistId) } }
        }
        val allMedia = dedupedResults.values
            .flatMap { it.getOrNull().orEmpty() }
            .distinctBy { resolveMediaKey(it.mediaKey, it.malId, it.anilistId) to it.mediaType }
        if (allMedia.isNotEmpty() || batch.enrichments.isNotEmpty()) {
            database.withTransaction {
                if (allMedia.isNotEmpty()) chunkedStore.mergeAndUpsertMedia(allMedia)
                if (batch.enrichments.isNotEmpty()) chunkedStore.mergeAndUpsertEnrichments(batch.enrichments)
            }
        }
        return HomeCatalogBatchResponse(
            results = dedupedResults,
            enrichments = batch.enrichments,
        )
    }

    override suspend fun loadHomeFeedCache(provider: TrackerProvider): Map<HomeCatalogKey, CachedHomeRail> {
        val rows = homeFeedCacheDao.getByProvider(provider.name)
        if (rows.isEmpty()) return emptyMap()
        val parsedRefsByGroup = HashMap<HomeCatalogKey, List<Pair<String, MediaType>>>(rows.size)
        val allRefs = mutableListOf<Pair<String, MediaType>>()
        val result = LinkedHashMap<HomeCatalogKey, CachedHomeRail>(rows.size)

        for (row in rows) {
            val group = runCatching { HomeCatalogKey.valueOf(row.groupKey) }.getOrNull() ?: continue
            if (group == HomeCatalogKey.NEWS) {
                val articles = row.payloadJson
                    ?.takeIf { it.isNotBlank() }
                    ?.let { raw -> runCatching { roomJson.decodeFromString<List<NewsArticle>>(raw) }.getOrNull() }
                    .orEmpty()
                result[group] = CachedHomeRail(newsItems = articles, updatedAtEpochMs = row.updatedAtEpochMs)
            } else {
                val refs = decodeOrderedHomeRefs(row.orderedKeysJson)
                parsedRefsByGroup[group] = refs
                allRefs.addAll(refs)
                result[group] = CachedHomeRail(updatedAtEpochMs = row.updatedAtEpochMs)
            }
        }

        if (allRefs.isNotEmpty()) {
            val mediaMap = chunkedStore.loadMediaMapByKeys(allRefs)
            for ((group, refs) in parsedRefsByGroup) {
                val items = refs.mapNotNull { ref -> mediaMap[ref] }
                val existing = result[group] ?: continue
                result[group] = existing.copy(items = items)
            }
        }
        return result
    }

    override suspend fun saveHomeFeedCache(
        provider: TrackerProvider,
        group: HomeCatalogKey,
        items: List<MediaItem>,
        newsItems: List<NewsArticle>,
        updatedAtEpochMs: Long,
    ) {
        val entity = if (group == HomeCatalogKey.NEWS) {
            HomeFeedCacheEntity(
                provider = provider.name,
                groupKey = group.name,
                orderedKeysJson = "[]",
                payloadJson = roomJson.encodeToString(newsItems),
                updatedAtEpochMs = updatedAtEpochMs,
            )
        } else {
            val encodedKeys = items.map { item ->
                "${resolveMediaKey(item.mediaKey, item.malId, item.anilistId)}|${item.mediaType.name}"
            }
            HomeFeedCacheEntity(
                provider = provider.name,
                groupKey = group.name,
                orderedKeysJson = roomJson.encodeToString(encodedKeys),
                payloadJson = null,
                updatedAtEpochMs = updatedAtEpochMs,
            )
        }
        homeFeedCacheDao.upsert(entity)
    }

    private fun decodeOrderedHomeRefs(raw: String): List<Pair<String, MediaType>> {
        if (raw.isBlank()) return emptyList()
        val entries = runCatching { roomJson.decodeFromString<List<String>>(raw) }.getOrNull() ?: return emptyList()
        return entries.mapNotNull { token ->
            val sep = token.lastIndexOf('|')
            if (sep <= 0 || sep >= token.lastIndex) return@mapNotNull null
            val key = token.substring(0, sep)
            val mediaType = runCatching { MediaType.valueOf(token.substring(sep + 1)) }.getOrNull()
                ?: return@mapNotNull null
            key to mediaType
        }
    }

    private suspend fun fetchAndCacheMedia(fetch: suspend () -> Result<List<MediaItem>>): Result<List<MediaItem>> = fetch()
        .map { items -> items.distinctBy { resolveMediaKey(it.mediaKey, it.malId, it.anilistId) } }
        .onSuccess { items -> upsertMediaItems(items) }
}
