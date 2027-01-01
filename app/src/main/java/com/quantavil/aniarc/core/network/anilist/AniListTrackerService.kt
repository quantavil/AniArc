package com.quantavil.aniarc.core.network.anilist

import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.domain.model.ExternalIds
import com.quantavil.aniarc.core.domain.model.HomeCatalogKey
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaKey
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TrackerCapabilities
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.model.UserProfile
import com.quantavil.aniarc.core.domain.model.capabilities
import com.quantavil.aniarc.core.domain.repository.HomeCatalogBatchResponse
import com.quantavil.aniarc.core.domain.repository.TrackerService
import com.quantavil.aniarc.core.domain.repository.TrackerSyncProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AniListTrackerService @Inject constructor(private val graphQlClient: AniListGraphQlClient) : TrackerService {
    override val provider: TrackerProvider = TrackerProvider.ANILIST
    override val capabilities: TrackerCapabilities = TrackerProvider.ANILIST.capabilities

    private val _syncProgress = MutableStateFlow(TrackerSyncProgress(provider = TrackerProvider.ANILIST))
    override val syncProgress: StateFlow<TrackerSyncProgress> = _syncProgress.asStateFlow()

    override fun resetSyncProgress() {
        _syncProgress.value = TrackerSyncProgress(provider = TrackerProvider.ANILIST)
    }

    override suspend fun fetchCurrentUser(): Result<UserProfile> = runCatchingNonCancel {
        graphQlClient.fetchCurrentUser().profile
    }

    override suspend fun syncFullUserList(type: MediaType): Result<List<Pair<MediaItem, UserEntry>>> = runCatchingNonCancel {
        _syncProgress.update { it.copy(activeType = type) }
        val list = graphQlClient.fetchFullUserList(type) { count ->
            _syncProgress.update { current ->
                when (type) {
                    MediaType.ANIME -> current.copy(activeType = type, animeCount = count)
                    MediaType.MANGA -> current.copy(activeType = type, mangaCount = count)
                }
            }
        }
        _syncProgress.update { current ->
            when (type) {
                MediaType.ANIME -> current.copy(activeType = null, animeCount = list.size)
                MediaType.MANGA -> current.copy(activeType = null, mangaCount = list.size)
            }
        }
        list.map { (media, remoteEntry) -> media to remoteEntry.entry }
    }.onFailure {
        _syncProgress.update { it.copy(activeType = null) }
    }

    override suspend fun pushEntryUpdate(mediaKey: MediaKey, externalIds: ExternalIds, entry: UserEntry): Result<UserEntry> =
        runCatchingNonCancel {
            val anilistId = requireAniListId(mediaKey, externalIds)
            graphQlClient.saveMediaListEntry(
                anilistMediaId = anilistId,
                entry = entry,
                isRepeating = entry.isRepeating,
                isPrivate = entry.isPrivate,
            ).entry
        }

    override suspend fun deleteEntry(mediaKey: MediaKey, externalIds: ExternalIds, remoteEntryId: String?, type: MediaType): Result<Unit> =
        runCatchingNonCancel {
            val entryId = remoteEntryId?.takeIf { it.isNotBlank() }
                ?: throw IllegalArgumentException("AniList remoteEntryId is required to delete ${mediaKey.value}")
            graphQlClient.deleteMediaListEntry(entryId)
        }

    override suspend fun searchMedia(query: String, type: MediaType, limit: Int, offset: Int): Result<List<MediaItem>> =
        runCatchingNonCancel {
            val page = if (limit > 0) (offset / limit) + 1 else 1
            graphQlClient.searchMedia(query = query, type = type, limit = limit, page = page)
        }

    override suspend fun fetchSeasonalAnime(year: Int, season: String, limit: Int): Result<List<MediaItem>> = runCatchingNonCancel {
        graphQlClient.fetchSeasonalAnime(year = year, season = season, limit = limit)
    }

    override suspend fun fetchSuggestions(limit: Int): Result<List<MediaItem>> = Result.success(emptyList())

    override suspend fun fetchRankings(type: MediaType, rankingType: String, limit: Int): Result<List<MediaItem>> = runCatchingNonCancel {
        graphQlClient.fetchRankings(type = type, rankingType = rankingType, limit = limit)
    }

    override suspend fun fetchHomeCatalogBatch(
        groups: Set<HomeCatalogKey>,
        year: Int,
        season: String,
        limit: Int,
    ): HomeCatalogBatchResponse? {
        val batchResult = runCatchingNonCancel {
            graphQlClient.fetchHomeCatalogBatch(
                groups = groups,
                year = year,
                season = season,
                limit = limit,
            )
        }
        return batchResult.fold(
            onSuccess = { batch ->
                HomeCatalogBatchResponse(
                    results = batch.results,
                    enrichments = batch.enrichments,
                )
            },
            onFailure = { error ->
                HomeCatalogBatchResponse(
                    results = groups.associateWith { Result.failure(error) },
                    enrichments = emptyList(),
                )
            },
        )
    }

    override suspend fun fetchMediaDetail(mediaKey: MediaKey, externalIds: ExternalIds, type: MediaType): Result<MediaDetail> =
        runCatchingNonCancel {
            val anilistId = requireAniListId(mediaKey, externalIds)
            graphQlClient.fetchMediaDetail(anilistMediaId = anilistId, type = type)
        }

    private fun requireAniListId(mediaKey: MediaKey, externalIds: ExternalIds): Int {
        val resolved = externalIds.anilistId ?: mediaKey.anilistIdOrNull()
        require(resolved != null && resolved > 0) {
            "AniList ID is required for ${mediaKey.value}"
        }
        return resolved
    }
}
