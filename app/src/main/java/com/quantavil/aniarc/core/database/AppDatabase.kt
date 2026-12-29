package com.quantavil.aniarc.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.quantavil.aniarc.core.database.dao.EnrichmentDao
import com.quantavil.aniarc.core.database.dao.MediaDao
import com.quantavil.aniarc.core.database.dao.RelationDao
import com.quantavil.aniarc.core.database.dao.UserEntryDao
import com.quantavil.aniarc.core.database.entity.EnrichmentEntity
import com.quantavil.aniarc.core.database.entity.MediaEntity
import com.quantavil.aniarc.core.database.entity.RelationEntity
import com.quantavil.aniarc.core.database.entity.UserEntryEntity

@Database(
    entities = [
        MediaEntity::class,
        UserEntryEntity::class,
        EnrichmentEntity::class,
        RelationEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
@TypeConverters(DatabaseConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
    abstract fun userEntryDao(): UserEntryDao
    abstract fun enrichmentDao(): EnrichmentDao
    abstract fun relationDao(): RelationDao
}
