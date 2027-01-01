package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.BadgeCorner
import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.ThemeMode
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.feature.settings.BackupDto
import com.quantavil.aniarc.feature.settings.BackupEnrichmentDto
import com.quantavil.aniarc.feature.settings.BackupEntryDto
import com.quantavil.aniarc.feature.settings.BackupManager
import com.quantavil.aniarc.feature.settings.BackupMediaDto
import com.quantavil.aniarc.feature.settings.BackupPreferencesDto
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Modifier

class BackupManagerTest {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun instanceFieldNames(clazz: Class<*>): Set<String> = clazz.declaredFields
        .filterNot { Modifier.isStatic(it.modifiers) || it.isSynthetic }
        .map { it.name }
        .toSet()

    @Test
    fun backupDtos_roundTripAllPersistedFieldsIncludingMemberCount() {
        val basePrefs = sampleBasePreferences()
        val exportedPrefs = sampleExportedPreferences()
        val media = sampleMediaItem()
        val anilistOnlyMedia = sampleAniListOnlyMediaItem()
        val enrichment = sampleEnrichment()
        val entry = sampleEntry()

        val encoded = json.encodeToString(
            BackupDto.serializer(),
            BackupDto(
                version = BackupDto.CURRENT_VERSION,
                exportedAtEpochMs = 1_700_000_003_000L,
                preferences = BackupPreferencesDto.fromDomain(exportedPrefs),
                media = listOf(
                    BackupMediaDto.fromDomain(media),
                    BackupMediaDto.fromDomain(anilistOnlyMedia),
                ),
                enrichments = listOf(BackupEnrichmentDto.fromDomain(enrichment)),
                entries = listOf(BackupEntryDto.fromDomain(entry)),
            ),
        )
        val decoded = json.decodeFromString(BackupDto.serializer(), encoded)

        assertEquals(3, decoded.version)
        assertEquals(BackupDto.CURRENT_VERSION, decoded.version)
        assertEquals(
            exportedPrefs.copy(
                isSignedIn = basePrefs.isSignedIn,
                isGuestMode = basePrefs.isGuestMode,
                username = basePrefs.username,
                avatarUrl = basePrefs.avatarUrl,
                lastSyncedEpochMs = basePrefs.lastSyncedEpochMs,
            ),
            decoded.preferences?.toDomain(basePrefs),
        )
        assertEquals(listOf(media, anilistOnlyMedia), decoded.media.map(BackupMediaDto::toDomain))
        assertEquals("al:154587", decoded.media[1].toDomain().mediaKey)
        assertEquals(enrichment, decoded.enrichments.single().toDomain())
        assertEquals("mal:52991", decoded.enrichments.single().toDomain().mediaKey)
        val decodedEntry = decoded.entries.single().toDomain()
        assertEquals(entry, decodedEntry)
        assertEquals(TrackerProvider.ANILIST, decodedEntry.provider)
        assertEquals("987654321", decodedEntry.remoteEntryId)
        assertEquals(true, decodedEntry.isRepeating)
        assertEquals(true, decodedEntry.isPrivate)
        assertEquals("mal:52991", decodedEntry.mediaKey)
    }

    @Test
    fun legacyV2Backup_defaultsProviderAndMediaKeys() {
        val legacyJson = """
            {
              "version": 2,
              "exportedAtEpochMs": 1700000003000,
              "media": [
                {
                  "malId": 52991,
                  "anilistId": 154587,
                  "mediaType": "ANIME",
                  "titleRomaji": "Sousou no Frieren"
                }
              ],
              "enrichments": [
                {
                  "malId": 52991,
                  "mediaType": "ANIME",
                  "anilistId": 154587
                }
              ],
              "entries": [
                {
                  "malId": 52991,
                  "mediaType": "ANIME",
                  "status": "COMPLETED",
                  "progress": 28,
                  "score": 10
                }
              ]
            }
        """.trimIndent()

        val decoded = json.decodeFromString(BackupDto.serializer(), legacyJson)
        assertEquals(2, decoded.version)

        val decodedMedia = decoded.media.single().toDomain()
        assertEquals("mal:52991", decodedMedia.mediaKey)

        val decodedEnrichment = decoded.enrichments.single().toDomain()
        assertEquals("mal:52991", decodedEnrichment.mediaKey)

        val decodedEntry = decoded.entries.single().toDomain()
        assertEquals(TrackerProvider.MAL, decodedEntry.provider)
        assertEquals(null, decodedEntry.remoteEntryId)
        assertEquals(false, decodedEntry.isRepeating)
        assertEquals(false, decodedEntry.isPrivate)
        assertEquals("mal:52991", decodedEntry.mediaKey)
    }

