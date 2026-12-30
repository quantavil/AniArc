package com.quantavil.aniarc.core.domain.fake

import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.model.UserProfile
import com.quantavil.aniarc.core.domain.repository.TrackerRepository
import com.quantavil.aniarc.core.network.mal.MalMappers
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeTrackerRepository @Inject constructor() : TrackerRepository {
    override val providerId: String = "fake"

    private val mediaByKey = SeedFixtures.seedMediaItems()
        .associateBy { it.malId to it.mediaType }
        .toMutableMap()

    private val enrichmentsByKey = SeedFixtures.seedEnrichments()
        .associateBy { it.malId to it.mediaType }

    private val relations = SeedFixtures.seedRelations()

    override suspend fun fetchCurrentUser(): Result<UserProfile> = Result.success(
        UserProfile(
            id = 1,
            username = "AniArcDemo",
            avatarUrl = null,
            lastSyncedEpochMs = System.currentTimeMillis(),
        ),
    )

    override suspend fun syncFullUserList(
        type: MediaType,
    ): Result<List<Pair<MediaItem, UserEntry>>> {
        val media = SeedFixtures.seedMediaItems().filter { it.mediaType == type }.associateBy { it.malId }
        val entries = SeedFixtures.seedUserEntries().filter { it.mediaType == type }
        val pairs = entries.mapNotNull { entry ->
            media[entry.malId]?.let { item -> item to entry }
        }
        return Result.success(pairs)
    }

    override suspend fun pushEntryUpdate(entry: UserEntry): Result<UserEntry> =
        Result.success(entry.copy(syncState = SyncState.SYNCED))

    override suspend fun deleteEntry(malId: Int, type: MediaType): Result<Unit> =
        Result.success(Unit)

    override suspend fun searchMedia(
        query: String,
        type: MediaType,
        limit: Int,
        offset: Int,
    ): Result<List<MediaItem>> {
        val q = query.trim().lowercase()
        val matches = mediaByKey.values
            .filter { it.mediaType == type }
            .filter { item ->
                q.isEmpty() ||
                    item.titleRomaji.lowercase().contains(q) ||
                    (item.titleEnglish?.lowercase()?.contains(q) == true) ||
                    item.genres.any { it.lowercase().contains(q) }
            }
            .sortedByDescending { it.meanScore ?: 0f }
            .drop(offset)
            .take(limit)
        return Result.success(matches)
    }

    override suspend fun fetchSeasonalAnime(
        year: Int,
        season: String,
        limit: Int,
    ): Result<List<MediaItem>> {
        val allAnime = mediaByKey.values.filter { it.mediaType == MediaType.ANIME }
        val exact = allAnime.filter { it.releaseYear == year && it.season.equals(season, ignoreCase = true) }
        val result = (exact.ifEmpty { allAnime })
            .sortedByDescending { it.meanScore ?: 0f }
            .take(limit)
        return Result.success(result)
    }

    override suspend fun fetchSuggestions(limit: Int): Result<List<MediaItem>> =
        Result.success(emptyList())

    override suspend fun fetchRankings(
        type: MediaType,
        rankingType: String,
        limit: Int,
    ): Result<List<MediaItem>> {
        val filtered = mediaByKey.values.filter { it.mediaType == type }
        val ranked = when (rankingType.lowercase()) {
            "airing" -> filtered.filter { it.airingStatus == "currently_airing" }
            "upcoming" -> filtered.filter { it.airingStatus == "not_yet_aired" }
            "manga" -> filtered.filter { it.format.equals("manga", ignoreCase = true) }
            "novels" -> filtered.filter {
                it.format.contains("novel", ignoreCase = true)
            }
            "manhwa" -> filtered.filter { it.format.equals("manhwa", ignoreCase = true) }
            "bypopularity" -> filtered.sortedBy { it.popularity ?: Int.MAX_VALUE }
            else -> filtered.sortedByDescending { it.meanScore ?: 0f }
        }.ifEmpty { filtered.sortedByDescending { it.meanScore ?: 0f } }
        return Result.success(ranked.take(limit))
    }

    override suspend fun fetchMediaDetail(malId: Int, type: MediaType): Result<MediaDetail> {
        val media = mediaByKey[malId to type]
            ?: return Result.failure(NoSuchElementException("Media ($type, $malId) not found"))
        val recs = mediaByKey.values
            .filter { it.mediaType == type && it.malId != malId }
            .sortedByDescending { it.genres.intersect(media.genres).size }
            .take(6)
        return Result.success(
            MediaDetail(
                media = media,
                enrichment = enrichmentsByKey[malId to type],
                relations = relations.filter { it.sourceMalId == malId && it.sourceType == type },
                recommendations = recs,
                broadcastInfo = if (type == MediaType.ANIME && media.airingStatus == "currently_airing") {
                    MalMappers.formatBroadcastLocal("friday", "23:00")
                } else {
                    null
                },
                sourceMaterial = if (type == MediaType.ANIME) "Manga" else null,
                serialization = if (type == MediaType.MANGA) "Weekly Shonen Jump" else null,
            ),
        )
    }
}
