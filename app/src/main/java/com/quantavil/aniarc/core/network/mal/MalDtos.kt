package com.quantavil.aniarc.core.network.mal

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class MalTokenResponse(
    @SerialName("token_type") val tokenType: String = "Bearer",
    @SerialName("expires_in") val expiresIn: Long,
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
)

@Serializable
data class MalUserProfileDto(
    val id: Int,
    val name: String,
    val picture: String? = null,
)

@Serializable
data class MalPagedResponse<T>(
    val data: List<T> = emptyList(),
    val paging: MalPagingDto? = null,
)

@Serializable
data class MalPagingDto(
    val previous: String? = null,
    val next: String? = null,
)

@Serializable
data class MalListEdgeDto(
    val node: MalMediaNodeDto,
    @SerialName("list_status") val listStatus: MalListStatusDto? = null,
)

@Serializable
data class MalRankingEdgeDto(
    val node: MalMediaNodeDto,
    val ranking: MalRankingInfoDto? = null,
)

@Serializable
data class MalRankingInfoDto(
    val rank: Int? = null,
)

@Serializable
data class MalMediaNodeDto(
    val id: Int,
    val title: String,
    @SerialName("main_picture") val mainPicture: MalPictureDto? = null,
    @SerialName("alternative_titles") val alternativeTitles: MalAlternativeTitlesDto? = null,
    val synopsis: String? = null,
    val mean: Float? = null,
    val rank: Int? = null,
    val popularity: Int? = null,
    @SerialName("num_list_users") val numListUsers: Int? = null,
    @SerialName("media_type") val mediaType: String? = null,
    val status: String? = null,
    val genres: List<MalGenreDto> = emptyList(),
    @SerialName("num_episodes") val numEpisodes: Int? = null,
    @SerialName("average_episode_duration") val averageEpisodeDuration: Int? = null,
    @SerialName("start_season") val startSeason: MalStartSeasonDto? = null,
    val studios: List<MalStudioDto> = emptyList(),
    val broadcast: MalBroadcastDto? = null,
    val source: String? = null,
    @SerialName("num_chapters") val numChapters: Int? = null,
    @SerialName("num_volumes") val numVolumes: Int? = null,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("end_date") val endDate: String? = null,
    @SerialName("num_scoring_users") val numScoringUsers: Int? = null,
    val rating: String? = null,
    val background: String? = null,
    val pictures: List<MalPictureDto> = emptyList(),
    val statistics: MalStatisticsDto? = null,
    val authors: List<MalAuthorEdgeDto> = emptyList(),
    val serialization: List<MalSerializationEdgeDto> = emptyList(),
    @SerialName("my_list_status") val myListStatus: MalListStatusDto? = null,
    @SerialName("related_anime") val relatedAnime: List<MalRelatedNodeDto> = emptyList(),
    @SerialName("related_manga") val relatedManga: List<MalRelatedNodeDto> = emptyList(),
    val recommendations: List<MalRecommendationDto> = emptyList(),
)

@Serializable
data class MalPictureDto(
    val medium: String? = null,
    val large: String? = null,
)

@Serializable
data class MalAlternativeTitlesDto(
    val synonyms: List<String> = emptyList(),
    val en: String? = null,
    val ja: String? = null,
)

@Serializable
data class MalGenreDto(
    val id: Int,
    val name: String,
)

@Serializable
data class MalStartSeasonDto(
    val year: Int? = null,
    val season: String? = null,
)

@Serializable
data class MalStudioDto(
    val id: Int,
    val name: String,
)

@Serializable
data class MalBroadcastDto(
    @SerialName("day_of_the_week") val dayOfTheWeek: String? = null,
    @SerialName("start_time") val startTime: String? = null,
)

@Serializable
data class MalAuthorEdgeDto(
    val node: MalAuthorNodeDto,
    val role: String? = null,
)

@Serializable
data class MalAuthorNodeDto(
    val id: Int,
    @SerialName("first_name") val firstName: String? = null,
    @SerialName("last_name") val lastName: String? = null,
)

@Serializable
data class MalSerializationEdgeDto(
    val node: MalSerializationNodeDto,
)

@Serializable
data class MalSerializationNodeDto(
    val id: Int,
    val name: String,
)

@Serializable
data class MalListStatusDto(
    val status: String? = null,
    val score: Int? = null,
    @SerialName("num_episodes_watched") val numEpisodesWatched: Int? = null,
    @SerialName("is_rewatching") val isRewatching: Boolean? = null,
    @SerialName("num_times_rewatched") val numTimesRewatched: Int? = null,
    @SerialName("num_chapters_read") val numChaptersRead: Int? = null,
    @SerialName("num_volumes_read") val numVolumesRead: Int? = null,
    @SerialName("is_rereading") val isRereading: Boolean? = null,
    @SerialName("num_times_reread") val numTimesReread: Int? = null,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("finish_date") val finishDate: String? = null,
    val comments: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class MalRelatedNodeDto(
    val node: MalMediaNodeDto,
    @SerialName("relation_type") val relationType: String = "",
    @SerialName("relation_type_formatted") val relationTypeFormatted: String = "",
)

@Serializable
data class MalRecommendationDto(
    val node: MalMediaNodeDto,
    @SerialName("num_recommendations") val numRecommendations: Int = 0,
)

@Serializable
data class MalStatisticsDto(
    val status: MalStatisticsStatusDto? = null,
    @SerialName("num_list_users") val numListUsers: Int? = null,
)

@Serializable
data class MalStatisticsStatusDto(
    val watching: JsonPrimitive? = null,
    val completed: JsonPrimitive? = null,
    @SerialName("on_hold") val onHold: JsonPrimitive? = null,
    val dropped: JsonPrimitive? = null,
    @SerialName("plan_to_watch") val planToWatch: JsonPrimitive? = null,
)
