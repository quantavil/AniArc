package com.quantavil.aniarc.feature.settings

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.BackupPayload
import com.quantavil.aniarc.core.domain.model.BadgeCorner
import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.ThemeMode
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.UserEntry
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import timber.log.Timber
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

internal object DubConfidenceCompatSerializer : KSerializer<DubConfidence> {
    override val descriptor = PrimitiveSerialDescriptor("DubConfidence", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: DubConfidence) {
        encoder.encodeString(value.name)
    }

    override fun deserialize(decoder: Decoder): DubConfidence = when (val raw = decoder.decodeString()) {
        "VERY_HIGH" -> DubConfidence.HIGH

        else -> try {
            DubConfidence.valueOf(raw)
        } catch (_: IllegalArgumentException) {
            DubConfidence.NORMAL
        }
    }
}

@Serializable
internal data class BackupPreferencesDto(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dynamicColor: Boolean = true,
    val oledBlack: Boolean = false,
    val perTitleAccent: Boolean = true,
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
    val showDubBadge: Boolean = true,
    val dubLanguage: DubLanguage = DubLanguage.ENGLISH,
    @Serializable(with = DubConfidenceCompatSerializer::class)
    val dubConfidence: DubConfidence = DubConfidence.NORMAL,
    val autoStartDate: Boolean = true,
    val autoComplete: Boolean = true,
    val airingNotifications: Boolean = true,
    val allowNsfw: Boolean = true,
    val lastLibraryMediaType: MediaType = MediaType.ANIME,
    val libraryGridMode: Boolean = true,
    val libraryGridColumns: Int = AppPreferences.DEFAULT_LIBRARY_GRID_COLUMNS,
    val showMalScoreBadge: Boolean = true,
    val malScoreBadgeCorner: BadgeCorner = BadgeCorner.TOP_START,
    val showUserScoreBadge: Boolean = true,
    val userScoreBadgeCorner: BadgeCorner = BadgeCorner.TOP_END,
    val dubBadgeCorner: BadgeCorner = BadgeCorner.BOTTOM_START,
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
        allowNsfw = allowNsfw,
        lastLibraryMediaType = lastLibraryMediaType,
        libraryGridMode = libraryGridMode,
        libraryGridColumns = if (libraryGridColumns == 2) 2 else 3,
        showMalScoreBadge = showMalScoreBadge,
        malScoreBadgeCorner = malScoreBadgeCorner,
        showUserScoreBadge = showUserScoreBadge,
        userScoreBadgeCorner = userScoreBadgeCorner,
        dubBadgeCorner = dubBadgeCorner,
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
            allowNsfw = preferences.allowNsfw,
            lastLibraryMediaType = preferences.lastLibraryMediaType,
            libraryGridMode = preferences.libraryGridMode,
            libraryGridColumns = preferences.libraryGridColumns,
            showMalScoreBadge = preferences.showMalScoreBadge,
            malScoreBadgeCorner = preferences.malScoreBadgeCorner,
            showUserScoreBadge = preferences.showUserScoreBadge,
            userScoreBadgeCorner = preferences.userScoreBadgeCorner,
            dubBadgeCorner = preferences.dubBadgeCorner,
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
    val memberCount: Int? = null,
    val releaseYear: Int? = null,
    val season: String? = null,
    val studiosOrAuthors: List<String> = emptyList(),
    val genres: Set<String> = emptySet(),
    val synopsis: String? = null,
    val updatedAtEpochMs: Long = 0L,
    val mediaKey: String? = null,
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
        memberCount = memberCount,
        releaseYear = releaseYear,
        season = season,
        studiosOrAuthors = studiosOrAuthors,
        genres = genres,
        synopsis = synopsis,
        updatedAtEpochMs = updatedAtEpochMs,
        mediaKey = mediaKey?.takeIf { it.isNotBlank() } ?: defaultMediaKey(malId, null),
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
            memberCount = item.memberCount,
            releaseYear = item.releaseYear,
            season = item.season,
            studiosOrAuthors = item.studiosOrAuthors,
            genres = item.genres,
            synopsis = item.synopsis,
            updatedAtEpochMs = item.updatedAtEpochMs,
            mediaKey = item.mediaKey,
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
    val mediaKey: String? = null,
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
        mediaKey = mediaKey?.takeIf { it.isNotBlank() } ?: defaultMediaKey(malId, null),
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
            mediaKey = item.mediaKey,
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
    val provider: TrackerProvider = TrackerProvider.MAL,
    val remoteEntryId: String? = null,
    val isRepeating: Boolean = false,
    val isPrivate: Boolean = false,
    val mediaKey: String? = null,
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
        provider = provider,
        remoteEntryId = remoteEntryId,
        isRepeating = isRepeating,
        isPrivate = isPrivate,
        mediaKey = mediaKey?.takeIf { it.isNotBlank() } ?: defaultMediaKey(malId, null),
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
            provider = entry.provider,
            remoteEntryId = entry.remoteEntryId,
            isRepeating = entry.isRepeating,
            isPrivate = entry.isPrivate,
            mediaKey = entry.mediaKey,
        )
    }
}

