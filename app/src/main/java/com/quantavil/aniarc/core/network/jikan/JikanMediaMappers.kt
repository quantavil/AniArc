package com.quantavil.aniarc.core.network.jikan

import com.quantavil.aniarc.core.domain.model.MediaCharacter
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaReview
import com.quantavil.aniarc.core.domain.model.MediaScoreStats
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.core.domain.model.ReviewReactions
import com.quantavil.aniarc.core.domain.model.ScoreDistributionBucket
import com.quantavil.aniarc.core.domain.model.VoiceActorCredit
import java.util.Locale

internal fun mapTopAnimeToMediaItem(dto: JikanTopAnimeDto): MediaItem? {
    if (dto.malId <= 0) return null
    val title = dto.title?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val airingStatus = when (dto.status?.trim()?.lowercase(Locale.ROOT)) {
        "currently airing" -> "currently_airing"
        "finished airing" -> "finished_airing"
        "not yet aired" -> "not_yet_aired"
        null, "" -> ""
        else -> dto.status.trim().lowercase(Locale.ROOT).replace(' ', '_')
    }
    return MediaItem(
        malId = dto.malId,
        mediaType = MediaType.ANIME,
        titleRomaji = title,
        titleEnglish = dto.titleEnglish?.trim()?.takeIf { it.isNotEmpty() },
        titleNative = dto.titleJapanese?.trim()?.takeIf { it.isNotEmpty() },
        posterUrl = dto.images?.jpg?.largeImageUrl?.takeIf { it.isNotBlank() }
            ?: dto.images?.bestUrl(),
        format = dto.type.orEmpty().trim().lowercase(Locale.ROOT),
        airingStatus = airingStatus,
        totalUnits = dto.episodes?.takeIf { it > 0 },
        meanScore = dto.score?.takeIf { it > 0f },
        rank = dto.rank?.takeIf { it > 0 },
        popularity = dto.popularity?.takeIf { it > 0 },
        memberCount = dto.members?.takeIf { it > 0 },
        releaseYear = dto.year?.takeIf { it > 0 },
        season = dto.season?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() },
        studiosOrAuthors = dto.studios.mapNotNull { it.name?.trim()?.takeIf(String::isNotEmpty) },
        genres = mergeGenreNames(dto.genres, dto.explicitGenres, dto.themes, dto.demographics),
        synopsis = dto.synopsis?.trim()?.takeIf { it.isNotEmpty() },
    )
}

internal fun mapMangaToMediaItem(dto: JikanMangaSummaryDto): MediaItem? {
    if (dto.malId <= 0) return null
    val title = dto.title?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val publishingStatus = when (dto.status?.trim()?.lowercase(Locale.ROOT)) {
        "publishing", "currently publishing" -> "currently_publishing"
        "finished" -> "finished"
        "on hiatus" -> "on_hiatus"
        "discontinued" -> "discontinued"
        null, "" -> ""
        else -> dto.status.trim().lowercase(Locale.ROOT).replace(' ', '_')
    }
    return MediaItem(
        malId = dto.malId,
        mediaType = MediaType.MANGA,
        titleRomaji = title,
        titleEnglish = dto.titleEnglish?.trim()?.takeIf { it.isNotEmpty() },
        titleNative = dto.titleJapanese?.trim()?.takeIf { it.isNotEmpty() },
        posterUrl = dto.images?.jpg?.largeImageUrl?.takeIf { it.isNotBlank() }
            ?: dto.images?.bestUrl(),
        format = dto.type.orEmpty().trim().lowercase(Locale.ROOT),
        airingStatus = publishingStatus,
        totalUnits = dto.chapters?.takeIf { it > 0 },
        totalVolumes = dto.volumes?.takeIf { it > 0 },
        meanScore = dto.score?.takeIf { it > 0f },
        rank = dto.rank?.takeIf { it > 0 },
        popularity = dto.popularity?.takeIf { it > 0 },
        memberCount = dto.members?.takeIf { it > 0 },
        releaseYear = dto.published?.prop?.from?.year?.takeIf { it > 0 },
        studiosOrAuthors = dto.authors.mapNotNull { it.name?.trim()?.takeIf(String::isNotEmpty) },
        genres = mergeGenreNames(dto.genres, dto.explicitGenres, dto.themes, dto.demographics),
        synopsis = dto.synopsis?.trim()?.takeIf { it.isNotEmpty() },
    )
}

private fun mergeGenreNames(
    genres: List<JikanNameDto>,
    explicitGenres: List<JikanNameDto>,
    themes: List<JikanNameDto>,
    demographics: List<JikanNameDto>,
): Set<String> {
    val seen = HashSet<String>()
    val result = LinkedHashSet<String>()
    for (list in listOf(genres, explicitGenres, themes, demographics)) {
        for (dto in list) {
            val trimmed = dto.name?.trim()?.takeIf(String::isNotEmpty) ?: continue
            if (seen.add(trimmed.lowercase(Locale.ROOT))) {
                result.add(trimmed)
            }
        }
    }
    return result
}

