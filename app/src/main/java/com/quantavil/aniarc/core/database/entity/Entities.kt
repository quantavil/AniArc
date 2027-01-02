package com.quantavil.aniarc.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaKey
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaScoreStats
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.ScoreDistributionBucket
import com.quantavil.aniarc.core.domain.model.StudioRef
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.UserEntry
import kotlinx.serialization.json.Json

internal val roomJson = Json { ignoreUnknownKeys = true }
private const val STRING_LIST_DELIMITER_CHAR = '\u001F'
private const val STRING_LIST_DELIMITER = "\u001F"

internal fun encodeStringCollection(values: Collection<String>): String {
    if (values.isEmpty()) return ""
    return values.asSequence()
        .map { it.replace(STRING_LIST_DELIMITER_CHAR, ' ').trim() }
        .filter { it.isNotEmpty() }
        .joinToString(separator = STRING_LIST_DELIMITER)
}

internal fun decodeStringList(raw: String): List<String> {
    val firstNonWs = raw.indexOfFirst { !it.isWhitespace() }
    if (firstNonWs == -1) return emptyList()
    if (raw[firstNonWs] == '[') {
        return runCatching { roomJson.decodeFromString<List<String>>(raw.trim()) }
            .getOrDefault(emptyList())
    }
    return raw.split(STRING_LIST_DELIMITER_CHAR)
        .mapNotNull { part -> part.trim().takeIf { it.isNotEmpty() } }
}

internal fun decodeStringSet(raw: String): Set<String> = decodeStringList(raw).toCollection(LinkedHashSet())

internal fun resolveMediaKey(mediaKey: String, malId: Int, anilistId: Int?): String {
    if (mediaKey.isNotBlank()) return mediaKey
    return when {
        malId > 0 -> "${MediaKey.MAL_PREFIX}:$malId"
        anilistId != null && anilistId > 0 -> "${MediaKey.ANILIST_PREFIX}:$anilistId"
        else -> "${MediaKey.MAL_PREFIX}:0"
    }
}

@Entity(
    tableName = "media_items",
    primaryKeys = ["mediaKey", "mediaType"],
    indices = [
        Index(value = ["mediaType", "meanScore"]),
        Index(value = ["mediaType", "releaseYear"]),
        Index(value = ["mediaType", "airingStatus"]),
        Index(value = ["malId", "mediaType"]),
        Index(value = ["anilistId", "mediaType"]),
    ],
)
data class MediaEntity(
    val mediaKey: String,
    val malId: Int?,
    val anilistId: Int?,
    val mediaType: MediaType,
    val titleRomaji: String,
    val titleEnglish: String?,
    val titleNative: String?,
    val posterUrl: String?,
    val format: String,
    val airingStatus: String,
    val totalUnits: Int?,
    val totalVolumes: Int?,
    val averageDurationMin: Int?,
    val meanScore: Float?,
    val rank: Int?,
    val popularity: Int?,
    val memberCount: Int? = null,
    val releaseYear: Int?,
    val season: String?,
    val studiosOrAuthorsJson: String,
    val genresJson: String,
    val synopsis: String?,
    val updatedAtEpochMs: Long,
) {
    fun toDomain(): MediaItem = MediaItem(
        malId = malId ?: 0,
        anilistId = anilistId,
        mediaType = mediaType,
        titleRomaji = titleRomaji,
        titleEnglish = titleEnglish,
        titleNative = titleNative,
        posterUrl = posterUrl,
        format = format,
        airingStatus = airingStatus,
        totalUnits = totalUnits,
        totalVolumes = totalVolumes,
        averageDurationMin = averageDurationMin,
        meanScore = meanScore,
        rank = rank,
        popularity = popularity,
        memberCount = memberCount,
        releaseYear = releaseYear,
        season = season,
        studiosOrAuthors = decodeStringList(studiosOrAuthorsJson),
        genres = decodeStringSet(genresJson),
        synopsis = synopsis,
        updatedAtEpochMs = updatedAtEpochMs,
        mediaKey = mediaKey,
    )

    companion object {
        fun fromDomain(item: MediaItem): MediaEntity = MediaEntity(
            mediaKey = resolveMediaKey(item.mediaKey, item.malId, item.anilistId),
            malId = item.malId.takeIf { it > 0 },
            anilistId = item.anilistId,
            mediaType = item.mediaType,
            titleRomaji = item.titleRomaji,
            titleEnglish = item.titleEnglish,
            titleNative = item.titleNative,
            posterUrl = item.posterUrl,
            format = item.format,
            airingStatus = item.airingStatus,
            totalUnits = item.totalUnits,
            totalVolumes = item.totalVolumes,
            averageDurationMin = item.averageDurationMin,
            meanScore = item.meanScore,
            rank = item.rank,
            popularity = item.popularity,
            memberCount = item.memberCount,
            releaseYear = item.releaseYear,
            season = item.season,
            studiosOrAuthorsJson = encodeStringCollection(item.studiosOrAuthors),
            genresJson = encodeStringCollection(item.genres),
            synopsis = item.synopsis,
            updatedAtEpochMs = item.updatedAtEpochMs,
        )
    }
}

