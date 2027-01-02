package com.quantavil.aniarc.core.network.anilist

import com.quantavil.aniarc.core.domain.model.ScoreFormat
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.model.UserProfile
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class AniListTrackerRequest(val query: String, val variables: JsonObject = JsonObject(emptyMap()))

@Serializable
data class AniListTrackerResponse<T>(val data: T? = null, val errors: List<AniListGraphQlError>? = null)

@Serializable
data class AniListViewerData(
    @SerialName("Viewer")
    val viewer: AniListViewerDto? = null,
)

@Serializable
data class AniListViewerDto(
    val id: Int,
    val name: String,
    val avatar: AniListImageDto? = null,
    val mediaListOptions: AniListMediaListOptionsDto? = null,
)

@Serializable
data class AniListMediaListOptionsDto(val scoreFormat: String? = null)

@Serializable
data class AniListFuzzyDateDto(val year: Int? = null, val month: Int? = null, val day: Int? = null)

@Serializable
data class AniListFuzzyDateInput(val year: Int, val month: Int, val day: Int)

@Serializable
data class AniListMediaTitleDto(val romaji: String? = null, val english: String? = null, val native: String? = null)

@Serializable
data class AniListStudioNodeDto(val id: Int, val name: String)

@Serializable
data class AniListStudioConnectionDto(val nodes: List<AniListStudioNodeDto> = emptyList())

@Serializable
data class AniListMediaEdgeDto(val relationType: String? = null, val node: AniListTrackerMediaDto? = null)

@Serializable
data class AniListRelationConnectionDto(val edges: List<AniListMediaEdgeDto> = emptyList())

@Serializable
data class AniListRecommendationNodeDto(val mediaRecommendation: AniListTrackerMediaDto? = null)

@Serializable
data class AniListRecommendationConnectionDto(val nodes: List<AniListRecommendationNodeDto> = emptyList())

@Serializable
data class AniListTrackerMediaDto(
    val id: Int,
    val idMal: Int? = null,
    val type: String? = null,
    val title: AniListMediaTitleDto? = null,
    val coverImage: AniListCoverImageDto? = null,
    val bannerImage: String? = null,
    val format: String? = null,
    val status: String? = null,
    val episodes: Int? = null,
    val chapters: Int? = null,
    val volumes: Int? = null,
    val duration: Int? = null,
    val averageScore: Int? = null,
    val popularity: Int? = null,
    val favourites: Int? = null,
    val season: String? = null,
    val seasonYear: Int? = null,
    val startDate: AniListFuzzyDateDto? = null,
    val endDate: AniListFuzzyDateDto? = null,
    val genres: List<String> = emptyList(),
    val description: String? = null,
    val source: String? = null,
    val isAdult: Boolean? = null,
    val nextAiringEpisode: AniListNextAiringDto? = null,
    val studios: AniListStudioConnectionDto? = null,
    val relations: AniListRelationConnectionDto? = null,
    val recommendations: AniListRecommendationConnectionDto? = null,
)

@Serializable
data class AniListMediaListEntryDto(
    val id: Int,
    val mediaId: Int,
    val status: String? = null,
    val score: Float? = null,
    val progress: Int? = null,
    val progressVolumes: Int? = null,
    val repeat: Int? = null,
    val private: Boolean? = null,
    val notes: String? = null,
    val startedAt: AniListFuzzyDateDto? = null,
    val completedAt: AniListFuzzyDateDto? = null,
    val updatedAt: Long? = null,
    val media: AniListTrackerMediaDto? = null,
)

@Serializable
data class AniListMediaListGroupDto(
    val name: String? = null,
    val isCustomList: Boolean? = null,
    val entries: List<AniListMediaListEntryDto> = emptyList(),
)

@Serializable
data class AniListMediaListCollectionDto(val lists: List<AniListMediaListGroupDto> = emptyList())

@Serializable
data class AniListMediaListCollectionData(
    @SerialName("MediaListCollection")
    val mediaListCollection: AniListMediaListCollectionDto? = null,
)

@Serializable
data class AniListSaveMediaListEntryData(
    @SerialName("SaveMediaListEntry")
    val saveMediaListEntry: AniListMediaListEntryDto? = null,
)

@Serializable
data class AniListDeleteResultDto(val deleted: Boolean = false)

@Serializable
data class AniListDeleteMediaListEntryData(
    @SerialName("DeleteMediaListEntry")
    val deleteMediaListEntry: AniListDeleteResultDto? = null,
)

