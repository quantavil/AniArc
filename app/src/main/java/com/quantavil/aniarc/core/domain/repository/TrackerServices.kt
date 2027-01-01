package com.quantavil.aniarc.core.domain.repository

import androidx.compose.runtime.Immutable
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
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
import kotlinx.coroutines.flow.Flow

@Immutable
data class TrackerSyncProgress(
    val provider: TrackerProvider,
    val activeType: MediaType? = null,
    val animeCount: Int = 0,
    val mangaCount: Int = 0,
)

interface TrackerListService {
    suspend fun fetchCurrentUser(): Result<UserProfile>

    suspend fun syncFullUserList(type: MediaType): Result<List<Pair<MediaItem, UserEntry>>>

    suspend fun pushEntryUpdate(mediaKey: MediaKey, externalIds: ExternalIds, entry: UserEntry): Result<UserEntry>

    suspend fun deleteEntry(mediaKey: MediaKey, externalIds: ExternalIds, remoteEntryId: String?, type: MediaType): Result<Unit>
}

@Immutable
data class HomeCatalogBatchResponse(
    val results: Map<HomeCatalogKey, Result<List<MediaItem>>>,
    val enrichments: List<AiringEnrichment> = emptyList(),
)

interface TrackerCatalogService {
    suspend fun searchMedia(query: String, type: MediaType, limit: Int = 25, offset: Int = 0): Result<List<MediaItem>>

    suspend fun fetchSeasonalAnime(year: Int, season: String, limit: Int = 50): Result<List<MediaItem>>

    suspend fun fetchSuggestions(limit: Int = 20): Result<List<MediaItem>>

    suspend fun fetchRankings(type: MediaType, rankingType: String, limit: Int = 30): Result<List<MediaItem>>

    suspend fun fetchHomeCatalogBatch(
        groups: Set<HomeCatalogKey>,
        year: Int,
        season: String,
        limit: Int = 20,
    ): HomeCatalogBatchResponse? = null

    suspend fun fetchMediaDetail(mediaKey: MediaKey, externalIds: ExternalIds, type: MediaType): Result<MediaDetail>
}

interface TrackerService :
    TrackerListService,
    TrackerCatalogService {
    val provider: TrackerProvider
    val capabilities: TrackerCapabilities
    val syncProgress: Flow<TrackerSyncProgress>

    fun resetSyncProgress()
}
