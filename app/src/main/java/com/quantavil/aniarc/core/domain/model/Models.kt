package com.quantavil.aniarc.core.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class MediaType {
    ANIME,
    MANGA,
}

typealias OpenDetailCallback = (malId: Int, mediaType: MediaType, mediaKey: String?, anilistId: Int?) -> Unit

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
    SYNC_FAILED,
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
enum class BadgeCorner {
    TOP_START,
    TOP_END,
    BOTTOM_START,
    BOTTOM_END,
}

@Immutable
data class CardBadgeConfig(
    val showMalScore: Boolean = true,
    val malScoreCorner: BadgeCorner = BadgeCorner.TOP_START,
    val showUserScore: Boolean = true,
    val userScoreCorner: BadgeCorner = BadgeCorner.TOP_END,
    val showDubBadge: Boolean = true,
    val dubBadgeCorner: BadgeCorner = BadgeCorner.BOTTOM_START,
)

@Serializable
enum class MainTab {
    HOME,
    LIBRARY,
    EXPLORE,
    STATS,
}

@Serializable
enum class HomeSection {
    HERO,
    CHOOSE_FOR_ME,
    NEWS,
    THIS_SEASON,
    AIRING_THIS_WEEK,
    SUGGESTED_ANIME,
    UPCOMING_ANIME,
    TOP_ANIME,
    TOP_TV_SERIES,
    TOP_MOVIES,
    TOP_OVAS,
    TOP_ONAS,
    TOP_SPECIALS,
    POPULAR_ANIME,
    MOST_FAVORITED_ANIME,
    TOP_MANGA,
    TOP_ONESHOTS,
    TOP_DOUJINSHI,
    TOP_LIGHT_NOVELS,
    TOP_NOVELS,
    TOP_MANHWA,
    TOP_MANHUA,
    POPULAR_MANGA,
    MOST_FAVORITED_MANGA,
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
    val mediaKey: String = defaultMediaKey(malId, anilistId),
) {
    fun externalIds(): ExternalIds = ExternalIds(
        malId = malId.takeIf { it > 0 },
        anilistId = anilistId?.takeIf { it > 0 },
    )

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
    val mutationVersion: Long = 0L,
    val retryCount: Int = 0,
    val lastSyncError: String? = null,
    val provider: TrackerProvider = TrackerProvider.MAL,
    val remoteEntryId: String? = null,
    val isRepeating: Boolean = false,
    val isPrivate: Boolean = false,
    val mediaKey: String = defaultMediaKey(malId, null),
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
    val mediaKey: String = defaultMediaKey(malId, anilistId),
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
    val sourceMediaKey: String = defaultMediaKey(sourceMalId, null),
    val targetMediaKey: String = defaultMediaKey(targetMalId, null),
)

@Immutable
data class LibraryItem(val media: MediaItem, val entry: UserEntry, val enrichment: AiringEnrichment? = null) {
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
data class StudioRef(val malId: Int, val name: String)

@Immutable
data class MediaDetail(
    val media: MediaItem,
    val enrichment: AiringEnrichment? = null,
    val relations: List<MediaRelation> = emptyList(),
    val recommendations: List<MediaItem> = emptyList(),
    val studios: List<StudioRef> = emptyList(),
    val broadcastInfo: String? = null,
    val sourceMaterial: String? = null,
    val serialization: String? = null,
    val startDate: String? = null,
    val endDate: String? = null,
    val numScoringUsers: Int? = null,
    val ageRating: String? = null,
    val background: String? = null,
    val pictures: List<String> = emptyList(),
    val initialScoreStats: MediaScoreStats? = null,
)

@Immutable
data class MediaDetailLoadResult(val detail: MediaDetail, val isStale: Boolean = false, val remoteError: Throwable? = null)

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
        get() = (if (scoreRange != null) 1 else 0) +
            (if (yearRange != null) 1 else 0) +
            (if (formats.isNotEmpty()) 1 else 0) +
            (if (genres.isNotEmpty()) 1 else 0) +
            (if (sortField != SortField.LAST_UPDATED || ascending) 1 else 0)
}

@Immutable
data class GenreStat(val genre: String, val count: Int, val meanScore: Float, val ratedCount: Int = 0)

@Immutable
data class LabeledStat(val label: String, val count: Int, val meanScore: Float, val ratedCount: Int = 0)

@Immutable
data class RatingDeltaItem(val item: LibraryItem, val userScore: Int, val communityScore: Float, val delta: Float)

@Immutable
data class StatsSnapshot(
    val animeCount: Int = 0,
    val mangaCount: Int = 0,
    val episodesWatched: Int = 0,
    val daysWatched: Float = 0f,
    val chaptersRead: Int = 0,
    val volumesRead: Int = 0,
    val meanScore: Float = 0f,
    val communityMeanScore: Float = 0f,
    val scoreBias: Float = 0f,
    val unratedCount: Int = 0,
    val rewatchCount: Int = 0,
    val statusCounts: Map<ListStatus, Int> = emptyMap(),
    val statusDays: Map<ListStatus, Float> = emptyMap(),
    val scoreDistribution: Map<Int, Int> = emptyMap(),
    val topGenres: List<GenreStat> = emptyList(),
    val formatStats: List<LabeledStat> = emptyList(),
    val studioOrAuthorStats: List<LabeledStat> = emptyList(),
    val decadeStats: List<LabeledStat> = emptyList(),
    val likedMoreThanMal: List<RatingDeltaItem> = emptyList(),
    val likedLessThanMal: List<RatingDeltaItem> = emptyList(),
)