    @Test
    fun backupDtos_coverEveryDomainFieldExceptExplicitlyTransientOnes() {
        assertEquals(
            instanceFieldNames(MediaItem::class.java),
            instanceFieldNames(BackupMediaDto::class.java),
        )
        assertEquals(
            instanceFieldNames(AiringEnrichment::class.java),
            instanceFieldNames(BackupEnrichmentDto::class.java),
        )
        assertEquals(
            instanceFieldNames(UserEntry::class.java) - setOf(
                "mutationVersion",
                "retryCount",
                "lastSyncError",
            ),
            // anilistId is an optional legacy fallback field for AniList-only entries lacking mediaKey.
            instanceFieldNames(BackupEntryDto::class.java) - setOf("anilistId"),
        )
        assertEquals(
            instanceFieldNames(AppPreferences::class.java) - setOf(
                "isSignedIn",
                "isGuestMode",
                "username",
                "avatarUrl",
                "lastActiveTab",
                "lastSyncedEpochMs",
                "activeTracker",
                "anilistSignedIn",
                "anilistUsername",
                "anilistAvatarUrl",
                "anilistScoreFormat",
            ),
            instanceFieldNames(BackupPreferencesDto::class.java),
        )
    }

    @Test
    fun backupPreferences_mapsRemovedVeryHighDubConfidenceToHigh() {
        val raw = """{"dubConfidence":"VERY_HIGH"}"""
        val decoded = json.decodeFromString(BackupPreferencesDto.serializer(), raw)
        assertEquals(DubConfidence.HIGH, decoded.dubConfidence)
    }

    @Test
    fun decodeBackupJson_isStrictAndRejectsLenientSyntax() {
        val valid = """{"version":3,"exportedAtEpochMs":1700000003000}"""
        val decoded = BackupManager.decodeBackupJson(valid, json)
        assertEquals(3, decoded.version)
        assertEquals(1_700_000_003_000L, decoded.exportedAtEpochMs)

        val unquotedKeys = """{version:3,exportedAtEpochMs:1700000003000}"""
        assertTrue(runCatching { BackupManager.decodeBackupJson(unquotedKeys, json) }.isFailure)

        val trailingComma = """{"version":3,"exportedAtEpochMs":1700000003000,}"""
        assertTrue(runCatching { BackupManager.decodeBackupJson(trailingComma, json) }.isFailure)
    }

    @Test
    fun validateBackupLimits_rejectsOversizedFieldsAndCollections() {
        val base = BackupDto(version = BackupDto.CURRENT_VERSION, exportedAtEpochMs = 1L)
        BackupManager.validateBackupLimits(base)

        val tooManyEntries = base.copy(
            entries = List(BackupManager.MAX_BACKUP_ENTRIES + 1) {
                BackupEntryDto(malId = it, mediaType = MediaType.ANIME, status = ListStatus.CURRENT)
            },
        )
        assertTrue(runCatching { BackupManager.validateBackupLimits(tooManyEntries) }.exceptionOrNull() is IOException)

        val oversizedTitle = base.copy(
            media = listOf(
                BackupMediaDto(
                    malId = 1,
                    mediaType = MediaType.ANIME,
                    titleRomaji = "x".repeat(BackupManager.MAX_TITLE_CHARS + 1),
                ),
            ),
        )
        assertTrue(runCatching { BackupManager.validateBackupLimits(oversizedTitle) }.exceptionOrNull() is IOException)

        val oversizedNotes = base.copy(
            entries = listOf(
                BackupEntryDto(
                    malId = 1,
                    mediaType = MediaType.ANIME,
                    status = ListStatus.CURRENT,
                    notes = "x".repeat(BackupManager.MAX_NOTES_CHARS + 1),
                ),
            ),
        )
        assertTrue(runCatching { BackupManager.validateBackupLimits(oversizedNotes) }.exceptionOrNull() is IOException)

        val tooManyRecentSearches = base.copy(
            preferences = BackupPreferencesDto(
                recentSearches = List(BackupManager.MAX_RECENT_SEARCHES + 1) { "query-$it" },
            ),
        )
        assertTrue(
            runCatching { BackupManager.validateBackupLimits(tooManyRecentSearches) }.exceptionOrNull() is IOException,
        )
    }

