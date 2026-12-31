package com.quantavil.aniarc.core.network.mal

import com.quantavil.aniarc.core.common.DateFormatters
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaScoreStats
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.StudioRef
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.model.UserProfile
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

object MalMappers {
    private val JST_ZONE: ZoneId = ZoneId.of("Asia/Tokyo")
    private val LOCAL_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    private val YEAR_PREFIX_REGEX = Regex("^(\\d{4})")

    fun mapMalStatusToDomain(raw: String?): ListStatus = when (raw?.lowercase(Locale.ROOT)) {
        "watching", "reading" -> ListStatus.CURRENT
        "plan_to_watch", "plan_to_read" -> ListStatus.PLANNING
        "completed" -> ListStatus.COMPLETED
        "on_hold" -> ListStatus.PAUSED
        "dropped" -> ListStatus.DROPPED
        else -> ListStatus.PLANNING
    }

    fun mapDomainStatusToMal(status: ListStatus, type: MediaType): String = when (status) {
        ListStatus.CURRENT -> if (type == MediaType.ANIME) "watching" else "reading"
        ListStatus.PLANNING -> if (type == MediaType.ANIME) "plan_to_watch" else "plan_to_read"
        ListStatus.COMPLETED -> "completed"
        ListStatus.PAUSED -> "on_hold"
        ListStatus.DROPPED -> "dropped"
    }

    fun formatStrictIsoDate(raw: String?): String? {
        val candidate = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching {
            val parsed = LocalDate.parse(candidate, DateFormatters.STRICT_ISO_DATE)
            parsed.format(DateFormatters.STRICT_ISO_DATE)
        }.getOrNull()
    }

    fun parseEpochMillis(raw: String?): Long {
        val candidate = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return 0L
        return runCatching { OffsetDateTime.parse(candidate).toInstant().toEpochMilli() }
            .recoverCatching { Instant.parse(candidate).toEpochMilli() }
            .getOrDefault(0L)
    }