@Immutable
data class UserProfile(val id: Int, val username: String, val avatarUrl: String? = null, val lastSyncedEpochMs: Long = 0L)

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
    val allowNsfw: Boolean = true,
    val lastActiveTab: MainTab = MainTab.HOME,
    val lastLibraryMediaType: MediaType = MediaType.ANIME,
    val libraryGridMode: Boolean = true,
    val libraryGridColumns: Int = DEFAULT_LIBRARY_GRID_COLUMNS,
    val showMalScoreBadge: Boolean = true,
    val malScoreBadgeCorner: BadgeCorner = BadgeCorner.TOP_START,
    val showUserScoreBadge: Boolean = true,
    val userScoreBadgeCorner: BadgeCorner = BadgeCorner.TOP_END,
    val dubBadgeCorner: BadgeCorner = BadgeCorner.BOTTOM_START,
    val disabledHomeSections: Set<String> = DEFAULT_DISABLED_HOME_SECTIONS,
    val homeSectionOrder: List<String> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val isSignedIn: Boolean = false,
    val isGuestMode: Boolean = false,
    val username: String? = null,
    val avatarUrl: String? = null,
    val lastSyncedEpochMs: Long = 0L,
    val activeTracker: TrackerProvider = TrackerProvider.MAL,
    val anilistSignedIn: Boolean = false,
    val anilistUsername: String? = null,
    val anilistAvatarUrl: String? = null,
    val anilistScoreFormat: ScoreFormat = ScoreFormat.POINT_10_DECIMAL,
) {
    val hasAnySignedInTracker: Boolean
        get() = isSignedIn || anilistSignedIn

    fun activeUsername(): String? = when (activeTracker) {
        TrackerProvider.MAL -> username?.takeIf { isSignedIn } ?: anilistUsername?.takeIf { anilistSignedIn }
        TrackerProvider.ANILIST -> anilistUsername?.takeIf { anilistSignedIn } ?: username?.takeIf { isSignedIn }
    }

    fun activeAvatarUrl(): String? = when (activeTracker) {
        TrackerProvider.MAL -> avatarUrl?.takeIf { isSignedIn } ?: anilistAvatarUrl?.takeIf { anilistSignedIn }
        TrackerProvider.ANILIST -> anilistAvatarUrl?.takeIf { anilistSignedIn } ?: avatarUrl?.takeIf { isSignedIn }
    }

    fun isHomeSectionEnabled(section: HomeSection): Boolean = section.name !in disabledHomeSections

    fun resolvedHomeSectionOrder(): List<HomeSection> {
        val parsed = homeSectionOrder.mapNotNull { raw ->
            runCatching { HomeSection.valueOf(raw) }.getOrNull()
        }.distinct()
        val missing = HomeSection.entries.filterNot { it in parsed }
        return parsed + missing
    }

    companion object {
        const val DEFAULT_LIBRARY_GRID_COLUMNS: Int = 3

        val DEFAULT_DISABLED_HOME_SECTIONS: Set<String> = setOf(
            HomeSection.TOP_ANIME.name,
            HomeSection.TOP_TV_SERIES.name,
            HomeSection.TOP_MOVIES.name,
            HomeSection.TOP_OVAS.name,
            HomeSection.TOP_ONAS.name,
            HomeSection.TOP_SPECIALS.name,
            HomeSection.MOST_FAVORITED_ANIME.name,
            HomeSection.TOP_MANGA.name,
            HomeSection.TOP_ONESHOTS.name,
            HomeSection.TOP_DOUJINSHI.name,
            HomeSection.TOP_LIGHT_NOVELS.name,
            HomeSection.TOP_NOVELS.name,
            HomeSection.TOP_MANHWA.name,
            HomeSection.TOP_MANHUA.name,
            HomeSection.MOST_FAVORITED_MANGA.name,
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
data class BackupPayload(
    val version: Int = 3,
    val exportedAtEpochMs: Long,
    val preferences: AppPreferences? = null,
    val media: List<MediaItem> = emptyList(),
    val enrichments: List<AiringEnrichment> = emptyList(),
    val entries: List<UserEntry> = emptyList(),
)

@Immutable
data class BackupRestoreSummary(val restoredCount: Int, val skippedCount: Int = 0, val failedEntries: List<String> = emptyList())

class AuthRequiredException(message: String = "Authentication required to contact MyAnimeList", cause: Throwable? = null) :
    Exception(message, cause)

class PermanentSyncException(val statusCode: Int, override val message: String, cause: Throwable? = null) : Exception(message, cause)

class SyncPartialFailureException(
    val failedPushCount: Int,
    val failedDeleteCount: Int,
    override val message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

private fun defaultMediaKey(malId: Int, anilistId: Int?): String = when {
    malId > 0 -> "${MediaKey.MAL_PREFIX}:$malId"
    anilistId != null && anilistId > 0 -> "${MediaKey.ANILIST_PREFIX}:$anilistId"
    else -> "${MediaKey.MAL_PREFIX}:0"
}
