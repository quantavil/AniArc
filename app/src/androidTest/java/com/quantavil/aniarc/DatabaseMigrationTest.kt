package com.quantavil.aniarc

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.quantavil.aniarc.core.database.AppDatabase
import com.quantavil.aniarc.core.database.entity.HomeFeedCacheEntity
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {
    @get:Rule
    val migrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
    )

    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @After
    fun tearDown() {
        context.deleteDatabase(TEST_DB_NAME)
    }

    @Test
    fun migrate1To2_preservesExistingRowsAndInitializesNewColumns() {
        migrationTestHelper.createDatabase(TEST_DB_NAME, 1).apply {
            seedVersion1Data(this)
            close()
        }

        val db = migrationTestHelper.runMigrationsAndValidate(TEST_DB_NAME, 2, true, AppDatabase.MIGRATION_1_2)
        try {
            db.query("SELECT memberCount FROM media_items WHERE malId = 52991").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertTrue(cursor.isNull(0))
            }
            db.query(
                "SELECT mutationVersion, retryCount, lastSyncError, syncGenerationId FROM user_entries WHERE malId = 52991",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0L, cursor.getLong(0))
                assertEquals(0, cursor.getInt(1))
                assertNull(cursor.getString(2))
                assertEquals(0L, cursor.getLong(3))
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun migrate1To6_validatesFullChainAgainstSchemaAndPreservesData() {
        migrationTestHelper.createDatabase(TEST_DB_NAME, 1).apply {
            seedVersion1Data(this)
            close()
        }

        val db = migrationTestHelper.runMigrationsAndValidate(
            TEST_DB_NAME,
            6,
            true,
            AppDatabase.MIGRATION_1_2,
            AppDatabase.MIGRATION_2_3,
            AppDatabase.MIGRATION_3_4,
            AppDatabase.MIGRATION_4_5,
            AppDatabase.MIGRATION_5_6,
        )
        try {
            db.query("SELECT mediaKey, memberCount FROM media_items WHERE malId = 52991").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("mal:52991", cursor.getString(0))
                assertTrue(cursor.isNull(1))
            }
            db.query("SELECT mediaKey, provider, scoreRaw, failedDelete FROM user_entries WHERE malId = 52991").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("mal:52991", cursor.getString(0))
                assertEquals("MAL", cursor.getString(1))
                assertEquals(100.0, cursor.getDouble(2), 0.001)
                assertEquals(0, cursor.getInt(3))
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun migrate3To4_backfillsMediaKeysProviderScoreRawAndPreservesData() = runTest {
        migrationTestHelper.createDatabase(TEST_DB_NAME, 3).apply {
            seedVersion3Data(this)
            close()
        }

        val validatedDb = migrationTestHelper.runMigrationsAndValidate(
            TEST_DB_NAME,
            4,
            true,
            AppDatabase.MIGRATION_3_4,
        )
        try {
            assertMediaItemsMigrated(validatedDb)
            assertUserEntriesMigrated(validatedDb)
            assertAiringEnrichmentMigrated(validatedDb)
            assertMediaRelationsMigrated(validatedDb)
        } finally {
            validatedDb.close()
        }

        val migratedRoomDb = Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            TEST_DB_NAME,
        )
            .addMigrations(AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6)
            .allowMainThreadQueries()
            .build()

        try {
            // Verify Room DAOs read migrated rows cleanly.
            val animeItem = checkNotNull(migratedRoomDb.mediaDao().getByKey("mal:42", MediaType.ANIME))
            assertEquals(42, animeItem.malId)
            assertEquals("Test Anime", animeItem.titleRomaji)

            val entry42 = checkNotNull(
                migratedRoomDb.userEntryDao().getByKeyIncludingPending(TrackerProvider.MAL, "mal:42", MediaType.ANIME),
            )
            assertEquals(TrackerProvider.MAL, entry42.provider)
            assertEquals(80f, entry42.scoreRaw)
            assertNull(entry42.remoteEntryId)
            assertFalse(entry42.isRepeating)
            assertFalse(entry42.isPrivate)

            val entry99 = checkNotNull(
                migratedRoomDb.userEntryDao().getByKeyIncludingPending(TrackerProvider.MAL, "mal:99", MediaType.MANGA),
            )
            assertEquals(75f, entry99.scoreRaw)
        } finally {
            migratedRoomDb.close()
        }
    }

    @Test
    fun migrate5To6_createsHomeFeedCacheAndPreservesV5Data() = runTest {
        migrationTestHelper.createDatabase(TEST_DB_NAME, 5).apply {
            execSQL(
                """
                INSERT INTO media_items (
                    mediaKey, malId, anilistId, mediaType, titleRomaji, titleEnglish, titleNative,
                    posterUrl, format, airingStatus, totalUnits, totalVolumes, averageDurationMin,
                    meanScore, `rank`, popularity, memberCount, releaseYear, season,
                    studiosOrAuthorsJson, genresJson, synopsis, updatedAtEpochMs
                ) VALUES (
                    'mal:52991', 52991, 154587, 'ANIME', 'Sousou no Frieren', 'Frieren', NULL,
                    'https://example.com/frieren.jpg', 'tv', 'finished_airing', 28, NULL, 24,
                    9.3, 1, 100, 500000, 2023, 'fall',
                    'Madhouse', 'Adventure', 'Synopsis', 5000
                )
                """.trimIndent(),
            )
            close()
        }

        val validatedDb = migrationTestHelper.runMigrationsAndValidate(
            TEST_DB_NAME,
            6,
            true,
            AppDatabase.MIGRATION_5_6,
        )
        validatedDb.close()

        val migratedRoomDb = Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            TEST_DB_NAME,
        )
            .addMigrations(AppDatabase.MIGRATION_5_6)
            .allowMainThreadQueries()
            .build()

        try {
            val preserved = checkNotNull(migratedRoomDb.mediaDao().getByKey("mal:52991", MediaType.ANIME))
            assertEquals("Sousou no Frieren", preserved.titleRomaji)

            migratedRoomDb.homeFeedCacheDao().upsert(
                HomeFeedCacheEntity(
                    provider = "ANILIST",
                    groupKey = "SEASONAL",
                    orderedKeysJson = "[\"mal:52991|ANIME\"]",
                    payloadJson = null,
                    updatedAtEpochMs = 12_345L,
                ),
            )
            val rows = migratedRoomDb.homeFeedCacheDao().getByProvider("ANILIST")
            assertEquals(1, rows.size)
            assertEquals("SEASONAL", rows.single().groupKey)
            assertEquals("[\"mal:52991|ANIME\"]", rows.single().orderedKeysJson)
        } finally {
            migratedRoomDb.close()
        }
    }

    private fun seedVersion1Data(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            INSERT INTO media_items (
                malId, anilistId, mediaType, titleRomaji, titleEnglish, titleNative,
                posterUrl, format, airingStatus, totalUnits, totalVolumes, averageDurationMin,
                meanScore, rank, popularity, releaseYear, season, studiosOrAuthorsJson,
                genresJson, synopsis, updatedAtEpochMs
            ) VALUES (
                52991, NULL, 'ANIME', 'Sousou no Frieren', 'Frieren', NULL,
                NULL, 'tv', 'finished_airing', 28, NULL, 24,
                9.3, 1, 100, 2023, 'fall', '["Madhouse"]',
                '["Adventure"]', 'Test', 1000
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            INSERT INTO user_entries (
                malId, mediaType, status, progress, volumesProgress, score, scoreRaw,
                repeatCount, startDate, finishDate, notes, isFavorite, updatedAtEpochMs, syncState
            ) VALUES (
                52991, 'ANIME', 'CURRENT', 12, 0, 10, NULL,
                0, NULL, NULL, NULL, 0, 2000, 'SYNCED'
            )
            """.trimIndent(),
        )
    }

    private fun seedVersion3Data(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            INSERT INTO media_items (
                malId, anilistId, mediaType, titleRomaji, titleEnglish, titleNative,
                posterUrl, format, airingStatus, totalUnits, totalVolumes, averageDurationMin,
                meanScore, `rank`, popularity, memberCount, releaseYear, season,
                studiosOrAuthorsJson, genresJson, synopsis, updatedAtEpochMs
            ) VALUES
                (42, 10042, 'ANIME', 'Test Anime', 'Test Anime EN', 'テスト',
                 'https://example.com/42.jpg', 'TV', 'finished_airing', 12, NULL, 24,
                 8.4, 100, 200, 50000, 2025, 'winter',
                 'Studio A', 'Action', 'Synopsis 42', 1000),
                (0, NULL, 'MANGA', 'Zero ID Manga', NULL, NULL,
                 NULL, 'MANGA', 'publishing', NULL, 5, NULL,
                 7.2, NULL, NULL, NULL, 2024, NULL,
                 '', '', NULL, 2000)
            """.trimIndent(),
        )

        db.execSQL(
            """
            INSERT INTO user_entries (
                malId, mediaType, status, progress, volumesProgress, score, scoreRaw,
                repeatCount, startDate, finishDate, notes, isFavorite, updatedAtEpochMs,
                syncState, mutationVersion, retryCount, lastSyncError, syncGenerationId
            ) VALUES
                (42, 'ANIME', 'CURRENT', 6, 0, 8, NULL,
                 0, '2026-01-01', NULL, 'Great show', 1, 1500,
                 'SYNCED', 2, 0, NULL, 1),
                (99, 'MANGA', 'COMPLETED', 50, 5, 7, 75.0,
                 1, '2025-05-01', '2025-06-01', NULL, 0, 2500,
                 'SYNCED', 3, 0, NULL, 1)
            """.trimIndent(),
        )

        db.execSQL(
            """
            INSERT INTO airing_enrichment (
                malId, mediaType, anilistId, bannerUrl, hdCoverUrl, coverAccentHex,
                nextEpisodeNumber, nextAiringAtEpochSec, fetchedAtEpochMs
            ) VALUES (
                42, 'ANIME', 10042, 'https://example.com/banner.jpg', 'https://example.com/cover.jpg',
                16711680, 7, 1767225600, 3000
            )
            """.trimIndent(),
        )

        db.execSQL(
            """
            INSERT INTO media_relations (
                sourceMalId, sourceType, targetMalId, targetType, relationType,
                targetTitle, targetPosterUrl, meanScore
            ) VALUES (
                42, 'ANIME', 99, 'MANGA', 'Adaptation',
                'Source Manga', 'https://example.com/99.jpg', 8.1
            )
            """.trimIndent(),
        )
    }

    private fun assertMediaItemsMigrated(db: SupportSQLiteDatabase) {
        db.query("SELECT mediaKey, malId, mediaType FROM media_items ORDER BY updatedAtEpochMs ASC").use { cursor ->
            assertEquals(2, cursor.count)

            assertTrue(cursor.moveToFirst())
            assertEquals("mal:42", cursor.getString(0))
            assertFalse(cursor.isNull(1))
            assertEquals(42, cursor.getInt(1))
            assertEquals("ANIME", cursor.getString(2))

            assertTrue(cursor.moveToNext())
            assertEquals("mal:0", cursor.getString(0))
            assertTrue("malId <= 0 should become NULL after migration", cursor.isNull(1))
            assertEquals("MANGA", cursor.getString(2))
        }

        assertIndexExists(db, "media_items", "index_media_items_malId_mediaType")
        assertIndexExists(db, "media_items", "index_media_items_anilistId_mediaType")
        assertIndexExists(db, "media_items", "index_media_items_mediaType_airingStatus")
    }

    private fun assertUserEntriesMigrated(db: SupportSQLiteDatabase) {
        db.query(
            """
            SELECT mediaKey, provider, remoteEntryId, isRepeating, isPrivate, score, scoreRaw
            FROM user_entries
            ORDER BY updatedAtEpochMs ASC
            """.trimIndent(),
        ).use { cursor ->
            assertEquals(2, cursor.count)

            assertTrue(cursor.moveToFirst())
            assertEquals("mal:42", cursor.getString(0))
            assertEquals("MAL", cursor.getString(1))
            assertTrue(cursor.isNull(2))
            assertEquals(0, cursor.getInt(3))
            assertEquals(0, cursor.getInt(4))
            assertEquals(8, cursor.getInt(5))
            assertEquals(80.0, cursor.getDouble(6), 0.001)

            assertTrue(cursor.moveToNext())
            assertEquals("mal:99", cursor.getString(0))
            assertEquals("MAL", cursor.getString(1))
            assertTrue(cursor.isNull(2))
            assertEquals(0, cursor.getInt(3))
            assertEquals(0, cursor.getInt(4))
            assertEquals(7, cursor.getInt(5))
            assertEquals(75.0, cursor.getDouble(6), 0.001)
        }

        assertIndexExists(db, "user_entries", "index_user_entries_provider_mediaType_status_updatedAtEpochMs")
        assertIndexExists(db, "user_entries", "index_user_entries_provider_syncState")
        assertIndexExists(db, "user_entries", "index_user_entries_malId_mediaType")
    }

    private fun assertAiringEnrichmentMigrated(db: SupportSQLiteDatabase) {
        db.query("SELECT mediaKey, malId, mediaType FROM airing_enrichment").use { cursor ->
            assertEquals(1, cursor.count)
            assertTrue(cursor.moveToFirst())
            assertEquals("mal:42", cursor.getString(0))
            assertEquals(42, cursor.getInt(1))
            assertEquals("ANIME", cursor.getString(2))
        }

        assertIndexExists(db, "airing_enrichment", "index_airing_enrichment_malId_mediaType")
    }

    private fun assertMediaRelationsMigrated(db: SupportSQLiteDatabase) {
        db.query("SELECT sourceMediaKey, sourceMalId, targetMediaKey, targetMalId FROM media_relations").use { cursor ->
            assertEquals(1, cursor.count)
            assertTrue(cursor.moveToFirst())
            assertEquals("mal:42", cursor.getString(0))
            assertEquals(42, cursor.getInt(1))
            assertEquals("mal:99", cursor.getString(2))
            assertEquals(99, cursor.getInt(3))
        }

        assertIndexExists(db, "media_relations", "index_media_relations_sourceMalId_sourceType")
    }

    private fun assertIndexExists(db: SupportSQLiteDatabase, tableName: String, expectedIndexName: String) {
        val found = mutableSetOf<String>()
        db.query("PRAGMA index_list(`$tableName`)").use { cursor ->
            val nameIdx = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) {
                found.add(cursor.getString(nameIdx))
            }
        }
        assertTrue(
            "Expected index $expectedIndexName on $tableName, found: $found",
            expectedIndexName in found,
        )
    }

    companion object {
        private const val TEST_DB_NAME = "aniarc-migration-test.db"
    }
}
