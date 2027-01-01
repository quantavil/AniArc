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
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.feature.settings.BackupDto
import com.quantavil.aniarc.feature.settings.BackupEnrichmentDto
import com.quantavil.aniarc.feature.settings.BackupEntryDto
import com.quantavil.aniarc.feature.settings.BackupMediaDto
import com.quantavil.aniarc.feature.settings.BackupPreferencesDto
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test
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
        val basePrefs = AppPreferences(
            isSignedIn = true,
            isGuestMode = false,
            username = "ExistingUser",
            avatarUrl = "https://cdn.example/avatar.png",
            lastSyncedEpochMs = 999L,
        )
        val exportedPrefs = AppPreferences(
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
        val media = MediaItem(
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
        )
        val enrichment = AiringEnrichment(
            malId = 52991,
            mediaType = MediaType.ANIME,
            anilistId = 154587,
            bannerUrl = "https://cdn.example/banner.jpg",
            hdCoverUrl = "https://cdn.example/hd.jpg",
            coverAccentHex = 0xFF7B9FE2.toInt(),
            nextEpisodeNumber = 29,
            nextAiringAtEpochSec = 1_800_000_000L,
            fetchedAtEpochMs = 1_700_000_001_000L,
        )
        val entry = UserEntry(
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
        )

        val encoded = json.encodeToString(
            BackupDto.serializer(),
            BackupDto(
                version = BackupDto.CURRENT_VERSION,
                exportedAtEpochMs = 1_700_000_003_000L,
                preferences = BackupPreferencesDto.fromDomain(exportedPrefs),
                media = listOf(BackupMediaDto.fromDomain(media)),
                enrichments = listOf(BackupEnrichmentDto.fromDomain(enrichment)),
                entries = listOf(BackupEntryDto.fromDomain(entry)),
            ),
        )
        val decoded = json.decodeFromString(BackupDto.serializer(), encoded)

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
        assertEquals(media, decoded.media.single().toDomain())
        assertEquals(enrichment, decoded.enrichments.single().toDomain())
        assertEquals(entry, decoded.entries.single().toDomain())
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
            instanceFieldNames(BackupEntryDto::class.java),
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
}
