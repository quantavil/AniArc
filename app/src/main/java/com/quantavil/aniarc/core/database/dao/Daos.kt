package com.quantavil.aniarc.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.quantavil.aniarc.core.database.entity.EnrichmentEntity
import com.quantavil.aniarc.core.database.entity.MediaEntity
import com.quantavil.aniarc.core.database.entity.RelationEntity
import com.quantavil.aniarc.core.database.entity.UserEntryEntity
import com.quantavil.aniarc.core.domain.model.MediaType
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<MediaEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MediaEntity)

    @Query("SELECT * FROM media_items WHERE malId = :malId AND mediaType = :mediaType LIMIT 1")
    fun observeById(malId: Int, mediaType: MediaType): Flow<MediaEntity?>

    @Query("SELECT * FROM media_items WHERE malId = :malId AND mediaType = :mediaType LIMIT 1")
    suspend fun getById(malId: Int, mediaType: MediaType): MediaEntity?

    @Query("SELECT * FROM media_items WHERE mediaType = :mediaType ORDER BY meanScore DESC")
    fun observeByType(mediaType: MediaType): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media_items")
    fun observeAll(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media_items")
    suspend fun getAllSnapshot(): List<MediaEntity>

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
    @Query("SELECT * FROM user_entries WHERE syncState != 'PENDING_DELETE' ORDER BY updatedAtEpochMs DESC")
    fun observeVisibleAll(): Flow<List<UserEntryEntity>>

    @Query("SELECT * FROM user_entries WHERE mediaType = :mediaType AND syncState != 'PENDING_DELETE' ORDER BY updatedAtEpochMs DESC")
    fun observeVisibleByType(mediaType: MediaType): Flow<List<UserEntryEntity>>

    @Query("SELECT * FROM user_entries WHERE mediaType = :mediaType AND status = 'CURRENT' AND syncState != 'PENDING_DELETE' ORDER BY updatedAtEpochMs DESC LIMIT :limit")
    fun observeCurrentByType(mediaType: MediaType, limit: Int): Flow<List<UserEntryEntity>>

    @Query("SELECT * FROM user_entries WHERE status = 'CURRENT' AND syncState != 'PENDING_DELETE' ORDER BY updatedAtEpochMs DESC LIMIT :limit")
    fun observeCurrentAll(limit: Int): Flow<List<UserEntryEntity>>

    @Query("SELECT * FROM user_entries WHERE malId = :malId AND mediaType = :mediaType AND syncState != 'PENDING_DELETE' LIMIT 1")
    fun observeVisibleById(malId: Int, mediaType: MediaType): Flow<UserEntryEntity?>

    @Query("SELECT * FROM user_entries WHERE malId = :malId AND mediaType = :mediaType LIMIT 1")
    suspend fun getByIdIncludingPending(malId: Int, mediaType: MediaType): UserEntryEntity?

    @Query("SELECT * FROM user_entries WHERE syncState != 'PENDING_DELETE' ORDER BY updatedAtEpochMs DESC")
    suspend fun getVisibleAllSnapshot(): List<UserEntryEntity>

    @Query("SELECT * FROM user_entries WHERE mediaType = :mediaType AND syncState != 'PENDING_DELETE' ORDER BY updatedAtEpochMs DESC")
    suspend fun getVisibleByTypeSnapshot(mediaType: MediaType): List<UserEntryEntity>

    @Query("SELECT * FROM user_entries WHERE syncState != 'SYNCED' ORDER BY updatedAtEpochMs ASC")
    suspend fun getPendingSyncEntries(): List<UserEntryEntity>

    @Query("SELECT COUNT(*) FROM user_entries WHERE syncState != 'SYNCED'")
    fun observePendingSyncCount(): Flow<Int>

    @Query("UPDATE user_entries SET syncState = 'PENDING_DELETE', updatedAtEpochMs = :updatedAtMs WHERE malId = :malId AND mediaType = :mediaType")
    suspend fun markPendingDelete(malId: Int, mediaType: MediaType, updatedAtMs: Long)

    @Query("DELETE FROM user_entries WHERE malId = :malId AND mediaType = :mediaType")
    suspend fun hardDelete(malId: Int, mediaType: MediaType)

    @Query("DELETE FROM user_entries WHERE mediaType = :mediaType AND syncState = 'SYNCED' AND malId NOT IN (:remoteMalIds)")
    suspend fun deleteSyncedNotIn(mediaType: MediaType, remoteMalIds: List<Int>)

    @Query("DELETE FROM user_entries WHERE mediaType = :mediaType AND syncState = 'SYNCED'")
    suspend fun deleteAllSyncedForType(mediaType: MediaType)

    @Query("SELECT COUNT(*) FROM user_entries")
    suspend fun countAll(): Int

    @Query("DELETE FROM user_entries")
    suspend fun clearAll()
}