internal fun mapReviewsResponse(dto: JikanReviewsResponseDto): List<MediaReview> = dto.data.map { review ->
    MediaReview(
        malId = review.malId,
        username = review.user?.username?.takeIf { it.isNotBlank() } ?: "Anonymous",
        avatarUrl = review.user?.images?.bestUrl(),
        date = review.date?.takeIf { it.isNotBlank() },
        reviewText = review.review.orEmpty().trim(),
        score = (review.score ?: 0).coerceIn(0, 10),
        tags = review.tags.filter { it.isNotBlank() },
        isSpoiler = review.isSpoiler,
        isPreliminary = review.isPreliminary,
        helpfulCount = (review.reactions?.overall ?: 0).coerceAtLeast(0),
        episodesWatched = review.episodesWatched?.takeIf { it >= 0 },
        url = review.url?.takeIf { it.isNotBlank() },
        reactions = review.reactions?.let { r ->
            ReviewReactions(
                nice = (r.nice ?: 0).coerceAtLeast(0),
                loveIt = (r.loveIt ?: 0).coerceAtLeast(0),
                funny = (r.funny ?: 0).coerceAtLeast(0),
                confusing = (r.confusing ?: 0).coerceAtLeast(0),
                informative = (r.informative ?: 0).coerceAtLeast(0),
                wellWritten = (r.wellWritten ?: 0).coerceAtLeast(0),
                creative = (r.creative ?: 0).coerceAtLeast(0),
            )
        } ?: ReviewReactions(),
    )
}

internal fun mapCharactersResponse(
    dto: JikanCharactersResponseDto,
    maxCharacters: Int,
): List<MediaCharacter> = dto.data
    .mapNotNull { edge ->
        val character = edge.character ?: return@mapNotNull null
        val name = character.name?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val voiceActors = edge.voiceActors
            .filter { va ->
                val lang = va.language?.trim()?.lowercase(Locale.ROOT)
                lang == "japanese" || lang == "english"
            }
            .mapNotNull { va ->
                val person = va.person ?: return@mapNotNull null
                val personName = person.name?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                VoiceActorCredit(
                    malId = person.malId,
                    name = personName,
                    imageUrl = person.images?.bestUrl(),
                    language = va.language?.trim().orEmpty(),
                )
            }
        MediaCharacter(
            malId = character.malId,
            name = name,
            imageUrl = character.images?.bestUrl(),
            role = edge.role?.trim().orEmpty(),
            favorites = (edge.favorites ?: 0).coerceAtLeast(0),
            voiceActors = voiceActors,
        )
    }
    .sortedWith(
        compareByDescending<MediaCharacter> { it.role.equals("Main", ignoreCase = true) }
            .thenByDescending { it.favorites },
    )
    .take(maxCharacters)

internal fun mapScoreStatsResponse(dto: JikanStatisticsResponseDto): MediaScoreStats {
    val stats = dto.data ?: return MediaScoreStats()
    val watching = (stats.watching ?: stats.reading ?: 0).coerceAtLeast(0)
    val completed = (stats.completed ?: 0).coerceAtLeast(0)
    val onHold = (stats.onHold ?: 0).coerceAtLeast(0)
    val dropped = (stats.dropped ?: 0).coerceAtLeast(0)
    val planToWatch = (stats.planToWatch ?: stats.planToRead ?: 0).coerceAtLeast(0)
    val total = (stats.total ?: (watching + completed + onHold + dropped + planToWatch)).coerceAtLeast(0)
    val scores = stats.scores
        .mapNotNull { bucket ->
            val score = bucket.score?.takeIf { it in 1..10 } ?: return@mapNotNull null
            ScoreDistributionBucket(
                score = score,
                votes = (bucket.votes ?: 0).coerceAtLeast(0),
                percentage = (bucket.percentage ?: 0f).coerceIn(0f, 100f),
            )
        }
        .sortedBy { it.score }

    return MediaScoreStats(
        watching = watching,
        completed = completed,
        onHold = onHold,
        dropped = dropped,
        planToWatch = planToWatch,
        total = total,
        scores = scores,
    )
}

internal fun mapVideosResponse(dto: JikanVideosResponseDto): List<MediaVideo> {
    val data = dto.data ?: return emptyList()
    val promos = data.promo.mapNotNull { mapTrailerVideo(it.title, it.trailer, "Trailer") }
    val musicVideos = data.musicVideos.mapNotNull { mapTrailerVideo(it.title, it.video, "Music Video") }
    val episodes = data.episodes.mapNotNull { ep ->
        val epTitle = listOfNotNull(
            ep.episode?.trim()?.takeIf { it.isNotEmpty() },
            ep.title?.trim()?.takeIf { it.isNotEmpty() },
        ).joinToString(" • ").ifBlank { return@mapNotNull null }
        MediaVideo(
            title = epTitle,
            thumbnailUrl = ep.images?.bestUrl(),
            watchUrl = ep.url?.takeIf { it.isNotBlank() },
            kind = "Episode",
        )
    }
    return promos + musicVideos + episodes
}

private fun mapTrailerVideo(rawTitle: String?, trailer: JikanTrailerDto?, kind: String): MediaVideo? {
    val title = rawTitle?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val thumbnail = trailer?.images?.let { images ->
        images.maximumImageUrl?.takeIf { it.isNotBlank() }
            ?: images.largeImageUrl?.takeIf { it.isNotBlank() }
            ?: images.mediumImageUrl?.takeIf { it.isNotBlank() }
            ?: images.imageUrl?.takeIf { it.isNotBlank() }
            ?: images.smallImageUrl?.takeIf { it.isNotBlank() }
    }
    val watchUrl = trailer?.url?.takeIf { it.isNotBlank() }
        ?: trailer?.embedUrl?.takeIf { it.isNotBlank() }
    return MediaVideo(
        title = title,
        thumbnailUrl = thumbnail,
        watchUrl = watchUrl,
        kind = kind,
        youtubeId = JikanApiClient.extractYoutubeId(
            youtubeId = trailer?.youtubeId,
            url = trailer?.url,
            embedUrl = trailer?.embedUrl,
        ),
        durationIso = trailer?.duration?.takeIf { it.isNotBlank() },
        views = trailer?.views?.takeIf { it >= 0L },
    )
}
