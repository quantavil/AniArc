package com.quantavil.aniarc.feature.settings

import android.content.Context
import android.net.Uri
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.BackupPayload
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.ThemeMode
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
internal data class BackupPreferencesDto(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dynamicColor: Boolean = true,
    val oledBlack: Boolean = false,
    val perTitleAccent: Boolean = true,
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
    val autoStartDate: Boolean = true,
    val autoComplete: Boolean = true,
    val airingNotifications: Boolean = true,
    val libraryGridMode: Boolean = true,
) {
    fun toDomain(base: AppPreferences = AppPreferences()): AppPreferences = base.copy(
        themeMode = themeMode,
        dynamicColor = dynamicColor,
        oledBlack = oledBlack,
        perTitleAccent = perTitleAccent,
        titleLanguage = titleLanguage,
        autoStartDate = autoStartDate,
        autoComplete = autoComplete,
        airingNotifications = airingNotifications,
        libraryGridMode = libraryGridMode,
    )

    companion object {
        fun fromDomain(preferences: AppPreferences): BackupPreferencesDto = BackupPreferencesDto(
            themeMode = preferences.themeMode,
            dynamicColor = preferences.dynamicColor,
            oledBlack = preferences.oledBlack,
            perTitleAccent = preferences.perTitleAccent,
            titleLanguage = preferences.titleLanguage,
            autoStartDate = preferences.autoStartDate,
            autoComplete = preferences.autoComplete,
            airingNotifications = preferences.airingNotifications,
            libraryGridMode = preferences.libraryGridMode,
        )
    }
}

@Serializable
internal data class BackupEntryDto(
    val malId: Int,
    val mediaType: MediaType,
    val status: ListStatus,
    val progress: Int = 0,
    val volumesProgress: Int = 0,
    val score: Int = 0,
    val scoreRaw: Float? = null,
    val repeatCount: Int = 0,
    val startDate: String? = null,
    val finishDate: String? = null,
    val notes: String? = null,
    val isFavorite: Boolean = false,
    val updatedAtEpochMs: Long = 0L,
    val syncState: SyncState = SyncState.PENDING_UPDATE,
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
        fun fromDomain(entry: UserEntry): BackupEntryDto = BackupEntryDto(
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

@Serializable
internal data class BackupDto(
    val version: Int = CURRENT_VERSION,
    val exportedAtEpochMs: Long,
    val preferences: BackupPreferencesDto? = null,
    val entries: List<BackupEntryDto> = emptyList(),
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
) {
    private val prettyJson = Json(from = json) {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportToUri(
        uri: Uri,
        preferences: AppPreferences,
        entries: List<UserEntry>,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val dto = BackupDto(
                version = BackupDto.CURRENT_VERSION,
                exportedAtEpochMs = System.currentTimeMillis(),
                preferences = BackupPreferencesDto.fromDomain(preferences),
                entries = entries.map(BackupEntryDto::fromDomain),
            )
            val serialized = prettyJson.encodeToString(BackupDto.serializer(), dto)
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: throw IOException("Unable to open destination file for writing")
            stream.use { output ->
                output.write(serialized.toByteArray(Charsets.UTF_8))
                output.flush()
            }
            entries.size
        }
    }

    suspend fun importFromUri(uri: Uri): Result<BackupPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw IOException("Unable to open backup file for reading")
            val raw = stream.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            }
            if (raw.isBlank()) {
                throw IOException("Backup file is empty")
            }
            val dto = prettyJson.decodeFromString(BackupDto.serializer(), raw)
            if (dto.version < 1) {
                throw IOException("Unsupported backup version: ${dto.version}")
            }
            BackupPayload(
                version = dto.version,
                exportedAtEpochMs = dto.exportedAtEpochMs,
                preferences = dto.preferences?.toDomain(),
                entries = dto.entries.map(BackupEntryDto::toDomain),
            )
        }
    }
}
