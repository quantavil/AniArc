package com.quantavil.aniarc.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaKey
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaType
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

internal fun resolveMediaKey(
    mediaKey: String,
    malId: Int,
    anilistId: Int?,
): String {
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
        fun fromDomain(
            entry: UserEntry,
            syncGenerationId: Long = 0L,
        ): UserEntryEntity = UserEntryEntity(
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
