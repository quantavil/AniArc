package com.quantavil.aniarc.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.quantavil.aniarc.core.database.entity.EnrichmentEntity
import com.quantavil.aniarc.core.database.entity.HomeFeedCacheEntity
import com.quantavil.aniarc.core.database.entity.MediaDetailEntity
import com.quantavil.aniarc.core.database.entity.MediaEntity
import com.quantavil.aniarc.core.database.entity.RelationEntity
import com.quantavil.aniarc.core.database.entity.UserEntryEntity
import com.quantavil.aniarc.core.database.entity.decodeStringList
import com.quantavil.aniarc.core.database.entity.decodeStringSet
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.UserEntry
import kotlinx.coroutines.flow.Flow

/**
 * Flat SQL projection joining [UserEntryEntity], [MediaEntity], and optional [EnrichmentEntity].
 * Intentionally omits `synopsis` to keep list-view memory footprint bounded for large libraries.
 */
data class LibraryJoinRow(
    val mediaKey: String,
    val malId: Int?,
    val mediaType: MediaType,
    val provider: TrackerProvider,
    val remoteEntryId: String?,
    val status: ListStatus,
    val progress: Int,
    val volumesProgress: Int,
    val score: Int,
    val scoreRaw: Float?,
    val repeatCount: Int,
    val isRepeating: Boolean,
    val isPrivate: Boolean,
    val startDate: String?,
    val finishDate: String?,
    val notes: String?,
    val isFavorite: Boolean,
    val entryUpdatedAtEpochMs: Long,
    val syncState: SyncState,
    val mutationVersion: Long,
    val retryCount: Int,
    val lastSyncError: String?,
    val mediaAnilistId: Int?,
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
    val memberCount: Int?,
    val releaseYear: Int?,
    val season: String?,
    val studiosOrAuthorsJson: String,
    val genresJson: String,
    val mediaUpdatedAtEpochMs: Long,
    val enrichMediaKey: String?,
    val enrichMalId: Int?,
    val enrichAnilistId: Int?,
    val bannerUrl: String?,
    val hdCoverUrl: String?,
    val coverAccentHex: Int?,
    val nextEpisodeNumber: Int?,
    val nextAiringAtEpochSec: Long?,
    val fetchedAtEpochMs: Long?,
) {
    fun toDomain(): LibraryItem {
        val resolvedMalId = malId ?: 0
        val media = MediaItem(
            malId = resolvedMalId,
            anilistId = mediaAnilistId,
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
            synopsis = null,
            updatedAtEpochMs = mediaUpdatedAtEpochMs,
            mediaKey = mediaKey,
        )
        val entry = UserEntry(
            malId = resolvedMalId,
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
            updatedAtEpochMs = entryUpdatedAtEpochMs,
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
        val enrichment = if (enrichMediaKey != null && fetchedAtEpochMs != null) {
            AiringEnrichment(
                malId = enrichMalId ?: 0,
                mediaType = mediaType,
                anilistId = enrichAnilistId,
                bannerUrl = bannerUrl,
                hdCoverUrl = hdCoverUrl,
                coverAccentHex = coverAccentHex,
                nextEpisodeNumber = nextEpisodeNumber,
                nextAiringAtEpochSec = nextAiringAtEpochSec,
                fetchedAtEpochMs = fetchedAtEpochMs,
                mediaKey = enrichMediaKey,
            )
        } else {
            null
        }
        return LibraryItem(
            media = media,
            entry = entry,
            enrichment = enrichment,
        )
    }
}

private const val LIBRARY_JOIN_SELECT = """
    SELECT
        u.mediaKey AS mediaKey,
        u.malId AS malId,
        u.mediaType AS mediaType,
        u.provider AS provider,
        u.remoteEntryId AS remoteEntryId,
        u.status AS status,
        u.progress AS progress,
        u.volumesProgress AS volumesProgress,
        u.score AS score,
        u.scoreRaw AS scoreRaw,
        u.repeatCount AS repeatCount,
        u.isRepeating AS isRepeating,
        u.isPrivate AS isPrivate,
        u.startDate AS startDate,
        u.finishDate AS finishDate,
        u.notes AS notes,
        u.isFavorite AS isFavorite,
        u.updatedAtEpochMs AS entryUpdatedAtEpochMs,
        u.syncState AS syncState,
        u.mutationVersion AS mutationVersion,
        u.retryCount AS retryCount,
        u.lastSyncError AS lastSyncError,
        m.anilistId AS mediaAnilistId,
        m.titleRomaji AS titleRomaji,
        m.titleEnglish AS titleEnglish,
        m.titleNative AS titleNative,
        m.posterUrl AS posterUrl,
        m.format AS format,
        m.airingStatus AS airingStatus,
        m.totalUnits AS totalUnits,
        m.totalVolumes AS totalVolumes,
        m.averageDurationMin AS averageDurationMin,
        m.meanScore AS meanScore,
        m.`rank` AS `rank`,
        m.popularity AS popularity,
        m.memberCount AS memberCount,
        m.releaseYear AS releaseYear,
        m.season AS season,
        m.studiosOrAuthorsJson AS studiosOrAuthorsJson,
        m.genresJson AS genresJson,
        m.updatedAtEpochMs AS mediaUpdatedAtEpochMs,
        e.mediaKey AS enrichMediaKey,
        e.malId AS enrichMalId,
        e.anilistId AS enrichAnilistId,
        e.bannerUrl AS bannerUrl,
        e.hdCoverUrl AS hdCoverUrl,
        e.coverAccentHex AS coverAccentHex,
        e.nextEpisodeNumber AS nextEpisodeNumber,
        e.nextAiringAtEpochSec AS nextAiringAtEpochSec,
        e.fetchedAtEpochMs AS fetchedAtEpochMs
    FROM user_entries u
    INNER JOIN media_items m ON u.mediaKey = m.mediaKey AND u.mediaType = m.mediaType
    LEFT JOIN airing_enrichment e ON u.mediaKey = e.mediaKey AND u.mediaType = e.mediaType
"""

@Dao
interface MediaDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<MediaEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MediaEntity)

    @Query("SELECT * FROM media_items WHERE mediaKey = :mediaKey AND mediaType = :mediaType LIMIT 1")
    fun observeByKey(mediaKey: String, mediaType: MediaType): Flow<MediaEntity?>

    @Query("SELECT * FROM media_items WHERE mediaKey = :mediaKey AND mediaType = :mediaType LIMIT 1")
    suspend fun getByKey(mediaKey: String, mediaType: MediaType): MediaEntity?

    @Query("SELECT * FROM media_items WHERE mediaType = :mediaType AND mediaKey IN (:mediaKeys)")
    suspend fun getByKeys(mediaType: MediaType, mediaKeys: List<String>): List<MediaEntity>

    @Query("SELECT * FROM media_items WHERE malId = :malId AND mediaType = :mediaType LIMIT 1")
    fun observeById(malId: Int, mediaType: MediaType): Flow<MediaEntity?>

    @Query("SELECT * FROM media_items WHERE malId = :malId AND mediaType = :mediaType LIMIT 1")
    suspend fun getById(malId: Int, mediaType: MediaType): MediaEntity?

    @Query("SELECT * FROM media_items WHERE mediaType = :mediaType AND malId IN (:malIds)")
    suspend fun getByIds(mediaType: MediaType, malIds: List<Int>): List<MediaEntity>

    @Query("SELECT * FROM media_items")
    fun observeAll(): Flow<List<MediaEntity>>

    @Query(
        """
        SELECT * FROM media_items
        WHERE mediaType = :mediaType
          AND posterUrl IS NOT NULL
          AND TRIM(posterUrl) != ''
        ORDER BY COALESCE(meanScore, 0) DESC, COALESCE(popularity, 9999999) ASC
        LIMIT :limit
        """,
    )
    fun observeCachedArtworkPool(mediaType: MediaType, limit: Int): Flow<List<MediaEntity>>

    @Query("SELECT COUNT(*) FROM media_items")
    suspend fun count(): Int
}

