package com.quantavil.aniarc.feature.settings

import android.content.Context
import android.net.Uri
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.BackupPayload
import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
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
    val showDubBadge: Boolean = true,
    val dubLanguage: DubLanguage = DubLanguage.ENGLISH,
    val dubConfidence: DubConfidence = DubConfidence.NORMAL,
    val autoStartDate: Boolean = true,
    val autoComplete: Boolean = true,
    val airingNotifications: Boolean = true,
    val lastLibraryMediaType: MediaType = MediaType.ANIME,
    val libraryGridMode: Boolean = true,
    val disabledHomeSections: Set<String> = AppPreferences.DEFAULT_DISABLED_HOME_SECTIONS,
    val homeSectionOrder: List<String> = emptyList(),
    val recentSearches: List<String> = emptyList(),
) {
    fun toDomain(base: AppPreferences): AppPreferences = base.copy(
        themeMode = themeMode,
        dynamicColor = dynamicColor,
        oledBlack = oledBlack,
        perTitleAccent = perTitleAccent,
        titleLanguage = titleLanguage,
        showDubBadge = showDubBadge,
        dubLanguage = dubLanguage,
        dubConfidence = dubConfidence,
        autoStartDate = autoStartDate,
        autoComplete = autoComplete,
        airingNotifications = airingNotifications,
        lastLibraryMediaType = lastLibraryMediaType,
        libraryGridMode = libraryGridMode,
        disabledHomeSections = disabledHomeSections,
        homeSectionOrder = homeSectionOrder,
        recentSearches = recentSearches.take(8),
    )

    companion object {
        fun fromDomain(preferences: AppPreferences): BackupPreferencesDto = BackupPreferencesDto(
            themeMode = preferences.themeMode,
            dynamicColor = preferences.dynamicColor,
            oledBlack = preferences.oledBlack,
            perTitleAccent = preferences.perTitleAccent,
            titleLanguage = preferences.titleLanguage,
            showDubBadge = preferences.showDubBadge,
            dubLanguage = preferences.dubLanguage,
            dubConfidence = preferences.dubConfidence,
            autoStartDate = preferences.autoStartDate,
            autoComplete = preferences.autoComplete,
            airingNotifications = preferences.airingNotifications,
            lastLibraryMediaType = preferences.lastLibraryMediaType,
            libraryGridMode = preferences.libraryGridMode,
            disabledHomeSections = preferences.disabledHomeSections,
            homeSectionOrder = preferences.homeSectionOrder,
            recentSearches = preferences.recentSearches.take(8),
        )
    }
}

@Serializable
internal data class BackupMediaDto(
    val malId: Int,
    val anilistId: Int? = null,
    val mediaType: MediaType,
    val titleRomaji: String,
    val titleEnglish: String? = null,
    val titleNative: String? = null,
    val posterUrl: String? = null,
    val format: String = "",
    val airingStatus: String = "",
    val totalUnits: Int? = null,
    val totalVolumes: Int? = null,
    val averageDurationMin: Int? = null,
    val meanScore: Float? = null,
    val rank: Int? = null,
    val popularity: Int? = null,
    val releaseYear: Int? = null,
    val season: String? = null,
    val studiosOrAuthors: List<String> = emptyList(),
    val genres: Set<String> = emptySet(),
    val synopsis: String? = null,
    val updatedAtEpochMs: Long = 0L,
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
        studiosOrAuthors = studiosOrAuthors,
        genres = genres,
        synopsis = synopsis,
        updatedAtEpochMs = updatedAtEpochMs,
    )

    companion object {
        fun fromDomain(item: MediaItem): BackupMediaDto = BackupMediaDto(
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
            studiosOrAuthors = item.studiosOrAuthors,
            genres = item.genres,
            synopsis = item.synopsis,
            updatedAtEpochMs = item.updatedAtEpochMs,
        )
    }
}

@Serializable
internal data class BackupEnrichmentDto(
    val malId: Int,
    val mediaType: MediaType,
    val anilistId: Int? = null,
    val bannerUrl: String? = null,
    val hdCoverUrl: String? = null,
    val coverAccentHex: Int? = null,
    val nextEpisodeNumber: Int? = null,
    val nextAiringAtEpochSec: Long? = null,
    val fetchedAtEpochMs: Long = 0L,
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
        fun fromDomain(item: AiringEnrichment): BackupEnrichmentDto = BackupEnrichmentDto(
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
    val media: List<BackupMediaDto> = emptyList(),
    val enrichments: List<BackupEnrichmentDto> = emptyList(),
    val entries: List<BackupEntryDto> = emptyList(),
) {
    companion object {
        const val CURRENT_VERSION = 2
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
        media: List<MediaItem>,
        enrichments: List<AiringEnrichment>,
        entries: List<UserEntry>,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val dto = BackupDto(
                version = BackupDto.CURRENT_VERSION,
                exportedAtEpochMs = System.currentTimeMillis(),
                preferences = BackupPreferencesDto.fromDomain(preferences),
                media = media.map(BackupMediaDto::fromDomain),
                enrichments = enrichments.map(BackupEnrichmentDto::fromDomain),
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

    suspend fun importFromUri(uri: Uri, currentPreferences: AppPreferences): Result<BackupPayload> =
        withContext(Dispatchers.IO) {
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
                if (dto.version !in 1..BackupDto.CURRENT_VERSION) {
                    throw IOException("Unsupported backup version: ${dto.version}")
                }
                BackupPayload(
                    version = dto.version,
                    exportedAtEpochMs = dto.exportedAtEpochMs,
                    preferences = dto.preferences?.toDomain(base = currentPreferences),
                    media = dto.media.map(BackupMediaDto::toDomain),
                    enrichments = dto.enrichments.map(BackupEnrichmentDto::toDomain),
                    entries = dto.entries.map(BackupEntryDto::toDomain),
                )
            }
        }
}