private fun defaultMediaKey(malId: Int, anilistId: Int?): String = when {
    malId > 0 -> "mal:$malId"
    anilistId != null && anilistId > 0 -> "al:$anilistId"
    else -> "mal:$malId"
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
        const val CURRENT_VERSION = 3
    }
}

@Singleton
class BackupManager @Inject constructor(@ApplicationContext private val context: Context, private val json: Json) {
    private val exportJson = Json(from = json) {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val importJson = strictImportJson(json)

    @OptIn(ExperimentalSerializationApi::class)
    suspend fun exportToUri(
        uri: Uri,
        preferences: AppPreferences,
        media: List<MediaItem>,
        enrichments: List<AiringEnrichment>,
        entries: List<UserEntry>,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatchingNonCancel {
            val dto = BackupDto(
                version = BackupDto.CURRENT_VERSION,
                exportedAtEpochMs = System.currentTimeMillis(),
                preferences = BackupPreferencesDto.fromDomain(preferences),
                media = media.map(BackupMediaDto::fromDomain),
                enrichments = enrichments.map(BackupEnrichmentDto::fromDomain),
                entries = entries.map(BackupEntryDto::fromDomain),
            )
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: throw IOException("Unable to open destination file for writing")
            stream.buffered().use { output ->
                exportJson.encodeToStream(dto, output)
                output.flush()
            }
            entries.size
        }
    }

    @OptIn(ExperimentalSerializationApi::class)
    suspend fun importFromUri(uri: Uri, currentPreferences: AppPreferences): Result<BackupPayload> = withContext(Dispatchers.IO) {
        runCatchingNonCancel {
            val reportedSize = queryFileSizeBytes(uri)
            if (reportedSize != null && reportedSize > MAX_BACKUP_BYTES) {
                throw IOException("Backup file exceeds maximum supported size (20 MB)")
            }
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw IOException("Unable to open backup file for reading")
            val dto = stream.use { rawInput ->
                val limited = LimitedInputStream(rawInput, MAX_BACKUP_BYTES)
                val buffered = limited.buffered()
                buffered.mark(1)
                val firstByte = buffered.read()
                if (firstByte == -1) {
                    throw IOException("Backup file is empty")
                }
                buffered.reset()
                importJson.decodeFromStream<BackupDto>(buffered)
            }
            if (dto.version !in 1..BackupDto.CURRENT_VERSION) {
                throw IOException("Unsupported backup version: ${dto.version}")
            }
            Companion.validateBackupLimits(dto)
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

    private suspend fun queryFileSizeBytes(uri: Uri): Long? = runCatchingNonCancel {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (sizeIndex >= 0 && cursor.moveToFirst() && !cursor.isNull(sizeIndex)) {
                cursor.getLong(sizeIndex)
            } else {
                null
            }
        }
    }.onFailure { e ->
        Timber.w(e, "Failed to query backup file size")
    }.getOrNull()

    private class LimitedInputStream(private val delegate: InputStream, private val maxBytes: Long) : InputStream() {
        private var bytesRead: Long = 0L

        override fun read(): Int {
            val b = delegate.read()
            if (b != -1) {
                recordRead(1L)
            }
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val count = delegate.read(b, off, len)
            if (count > 0) {
                recordRead(count.toLong())
            }
            return count
        }

        override fun close() {
            delegate.close()
        }

        private fun recordRead(count: Long) {
            bytesRead += count
            if (bytesRead > maxBytes) {
                throw IOException("Backup file exceeds maximum supported size (20 MB)")
            }
        }
    }

    companion object {
        private fun strictImportJson(base: Json): Json = Json(from = base) {
            prettyPrint = false
            ignoreUnknownKeys = true
            isLenient = false
            encodeDefaults = false
        }

        internal fun decodeBackupJson(raw: String, baseJson: Json): BackupDto = strictImportJson(baseJson).decodeFromString(raw)

        internal fun validateBackupLimits(dto: BackupDto) {
            validateBackupCounts(dto)
            validateMediaFields(dto.media)
            validateEnrichmentFields(dto.enrichments)
            validateEntryFields(dto.entries)
            validatePreferenceFields(dto.preferences)
        }

        private fun validateBackupCounts(dto: BackupDto) {
            ensureBackupLimit(dto.media.size <= MAX_BACKUP_MEDIA_ITEMS) {
                "Backup contains too many media items (${dto.media.size})"
            }
            ensureBackupLimit(dto.enrichments.size <= MAX_BACKUP_ENRICHMENTS) {
                "Backup contains too many enrichment records (${dto.enrichments.size})"
            }
            ensureBackupLimit(dto.entries.size <= MAX_BACKUP_ENTRIES) {
                "Backup contains too many entries (${dto.entries.size})"
            }
        }

        private fun validateMediaFields(media: List<BackupMediaDto>) {
            val oversized = media.any { item ->
                exceeds(item.titleRomaji, MAX_TITLE_CHARS) ||
                    exceeds(item.titleEnglish, MAX_TITLE_CHARS) ||
                    exceeds(item.titleNative, MAX_TITLE_CHARS) ||
                    exceeds(item.synopsis, MAX_SYNOPSIS_CHARS) ||
                    exceeds(item.posterUrl, MAX_URL_CHARS) ||
                    item.studiosOrAuthors.size > MAX_NAME_LIST_SIZE ||
                    item.studiosOrAuthors.any { exceeds(it, MAX_TITLE_CHARS) } ||
                    item.genres.size > MAX_NAME_LIST_SIZE ||
                    item.genres.any { exceeds(it, MAX_TITLE_CHARS) }
            }
            ensureBackupLimit(!oversized) { "Backup contains an oversized media field" }
        }

        private fun validateEnrichmentFields(enrichments: List<BackupEnrichmentDto>) {
            val oversized = enrichments.any { item ->
                exceeds(item.bannerUrl, MAX_URL_CHARS) || exceeds(item.hdCoverUrl, MAX_URL_CHARS)
            }
            ensureBackupLimit(!oversized) { "Backup contains an oversized enrichment field" }
        }

        private fun validateEntryFields(entries: List<BackupEntryDto>) {
            val oversized = entries.any { item ->
                exceeds(item.notes, MAX_NOTES_CHARS) ||
                    exceeds(item.remoteEntryId, MAX_REMOTE_ID_CHARS) ||
                    exceeds(item.mediaKey, MAX_REMOTE_ID_CHARS) ||
                    exceeds(item.startDate, MAX_DATE_CHARS) ||
                    exceeds(item.finishDate, MAX_DATE_CHARS)
            }
            ensureBackupLimit(!oversized) { "Backup contains an oversized entry field" }
        }

        private fun validatePreferenceFields(preferences: BackupPreferencesDto?) {
            if (preferences == null) return
            val oversized = preferences.recentSearches.size > MAX_RECENT_SEARCHES ||
                preferences.recentSearches.any { exceeds(it, MAX_TITLE_CHARS) } ||
                preferences.disabledHomeSections.size > MAX_HOME_SECTIONS ||
                preferences.disabledHomeSections.any { exceeds(it, MAX_REMOTE_ID_CHARS) } ||
                preferences.homeSectionOrder.size > MAX_HOME_SECTIONS ||
                preferences.homeSectionOrder.any { exceeds(it, MAX_REMOTE_ID_CHARS) }
            ensureBackupLimit(!oversized) { "Backup contains oversized preference data" }
        }

        private fun exceeds(value: String?, maxLength: Int): Boolean = (value?.length ?: 0) > maxLength

        private fun ensureBackupLimit(isValid: Boolean, message: () -> String) {
            if (!isValid) throw IOException(message())
        }

        internal const val MAX_BACKUP_BYTES: Long = 20L * 1024L * 1024L
        internal const val MAX_BACKUP_MEDIA_ITEMS = 20_000
        internal const val MAX_BACKUP_ENRICHMENTS = 20_000
        internal const val MAX_BACKUP_ENTRIES = 10_000
        internal const val MAX_TITLE_CHARS = 500
        internal const val MAX_SYNOPSIS_CHARS = 40_000
        internal const val MAX_URL_CHARS = 2_048
        internal const val MAX_NOTES_CHARS = 8_000
        internal const val MAX_REMOTE_ID_CHARS = 256
        internal const val MAX_DATE_CHARS = 32
        internal const val MAX_NAME_LIST_SIZE = 100
        internal const val MAX_RECENT_SEARCHES = 8
        internal const val MAX_HOME_SECTIONS = 100
    }
}