@Entity(
    tableName = "user_entries",
    primaryKeys = ["mediaKey", "mediaType", "provider"],
    indices = [
        Index(value = ["provider", "mediaType", "status", "updatedAtEpochMs"]),
        Index(value = ["provider", "syncState"]),
        Index(value = ["malId", "mediaType"]),
    ],
)
data class UserEntryEntity(
    val mediaKey: String,
    val malId: Int?,
    val mediaType: MediaType,
    val provider: TrackerProvider,
    val remoteEntryId: String? = null,
    val status: ListStatus,
    val progress: Int,
    val volumesProgress: Int,
    val score: Int,
    val scoreRaw: Float?,
    val repeatCount: Int,
    val isRepeating: Boolean = false,
    val isPrivate: Boolean = false,
    val startDate: String?,
    val finishDate: String?,
    val notes: String?,
    val isFavorite: Boolean,
    val updatedAtEpochMs: Long,
    val syncState: SyncState,
    val mutationVersion: Long = 0L,
    val retryCount: Int = 0,
    val lastSyncError: String? = null,
    val syncGenerationId: Long = 0L,
    @ColumnInfo(defaultValue = "0")
    val failedDelete: Boolean = false,
) {
    fun toDomain(): UserEntry = UserEntry(
        malId = malId ?: 0,
        mediaType = mediaType,
        status = status,
        progress = progress,
        volumesProgress = volumesProgress,
        score = score,
        scoreRaw = scoreRaw,
        repeatCount = repeatCount,
        startDate = startDate,
        finishDate = finishDate,
        notes = notes,
        isFavorite = isFavorite,
        updatedAtEpochMs = updatedAtEpochMs,
        syncState = syncState,
        mutationVersion = mutationVersion,
        retryCount = retryCount,
        lastSyncError = lastSyncError,
        provider = provider,
        remoteEntryId = remoteEntryId,
        isRepeating = isRepeating,
        isPrivate = isPrivate,
        mediaKey = mediaKey,
    )

    companion object {
        fun fromDomain(entry: UserEntry, syncGenerationId: Long = 0L): UserEntryEntity = UserEntryEntity(
            mediaKey = resolveMediaKey(entry.mediaKey, entry.malId, null),
            malId = entry.malId.takeIf { it > 0 },
            mediaType = entry.mediaType,
            provider = entry.provider,
            remoteEntryId = entry.remoteEntryId,
            status = entry.status,
            progress = entry.progress,
            volumesProgress = entry.volumesProgress,
            score = entry.score,
            scoreRaw = entry.scoreRaw,
            repeatCount = entry.repeatCount,
            isRepeating = entry.isRepeating,
            isPrivate = entry.isPrivate,
            startDate = entry.startDate,
            finishDate = entry.finishDate,
            notes = entry.notes,
            isFavorite = entry.isFavorite,
            updatedAtEpochMs = entry.updatedAtEpochMs,
            syncState = entry.syncState,
            mutationVersion = entry.mutationVersion,
            retryCount = entry.retryCount,
            lastSyncError = entry.lastSyncError,
            syncGenerationId = syncGenerationId,
            // Persistence-only flag managed exclusively by UserEntryDao sync failure/delete/retry queries.
            failedDelete = false,
        )
    }
}

