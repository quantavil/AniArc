package com.quantavil.aniarc.core.network.jikan

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class JikanImageSetDto(
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("small_image_url") val smallImageUrl: String? = null,
    @SerialName("large_image_url") val largeImageUrl: String? = null,
    @SerialName("medium_image_url") val mediumImageUrl: String? = null,
    @SerialName("maximum_image_url") val maximumImageUrl: String? = null,
)

@Serializable
data class JikanImagesDto(
    val jpg: JikanImageSetDto? = null,
    val webp: JikanImageSetDto? = null,
) {
    fun bestUrl(): String? = webp?.largeImageUrl?.takeIf { it.isNotBlank() }
        ?: jpg?.largeImageUrl?.takeIf { it.isNotBlank() }
        ?: webp?.imageUrl?.takeIf { it.isNotBlank() }
        ?: jpg?.imageUrl?.takeIf { it.isNotBlank() }
        ?: webp?.maximumImageUrl?.takeIf { it.isNotBlank() }
        ?: jpg?.maximumImageUrl?.takeIf { it.isNotBlank() }
        ?: webp?.mediumImageUrl?.takeIf { it.isNotBlank() }
        ?: jpg?.mediumImageUrl?.takeIf { it.isNotBlank() }
        ?: webp?.smallImageUrl?.takeIf { it.isNotBlank() }
        ?: jpg?.smallImageUrl?.takeIf { it.isNotBlank() }
}

// --- Reviews ---

@Serializable
data class JikanReviewsResponseDto(
    val data: List<JikanReviewDto> = emptyList(),
)

@Serializable
data class JikanReviewDto(
    @SerialName("mal_id") val malId: Int = 0,
    val url: String? = null,
    val date: String? = null,
    val review: String? = null,
    val score: Int? = null,
    val tags: List<String> = emptyList(),
    @SerialName("is_spoiler") val isSpoiler: Boolean = false,
    @SerialName("is_preliminary") val isPreliminary: Boolean = false,
    @SerialName("episodes_watched") val episodesWatched: Int? = null,
    val reactions: JikanReviewReactionsDto? = null,
    val user: JikanReviewUserDto? = null,
)

@Serializable
data class JikanReviewReactionsDto(
    val overall: Int? = null,
    val nice: Int? = null,
    @SerialName("love_it") val loveIt: Int? = null,
    val funny: Int? = null,
    val confusing: Int? = null,
    val informative: Int? = null,
    @SerialName("well_written") val wellWritten: Int? = null,
    val creative: Int? = null,
)

@Serializable
data class JikanReviewUserDto(
    val username: String? = null,
    val images: JikanImagesDto? = null,
)

// --- Characters ---

@Serializable
data class JikanCharactersResponseDto(
    val data: List<JikanCharacterEdgeDto> = emptyList(),
)

@Serializable
data class JikanCharacterEdgeDto(
    val character: JikanCharacterDto? = null,
    val role: String? = null,
    val favorites: Int? = null,
    @SerialName("voice_actors") val voiceActors: List<JikanVoiceActorEdgeDto> = emptyList(),
)

@Serializable
data class JikanCharacterDto(
    @SerialName("mal_id") val malId: Int = 0,
    val name: String? = null,
    val images: JikanImagesDto? = null,
)

@Serializable
data class JikanVoiceActorEdgeDto(
    val person: JikanPersonDto? = null,
    val language: String? = null,
)

@Serializable
data class JikanPersonDto(
    @SerialName("mal_id") val malId: Int = 0,
    val name: String? = null,
    val images: JikanImagesDto? = null,
)

// --- Statistics ---

@Serializable
data class JikanStatisticsResponseDto(
    val data: JikanStatisticsDto? = null,
)

@Serializable
data class JikanStatisticsDto(
    val watching: Int? = null,
    val reading: Int? = null,
    val completed: Int? = null,
    @SerialName("on_hold") val onHold: Int? = null,
    val dropped: Int? = null,
    @SerialName("plan_to_watch") val planToWatch: Int? = null,
    @SerialName("plan_to_read") val planToRead: Int? = null,
    val total: Int? = null,
    val scores: List<JikanScoreBucketDto> = emptyList(),
)