@Dao
interface UserEntryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: UserEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<UserEntryEntity>)

    // Mandatory rule: every user-facing SELECT filters out PENDING_DELETE rows.
    @Query(
        "$LIBRARY_JOIN_SELECT WHERE u.provider = :provider AND u.syncState != 'PENDING_DELETE' ORDER BY u.updatedAtEpochMs DESC",
    )
    fun observeLibraryJoinAll(provider: TrackerProvider): Flow<List<LibraryJoinRow>>

    @Query(
        """
        $LIBRARY_JOIN_SELECT
        WHERE u.provider = :provider AND u.mediaType = :mediaType AND u.syncState != 'PENDING_DELETE'
        ORDER BY u.updatedAtEpochMs DESC
        """,
    )
    fun observeLibraryJoinByType(provider: TrackerProvider, mediaType: MediaType): Flow<List<LibraryJoinRow>>

    @Query(
        """
        $LIBRARY_JOIN_SELECT
        WHERE u.provider = :provider AND u.status = 'CURRENT' AND u.syncState != 'PENDING_DELETE'
        ORDER BY u.updatedAtEpochMs DESC
        LIMIT :limit
        """,
    )
    fun observeContinueJoinAll(provider: TrackerProvider, limit: Int): Flow<List<LibraryJoinRow>>

    @Query(
        """
        $LIBRARY_JOIN_SELECT
        WHERE u.provider = :provider AND u.mediaType = :mediaType AND u.status = 'CURRENT' AND u.syncState != 'PENDING_DELETE'
        ORDER BY u.updatedAtEpochMs DESC
        LIMIT :limit
        """,
    )
    fun observeContinueJoinByType(provider: TrackerProvider, mediaType: MediaType, limit: Int): Flow<List<LibraryJoinRow>>

    @Query(
        """
        SELECT * FROM user_entries
        WHERE provider = :provider AND mediaType = :mediaType AND syncState != 'PENDING_DELETE'
        ORDER BY updatedAtEpochMs DESC
        """,
    )
    fun observeVisibleByType(provider: TrackerProvider, mediaType: MediaType): Flow<List<UserEntryEntity>>

    @Query(
        """
        SELECT * FROM user_entries
        WHERE provider = :provider AND malId = :malId AND mediaType = :mediaType AND syncState != 'PENDING_DELETE'
        LIMIT 1
        """,
    )
    fun observeVisibleById(provider: TrackerProvider, malId: Int, mediaType: MediaType): Flow<UserEntryEntity?>

    @Query(
        """
        SELECT * FROM user_entries
        WHERE provider = :provider AND mediaKey = :mediaKey AND mediaType = :mediaType AND syncState != 'PENDING_DELETE'
        LIMIT 1
        """,
    )
    fun observeVisibleByKey(provider: TrackerProvider, mediaKey: String, mediaType: MediaType): Flow<UserEntryEntity?>

    @Query("SELECT * FROM user_entries WHERE provider = :provider AND mediaKey = :mediaKey AND mediaType = :mediaType LIMIT 1")
    suspend fun getByKeyIncludingPending(provider: TrackerProvider, mediaKey: String, mediaType: MediaType): UserEntryEntity?

    @Query("SELECT * FROM user_entries WHERE provider = :provider AND mediaType = :mediaType AND mediaKey IN (:mediaKeys)")
    suspend fun getByKeysIncludingPending(provider: TrackerProvider, mediaType: MediaType, mediaKeys: List<String>): List<UserEntryEntity>

    @Query("SELECT * FROM user_entries WHERE provider = :provider AND malId = :malId AND mediaType = :mediaType LIMIT 1")
    suspend fun getByIdIncludingPending(provider: TrackerProvider, malId: Int, mediaType: MediaType): UserEntryEntity?

    @Query("SELECT * FROM user_entries WHERE provider = :provider AND mediaType = :mediaType AND malId IN (:malIds)")
    suspend fun getByIdsIncludingPending(provider: TrackerProvider, mediaType: MediaType, malIds: List<Int>): List<UserEntryEntity>

    @Query("SELECT * FROM user_entries WHERE provider = :provider AND syncState != 'PENDING_DELETE' ORDER BY updatedAtEpochMs DESC")
    suspend fun getVisibleAllSnapshot(provider: TrackerProvider): List<UserEntryEntity>

    @Query("SELECT * FROM user_entries WHERE syncState != 'PENDING_DELETE' ORDER BY updatedAtEpochMs DESC")
    suspend fun getVisibleAllProvidersSnapshot(): List<UserEntryEntity>

    @Query(
        """
        SELECT * FROM user_entries
        WHERE provider = :provider AND mediaType = :mediaType AND syncState != 'PENDING_DELETE'
        ORDER BY updatedAtEpochMs DESC
        """,
    )
    suspend fun getVisibleByTypeSnapshot(provider: TrackerProvider, mediaType: MediaType): List<UserEntryEntity>

    @Query(
        """
        SELECT * FROM user_entries
        WHERE provider = :provider AND syncState IN ('PENDING_UPDATE', 'PENDING_DELETE')
        ORDER BY updatedAtEpochMs ASC
        """,
    )
    suspend fun getPendingSyncEntries(provider: TrackerProvider): List<UserEntryEntity>

    @Query("SELECT COUNT(*) FROM user_entries WHERE provider = :provider AND syncState IN ('PENDING_UPDATE', 'PENDING_DELETE')")
    fun observePendingSyncCount(provider: TrackerProvider): Flow<Int>

    @Query("SELECT COUNT(*) FROM user_entries WHERE provider = :provider AND syncState = 'SYNC_FAILED'")
    fun observeFailedSyncCount(provider: TrackerProvider): Flow<Int>

    @Query(
        """
        UPDATE user_entries
        SET syncState = CASE WHEN failedDelete = 1 THEN 'PENDING_DELETE' ELSE 'PENDING_UPDATE' END,
            failedDelete = 0,
            retryCount = 0,
            lastSyncError = NULL
        WHERE provider = :provider AND syncState = 'SYNC_FAILED'
        """,
    )
    suspend fun retryFailedByProvider(provider: TrackerProvider): Int

    @Query(
        """
        UPDATE user_entries
        SET syncState = 'PENDING_DELETE',
            updatedAtEpochMs = :updatedAtMs,
            mutationVersion = mutationVersion + 1,
            retryCount = 0,
            lastSyncError = NULL,
            failedDelete = 0
        WHERE provider = :provider AND mediaKey = :mediaKey AND mediaType = :mediaType
        """,
    )
    suspend fun markPendingDeleteByKey(provider: TrackerProvider, mediaKey: String, mediaType: MediaType, updatedAtMs: Long)

    @Query(
        """
        UPDATE user_entries
        SET retryCount = :retryCount,
            lastSyncError = :error,
            syncState = :syncState,
            failedDelete = :failedDelete
        WHERE provider = :provider AND mediaKey = :mediaKey AND mediaType = :mediaType AND mutationVersion = :mutationVersion
        """,
    )
    suspend fun recordSyncFailureByKey(
        provider: TrackerProvider,
        mediaKey: String,
        mediaType: MediaType,
        mutationVersion: Long,
        retryCount: Int,
        error: String?,
        syncState: SyncState,
        failedDelete: Boolean,
    )

    @Query("DELETE FROM user_entries WHERE provider = :provider AND mediaKey = :mediaKey AND mediaType = :mediaType")
    suspend fun hardDeleteByKey(provider: TrackerProvider, mediaKey: String, mediaType: MediaType)

    @Query(
        """
        DELETE FROM user_entries
        WHERE provider = :provider AND mediaType = :mediaType
          AND syncState = 'SYNCED' AND syncGenerationId != :generationId
        """,
    )
    suspend fun deleteSyncedNotInGeneration(provider: TrackerProvider, mediaType: MediaType, generationId: Long)

    @Query("SELECT COUNT(*) FROM user_entries WHERE provider = :provider AND mediaType = :mediaType AND syncState = 'SYNCED'")
    suspend fun countSyncedByType(provider: TrackerProvider, mediaType: MediaType): Int

    @Query("DELETE FROM user_entries WHERE provider = :provider AND mediaType = :mediaType AND syncState = 'SYNCED'")
    suspend fun deleteAllSyncedForType(provider: TrackerProvider, mediaType: MediaType)

    @Query("SELECT COUNT(*) FROM user_entries")
    suspend fun countAll(): Int

    @Query("DELETE FROM user_entries WHERE provider = :provider")
    suspend fun clearByProvider(provider: TrackerProvider)

    @Query("DELETE FROM user_entries")
    suspend fun clearAll()
}