@Dao
interface EnrichmentDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<EnrichmentEntity>)

    @Query("SELECT * FROM airing_enrichment")
    fun observeAll(): Flow<List<EnrichmentEntity>>

    @Query("SELECT * FROM airing_enrichment")
    suspend fun getAllSnapshot(): List<EnrichmentEntity>

    @Query("SELECT * FROM airing_enrichment WHERE malId = :malId AND mediaType = :mediaType LIMIT 1")
    fun observeById(malId: Int, mediaType: MediaType): Flow<EnrichmentEntity?>

    @Query("SELECT * FROM airing_enrichment WHERE malId = :malId AND mediaType = :mediaType LIMIT 1")
    suspend fun getById(malId: Int, mediaType: MediaType): EnrichmentEntity?

    @Query(
        """
        SELECT m.malId FROM media_items m
        LEFT JOIN airing_enrichment e ON m.malId = e.malId AND m.mediaType = e.mediaType
        WHERE m.mediaType = :mediaType
          AND (e.fetchedAtEpochMs IS NULL OR e.fetchedAtEpochMs < :staleBeforeMs)
        LIMIT :limit
        """,
    )
    suspend fun getStaleMediaIds(mediaType: MediaType, staleBeforeMs: Long, limit: Int): List<Int>

    @Query(
        """
        SELECT m.malId FROM media_items m
        LEFT JOIN airing_enrichment e ON m.malId = e.malId AND m.mediaType = e.mediaType
        WHERE m.mediaType = 'ANIME'
          AND m.airingStatus = 'currently_airing'
          AND (e.fetchedAtEpochMs IS NULL OR e.fetchedAtEpochMs < :staleBeforeMs)
        LIMIT :limit
        """,
    )
    suspend fun getStaleReleasingAnimeIds(staleBeforeMs: Long, limit: Int): List<Int>

    @Query(
        """
        SELECT e.malId FROM user_entries u
        INNER JOIN media_items m ON u.malId = m.malId AND u.mediaType = m.mediaType
        INNER JOIN airing_enrichment e ON u.malId = e.malId AND u.mediaType = e.mediaType
        WHERE u.mediaType = 'ANIME'
          AND u.status = 'CURRENT'
          AND u.syncState != 'PENDING_DELETE'
          AND m.airingStatus = 'currently_airing'
          AND e.nextAiringAtEpochSec BETWEEN :minEpochSec AND :maxEpochSec
        ORDER BY e.nextAiringAtEpochSec ASC
        LIMIT :limit
        """,
    )
    fun observeUpcomingAiringIds(minEpochSec: Long, maxEpochSec: Long, limit: Int): Flow<List<Int>>

    @Query("DELETE FROM airing_enrichment")
    suspend fun clearAll()
}

@Dao
interface RelationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<RelationEntity>)

    @Query("SELECT * FROM media_relations WHERE sourceMalId = :malId AND sourceType = :mediaType")
    fun observeForMedia(malId: Int, mediaType: MediaType): Flow<List<RelationEntity>>

    @Query("SELECT * FROM media_relations WHERE sourceMalId = :malId AND sourceType = :mediaType")
    suspend fun getForMedia(malId: Int, mediaType: MediaType): List<RelationEntity>
}