@Serializable
data class JikanScoreBucketDto(
    val score: Int? = null,
    val votes: Int? = null,
    val percentage: Float? = null,
)

// --- Videos ---

@Serializable
data class JikanVideosResponseDto(
    val data: JikanVideosDataDto? = null,
)

@Serializable
data class JikanVideosDataDto(
    val promo: List<JikanPromoDto> = emptyList(),
    @SerialName("music_videos") val musicVideos: List<JikanMusicVideoDto> = emptyList(),
    val episodes: List<JikanEpisodeVideoDto> = emptyList(),
)

@Serializable
data class JikanPromoDto(
    val title: String? = null,
    val trailer: JikanTrailerDto? = null,
)

@Serializable
data class JikanTrailerDto(
    @SerialName("youtube_id") val youtubeId: String? = null,
    val url: String? = null,
    @SerialName("embed_url") val embedUrl: String? = null,
    val images: JikanImageSetDto? = null,
    val duration: String? = null,
    val views: Long? = null,
)

@Serializable
data class JikanMusicVideoDto(
    val title: String? = null,
    val video: JikanTrailerDto? = null,
)

@Serializable
data class JikanEpisodeVideoDto(
    val episode: String? = null,
    val title: String? = null,
    val url: String? = null,
    val images: JikanImagesDto? = null,
)

// --- Themes ---

@Serializable
data class JikanThemesResponseDto(
    val data: JikanThemesDto? = null,
)

@Serializable
data class JikanThemesDto(
    val openings: List<String> = emptyList(),
    val endings: List<String> = emptyList(),
)

// --- External links ---

@Serializable
data class JikanExternalResponseDto(
    val data: List<JikanExternalLinkDto> = emptyList(),
)

@Serializable
data class JikanExternalLinkDto(
    val name: String? = null,
    val url: String? = null,
)

// --- Pagination & Genres ---

@Serializable
data class JikanPaginationDto(
    @SerialName("last_visible_page") val lastVisiblePage: Int? = null,
    @SerialName("has_next_page") val hasNextPage: Boolean = false,
    @SerialName("current_page") val currentPage: Int = 1,
)

@Serializable
data class JikanGenresResponseDto(
    val data: List<JikanGenreDto> = emptyList(),
)

@Serializable
data class JikanGenreDto(
    @SerialName("mal_id") val malId: Int = 0,
    val name: String? = null,
    val count: Int? = null,
)

@Serializable
data class JikanPublishedDto(
    val prop: JikanPublishedPropDto? = null,
)

@Serializable
data class JikanPublishedPropDto(
    val from: JikanDatePartDto? = null,
)

@Serializable
data class JikanDatePartDto(
    val year: Int? = null,
)

// --- Top Anime ---

@Serializable
data class JikanTopAnimeResponseDto(
    val pagination: JikanPaginationDto? = null,
    val data: List<JikanTopAnimeDto> = emptyList(),
)

@Serializable
data class JikanTopAnimeDto(
    @SerialName("mal_id") val malId: Int = 0,
    val title: String? = null,
    @SerialName("title_english") val titleEnglish: String? = null,
    @SerialName("title_japanese") val titleJapanese: String? = null,
    val images: JikanImagesDto? = null,
    val type: String? = null,
    val episodes: Int? = null,
    val score: Float? = null,
    val members: Int? = null,
    val rank: Int? = null,
    val popularity: Int? = null,
    val year: Int? = null,
    val season: String? = null,
    val status: String? = null,
    val synopsis: String? = null,
    val genres: List<JikanNameDto> = emptyList(),
    @SerialName("explicit_genres") val explicitGenres: List<JikanNameDto> = emptyList(),
    val themes: List<JikanNameDto> = emptyList(),
    val demographics: List<JikanNameDto> = emptyList(),
    val studios: List<JikanNameDto> = emptyList(),
)

@Serializable
data class JikanNameDto(
    val name: String? = null,
)