@Dao
interface EnrichmentDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<EnrichmentEntity>)

    @Query("SELECT * FROM airing_enrichment")
    fun observeAll(): Flow<List<EnrichmentEntity>>

    @Query("SELECT * FROM airing_enrichment WHERE mediaKey = :mediaKey AND mediaType = :mediaType LIMIT 1")
    fun observeByKey(mediaKey: String, mediaType: MediaType): Flow<EnrichmentEntity?>

    @Query("SELECT * FROM airing_enrichment WHERE mediaKey = :mediaKey AND mediaType = :mediaType LIMIT 1")
    suspend fun getByKey(mediaKey: String, mediaType: MediaType): EnrichmentEntity?

    @Query("SELECT * FROM airing_enrichment WHERE mediaType = :mediaType AND mediaKey IN (:mediaKeys)")
    suspend fun getByKeys(mediaType: MediaType, mediaKeys: List<String>): List<EnrichmentEntity>

    @Query("SELECT * FROM airing_enrichment WHERE malId = :malId AND mediaType = :mediaType LIMIT 1")
    fun observeById(malId: Int, mediaType: MediaType): Flow<EnrichmentEntity?>

    @Query("SELECT * FROM airing_enrichment WHERE malId = :malId AND mediaType = :mediaType LIMIT 1")
    suspend fun getById(malId: Int, mediaType: MediaType): EnrichmentEntity?

    @Query("SELECT * FROM airing_enrichment WHERE mediaType = :mediaType AND malId IN (:malIds)")
    suspend fun getByIds(mediaType: MediaType, malIds: List<Int>): List<EnrichmentEntity>

    @Query(
        """
        SELECT m.malId FROM media_items m
        LEFT JOIN airing_enrichment e ON m.mediaKey = e.mediaKey AND m.mediaType = e.mediaType
        WHERE m.mediaType = :mediaType
          AND m.malId IS NOT NULL
          AND (e.fetchedAtEpochMs IS NULL OR e.fetchedAtEpochMs < :staleBeforeMs)
        LIMIT :limit
        """,
    )
    suspend fun getStaleMediaIds(mediaType: MediaType, staleBeforeMs: Long, limit: Int): List<Int>

    @Query(
        """
        SELECT m.malId FROM media_items m
        LEFT JOIN airing_enrichment e ON m.mediaKey = e.mediaKey AND m.mediaType = e.mediaType
        WHERE m.mediaType = 'ANIME'
          AND m.malId IS NOT NULL
          AND m.airingStatus = 'currently_airing'
          AND (e.fetchedAtEpochMs IS NULL OR e.fetchedAtEpochMs < :staleBeforeMs)
        LIMIT :limit
        """,
    )
    suspend fun getStaleReleasingAnimeIds(staleBeforeMs: Long, limit: Int): List<Int>

    @Query(
        """
        SELECT e.mediaKey FROM user_entries u
        INNER JOIN media_items m ON u.mediaKey = m.mediaKey AND u.mediaType = m.mediaType
        INNER JOIN airing_enrichment e ON u.mediaKey = e.mediaKey AND u.mediaType = e.mediaType
        WHERE u.provider = :provider
          AND u.mediaType = 'ANIME'
          AND u.status = 'CURRENT'
          AND u.syncState != 'PENDING_DELETE'
          AND m.airingStatus = 'currently_airing'
          AND e.nextAiringAtEpochSec BETWEEN :minEpochSec AND :maxEpochSec
        ORDER BY e.nextAiringAtEpochSec ASC
        LIMIT :limit
        """,
    )
    fun observeUpcomingAiringIds(provider: TrackerProvider, minEpochSec: Long, maxEpochSec: Long, limit: Int): Flow<List<String>>

    @Query("DELETE FROM airing_enrichment")
    suspend fun clearAll()
}

