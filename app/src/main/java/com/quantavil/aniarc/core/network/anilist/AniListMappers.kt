package com.quantavil.aniarc.core.network.anilist

import com.quantavil.aniarc.core.common.DateFormatters
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaKey
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.ScoreFormat
import com.quantavil.aniarc.core.domain.model.StudioRef
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.model.UserProfile
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.TextNode
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure mapping helpers between AniList GraphQL DTOs and AniArc domain models.
 */
object AniListMappers {
    private const val SCORE_SCALE_MAX = 100
    private const val MS_PER_SECOND = 1_000L

    fun mapViewerProfile(dto: AniListViewerDto): UserProfile = UserProfile(
        id = dto.id,
        username = dto.name,
        avatarUrl = dto.avatar?.large?.takeIf { it.isNotBlank() }
            ?: dto.avatar?.medium?.takeIf { it.isNotBlank() },
    )

    fun parseScoreFormat(raw: String?): ScoreFormat = when (raw?.trim()?.uppercase(Locale.ROOT)) {
        "POINT_100" -> ScoreFormat.POINT_100
        "POINT_10_DECIMAL" -> ScoreFormat.POINT_10_DECIMAL
        "POINT_10" -> ScoreFormat.POINT_10
        "POINT_5" -> ScoreFormat.POINT_5
        "POINT_3" -> ScoreFormat.POINT_3
        else -> ScoreFormat.POINT_10
    }

    /**
     * Maps an AniList media list status string to a domain [ListStatus] paired with
     * `isRepeating = true` when the remote status is `REPEATING`.
     */
    fun mapStatusFromAniList(raw: String?): Pair<ListStatus, Boolean> = when (raw?.trim()?.uppercase(Locale.ROOT)) {
        "CURRENT" -> ListStatus.CURRENT to false
        "REPEATING" -> ListStatus.CURRENT to true
        "PLANNING" -> ListStatus.PLANNING to false
        "COMPLETED" -> ListStatus.COMPLETED to false
        "PAUSED" -> ListStatus.PAUSED to false
        "DROPPED" -> ListStatus.DROPPED to false
        else -> ListStatus.PLANNING to false
    }

    fun mapStatusToAniList(status: ListStatus, isRepeating: Boolean): String = when {
        status == ListStatus.CURRENT && isRepeating -> "REPEATING"
        status == ListStatus.CURRENT -> "CURRENT"
        status == ListStatus.PLANNING -> "PLANNING"
        status == ListStatus.COMPLETED -> "COMPLETED"
        status == ListStatus.PAUSED -> "PAUSED"
        else -> "DROPPED"
    }

    /**
     * Converts a [UserEntry]'s score to AniList's `scoreRaw` (`0..100`, where `0` clears the score).
     */
    fun toScoreRaw100(entry: UserEntry): Int {
        val raw = entry.scoreRaw?.roundToInt() ?: (entry.score * 10)
        return raw.coerceIn(0, SCORE_SCALE_MAX)
    }

    fun formatFuzzyDate(dto: AniListFuzzyDateDto?): String? {
        val year = dto?.year?.takeIf { it > 0 } ?: return null
        val month = dto.month?.takeIf { it in 1..12 } ?: return null
        val day = dto.day?.takeIf { it in 1..31 } ?: return null
        return runCatching {
            LocalDate.of(year, month, day).format(DateFormatters.STRICT_ISO_DATE)
        }.getOrNull()
    }

    fun parseFuzzyDate(raw: String?): AniListFuzzyDateInput? {
        val candidate = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching {
            val date = LocalDate.parse(candidate, DateFormatters.STRICT_ISO_DATE)
            AniListFuzzyDateInput(
                year = date.year,
                month = date.monthValue,
                day = date.dayOfMonth,
            )
        }.getOrNull()
    }

    fun stripHtmlDescription(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val doc = Jsoup.parseBodyFragment(raw)
        doc.outputSettings(Document.OutputSettings().prettyPrint(false))
        doc.select("br").forEach { it.replaceWith(TextNode("\n")) }
        doc.select("p").forEach { it.prependChild(TextNode("\n\n")) }
        return doc.wholeText()
            .lines()
            .joinToString("\n") { it.trimEnd() }
            .trim()
            .takeIf { it.isNotEmpty() }
    }

