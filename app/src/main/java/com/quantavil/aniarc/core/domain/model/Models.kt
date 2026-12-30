package com.quantavil.aniarc.core.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class MediaType {
    ANIME,
    MANGA,
}

@Serializable
enum class ListStatus {
    CURRENT,
    PLANNING,
    COMPLETED,
    PAUSED,
    DROPPED,
}

@Serializable
enum class SyncState {
    SYNCED,
    PENDING_UPDATE,
    PENDING_DELETE,
}

@Serializable
enum class TitleLanguage {
    ROMAJI,
    ENGLISH,
    NATIVE,
}

@Serializable
enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT,
}

@Serializable
enum class SortField {
    LAST_UPDATED,
    MY_SCORE,
    MAL_SCORE,
    TITLE,
    PROGRESS_PERCENT,
    RELEASE_YEAR,
}

@Serializable
enum class HomeSection {
    HERO,
    NEWS,
    THIS_SEASON,
    AIRING_THIS_WEEK,
    SUGGESTED_ANIME,
    UPCOMING_ANIME,
    TOP_ANIME,
    POPULAR_ANIME,
    TOP_MANGA,
    POPULAR_MANGA,
}

@Immutable
data class MediaItem(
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
) {
    fun displayTitle(language: TitleLanguage): String = when (language) {
        TitleLanguage.ROMAJI -> titleRomaji
        TitleLanguage.ENGLISH -> titleEnglish?.takeIf { it.isNotBlank() } ?: titleRomaji
        TitleLanguage.NATIVE -> titleNative?.takeIf { it.isNotBlank() } ?: titleRomaji
    }
}

@Immutable
data class UserEntry(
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
    val syncState: SyncState = SyncState.SYNCED,
)

@Immutable
data class AiringEnrichment(
    val malId: Int,
    val mediaType: MediaType,
    val anilistId: Int? = null,
    val bannerUrl: String? = null,
    val hdCoverUrl: String? = null,
    val coverAccentHex: Int? = null,
    val nextEpisodeNumber: Int? = null,
    val nextAiringAtEpochSec: Long? = null,
    val fetchedAtEpochMs: Long = 0L,
)

@Immutable
data class MediaRelation(
    val sourceMalId: Int,
    val sourceType: MediaType,
    val targetMalId: Int,
    val targetType: MediaType,
    val relationType: String,
    val targetTitle: String,
    val targetPosterUrl: String? = null,
    val meanScore: Float? = null,
)

@Immutable
data class LibraryItem(
    val media: MediaItem,
    val entry: UserEntry,
    val enrichment: AiringEnrichment? = null,
) {
    val progressFraction: Float
        get() {
            val total = media.totalUnits ?: return if (entry.progress > 0) 0.15f else 0f
            if (total <= 0) return 0f
            return (entry.progress.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }

    fun matchesQuery(lowercaseQuery: String, titleLang: TitleLanguage): Boolean {
        if (lowercaseQuery.isEmpty()) return true
        return media.displayTitle(titleLang).lowercase().contains(lowercaseQuery) ||
            media.titleRomaji.lowercase().contains(lowercaseQuery) ||
            (media.titleEnglish?.lowercase()?.contains(lowercaseQuery) == true) ||
            (media.titleNative?.lowercase()?.contains(lowercaseQuery) == true)
    }
}

@Immutable
data class MediaDetail(
    val media: MediaItem,
    val enrichment: AiringEnrichment? = null,
    val relations: List<MediaRelation> = emptyList(),
    val recommendations: List<MediaItem> = emptyList(),
    val broadcastInfo: String? = null,
    val sourceMaterial: String? = null,
    val serialization: String? = null,
)

@Immutable
data class FilterState(
    val query: String = "",
    val status: ListStatus? = null,
    val scoreRange: IntRange? = null,
    val useMalScoreForRange: Boolean = false,
    val yearRange: IntRange? = null,
    val formats: Set<String> = emptySet(),
    val genres: Set<String> = emptySet(),
    val sortField: SortField = SortField.LAST_UPDATED,
    val ascending: Boolean = false,
) {
    val activeFilterCount: Int
        get() = listOf(
            scoreRange != null,
            yearRange != null,
            formats.isNotEmpty(),
            genres.isNotEmpty(),
            sortField != SortField.LAST_UPDATED || ascending,
        ).count { it }
}

@Immutable
data class GenreStat(
    val genre: String,
    val count: Int,
    val meanScore: Float,
)

@Immutable
data class StatsSnapshot(
    val animeCount: Int = 0,
    val mangaCount: Int = 0,
    val episodesWatched: Int = 0,
    val daysWatched: Float = 0f,
    val chaptersRead: Int = 0,
    val volumesRead: Int = 0,
    val meanScore: Float = 0f,
    val statusCounts: Map<ListStatus, Int> = emptyMap(),
    val scoreDistribution: Map<Int, Int> = emptyMap(),
    val topGenres: List<GenreStat> = emptyList(),
)

@Immutable
data class UserProfile(
    val id: Int,
    val username: String,
    val avatarUrl: String? = null,
    val lastSyncedEpochMs: Long = 0L,
)

@Immutable
data class AppPreferences(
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
    val disabledHomeSections: Set<String> = DEFAULT_DISABLED_HOME_SECTIONS,
    val homeSectionOrder: List<String> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val isSignedIn: Boolean = false,
    val useDemoMode: Boolean = false,
    val username: String? = null,
    val avatarUrl: String? = null,
    val lastSyncedEpochMs: Long = 0L,
) {
    fun isHomeSectionEnabled(section: HomeSection): Boolean = section.name !in disabledHomeSections

    fun resolvedHomeSectionOrder(): List<HomeSection> {
        val parsed = homeSectionOrder.mapNotNull { raw ->
            runCatching { HomeSection.valueOf(raw) }.getOrNull()
        }.distinct()
        val missing = HomeSection.entries.filterNot { it in parsed }
        return parsed + missing
    }

    companion object {
        val DEFAULT_DISABLED_HOME_SECTIONS: Set<String> = setOf(
            HomeSection.TOP_ANIME.name,
            HomeSection.TOP_MANGA.name,
        )
    }
}

@Immutable
data class ProgressUpdateResult(
    val updatedEntry: UserEntry,
    val previousEntry: UserEntry,
    val autoCompleted: Boolean,
    val movedToCurrent: Boolean,
)

@Immutable
data class RankingCategory(
    val id: String,
    val label: String,
    val mediaType: MediaType,
)

@Immutable
data class SyncSummary(
    val animeCount: Int = 0,
    val mangaCount: Int = 0,
    val syncedAtEpochMs: Long = 0L,
)

@Immutable
data class BackupPayload(
    val version: Int = 2,
    val exportedAtEpochMs: Long,
    val preferences: AppPreferences? = null,
    val media: List<MediaItem> = emptyList(),
    val enrichments: List<AiringEnrichment> = emptyList(),
    val entries: List<UserEntry> = emptyList(),
)

@Immutable
data class BackupRestoreSummary(
    val restoredCount: Int,
    val skippedCount: Int = 0,
    val failedEntries: List<String> = emptyList(),
)

class AuthRequiredException(
    message: String = "Authentication required to contact MyAnimeList",
    cause: Throwable? = null,
) : Exception(message, cause)

class SyncPartialFailureException(
    val failedPushCount: Int,
    val failedDeleteCount: Int,
    override val message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