@Serializable
data class AniListPageInfoDto(val currentPage: Int? = null, val hasNextPage: Boolean? = null)

@Serializable
data class AniListTrackerPageDto(val pageInfo: AniListPageInfoDto? = null, val media: List<AniListTrackerMediaDto> = emptyList())

@Serializable
data class AniListTrackerPageData(
    @SerialName("Page")
    val page: AniListTrackerPageDto? = null,
)

@Serializable
data class AniListSingleMediaData(
    @SerialName("Media")
    val media: AniListTrackerMediaDto? = null,
)

@Serializable
data class AniListGenreCollectionData(
    @SerialName("GenreCollection")
    val genreCollection: List<String> = emptyList(),
)

@Serializable
data class AniListMediaTagDto(
    val id: Int,
    val name: String,
    val category: String? = null,
    val isAdult: Boolean = false,
    val rank: Int? = null,
    val isMediaSpoiler: Boolean? = null,
)

@Serializable
data class AniListTagCollectionData(
    @SerialName("MediaTagCollection")
    val tagCollection: List<AniListMediaTagDto> = emptyList(),
)

@Serializable
data class AniListReviewUserDto(val name: String? = null, val avatar: AniListImageDto? = null)

@Serializable
data class AniListReviewNodeDto(
    val id: Int,
    val summary: String? = null,
    val body: String? = null,
    val score: Int? = null,
    val rating: Int? = null,
    val ratingAmount: Int? = null,
    val createdAt: Long? = null,
    val siteUrl: String? = null,
    val user: AniListReviewUserDto? = null,
)

@Serializable
data class AniListReviewConnectionDto(val nodes: List<AniListReviewNodeDto> = emptyList())

@Serializable
data class AniListNameDto(val full: String? = null)

@Serializable
data class AniListStaffNodeDto(
    val id: Int,
    val name: AniListNameDto? = null,
    val image: AniListImageDto? = null,
    val languageV2: String? = null,
    val siteUrl: String? = null,
)

@Serializable
data class AniListCharacterNodeDto(
    val id: Int,
    val name: AniListNameDto? = null,
    val image: AniListImageDto? = null,
    val favourites: Int? = null,
    val siteUrl: String? = null,
)

@Serializable
data class AniListCharacterEdgeDto(
    val role: String? = null,
    val node: AniListCharacterNodeDto? = null,
    val voiceActors: List<AniListStaffNodeDto> = emptyList(),
)

@Serializable
data class AniListCharacterConnectionDto(val edges: List<AniListCharacterEdgeDto> = emptyList())

@Serializable
data class AniListScoreDistDto(val score: Int? = null, val amount: Int? = null)

@Serializable
data class AniListStatusDistDto(val status: String? = null, val amount: Int? = null)

@Serializable
data class AniListMediaStatsDto(
    val scoreDistribution: List<AniListScoreDistDto> = emptyList(),
    val statusDistribution: List<AniListStatusDistDto> = emptyList(),
)

@Serializable
data class AniListTrailerDto(val id: String? = null, val site: String? = null, val thumbnail: String? = null)

@Serializable
data class AniListDetailExtrasMediaDto(
    val id: Int? = null,
    val idMal: Int? = null,
    val reviews: AniListReviewConnectionDto? = null,
    val characters: AniListCharacterConnectionDto? = null,
    val stats: AniListMediaStatsDto? = null,
    val trailer: AniListTrailerDto? = null,
    val tags: List<AniListMediaTagDto> = emptyList(),
)

@Serializable
data class AniListDetailExtrasData(
    @SerialName("Media")
    val media: AniListDetailExtrasMediaDto? = null,
)

@Serializable
data class AniListTrailerMediaDto(val trailer: AniListTrailerDto? = null)

@Serializable
data class AniListTrailerData(
    @SerialName("Media")
    val media: AniListTrailerMediaDto? = null,
)

/**
 * Lightweight wrapper pairing a tracker-agnostic [UserEntry] with AniList-specific
 * metadata (`remoteEntryId`, `isRepeating`, `isPrivate`, and `anilistMediaId`) so
 * Room v6 can persist them without losing `REPEATING` or entry-level IDs needed for deletion.
 */
data class AniListRemoteEntry(
    val entry: UserEntry,
    val remoteEntryId: String,
    val isRepeating: Boolean = false,
    val isPrivate: Boolean = false,
    val anilistMediaId: Int,
)

data class AniListViewerResult(val profile: UserProfile, val userId: Int, val scoreFormat: ScoreFormat)