    /**
     * Maps an AniList media node to [MediaItem].
     */
    fun mapMediaItem(
        dto: AniListTrackerMediaDto,
        fallbackType: MediaType = MediaType.ANIME,
        fallbackRank: Int? = null,
    ): MediaItem {
        val resolvedType = parseMediaType(dto.type, fallbackType)
        val romajiTitle = dto.title?.romaji?.takeIf { it.isNotBlank() }
            ?: dto.title?.english?.takeIf { it.isNotBlank() }
            ?: dto.title?.native?.takeIf { it.isNotBlank() }
            ?: "Unknown"

        val totalUnits = when (resolvedType) {
            MediaType.ANIME -> dto.episodes?.takeIf { it > 0 }
            MediaType.MANGA -> dto.chapters?.takeIf { it > 0 }
        }
        val totalVolumes = if (resolvedType == MediaType.MANGA) dto.volumes?.takeIf { it > 0 } else null
        val duration = if (resolvedType == MediaType.ANIME) dto.duration?.takeIf { it > 0 } else null
        val mediaKey = MediaKey.forIds(malId = dto.idMal?.takeIf { it > 0 }, anilistId = dto.id).value

        return MediaItem(
            malId = dto.idMal ?: 0,
            anilistId = dto.id,
            mediaType = resolvedType,
            titleRomaji = romajiTitle,
            titleEnglish = dto.title?.english?.takeIf { it.isNotBlank() },
            titleNative = dto.title?.native?.takeIf { it.isNotBlank() },
            posterUrl = dto.coverImage?.extraLarge?.takeIf { it.isNotBlank() }
                ?: dto.coverImage?.large?.takeIf { it.isNotBlank() }
                ?: dto.coverImage?.medium?.takeIf { it.isNotBlank() },
            format = mapFormat(dto.format),
            airingStatus = mapAiringStatus(dto.status),
            totalUnits = totalUnits,
            totalVolumes = totalVolumes,
            averageDurationMin = duration,
            meanScore = dto.averageScore?.takeIf { it > 0 }?.div(10f),
            rank = fallbackRank,
            popularity = dto.popularity?.takeIf { it > 0 },
            memberCount = dto.popularity?.takeIf { it > 0 },
            releaseYear = dto.seasonYear ?: dto.startDate?.year?.takeIf { it > 0 },
            season = dto.season?.lowercase(Locale.ROOT),
            studiosOrAuthors = dto.studios?.nodes
                ?.mapNotNull { it.name.trim().takeIf(String::isNotEmpty) }
                .orEmpty(),
            genres = dto.genres
                .mapNotNull { it.trim().takeIf(String::isNotEmpty) }
                .toSet(),
            synopsis = stripHtmlDescription(dto.description),
            mediaKey = mediaKey,
        )
    }

    fun mapAiringEnrichment(
        dto: AniListTrackerMediaDto,
        mediaType: MediaType,
        fetchedAtMs: Long,
    ): AiringEnrichment? {
        val banner = dto.bannerImage?.takeIf { it.isNotBlank() }
        val hdCover = dto.coverImage?.extraLarge?.takeIf { it.isNotBlank() }
        val accent = AniListEnrichmentClient.parseHexColor(dto.coverImage?.color)
        val nextEp = dto.nextAiringEpisode?.episode
        val nextAt = dto.nextAiringEpisode?.airingAt
        val hasArt = banner != null || hdCover != null || accent != null
        val hasAiring = nextEp != null || nextAt != null
        if (!hasArt && !hasAiring) {
            return null
        }
        val mediaKey = MediaKey.forIds(malId = dto.idMal?.takeIf { it > 0 }, anilistId = dto.id).value
        return AiringEnrichment(
            malId = dto.idMal ?: 0,
            mediaType = mediaType,
            anilistId = dto.id,
            bannerUrl = banner,
            hdCoverUrl = hdCover,
            coverAccentHex = accent,
            nextEpisodeNumber = nextEp,
            nextAiringAtEpochSec = nextAt,
            fetchedAtEpochMs = fetchedAtMs,
            mediaKey = mediaKey,
        )
    }

    fun mapUserEntry(
        dto: AniListMediaListEntryDto,
        mediaType: MediaType,
    ): AniListRemoteEntry {
        val (status, isRepeating) = mapStatusFromAniList(dto.status)
        val scoreRaw = dto.score?.takeIf { it > 0f }?.coerceIn(0f, SCORE_SCALE_MAX.toFloat())
        val scoreInt10 = scoreRaw?.div(10f)?.roundToInt()?.coerceIn(0, 10) ?: 0
        val mediaKey = MediaKey.forIds(malId = dto.media?.idMal?.takeIf { it > 0 }, anilistId = dto.mediaId).value
        val remoteEntryId = dto.id.toString()
        val isPrivate = dto.private == true
        val entry = UserEntry(
            malId = dto.media?.idMal ?: 0,
            mediaType = mediaType,
            status = status,
            progress = (dto.progress ?: 0).coerceAtLeast(0),
            volumesProgress = if (mediaType == MediaType.MANGA) (dto.progressVolumes ?: 0).coerceAtLeast(0) else 0,
            score = scoreInt10,
            scoreRaw = scoreRaw,
            repeatCount = (dto.repeat ?: 0).coerceAtLeast(0),
            startDate = formatFuzzyDate(dto.startedAt),
            finishDate = formatFuzzyDate(dto.completedAt),
            notes = dto.notes?.takeIf { it.isNotBlank() },
            updatedAtEpochMs = (dto.updatedAt ?: 0L).coerceAtLeast(0L) * MS_PER_SECOND,
            syncState = SyncState.SYNCED,
            provider = TrackerProvider.ANILIST,
            remoteEntryId = remoteEntryId,
            isRepeating = isRepeating,
            isPrivate = isPrivate,
            mediaKey = mediaKey,
        )
        return AniListRemoteEntry(
            entry = entry,
            remoteEntryId = remoteEntryId,
            isRepeating = isRepeating,
            isPrivate = isPrivate,
            anilistMediaId = dto.mediaId,
        )
    }