    private fun sampleBasePreferences(): AppPreferences = AppPreferences(
        isSignedIn = true,
        isGuestMode = false,
        username = "ExistingUser",
        avatarUrl = "https://cdn.example/avatar.png",
        lastSyncedEpochMs = 999L,
    )

    private fun sampleExportedPreferences(): AppPreferences = AppPreferences(
        themeMode = ThemeMode.LIGHT,
        dynamicColor = false,
        oledBlack = true,
        perTitleAccent = false,
        titleLanguage = TitleLanguage.ROMAJI,
        showDubBadge = false,
        dubLanguage = DubLanguage.SPANISH,
        dubConfidence = DubConfidence.LOW,
        autoStartDate = false,
        autoComplete = false,
        airingNotifications = false,
        lastLibraryMediaType = MediaType.MANGA,
        libraryGridMode = false,
        libraryGridColumns = 2,
        showMalScoreBadge = false,
        malScoreBadgeCorner = BadgeCorner.TOP_END,
        showUserScoreBadge = true,
        userScoreBadgeCorner = BadgeCorner.BOTTOM_END,
        dubBadgeCorner = BadgeCorner.TOP_START,
        disabledHomeSections = setOf(HomeSection.NEWS.name, HomeSection.TOP_OVAS.name),
        homeSectionOrder = listOf(HomeSection.AIRING_THIS_WEEK.name, HomeSection.HERO.name),
        recentSearches = listOf("Frieren", "Berserk", "Vagabond"),
    )

    private fun sampleMediaItem(): MediaItem = MediaItem(
        malId = 52991,
        anilistId = 154587,
        mediaType = MediaType.ANIME,
        titleRomaji = "Sousou no Frieren",
        titleEnglish = "Frieren: Beyond Journey's End",
        titleNative = "葬送のフリーレン",
        posterUrl = "https://cdn.example/frieren.jpg",
        format = "TV",
        airingStatus = "FINISHED",
        totalUnits = 28,
        totalVolumes = null,
        averageDurationMin = 24,
        meanScore = 9.32f,
        rank = 1,
        popularity = 180,
        memberCount = 1_234_567,
        releaseYear = 2023,
        season = "fall",
        studiosOrAuthors = listOf("Madhouse"),
        genres = setOf("Adventure", "Drama", "Fantasy"),
        synopsis = "After a ten-year quest...",
        updatedAtEpochMs = 1_700_000_000_000L,
        mediaKey = "mal:52991",
    )

    private fun sampleAniListOnlyMediaItem(): MediaItem = MediaItem(
        malId = 0,
        anilistId = 154587,
        mediaType = MediaType.ANIME,
        titleRomaji = "AniList Only Entry",
        titleEnglish = "AniList Only Entry",
        format = "ONA",
        airingStatus = "RELEASING",
        updatedAtEpochMs = 1_700_000_000_500L,
        mediaKey = "al:154587",
    )

    private fun sampleEnrichment(): AiringEnrichment = AiringEnrichment(
        malId = 52991,
        mediaType = MediaType.ANIME,
        anilistId = 154587,
        bannerUrl = "https://cdn.example/banner.jpg",
        hdCoverUrl = "https://cdn.example/hd.jpg",
        coverAccentHex = 0xFF7B9FE2.toInt(),
        nextEpisodeNumber = 29,
        nextAiringAtEpochSec = 1_800_000_000L,
        fetchedAtEpochMs = 1_700_000_001_000L,
        mediaKey = "mal:52991",
    )

    private fun sampleEntry(): UserEntry = UserEntry(
        malId = 52991,
        mediaType = MediaType.ANIME,
        status = ListStatus.COMPLETED,
        progress = 28,
        volumesProgress = 0,
        score = 10,
        scoreRaw = 9.8f,
        repeatCount = 2,
        startDate = "2023-09-29",
        finishDate = "2024-03-22",
        notes = "Peak fantasy",
        isFavorite = true,
        updatedAtEpochMs = 1_700_000_002_000L,
        syncState = SyncState.PENDING_UPDATE,
        provider = TrackerProvider.ANILIST,
        remoteEntryId = "987654321",
        isRepeating = true,
        isPrivate = true,
        mediaKey = "mal:52991",
    )
}