@Entity(
    tableName = "airing_enrichment",
    primaryKeys = ["mediaKey", "mediaType"],
    indices = [
        Index(value = ["malId", "mediaType"]),
    ],
)
data class EnrichmentEntity(
    val mediaKey: String,
    val malId: Int?,
    val mediaType: MediaType,
    val anilistId: Int?,
    val bannerUrl: String?,
    val hdCoverUrl: String?,
    val coverAccentHex: Int?,
    val nextEpisodeNumber: Int?,
    val nextAiringAtEpochSec: Long?,
    val fetchedAtEpochMs: Long,
) {
    fun toDomain(): AiringEnrichment = AiringEnrichment(
        malId = malId ?: 0,
        mediaType = mediaType,
        anilistId = anilistId,
        bannerUrl = bannerUrl,
        hdCoverUrl = hdCoverUrl,
        coverAccentHex = coverAccentHex,
        nextEpisodeNumber = nextEpisodeNumber,
        nextAiringAtEpochSec = nextAiringAtEpochSec,
        fetchedAtEpochMs = fetchedAtEpochMs,
        mediaKey = mediaKey,
    )

    companion object {
        fun fromDomain(item: AiringEnrichment): EnrichmentEntity = EnrichmentEntity(
            mediaKey = resolveMediaKey(item.mediaKey, item.malId, item.anilistId),
            malId = item.malId.takeIf { it > 0 },
            mediaType = item.mediaType,
            anilistId = item.anilistId,
            bannerUrl = item.bannerUrl,
            hdCoverUrl = item.hdCoverUrl,
            coverAccentHex = item.coverAccentHex,
            nextEpisodeNumber = item.nextEpisodeNumber,
            nextAiringAtEpochSec = item.nextAiringAtEpochSec,
            fetchedAtEpochMs = item.fetchedAtEpochMs,
        )
    }
}

@Entity(
    tableName = "media_relations",
    primaryKeys = ["sourceMediaKey", "sourceType", "targetMediaKey", "targetType"],
    indices = [
        Index(value = ["sourceMalId", "sourceType"]),
    ],
)
data class RelationEntity(
    val sourceMediaKey: String,
    val sourceMalId: Int?,
    val sourceType: MediaType,
    val targetMediaKey: String,
    val targetMalId: Int?,
    val targetType: MediaType,
    val relationType: String,
    val targetTitle: String,
    val targetPosterUrl: String?,
    val meanScore: Float? = null,
) {
    fun toDomain(): MediaRelation = MediaRelation(
        sourceMalId = sourceMalId ?: 0,
        sourceType = sourceType,
        targetMalId = targetMalId ?: 0,
        targetType = targetType,
        relationType = relationType,
        targetTitle = targetTitle,
        targetPosterUrl = targetPosterUrl,
        meanScore = meanScore,
        sourceMediaKey = sourceMediaKey,
        targetMediaKey = targetMediaKey,
    )

    companion object {
        fun fromDomain(item: MediaRelation): RelationEntity = RelationEntity(
            sourceMediaKey = resolveMediaKey(item.sourceMediaKey, item.sourceMalId, null),
            sourceMalId = item.sourceMalId.takeIf { it > 0 },
            sourceType = item.sourceType,
            targetMediaKey = resolveMediaKey(item.targetMediaKey, item.targetMalId, null),
            targetMalId = item.targetMalId.takeIf { it > 0 },
            targetType = item.targetType,
            relationType = item.relationType,
            targetTitle = item.targetTitle,
            targetPosterUrl = item.targetPosterUrl,
            meanScore = item.meanScore,
        )
    }
}