    /**
     * Deduplicates entries across AniList `MediaListCollection` lists by entry `id`,
     * always preferring entries from non-custom lists over custom-list duplicates.
     */
    fun deduplicateMediaListEntries(
        collection: AniListMediaListCollectionDto,
    ): List<AniListMediaListEntryDto> {
        val byId = LinkedHashMap<Int, AniListMediaListEntryDto>()
        val nonCustomLists = collection.lists.filter { it.isCustomList != true }
        val customLists = collection.lists.filter { it.isCustomList == true }
        for (group in nonCustomLists + customLists) {
            for (entry in group.entries) {
                if (entry.id !in byId) {
                    byId[entry.id] = entry
                }
            }
        }
        return byId.values.toList()
    }

    fun mapMediaDetail(
        dto: AniListTrackerMediaDto,
        fallbackType: MediaType = MediaType.ANIME,
        fetchedAtMs: Long = 0L,
    ): MediaDetail {
        val media = mapMediaItem(dto, fallbackType = fallbackType)
        val sourceMalId = dto.idMal ?: 0
        val sourceMediaKey = MediaKey.forIds(malId = dto.idMal?.takeIf { it > 0 }, anilistId = dto.id).value
        val enrichment = mapAiringEnrichment(dto, media.mediaType, fetchedAtMs)
        val relations = dto.relations?.edges.orEmpty().mapNotNull { edge ->
            val target = edge.node ?: return@mapNotNull null
            val targetType = parseMediaType(target.type, media.mediaType)
            val targetMediaKey = MediaKey.forIds(malId = target.idMal?.takeIf { it > 0 }, anilistId = target.id).value
            MediaRelation(
                sourceMalId = sourceMalId,
                sourceType = media.mediaType,
                targetMalId = target.idMal ?: 0,
                targetType = targetType,
                relationType = edge.relationType.orEmpty().lowercase(Locale.ROOT),
                targetTitle = target.title?.english?.takeIf { it.isNotBlank() }
                    ?: target.title?.romaji?.takeIf { it.isNotBlank() }
                    ?: target.title?.native?.takeIf { it.isNotBlank() }
                    ?: "Unknown",
                targetPosterUrl = target.coverImage?.extraLarge?.takeIf { it.isNotBlank() }
                    ?: target.coverImage?.large?.takeIf { it.isNotBlank() },
                meanScore = target.averageScore?.takeIf { it > 0 }?.div(10f),
                sourceMediaKey = sourceMediaKey,
                targetMediaKey = targetMediaKey,
            )
        }
        val recommendations = dto.recommendations?.nodes.orEmpty().mapNotNull { rec ->
            val recMedia = rec.mediaRecommendation ?: return@mapNotNull null
            mapMediaItem(recMedia, fallbackType = media.mediaType)
        }
        val studios = dto.studios?.nodes.orEmpty().map { node ->
            StudioRef(malId = node.id, name = node.name)
        }
        return MediaDetail(
            media = media,
            enrichment = enrichment,
            relations = relations,
            recommendations = recommendations,
            studios = studios,
            sourceMaterial = dto.source?.lowercase(Locale.ROOT),
            startDate = formatFuzzyDate(dto.startDate),
            endDate = formatFuzzyDate(dto.endDate),
        )
    }

    private fun parseMediaType(raw: String?, fallback: MediaType): MediaType = when (raw?.trim()?.uppercase(Locale.ROOT)) {
        "ANIME" -> MediaType.ANIME
        "MANGA" -> MediaType.MANGA
        else -> fallback
    }

    private fun mapFormat(raw: String?): String = when (raw?.trim()?.uppercase(Locale.ROOT)) {
        "TV" -> "tv"
        "TV_SHORT" -> "tv_short"
        "MOVIE" -> "movie"
        "SPECIAL" -> "special"
        "OVA" -> "ova"
        "ONA" -> "ona"
        "MUSIC" -> "music"
        "MANGA" -> "manga"
        "NOVEL" -> "novel"
        "ONE_SHOT" -> "one_shot"
        else -> raw.orEmpty().lowercase(Locale.ROOT)
    }

    private fun mapAiringStatus(raw: String?): String = when (raw?.trim()?.uppercase(Locale.ROOT)) {
        "RELEASING" -> "currently_airing"
        "FINISHED" -> "finished_airing"
        "NOT_YET_RELEASED" -> "not_yet_aired"
        else -> raw.orEmpty().lowercase(Locale.ROOT)
    }
}