@Dao
interface RelationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<RelationEntity>)

    @Query("SELECT * FROM media_relations WHERE sourceMediaKey = :mediaKey AND sourceType = :mediaType")
    fun observeForMediaKey(mediaKey: String, mediaType: MediaType): Flow<List<RelationEntity>>

    @Query("SELECT * FROM media_relations WHERE sourceMediaKey = :mediaKey AND sourceType = :mediaType")
    suspend fun getForMediaKey(mediaKey: String, mediaType: MediaType): List<RelationEntity>

    @Query("DELETE FROM media_relations WHERE sourceMediaKey = :mediaKey AND sourceType = :mediaType")
    suspend fun deleteForMediaKey(mediaKey: String, mediaType: MediaType)

    @Query("SELECT * FROM media_relations WHERE sourceMalId = :malId AND sourceType = :mediaType")
    fun observeForMedia(malId: Int, mediaType: MediaType): Flow<List<RelationEntity>>

    @Query("SELECT * FROM media_relations WHERE sourceMalId = :malId AND sourceType = :mediaType")
    suspend fun getForMedia(malId: Int, mediaType: MediaType): List<RelationEntity>

    @Query("DELETE FROM media_relations WHERE sourceMalId = :malId AND sourceType = :mediaType")
    suspend fun deleteForMedia(malId: Int, mediaType: MediaType)
}

@Dao
interface MediaDetailDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(detail: MediaDetailEntity)

    @Query("SELECT * FROM media_details WHERE mediaKey = :mediaKey AND mediaType = :mediaType")
    suspend fun getByKey(mediaKey: String, mediaType: MediaType): MediaDetailEntity?

    @Query("DELETE FROM media_details WHERE mediaKey = :mediaKey AND mediaType = :mediaType")
    suspend fun deleteByKey(mediaKey: String, mediaType: MediaType)

    @Query("DELETE FROM media_details")
    suspend fun clearAll()
}

@Dao
interface HomeFeedCacheDao {
    @Query("SELECT * FROM home_feed_cache WHERE provider = :provider")
    suspend fun getByProvider(provider: String): List<HomeFeedCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: HomeFeedCacheEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<HomeFeedCacheEntity>)

    @Query("DELETE FROM home_feed_cache WHERE provider = :provider AND groupKey = :groupKey")
    suspend fun deleteByProviderAndGroup(provider: String, groupKey: String)

    @Query("DELETE FROM home_feed_cache WHERE provider = :provider")
    suspend fun clearByProvider(provider: String)

    @Query("DELETE FROM home_feed_cache")
    suspend fun clearAll()
}