@Entity(
    tableName = "media_details",
    primaryKeys = ["mediaKey", "mediaType"],
)
data class MediaDetailEntity(
    val mediaKey: String,
    val mediaType: MediaType,
    val studiosIdsCsv: String,
    val studiosNamesCsv: String,
    val broadcastInfo: String?,
    val sourceMaterial: String?,
    val serialization: String?,
    val startDate: String?,
    val endDate: String?,
    val numScoringUsers: Int?,
    val ageRating: String?,
    val background: String?,
    val picturesCsv: String,
    val recommendationKeysCsv: String,
    val scoreWatching: Int?,
    val scoreCompleted: Int?,
    val scoreOnHold: Int?,
    val scoreDropped: Int?,
    val scorePlanToWatch: Int?,
    val scoreTotal: Int?,
    val scoreBucketsCsv: String?,
    val cachedAtEpochMs: Long,
) {
    fun studios(): List<StudioRef> {
        val ids = decodeStringList(studiosIdsCsv).mapNotNull { it.toIntOrNull() }
        val names = decodeStringList(studiosNamesCsv)
        return ids.zip(names).map { (id, name) -> StudioRef(malId = id, name = name) }
    }

    fun pictures(): List<String> = decodeStringList(picturesCsv)

    fun recommendationRefs(): List<Pair<String, MediaType>> = decodeStringList(recommendationKeysCsv)
        .mapNotNull { raw ->
            val separator = raw.lastIndexOf('|')
            if (separator <= 0 || separator >= raw.lastIndex) return@mapNotNull null
            val key = raw.substring(0, separator)
            val parsedType = runCatching { MediaType.valueOf(raw.substring(separator + 1)) }.getOrNull()
                ?: return@mapNotNull null
            key to parsedType
        }

    fun scoreStats(): MediaScoreStats? {
        val watching = scoreWatching ?: return null
        val buckets = decodeStringList(scoreBucketsCsv.orEmpty()).mapNotNull { raw ->
            val parts = raw.split('|')
            if (parts.size != 3) return@mapNotNull null
            val score = parts[0].toIntOrNull() ?: return@mapNotNull null
            val votes = parts[1].toIntOrNull() ?: return@mapNotNull null
            val percentage = parts[2].toFloatOrNull() ?: return@mapNotNull null
            ScoreDistributionBucket(score = score, votes = votes, percentage = percentage)
        }
        return MediaScoreStats(
            watching = watching,
            completed = scoreCompleted ?: 0,
            onHold = scoreOnHold ?: 0,
            dropped = scoreDropped ?: 0,
            planToWatch = scorePlanToWatch ?: 0,
            total = scoreTotal ?: 0,
            scores = buckets,
        )
    }

    fun toDomain(
        media: MediaItem,
        enrichment: AiringEnrichment?,
        relations: List<MediaRelation>,
        recommendations: List<MediaItem>,
    ): MediaDetail = MediaDetail(
        media = media,
        enrichment = enrichment,
        relations = relations,
        recommendations = recommendations,
        studios = studios(),
        broadcastInfo = broadcastInfo,
        sourceMaterial = sourceMaterial,
        serialization = serialization,
        startDate = startDate,
        endDate = endDate,
        numScoringUsers = numScoringUsers,
        ageRating = ageRating,
        background = background,
        pictures = pictures(),
        initialScoreStats = scoreStats(),
    )

    companion object {
        fun fromDomain(mediaKey: String, mediaType: MediaType, detail: MediaDetail, cachedAtEpochMs: Long): MediaDetailEntity {
            val scoreStats = detail.initialScoreStats
            return MediaDetailEntity(
                mediaKey = mediaKey,
                mediaType = mediaType,
                studiosIdsCsv = encodeStringCollection(detail.studios.map { it.malId.toString() }),
                studiosNamesCsv = encodeStringCollection(detail.studios.map { it.name }),
                broadcastInfo = detail.broadcastInfo,
                sourceMaterial = detail.sourceMaterial,
                serialization = detail.serialization,
                startDate = detail.startDate,
                endDate = detail.endDate,
                numScoringUsers = detail.numScoringUsers,
                ageRating = detail.ageRating,
                background = detail.background,
                picturesCsv = encodeStringCollection(detail.pictures),
                recommendationKeysCsv = encodeStringCollection(
                    detail.recommendations.map { rec ->
                        "${resolveMediaKey(rec.mediaKey, rec.malId, rec.anilistId)}|${rec.mediaType.name}"
                    },
                ),
                scoreWatching = scoreStats?.watching,
                scoreCompleted = scoreStats?.completed,
                scoreOnHold = scoreStats?.onHold,
                scoreDropped = scoreStats?.dropped,
                scorePlanToWatch = scoreStats?.planToWatch,
                scoreTotal = scoreStats?.total,
                scoreBucketsCsv = scoreStats?.scores?.let { buckets ->
                    encodeStringCollection(buckets.map { "${it.score}|${it.votes}|${it.percentage}" })
                },
                cachedAtEpochMs = cachedAtEpochMs,
            )
        }
    }
}

@Entity(
    tableName = "home_feed_cache",
    primaryKeys = ["provider", "groupKey"],
)
data class HomeFeedCacheEntity(
    val provider: String,
    val groupKey: String,
    val orderedKeysJson: String,
    val payloadJson: String? = null,
    val updatedAtEpochMs: Long,
)