// --- Entity details (people, characters, producers, magazines) ---

@Serializable
data class JikanMediaRefDto(
    @SerialName("mal_id") val malId: Int = 0,
    val title: String? = null,
    val images: JikanImagesDto? = null,
)

@Serializable
data class JikanPersonFullResponseDto(
    val data: JikanPersonFullDto? = null,
)

@Serializable
data class JikanPersonFullDto(
    @SerialName("mal_id") val malId: Int = 0,
    val name: String? = null,
    @SerialName("given_name") val givenName: String? = null,
    @SerialName("family_name") val familyName: String? = null,
    @SerialName("alternate_names") val alternateNames: List<String> = emptyList(),
    val birthday: String? = null,
    val favorites: Int? = null,
    val about: String? = null,
    val images: JikanImagesDto? = null,
    val voices: List<JikanPersonVoiceDto> = emptyList(),
    val anime: List<JikanPersonAnimePositionDto> = emptyList(),
    val manga: List<JikanPersonMangaPositionDto> = emptyList(),
)

@Serializable
data class JikanPersonVoiceDto(
    val role: String? = null,
    val anime: JikanMediaRefDto? = null,
    val character: JikanCharacterDto? = null,
)

@Serializable
data class JikanPersonAnimePositionDto(
    val position: String? = null,
    val anime: JikanMediaRefDto? = null,
)

@Serializable
data class JikanPersonMangaPositionDto(
    val position: String? = null,
    val manga: JikanMediaRefDto? = null,
)

@Serializable
data class JikanCharacterFullResponseDto(
    val data: JikanCharacterFullDto? = null,
)

@Serializable
data class JikanCharacterFullDto(
    @SerialName("mal_id") val malId: Int = 0,
    val name: String? = null,
    @SerialName("name_kanji") val nameKanji: String? = null,
    val nicknames: List<String> = emptyList(),
    val favorites: Int? = null,
    val about: String? = null,
    val images: JikanImagesDto? = null,
    val anime: List<JikanCharacterAnimeDto> = emptyList(),
    val manga: List<JikanCharacterMangaDto> = emptyList(),
)

@Serializable
data class JikanCharacterAnimeDto(
    val role: String? = null,
    val anime: JikanMediaRefDto? = null,
)

@Serializable
data class JikanCharacterMangaDto(
    val role: String? = null,
    val manga: JikanMediaRefDto? = null,
)

@Serializable
data class JikanProducerFullResponseDto(
    val data: JikanProducerFullDto? = null,
)

@Serializable
data class JikanProducerTitleDto(
    val type: String? = null,
    val title: String? = null,
)

@Serializable
data class JikanProducerFullDto(
    @SerialName("mal_id") val malId: Int = 0,
    val titles: List<JikanProducerTitleDto> = emptyList(),
    val images: JikanImagesDto? = null,
    val favorites: Int? = null,
    val established: String? = null,
    val about: String? = null,
    val count: Int? = null,
)

@Serializable
data class JikanMangaListResponseDto(
    val pagination: JikanPaginationDto? = null,
    val data: List<JikanMangaSummaryDto> = emptyList(),
)

@Serializable
data class JikanMangaSummaryDto(
    @SerialName("mal_id") val malId: Int = 0,
    val title: String? = null,
    @SerialName("title_english") val titleEnglish: String? = null,
    @SerialName("title_japanese") val titleJapanese: String? = null,
    val images: JikanImagesDto? = null,
    val type: String? = null,
    val score: Float? = null,
    val status: String? = null,
    val chapters: Int? = null,
    val volumes: Int? = null,
    val members: Int? = null,
    val rank: Int? = null,
    val popularity: Int? = null,
    val synopsis: String? = null,
    val published: JikanPublishedDto? = null,
    val authors: List<JikanNameDto> = emptyList(),
    val genres: List<JikanNameDto> = emptyList(),
    @SerialName("explicit_genres") val explicitGenres: List<JikanNameDto> = emptyList(),
    val themes: List<JikanNameDto> = emptyList(),
    val demographics: List<JikanNameDto> = emptyList(),
)
