package com.quantavil.aniarc.core.network.anilist

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AniListGraphQlRequest(val query: String, val variables: AniListBatchVariables)

@Serializable
data class AniListBatchVariables(
    val idMalIn: List<Int>,
    val type: String,
    val page: Int = 1,
    val perPage: Int = AniListEnrichmentClient.MAX_BATCH_SIZE,
)

@Serializable
data class AniListGraphQlResponse(val data: AniListPageData? = null, val errors: List<AniListGraphQlError>? = null)

@Serializable
data class AniListGraphQlError(val message: String? = null, val status: Int? = null)

@Serializable
data class AniListPageData(
    @SerialName("Page")
    val page: AniListPage? = null,
)

@Serializable
data class AniListPage(val media: List<AniListMediaDto> = emptyList())

@Serializable
data class AniListMediaDto(
    val id: Int? = null,
    val idMal: Int? = null,
    val bannerImage: String? = null,
    val coverImage: AniListCoverImageDto? = null,
    val nextAiringEpisode: AniListNextAiringDto? = null,
)

@Serializable
data class AniListCoverImageDto(
    val extraLarge: String? = null,
    val large: String? = null,
    val medium: String? = null,
    val color: String? = null,
)

@Serializable
data class AniListImageDto(val large: String? = null, val medium: String? = null)

@Serializable
data class AniListNextAiringDto(val episode: Int? = null, val airingAt: Long? = null)
