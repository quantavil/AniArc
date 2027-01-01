package com.quantavil.aniarc.core.network.mal

import com.quantavil.aniarc.core.domain.model.ExternalIds
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaKey
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TrackerCapabilities
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.model.UserProfile
import com.quantavil.aniarc.core.domain.model.capabilities
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.domain.repository.TrackerService
import com.quantavil.aniarc.core.domain.repository.TrackerSyncProgress
import com.quantavil.aniarc.core.network.jikan.JikanApiClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MalTrackerService @Inject constructor(
    private val malTrackerRepository: MalTrackerRepository,
    private val jikanApiClient: JikanApiClient,
    private val preferencesRepository: PreferencesRepository,
) : TrackerService {
    override val provider: TrackerProvider = TrackerProvider.MAL
    override val capabilities: TrackerCapabilities = TrackerProvider.MAL.capabilities

    override val syncProgress: Flow<TrackerSyncProgress> =
        malTrackerRepository.syncProgress.map { it.toTrackerSyncProgress() }

    override fun resetSyncProgress() {
        malTrackerRepository.resetSyncProgress()
    }

    override suspend fun fetchCurrentUser(): Result<UserProfile> = malTrackerRepository.fetchCurrentUser()

    override suspend fun syncFullUserList(type: MediaType): Result<List<Pair<MediaItem, UserEntry>>> =
        malTrackerRepository.syncFullUserList(type)

    override suspend fun pushEntryUpdate(mediaKey: MediaKey, externalIds: ExternalIds, entry: UserEntry): Result<UserEntry> {
        val malId = resolveMalId(mediaKey, externalIds)
            .getOrElse { return Result.failure(it) }
        return malTrackerRepository.pushEntryUpdate(entry.copy(malId = malId))
    }

    override suspend fun deleteEntry(mediaKey: MediaKey, externalIds: ExternalIds, remoteEntryId: String?, type: MediaType): Result<Unit> {
        val malId = resolveMalId(mediaKey = mediaKey, externalIds = externalIds)
            .getOrElse { return Result.failure(it) }
        return malTrackerRepository.deleteEntry(malId = malId, type = type)
    }

    override suspend fun searchMedia(query: String, type: MediaType, limit: Int, offset: Int): Result<List<MediaItem>> =
        malTrackerRepository.searchMedia(
            query = query,
            type = type,
            limit = limit,
            offset = offset,
        )

    override suspend fun fetchSeasonalAnime(year: Int, season: String, limit: Int): Result<List<MediaItem>> =
        malTrackerRepository.fetchSeasonalAnime(
            year = year,
            season = season,
            limit = limit,
        )

    override suspend fun fetchSuggestions(limit: Int): Result<List<MediaItem>> = malTrackerRepository.fetchSuggestions(limit = limit)

    override suspend fun fetchRankings(type: MediaType, rankingType: String, limit: Int): Result<List<MediaItem>> {
        if (type == MediaType.ANIME && rankingType.equals("ona", ignoreCase = true)) {
            val allowNsfw = preferencesRepository.currentPreferences?.allowNsfw
                ?: preferencesRepository.preferences.first().allowNsfw
            return jikanApiClient.fetchTopOna(
                limit = limit.coerceIn(1, 25),
                allowNsfw = allowNsfw,
            )
        }
        return malTrackerRepository.fetchRankings(
            type = type,
            rankingType = rankingType,
            limit = limit,
        )
    }

    override suspend fun fetchMediaDetail(mediaKey: MediaKey, externalIds: ExternalIds, type: MediaType): Result<MediaDetail> {
        val malId = resolveMalId(mediaKey = mediaKey, externalIds = externalIds)
            .getOrElse { return Result.failure(it) }
        return malTrackerRepository.fetchMediaDetail(malId = malId, type = type)
    }

    private fun resolveMalId(mediaKey: MediaKey, externalIds: ExternalIds): Result<Int> {
        val malId = externalIds.malId ?: mediaKey.malIdOrNull()
        return if (malId != null && malId > 0) {
            Result.success(malId)
        } else {
            Result.failure(IllegalArgumentException("MyAnimeList ID is required for ${mediaKey.value}"))
        }
    }

    private fun MalSyncProgress.toTrackerSyncProgress(): TrackerSyncProgress = TrackerSyncProgress(
        provider = TrackerProvider.MAL,
        activeType = activeType,
        animeCount = animeCount,
        mangaCount = mangaCount,
    )
}
