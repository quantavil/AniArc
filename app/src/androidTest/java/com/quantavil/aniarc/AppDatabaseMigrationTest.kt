package com.quantavil.aniarc

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.quantavil.aniarc.core.database.AppDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
    )

    @Test
    fun migrate1To2_preservesExistingRowsAndInitializesNewColumns() {
        helper.createDatabase(TEST_DB, 1).apply {
            execSQL(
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
            execSQL(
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
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB, 2, true, AppDatabase.MIGRATION_1_2)
        db.query("SELECT memberCount FROM media_items WHERE malId = 52991").use { cursor ->
            assertEquals(true, cursor.moveToFirst())
            assertEquals(true, cursor.isNull(0))
        }
        db.query(
            "SELECT mutationVersion, retryCount, lastSyncError, syncGenerationId FROM user_entries WHERE malId = 52991",
        ).use { cursor ->
            assertEquals(true, cursor.moveToFirst())
            assertEquals(0L, cursor.getLong(0))
            assertEquals(0, cursor.getInt(1))
            assertNull(cursor.getString(2))
            assertEquals(0L, cursor.getLong(3))
        }
    }

    private companion object {
        const val TEST_DB = "migration-test"
    }
}
