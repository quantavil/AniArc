package com.quantavil.aniarc.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.UserEntry
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal val roomJson = Json { ignoreUnknownKeys = true }

@Entity(
    tableName = "media_items",
    primaryKeys = ["malId", "mediaType"],
    indices = [
        Index(value = ["mediaType", "meanScore"]),
        Index(value = ["mediaType", "releaseYear"]),
    ],
)
data class MediaEntity(
    val malId: Int,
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
    val releaseYear: Int?,
    val season: String?,
    val studiosOrAuthorsJson: String,
    val genresJson: String,
    val synopsis: String?,
    val updatedAtEpochMs: Long,
) {
    fun toDomain(): MediaItem = MediaItem(
        malId = malId,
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
        releaseYear = releaseYear,
        season = season,
        studiosOrAuthors = runCatching { roomJson.decodeFromString<List<String>>(studiosOrAuthorsJson) }.getOrDefault(emptyList()),
        genres = runCatching { roomJson.decodeFromString<Set<String>>(genresJson) }.getOrDefault(emptySet()),
        synopsis = synopsis,
        updatedAtEpochMs = updatedAtEpochMs,
    )

    companion object {
        fun fromDomain(item: MediaItem): MediaEntity = MediaEntity(
            malId = item.malId,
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
            releaseYear = item.releaseYear,
            season = item.season,
            studiosOrAuthorsJson = roomJson.encodeToString(item.studiosOrAuthors),
            genresJson = roomJson.encodeToString(item.genres),
            synopsis = item.synopsis,
            updatedAtEpochMs = item.updatedAtEpochMs,
        )
    }
}

@Entity(
    tableName = "user_entries",
    primaryKeys = ["malId", "mediaType"],
    indices = [
        Index(value = ["mediaType", "status", "updatedAtEpochMs"]),
        Index(value = ["syncState"]),
    ],
)
data class UserEntryEntity(
    val malId: Int,
    val mediaType: MediaType,
    val status: ListStatus,
    val progress: Int,
    val volumesProgress: Int,
    val score: Int,
    val scoreRaw: Float?,
    val repeatCount: Int,
    val startDate: String?,
    val finishDate: String?,
    val notes: String?,
    val isFavorite: Boolean,
    val updatedAtEpochMs: Long,
    val syncState: SyncState,
) {
    fun toDomain(): UserEntry = UserEntry(
        malId = malId,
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
    )

    companion object {
        fun fromDomain(entry: UserEntry): UserEntryEntity = UserEntryEntity(
            malId = entry.malId,
            mediaType = entry.mediaType,
            status = entry.status,
            progress = entry.progress,
            volumesProgress = entry.volumesProgress,
            score = entry.score,
            scoreRaw = entry.scoreRaw,
            repeatCount = entry.repeatCount,
            startDate = entry.startDate,
            finishDate = entry.finishDate,
            notes = entry.notes,
            isFavorite = entry.isFavorite,
            updatedAtEpochMs = entry.updatedAtEpochMs,
            syncState = entry.syncState,
        )
    }
}

@Entity(
    tableName = "airing_enrichment",
    primaryKeys = ["malId", "mediaType"],
)
data class EnrichmentEntity(
    val malId: Int,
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
        malId = malId,
        mediaType = mediaType,
        anilistId = anilistId,
        bannerUrl = bannerUrl,
        hdCoverUrl = hdCoverUrl,
        coverAccentHex = coverAccentHex,
        nextEpisodeNumber = nextEpisodeNumber,
        nextAiringAtEpochSec = nextAiringAtEpochSec,
        fetchedAtEpochMs = fetchedAtEpochMs,
    )

    companion object {
        fun fromDomain(item: AiringEnrichment): EnrichmentEntity = EnrichmentEntity(
            malId = item.malId,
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
    primaryKeys = ["sourceMalId", "sourceType", "targetMalId", "targetType"],
)
data class RelationEntity(
    val sourceMalId: Int,
    val sourceType: MediaType,
    val targetMalId: Int,
    val targetType: MediaType,
    val relationType: String,
    val targetTitle: String,
    val targetPosterUrl: String?,
) {
    fun toDomain(): MediaRelation = MediaRelation(
        sourceMalId = sourceMalId,
        sourceType = sourceType,
        targetMalId = targetMalId,
        targetType = targetType,
        relationType = relationType,
        targetTitle = targetTitle,
        targetPosterUrl = targetPosterUrl,
    )

    companion object {
        fun fromDomain(item: MediaRelation): RelationEntity = RelationEntity(
            sourceMalId = item.sourceMalId,
            sourceType = item.sourceType,
            targetMalId = item.targetMalId,
            targetType = item.targetType,
            relationType = item.relationType,
            targetTitle = item.targetTitle,
            targetPosterUrl = item.targetPosterUrl,
        )
    }
}
