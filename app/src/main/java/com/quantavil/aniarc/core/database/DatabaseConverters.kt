package com.quantavil.aniarc.core.database

import androidx.room.TypeConverter
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.TrackerProvider

class DatabaseConverters {
    @TypeConverter
    fun fromMediaType(value: MediaType): String = value.name

    @TypeConverter
    fun toMediaType(value: String): MediaType = MediaType.valueOf(value)

    @TypeConverter
    fun fromListStatus(value: ListStatus): String = value.name

    @TypeConverter
    fun toListStatus(value: String): ListStatus = ListStatus.valueOf(value)

    @TypeConverter
    fun fromSyncState(value: SyncState): String = value.name

    @TypeConverter
    fun toSyncState(value: String): SyncState = SyncState.valueOf(value)

    @TypeConverter
    fun fromTrackerProvider(value: TrackerProvider): String = value.name

    @TypeConverter
    fun toTrackerProvider(value: String): TrackerProvider = runCatching { TrackerProvider.valueOf(value) }.getOrDefault(TrackerProvider.MAL)
}
