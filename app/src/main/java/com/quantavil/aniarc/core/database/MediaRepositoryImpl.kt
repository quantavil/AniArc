package com.quantavil.aniarc.core.database

import androidx.room.withTransaction
import com.quantavil.aniarc.core.database.entity.EnrichmentEntity
import com.quantavil.aniarc.core.database.entity.MediaEntity
import com.quantavil.aniarc.core.database.entity.RelationEntity
import com.quantavil.aniarc.core.database.entity.UserEntryEntity
import com.quantavil.aniarc.core.domain.fake.SeedFixtures
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.GenreStat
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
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
) : MediaRepository {
    private val mediaDao = database.mediaDao()
    private val userEntryDao = database.userEntryDao()
    private val enrichmentDao = database.enrichmentDao()
    private val relationDao = database.relationDao()

    override fun observeLibrary(type: MediaType?): Flow<List<LibraryItem>> {
        val entriesFlow = if (type != null) {
            userEntryDao.observeVisibleByType(type)
        } else {
            userEntryDao.observeVisibleAll()
        }
        val mediaFlow = if (type != null) mediaDao.observeByType(type) else mediaDao.observeAll()
        return combine(entriesFlow, mediaFlow, enrichmentDao.observeAll()) { entries, media, enrichments ->
            val mediaMap = media.associateBy { it.malId to it.mediaType }
            val enrichMap = enrichments.associateBy { it.malId to it.mediaType }
            entries.mapNotNull { entry ->
                val mediaEntity = mediaMap[entry.malId to entry.mediaType] ?: return@mapNotNull null
                LibraryItem(
                    media = mediaEntity.toDomain(),
                    entry = entry.toDomain(),
                    enrichment = enrichMap[entry.malId to entry.mediaType]?.toDomain(),
                )
            }
        }
    }

    override fun observeContinueTracking(type: MediaType?, limit: Int): Flow<List<LibraryItem>> {
        val entriesFlow = if (type != null) {
            userEntryDao.observeCurrentByType(type, limit)
        } else {
            userEntryDao.observeCurrentAll(limit)
        }
        val mediaFlow = if (type != null) mediaDao.observeByType(type) else mediaDao.observeAll()
        return combine(entriesFlow, mediaFlow, enrichmentDao.observeAll()) { entries, media, enrichments ->
            val mediaMap = media.associateBy { it.malId to it.mediaType }
            val enrichMap = enrichments.associateBy { it.malId to it.mediaType }
            entries.mapNotNull { entry ->
                val mediaEntity = mediaMap[entry.malId to entry.mediaType] ?: return@mapNotNull null
                LibraryItem(
                    media = mediaEntity.toDomain(),
                    entry = entry.toDomain(),
                    enrichment = enrichMap[entry.malId to entry.mediaType]?.toDomain(),
                )
            }
        }
    }

    override fun observeAiringThisWeek(limit: Int): Flow<List<LibraryItem>> =
        observeLibrary(MediaType.ANIME).map { items ->
            items.filter { item ->
                item.media.airingStatus == "currently_airing" ||
                    item.enrichment?.nextAiringAtEpochSec != null
            }.sortedWith(
                compareBy<LibraryItem> {
                    when (it.entry.status) {
                        ListStatus.CURRENT -> 0
                        ListStatus.PLANNING -> 1
                        else -> 2
                    }
                }.thenBy { it.enrichment?.nextAiringAtEpochSec ?: Long.MAX_VALUE },
            ).take(limit)
        }

    override fun observeEntry(malId: Int, type: MediaType): Flow<UserEntry?> =
        userEntryDao.observeVisibleById(malId, type).map { it?.toDomain() }

    override fun observeMediaItem(malId: Int, type: MediaType): Flow<MediaItem?> =
        mediaDao.observeById(malId, type).map { it?.toDomain() }

    override fun observeEnrichment(malId: Int, type: MediaType): Flow<AiringEnrichment?> =
        enrichmentDao.observeById(malId, type).map { it?.toDomain() }

    override fun observeRelations(malId: Int, type: MediaType): Flow<List<MediaRelation>> =
        relationDao.observeForMedia(malId, type).map { list -> list.map { it.toDomain() } }

    override fun observeAllEntriesMap(type: MediaType): Flow<Map<Int, UserEntry>> =
        userEntryDao.observeVisibleByType(type).map { list ->
            list.associate { it.malId to it.toDomain() }
        }

    override fun observePendingSyncCount(): Flow<Int> =
        userEntryDao.observePendingSyncCount()

    override fun observeStats(type: MediaType?): Flow<StatsSnapshot> =
        observeLibrary(type).map { computeStats(it) }

    override suspend fun getMediaDetail(malId: Int, type: MediaType): Result<MediaDetail> {
        val remote = trackerRepository.fetchMediaDetail(malId, type)
        if (remote.isSuccess) {
            val detail = remote.getOrThrow()
            val existingEnrich = enrichmentDao.getById(malId, type)?.toDomain()
            val effectiveEnrich = pickFresherEnrichment(existingEnrich, detail.enrichment)
            database.withTransaction {
                mediaDao.upsert(MediaEntity.fromDomain(detail.media))
                if (effectiveEnrich != null && effectiveEnrich !== existingEnrich) {
                    enrichmentDao.upsertAll(listOf(EnrichmentEntity.fromDomain(effectiveEnrich)))
                }
                if (detail.relations.isNotEmpty()) {
                    relationDao.upsertAll(detail.relations.map { RelationEntity.fromDomain(it) })
                }
                if (detail.recommendations.isNotEmpty()) {
                    mediaDao.upsertAll(detail.recommendations.map { MediaEntity.fromDomain(it) })
                }
            }
            return Result.success(detail.copy(enrichment = effectiveEnrich))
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

        syncScheduler.enqueuePendingSync()
        return Result.success(result)
    }

    override suspend fun restoreEntry(entry: UserEntry): Result<Unit> {
        val restored = entry.copy(
            updatedAtEpochMs = System.currentTimeMillis(),
            syncState = SyncState.PENDING_UPDATE,
        )
        userEntryDao.upsert(UserEntryEntity.fromDomain(restored))
        syncScheduler.enqueuePendingSync()
        return Result.success(Unit)
    }

    override suspend fun saveEntry(entry: UserEntry): Result<UserEntry> {
        val pending = entry.copy(
            updatedAtEpochMs = System.currentTimeMillis(),
            syncState = SyncState.PENDING_UPDATE,
        )
        userEntryDao.upsert(UserEntryEntity.fromDomain(pending))
        syncScheduler.enqueuePendingSync()
        return Result.success(pending)
    }

    override suspend fun addToLibrary(media: MediaItem, status: ListStatus): Result<UserEntry> {
        val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val prefs = preferencesRepository.preferences.first()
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
        database.withTransaction {
            mediaDao.upsert(MediaEntity.fromDomain(media))
            userEntryDao.upsert(UserEntryEntity.fromDomain(entry))
        }
        syncScheduler.enqueuePendingSync()
        return Result.success(entry)
    }

    override suspend fun markForDeletion(malId: Int, type: MediaType): Result<Unit> {
        userEntryDao.markPendingDelete(malId, type, System.currentTimeMillis())
        syncScheduler.enqueuePendingSync()
        return Result.success(Unit)
    }

    override suspend fun upsertMediaItems(items: List<MediaItem>) {
        if (items.isEmpty()) return
        mediaDao.upsertAll(items.map { MediaEntity.fromDomain(it) })
    }

    override suspend fun upsertEnrichments(enrichments: List<AiringEnrichment>) {
        if (enrichments.isEmpty()) return
        enrichmentDao.upsertAll(enrichments.map { EnrichmentEntity.fromDomain(it) })
    }

    override suspend fun getEntriesSnapshot(type: MediaType?): List<UserEntry> =
        if (type != null) {
            userEntryDao.getVisibleByTypeSnapshot(type).map { it.toDomain() }
        } else {
            userEntryDao.getVisibleAllSnapshot().map { it.toDomain() }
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
            if (mediaDao.count() == 0 && userEntryDao.countAll() == 0) {
                mediaDao.upsertAll(SeedFixtures.seedMediaItems().map { MediaEntity.fromDomain(it) })
                userEntryDao.upsertAll(SeedFixtures.seedUserEntries().map { UserEntryEntity.fromDomain(it) })
                enrichmentDao.upsertAll(SeedFixtures.seedEnrichments().map { EnrichmentEntity.fromDomain(it) })
                relationDao.upsertAll(SeedFixtures.seedRelations().map { RelationEntity.fromDomain(it) })
            }
        }
    }

    override suspend fun clearUserEntries() {
        userEntryDao.clearAll()
    }

    override suspend fun clearEnrichments() {
        enrichmentDao.clearAll()
    }

    override suspend fun syncWithTracker(): Result<Unit> {
        // Drain outgoing queue before pulling remote lists so local edits are never overwritten.
        val pending = userEntryDao.getPendingSyncEntries()
        for (entity in pending) {
            when (entity.syncState) {
                SyncState.PENDING_UPDATE -> {
                    val push = trackerRepository.pushEntryUpdate(entity.toDomain())
                    if (push.isSuccess) {
                        userEntryDao.upsert(UserEntryEntity.fromDomain(push.getOrThrow().copy(syncState = SyncState.SYNCED)))
                    }
                }

                SyncState.PENDING_DELETE -> {
                    val del = trackerRepository.deleteEntry(entity.malId, entity.mediaType)
                    if (del.isSuccess) {
                        userEntryDao.hardDelete(entity.malId, entity.mediaType)
                    }
                }

                SyncState.SYNCED -> Unit
            }
        }

        val animePull = trackerRepository.syncFullUserList(MediaType.ANIME)
        if (animePull.isFailure) return Result.failure(animePull.exceptionOrNull() ?: IllegalStateException("Anime sync failed"))
        val mangaPull = trackerRepository.syncFullUserList(MediaType.MANGA)
        if (mangaPull.isFailure) return Result.failure(mangaPull.exceptionOrNull() ?: IllegalStateException("Manga sync failed"))

        val allPairs = animePull.getOrThrow() + mangaPull.getOrThrow()
        database.withTransaction {
            mediaDao.upsertAll(allPairs.map { MediaEntity.fromDomain(it.first) })
            for ((_, remoteEntry) in allPairs) {
                val local = userEntryDao.getByIdIncludingPending(remoteEntry.malId, remoteEntry.mediaType)
                if (local == null || local.syncState == SyncState.SYNCED) {
                    userEntryDao.upsert(UserEntryEntity.fromDomain(remoteEntry.copy(syncState = SyncState.SYNCED)))
                }
            }
        }
        preferencesRepository.setLastSyncedEpochMs(System.currentTimeMillis())
        return Result.success(Unit)
    }

    override suspend fun searchMedia(query: String, type: MediaType): Result<List<MediaItem>> =
        trackerRepository.searchMedia(query, type).onSuccess { items -> upsertMediaItems(items) }

    override suspend fun fetchSeasonalAnime(year: Int, season: String): Result<List<MediaItem>> =
        trackerRepository.fetchSeasonalAnime(year, season).onSuccess { items -> upsertMediaItems(items) }

    override suspend fun fetchRankings(type: MediaType, rankingType: String): Result<List<MediaItem>> =
        trackerRepository.fetchRankings(type, rankingType).onSuccess { items -> upsertMediaItems(items) }

    companion object {
        fun computeStats(items: List<LibraryItem>): StatsSnapshot {
            val anime = items.filter { it.media.mediaType == MediaType.ANIME }
            val manga = items.filter { it.media.mediaType == MediaType.MANGA }
            val episodesWatched = anime.sumOf { it.entry.progress }
            val minutesWatched = anime.sumOf { item ->
                item.entry.progress * (item.media.averageDurationMin ?: 24)
            }
            val chaptersRead = manga.sumOf { it.entry.progress }
            val volumesRead = manga.sumOf { it.entry.volumesProgress }

            // Mandatory rule: exclude score == 0 (unrated) from all mean score calculations.
            val ratedScores = items.map { it.entry.score }.filter { it > 0 }
            val meanScore = if (ratedScores.isNotEmpty()) ratedScores.average().toFloat() else 0f

            val statusCounts = ListStatus.entries.associateWith { status ->
                items.count { it.entry.status == status }
            }
            val scoreDistribution = (1..10).associateWith { score ->
                items.count { it.entry.score == score }
            }

            val genreBuckets = mutableMapOf<String, MutableList<Int>>()
            for (item in items) {
                for (genre in item.media.genres) {
                    genreBuckets.getOrPut(genre) { mutableListOf() }.add(item.entry.score)
                }
            }
            val topGenres = genreBuckets.entries
                .map { (genre, scores) ->
                    val rated = scores.filter { it > 0 }
                    GenreStat(
                        genre = genre,
                        count = scores.size,
                        meanScore = if (rated.isNotEmpty()) rated.average().toFloat() else 0f,
                    )
                }
                .sortedByDescending { it.count }
                .take(8)

            return StatsSnapshot(
                animeCount = anime.size,
                mangaCount = manga.size,
                episodesWatched = episodesWatched,
                daysWatched = minutesWatched / 1440f,
                chaptersRead = chaptersRead,
                volumesRead = volumesRead,
                meanScore = meanScore,
                statusCounts = statusCounts,
                scoreDistribution = scoreDistribution,
                topGenres = topGenres,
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
        incoming.fetchedAtEpochMs > existing.fetchedAtEpochMs -> incoming
        else -> existing
    }
}
