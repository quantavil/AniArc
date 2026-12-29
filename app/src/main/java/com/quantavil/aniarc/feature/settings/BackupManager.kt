package com.quantavil.aniarc.feature.settings

import android.content.Context
import android.net.Uri
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.BackupPayload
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
internal data class BackupDto(
    val version: Int = CURRENT_VERSION,
    val exportedAtEpochMs: Long,
    val preferences: BackupPreferencesDto? = null,
    val entries: List<UserEntry> = emptyList(),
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
                entries = entries,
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
                entries = dto.entries,
            )
        }
    }
}