    fun parseYearFromDate(raw: String?): Int? {
        val candidate = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return YEAR_PREFIX_REGEX.find(candidate)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    fun mapUserProfile(dto: MalUserProfileDto): UserProfile = UserProfile(
        id = dto.id,
        username = dto.name,
        avatarUrl = dto.picture?.takeIf { it.isNotBlank() },
    )

    fun mapNodeToMediaItem(
        node: MalMediaNodeDto,
        type: MediaType,
        fallbackRank: Int? = null,
    ): MediaItem {
        val totalUnits = when (type) {
            MediaType.ANIME -> node.numEpisodes?.takeIf { it > 0 }
            MediaType.MANGA -> node.numChapters?.takeIf { it > 0 }
        }
        val totalVolumes = if (type == MediaType.MANGA) {
            node.numVolumes?.takeIf { it > 0 }
        } else {
            null
        }
        val averageDurationMin = if (type == MediaType.ANIME) {
            node.averageEpisodeDuration?.takeIf { it > 0 }?.div(60)
        } else {
            null
        }
        val studiosOrAuthors = when (type) {
            MediaType.ANIME ->
                node.studios
                    .mapNotNull { it.name.trim().takeIf(String::isNotEmpty) }

            MediaType.MANGA ->
                node.authors
                    .mapNotNull { edge ->
                        listOfNotNull(
                            edge.node.firstName?.trim()?.takeIf(String::isNotEmpty),
                            edge.node.lastName?.trim()?.takeIf(String::isNotEmpty),
                        ).joinToString(" ").takeIf(String::isNotEmpty)
                    }
        }
        val genres = node.genres
            .mapNotNull { it.name.trim().takeIf(String::isNotEmpty) }
            .toSet()

        return MediaItem(
            malId = node.id,
            mediaType = type,
            titleRomaji = node.title,
            titleEnglish = node.alternativeTitles?.en?.takeIf { it.isNotBlank() },
            titleNative = node.alternativeTitles?.ja?.takeIf { it.isNotBlank() },
            posterUrl = node.mainPicture?.large?.takeIf { it.isNotBlank() }
                ?: node.mainPicture?.medium?.takeIf { it.isNotBlank() },
            format = node.mediaType.orEmpty().lowercase(Locale.ROOT),
            airingStatus = node.status.orEmpty().lowercase(Locale.ROOT),
            totalUnits = totalUnits,
            totalVolumes = totalVolumes,
            averageDurationMin = averageDurationMin,
            meanScore = node.mean,
            rank = node.rank ?: fallbackRank,
            popularity = node.popularity,
            memberCount = node.numListUsers?.takeIf { it > 0 },
            releaseYear = node.startSeason?.year ?: parseYearFromDate(node.startDate),
            season = node.startSeason?.season?.lowercase(Locale.ROOT),
            studiosOrAuthors = studiosOrAuthors,
            genres = genres,
            synopsis = node.synopsis?.takeIf { it.isNotBlank() },
            updatedAtEpochMs = parseEpochMillis(node.myListStatus?.updatedAt),
        )
    }

    fun mapListStatusToUserEntry(
        malId: Int,
        type: MediaType,
        dto: MalListStatusDto,
    ): UserEntry {
        val progress = when (type) {
            MediaType.ANIME -> (dto.numEpisodesWatched ?: 0).coerceAtLeast(0)
            MediaType.MANGA -> (dto.numChaptersRead ?: 0).coerceAtLeast(0)
        }
        val volumesProgress = if (type == MediaType.MANGA) {
            (dto.numVolumesRead ?: 0).coerceAtLeast(0)
        } else {
            0
        }
        val repeatCount = when (type) {
            MediaType.ANIME -> (dto.numTimesRewatched ?: 0).coerceAtLeast(0)
            MediaType.MANGA -> (dto.numTimesReread ?: 0).coerceAtLeast(0)
        }

        return UserEntry(
            malId = malId,
            mediaType = type,
            status = mapMalStatusToDomain(dto.status),
            progress = progress,
            volumesProgress = volumesProgress,
            score = (dto.score ?: 0).coerceIn(0, 10),
            repeatCount = repeatCount,
            startDate = formatStrictIsoDate(dto.startDate),
            finishDate = formatStrictIsoDate(dto.finishDate),
            notes = dto.comments?.takeIf { it.isNotBlank() },
            updatedAtEpochMs = parseEpochMillis(dto.updatedAt),
            syncState = SyncState.SYNCED,
        )
    }

    fun mapListEdgeToPair(edge: MalListEdgeDto, type: MediaType): Pair<MediaItem, UserEntry>? {
        val statusDto = edge.listStatus ?: return null
        val media = mapNodeToMediaItem(edge.node, type)
            .let { item ->
                val updatedMs = parseEpochMillis(statusDto.updatedAt)
                if (updatedMs > 0L) item.copy(updatedAtEpochMs = updatedMs) else item
            }
        val entry = mapListStatusToUserEntry(edge.node.id, type, statusDto)
        return media to entry
    }

    fun mapDetailDtoToMediaDetail(node: MalMediaNodeDto, type: MediaType): MediaDetail {
        val media = mapNodeToMediaItem(node, type)
        val animeRelations = node.relatedAnime.map { rel ->
            MediaRelation(
                sourceMalId = node.id,
                sourceType = type,
                targetMalId = rel.node.id,
                targetType = MediaType.ANIME,
                relationType = rel.relationTypeFormatted.ifBlank { rel.relationType },
                targetTitle = rel.node.title,
                targetPosterUrl = rel.node.mainPicture?.large?.takeIf { it.isNotBlank() }
                    ?: rel.node.mainPicture?.medium?.takeIf { it.isNotBlank() },
                meanScore = rel.node.mean?.takeIf { it > 0f },
            )
        }
        val mangaRelations = node.relatedManga.map { rel ->
            MediaRelation(
                sourceMalId = node.id,
                sourceType = type,
                targetMalId = rel.node.id,
                targetType = MediaType.MANGA,
                relationType = rel.relationTypeFormatted.ifBlank { rel.relationType },
                targetTitle = rel.node.title,
                targetPosterUrl = rel.node.mainPicture?.large?.takeIf { it.isNotBlank() }
                    ?: rel.node.mainPicture?.medium?.takeIf { it.isNotBlank() },
                meanScore = rel.node.mean?.takeIf { it > 0f },
            )
        }
        val recommendations = node.recommendations.map { rec ->
            mapNodeToMediaItem(rec.node, type)
        }
        val broadcastInfo = formatBroadcastLocal(
            dayOfTheWeek = node.broadcast?.dayOfTheWeek,
            startTime = node.broadcast?.startTime,
        )
        val serialization = node.serialization
            .mapNotNull { it.node.name.trim().takeIf(String::isNotEmpty) }
            .joinToString(", ")
            .takeIf { it.isNotEmpty() }

        val studios = if (type == MediaType.ANIME) {
            node.studios.mapNotNull { dto ->
                val trimmed = dto.name.trim()
                if (dto.id > 0 && trimmed.isNotEmpty()) StudioRef(dto.id, trimmed) else null
            }
        } else {
            emptyList()
        }

        val pictures = node.pictures
            .mapNotNull { pic ->
                pic.large?.takeIf { it.isNotBlank() } ?: pic.medium?.takeIf { it.isNotBlank() }
            }
            .distinct()

        val initialScoreStats = mapInitialScoreStats(node.statistics)

        val ageRating = node.rating?.trim()?.takeIf { it.isNotEmpty() }?.let(::formatMalAgeRating)

        return MediaDetail(
            media = media,
            relations = animeRelations + mangaRelations,
            recommendations = recommendations,
            studios = studios,
            broadcastInfo = broadcastInfo,
            sourceMaterial = node.source?.takeIf { it.isNotBlank() }?.replace('_', ' '),
            serialization = serialization,
            startDate = node.startDate?.trim()?.takeIf { it.isNotEmpty() },
            endDate = node.endDate?.trim()?.takeIf { it.isNotEmpty() },
            numScoringUsers = node.numScoringUsers?.takeIf { it > 0 },
            ageRating = ageRating,
            background = node.background?.trim()?.takeIf { it.isNotEmpty() },
            pictures = pictures,
            initialScoreStats = initialScoreStats,
        )
    }

    private fun mapInitialScoreStats(stats: MalStatisticsDto?): MediaScoreStats? {
        val status = stats?.status ?: return null
        val watching = status.watching?.content?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val completed = status.completed?.content?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val onHold = status.onHold?.content?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val dropped = status.dropped?.content?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val planToWatch = status.planToWatch?.content?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val sum = watching + completed + onHold + dropped + planToWatch
        val total = (stats.numListUsers ?: 0).coerceAtLeast(sum)
        return if (total > 0) {
            MediaScoreStats(
                watching = watching,
                completed = completed,
                onHold = onHold,
                dropped = dropped,
                planToWatch = planToWatch,
                total = total,
            )
        } else {
            null
        }
    }

    private fun formatMalAgeRating(raw: String): String = when (raw.lowercase(Locale.ROOT)) {
        "g" -> "G"
        "pg" -> "PG"
        "pg_13" -> "PG-13"
        "r" -> "R - 17+"
        "r+" -> "R+ - Mild Nudity"
        "rx" -> "Rx - Hentai"
        else -> raw.replace('_', ' ').uppercase(Locale.ROOT)
    }

    /**
     * Converts MAL's JST broadcast day/time into [targetZone] (defaulting to the device's zone),
     * matching DailyAL's timezone-adjusted airing schedule display.
     */
    fun formatBroadcastLocal(
        dayOfTheWeek: String?,
        startTime: String?,
        targetZone: ZoneId = ZoneId.systemDefault(),
        referenceInstant: Instant = Instant.now(),
    ): String? {
        val rawDay = dayOfTheWeek?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() && it != "other" }
        val rawTime = startTime?.trim()?.takeIf { it.isNotEmpty() }
        val parsedDay = when (rawDay) {
            "monday" -> DayOfWeek.MONDAY
            "tuesday" -> DayOfWeek.TUESDAY
            "wednesday" -> DayOfWeek.WEDNESDAY
            "thursday" -> DayOfWeek.THURSDAY
            "friday" -> DayOfWeek.FRIDAY
            "saturday" -> DayOfWeek.SATURDAY
            "sunday" -> DayOfWeek.SUNDAY
            else -> null
        }
        val parsedTime = rawTime?.let {
            runCatching { LocalTime.parse(it, LOCAL_TIME_FORMAT) }.getOrNull()
        }
        if (parsedDay != null && parsedTime != null) {
            val baseJstDate = referenceInstant.atZone(JST_ZONE)
                .toLocalDate()
                .with(TemporalAdjusters.nextOrSame(parsedDay))
            val jstZoned = ZonedDateTime.of(baseJstDate, parsedTime, JST_ZONE)
            val localZoned = jstZoned.withZoneSameInstant(targetZone)
            val dayLabel = localZoned.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
            val timeLabel = localZoned.format(LOCAL_TIME_FORMAT)
            val zoneLabel = localZoned.zone.getDisplayName(TextStyle.SHORT, Locale.getDefault())
            return "$dayLabel at $timeLabel $zoneLabel"
        }
        val fallbackDay = rawDay?.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
        }
        return when {
            !fallbackDay.isNullOrEmpty() && !rawTime.isNullOrEmpty() -> "$fallbackDay at $rawTime JST"
            !fallbackDay.isNullOrEmpty() -> fallbackDay
            !rawTime.isNullOrEmpty() -> "$rawTime JST"
            else -> null
        }
    }

    /**
     * Builds form parameters for PATCH /v2/{anime|manga}/{id}/my_list_status.
     * Strictly omits null/blank optional fields because MAL rejects empty strings on PATCH.
     */
    fun buildPatchFormParams(entry: UserEntry): Map<String, String> = buildMap {
        put("status", mapDomainStatusToMal(entry.status, entry.mediaType))
        put("score", entry.score.coerceIn(0, 10).toString())

        when (entry.mediaType) {
            MediaType.ANIME -> {
                put("num_watched_episodes", entry.progress.coerceAtLeast(0).toString())
                put("num_times_rewatched", entry.repeatCount.coerceAtLeast(0).toString())
            }

            MediaType.MANGA -> {
                put("num_chapters_read", entry.progress.coerceAtLeast(0).toString())
                put("num_volumes_read", entry.volumesProgress.coerceAtLeast(0).toString())
                put("num_times_reread", entry.repeatCount.coerceAtLeast(0).toString())
            }
        }

        formatStrictIsoDate(entry.startDate)?.let { put("start_date", it) }
        formatStrictIsoDate(entry.finishDate)?.let { put("finish_date", it) }
        entry.notes?.trim()?.takeIf { it.isNotEmpty() }?.let { put("comments", it) }
    }
}
