package com.quantavil.aniarc.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.quantavil.aniarc.core.database.dao.EnrichmentDao
import com.quantavil.aniarc.core.database.dao.HomeFeedCacheDao
import com.quantavil.aniarc.core.database.dao.MediaDao
import com.quantavil.aniarc.core.database.dao.MediaDetailDao
import com.quantavil.aniarc.core.database.dao.RelationDao
import com.quantavil.aniarc.core.database.dao.UserEntryDao
import com.quantavil.aniarc.core.database.entity.EnrichmentEntity
import com.quantavil.aniarc.core.database.entity.HomeFeedCacheEntity
import com.quantavil.aniarc.core.database.entity.MediaDetailEntity
import com.quantavil.aniarc.core.database.entity.MediaEntity
import com.quantavil.aniarc.core.database.entity.RelationEntity
import com.quantavil.aniarc.core.database.entity.UserEntryEntity

@Database(
    entities = [
        MediaEntity::class,
        UserEntryEntity::class,
        EnrichmentEntity::class,
        RelationEntity::class,
        MediaDetailEntity::class,
        HomeFeedCacheEntity::class,
    ],
    version = 6,
    exportSchema = true,
)
@TypeConverters(DatabaseConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
    abstract fun mediaDetailDao(): MediaDetailDao
    abstract fun userEntryDao(): UserEntryDao
    abstract fun enrichmentDao(): EnrichmentDao
    abstract fun relationDao(): RelationDao
    abstract fun homeFeedCacheDao(): HomeFeedCacheDao

    companion object {
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE media_items ADD COLUMN memberCount INTEGER")
                db.execSQL("ALTER TABLE user_entries ADD COLUMN mutationVersion INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_entries ADD COLUMN retryCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_entries ADD COLUMN lastSyncError TEXT")
                db.execSQL("ALTER TABLE user_entries ADD COLUMN syncGenerationId INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE media_relations ADD COLUMN meanScore REAL")
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_entries ADD COLUMN failedDelete INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `media_details` (
                        `mediaKey` TEXT NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `studiosIdsCsv` TEXT NOT NULL,
                        `studiosNamesCsv` TEXT NOT NULL,
                        `broadcastInfo` TEXT,
                        `sourceMaterial` TEXT,
                        `serialization` TEXT,
                        `startDate` TEXT,
                        `endDate` TEXT,
                        `numScoringUsers` INTEGER,
                        `ageRating` TEXT,
                        `background` TEXT,
                        `picturesCsv` TEXT NOT NULL,
                        `recommendationKeysCsv` TEXT NOT NULL,
                        `scoreWatching` INTEGER,
                        `scoreCompleted` INTEGER,
                        `scoreOnHold` INTEGER,
                        `scoreDropped` INTEGER,
                        `scorePlanToWatch` INTEGER,
                        `scoreTotal` INTEGER,
                        `scoreBucketsCsv` TEXT,
                        `cachedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`mediaKey`, `mediaType`)
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `home_feed_cache` (
                        `provider` TEXT NOT NULL,
                        `groupKey` TEXT NOT NULL,
                        `orderedKeysJson` TEXT NOT NULL,
                        `payloadJson` TEXT,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`provider`, `groupKey`)
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                migrateMediaItems(db)
                migrateUserEntries(db)
                migrateAiringEnrichment(db)
                migrateMediaRelations(db)
            }

            private fun migrateMediaItems(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `media_items_new` (
                        `mediaKey` TEXT NOT NULL,
                        `malId` INTEGER,
                        `anilistId` INTEGER,
                        `mediaType` TEXT NOT NULL,
                        `titleRomaji` TEXT NOT NULL,
                        `titleEnglish` TEXT,
                        `titleNative` TEXT,
                        `posterUrl` TEXT,
                        `format` TEXT NOT NULL,
                        `airingStatus` TEXT NOT NULL,
                        `totalUnits` INTEGER,
                        `totalVolumes` INTEGER,
                        `averageDurationMin` INTEGER,
                        `meanScore` REAL,
                        `rank` INTEGER,
                        `popularity` INTEGER,
                        `memberCount` INTEGER,
                        `releaseYear` INTEGER,
                        `season` TEXT,
                        `studiosOrAuthorsJson` TEXT NOT NULL,
                        `genresJson` TEXT NOT NULL,
                        `synopsis` TEXT,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`mediaKey`, `mediaType`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO `media_items_new` (
                        `mediaKey`, `malId`, `anilistId`, `mediaType`, `titleRomaji`, `titleEnglish`,
                        `titleNative`, `posterUrl`, `format`, `airingStatus`, `totalUnits`,
                        `totalVolumes`, `averageDurationMin`, `meanScore`, `rank`, `popularity`,
                        `memberCount`, `releaseYear`, `season`, `studiosOrAuthorsJson`,
                        `genresJson`, `synopsis`, `updatedAtEpochMs`
                    )
                    SELECT
                        'mal:' || `malId`,
                        CASE WHEN `malId` > 0 THEN `malId` ELSE NULL END,
                        `anilistId`, `mediaType`, `titleRomaji`, `titleEnglish`,
                        `titleNative`, `posterUrl`, `format`, `airingStatus`, `totalUnits`,
                        `totalVolumes`, `averageDurationMin`, `meanScore`, `rank`, `popularity`,
                        `memberCount`, `releaseYear`, `season`, `studiosOrAuthorsJson`,
                        `genresJson`, `synopsis`, `updatedAtEpochMs`
                    FROM `media_items`
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE `media_items`")
                db.execSQL("ALTER TABLE `media_items_new` RENAME TO `media_items`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_media_items_mediaType_meanScore` ON `media_items` (`mediaType`, `meanScore`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_media_items_mediaType_releaseYear` ON `media_items` (`mediaType`, `releaseYear`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_media_items_mediaType_airingStatus` ON `media_items` (`mediaType`, `airingStatus`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_media_items_malId_mediaType` ON `media_items` (`malId`, `mediaType`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_media_items_anilistId_mediaType` ON `media_items` (`anilistId`, `mediaType`)",
                )
            }

            private fun migrateUserEntries(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_entries_new` (
                        `mediaKey` TEXT NOT NULL,
                        `malId` INTEGER,
                        `mediaType` TEXT NOT NULL,
                        `provider` TEXT NOT NULL,
                        `remoteEntryId` TEXT,
                        `status` TEXT NOT NULL,
                        `progress` INTEGER NOT NULL,
                        `volumesProgress` INTEGER NOT NULL,
                        `score` INTEGER NOT NULL,
                        `scoreRaw` REAL,
                        `repeatCount` INTEGER NOT NULL,
                        `isRepeating` INTEGER NOT NULL,
                        `isPrivate` INTEGER NOT NULL,
                        `startDate` TEXT,
                        `finishDate` TEXT,
                        `notes` TEXT,
                        `isFavorite` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        `syncState` TEXT NOT NULL,
                        `mutationVersion` INTEGER NOT NULL,
                        `retryCount` INTEGER NOT NULL,
                        `lastSyncError` TEXT,
                        `syncGenerationId` INTEGER NOT NULL,
                        PRIMARY KEY(`mediaKey`, `mediaType`, `provider`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO `user_entries_new` (
                        `mediaKey`, `malId`, `mediaType`, `provider`, `remoteEntryId`, `status`,
                        `progress`, `volumesProgress`, `score`, `scoreRaw`, `repeatCount`,
                        `isRepeating`, `isPrivate`, `startDate`, `finishDate`, `notes`,
                        `isFavorite`, `updatedAtEpochMs`, `syncState`, `mutationVersion`,
                        `retryCount`, `lastSyncError`, `syncGenerationId`
                    )
                    SELECT
                        'mal:' || `malId`,
                        CASE WHEN `malId` > 0 THEN `malId` ELSE NULL END,
                        `mediaType`,
                        'MAL',
                        NULL,
                        `status`,
                        `progress`,
                        `volumesProgress`,
                        `score`,
                        CASE WHEN `scoreRaw` IS NULL AND `score` > 0 THEN `score` * 10.0 ELSE `scoreRaw` END,
                        `repeatCount`,
                        0,
                        0,
                        `startDate`,
                        `finishDate`,
                        `notes`,
                        `isFavorite`,
                        `updatedAtEpochMs`,
                        `syncState`,
                        `mutationVersion`,
                        `retryCount`,
                        `lastSyncError`,
                        `syncGenerationId`
                    FROM `user_entries`
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE `user_entries`")
                db.execSQL("ALTER TABLE `user_entries_new` RENAME TO `user_entries`")
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_user_entries_provider_mediaType_status_updatedAtEpochMs`
                    ON `user_entries` (`provider`, `mediaType`, `status`, `updatedAtEpochMs`)
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_user_entries_provider_syncState` ON `user_entries` (`provider`, `syncState`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_user_entries_malId_mediaType` ON `user_entries` (`malId`, `mediaType`)",
                )
            }

            private fun migrateAiringEnrichment(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `airing_enrichment_new` (
                        `mediaKey` TEXT NOT NULL,
                        `malId` INTEGER,
                        `mediaType` TEXT NOT NULL,
                        `anilistId` INTEGER,
                        `bannerUrl` TEXT,
                        `hdCoverUrl` TEXT,
                        `coverAccentHex` INTEGER,
                        `nextEpisodeNumber` INTEGER,
                        `nextAiringAtEpochSec` INTEGER,
                        `fetchedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`mediaKey`, `mediaType`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO `airing_enrichment_new` (
                        `mediaKey`, `malId`, `mediaType`, `anilistId`, `bannerUrl`, `hdCoverUrl`,
                        `coverAccentHex`, `nextEpisodeNumber`, `nextAiringAtEpochSec`, `fetchedAtEpochMs`
                    )
                    SELECT
                        'mal:' || `malId`,
                        CASE WHEN `malId` > 0 THEN `malId` ELSE NULL END,
                        `mediaType`, `anilistId`, `bannerUrl`, `hdCoverUrl`,
                        `coverAccentHex`, `nextEpisodeNumber`, `nextAiringAtEpochSec`, `fetchedAtEpochMs`
                    FROM `airing_enrichment`
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE `airing_enrichment`")
                db.execSQL("ALTER TABLE `airing_enrichment_new` RENAME TO `airing_enrichment`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_airing_enrichment_malId_mediaType` ON `airing_enrichment` (`malId`, `mediaType`)",
                )
            }

            private fun migrateMediaRelations(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `media_relations_new` (
                        `sourceMediaKey` TEXT NOT NULL,
                        `sourceMalId` INTEGER,
                        `sourceType` TEXT NOT NULL,
                        `targetMediaKey` TEXT NOT NULL,
                        `targetMalId` INTEGER,
                        `targetType` TEXT NOT NULL,
                        `relationType` TEXT NOT NULL,
                        `targetTitle` TEXT NOT NULL,
                        `targetPosterUrl` TEXT,
                        `meanScore` REAL,
                        PRIMARY KEY(`sourceMediaKey`, `sourceType`, `targetMediaKey`, `targetType`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO `media_relations_new` (
                        `sourceMediaKey`, `sourceMalId`, `sourceType`, `targetMediaKey`, `targetMalId`,
                        `targetType`, `relationType`, `targetTitle`, `targetPosterUrl`, `meanScore`
                    )
                    SELECT
                        'mal:' || `sourceMalId`,
                        CASE WHEN `sourceMalId` > 0 THEN `sourceMalId` ELSE NULL END,
                        `sourceType`,
                        'mal:' || `targetMalId`,
                        CASE WHEN `targetMalId` > 0 THEN `targetMalId` ELSE NULL END,
                        `targetType`, `relationType`, `targetTitle`, `targetPosterUrl`, `meanScore`
                    FROM `media_relations`
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE `media_relations`")
                db.execSQL("ALTER TABLE `media_relations_new` RENAME TO `media_relations`")
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_media_relations_sourceMalId_sourceType`
                    ON `media_relations` (`sourceMalId`, `sourceType`)
                    """.trimIndent(),
                )
            }
        }
    }
}
