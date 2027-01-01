package com.quantavil.aniarc.feature.home

import androidx.compose.runtime.Immutable
import com.quantavil.aniarc.core.designsystem.components.HeroBannerItem
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.NewsArticle
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet

@Immutable
data class HomeUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val pendingSyncCount: Int = 0,
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
    val enabledSections: ImmutableSet<HomeSection> = HomeSection.entries.filter {
        it.name !in AppPreferences.DEFAULT_DISABLED_HOME_SECTIONS
    }.toImmutableSet(),
    val sectionOrder: ImmutableList<HomeSection> = HomeSection.entries.toImmutableList(),
    val heroItems: ImmutableList<HeroBannerItem> = persistentListOf(),
    val newsItems: ImmutableList<NewsArticle> = persistentListOf(),
    val airingCatalogItems: ImmutableList<MediaItem> = persistentListOf(),
    val suggestedAnimeItems: ImmutableList<MediaItem> = persistentListOf(),
    val topSeasonalItems: ImmutableList<MediaItem> = persistentListOf(),
    val upcomingAnimeItems: ImmutableList<MediaItem> = persistentListOf(),
    val topAnimeItems: ImmutableList<MediaItem> = persistentListOf(),
    val popularAnimeItems: ImmutableList<MediaItem> = persistentListOf(),
    val topMangaItems: ImmutableList<MediaItem> = persistentListOf(),
    val popularMangaItems: ImmutableList<MediaItem> = persistentListOf(),
    val extraRankingItems: ImmutableMap<HomeSection, ImmutableList<MediaItem>> = persistentMapOf(),
    val currentAnimeItems: ImmutableList<LibraryItem> = persistentListOf(),
    val planningItems: ImmutableList<LibraryItem> = persistentListOf(),
    val entriesByAnimeKey: ImmutableMap<String, UserEntry> = persistentMapOf(),
    val entriesByMangaKey: ImmutableMap<String, UserEntry> = persistentMapOf(),
    val enrichmentsByKey: ImmutableMap<Pair<String, MediaType>, AiringEnrichment> = persistentMapOf(),
    val loadingTrailerMalId: Int? = null,
    val username: String? = null,
    val avatarUrl: String? = null,
)

sealed interface HomeEvent {
    data object ShowNoTrailer : HomeEvent
    data class OpenYouTube(val url: String) : HomeEvent
    data class QuickAddSucceeded(val title: String) : HomeEvent
    data class QuickAddFailed(val title: String) : HomeEvent
}

internal enum class HomeCatalogGroup {
    SEASONAL,
    AIRING,
    SUGGESTED_ANIME,
    UPCOMING,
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
    NEWS,
}

internal data class ExtraRankingSpec(
    val section: HomeSection,
    val group: HomeCatalogGroup,
    val mediaType: MediaType,
    val rankingType: String,
)

internal data class HeroTrailerInfo(
    val youtubeId: String?,
    val watchUrl: String?,
)

internal data class HomeRemoteState(
    val isInitialized: Boolean = false,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val newsItems: List<NewsArticle> = emptyList(),
    val seasonalAnime: List<MediaItem> = emptyList(),
    val airingAnime: List<MediaItem> = emptyList(),
    val suggestedAnime: List<MediaItem> = emptyList(),
    val upcomingAnime: List<MediaItem> = emptyList(),
    val topAnime: List<MediaItem> = emptyList(),
    val popularAnime: List<MediaItem> = emptyList(),
    val topManga: List<MediaItem> = emptyList(),
    val popularManga: List<MediaItem> = emptyList(),
    val extraRankings: Map<HomeSection, List<MediaItem>> = emptyMap(),
)

internal data class HomeMediaSnapshot(
    val libraryItems: List<LibraryItem>,
    val airingItems: List<LibraryItem>,
    val animeEntries: Map<String, UserEntry>,
    val mangaEntries: Map<String, UserEntry>,
    val allEnrichments: Map<Pair<String, MediaType>, AiringEnrichment>,
)

internal data class HomeTrailerState(
    val cache: Map<Int, HeroTrailerInfo> = emptyMap(),
    val loadingMalId: Int? = null,
)

internal data class CatalogFetchBundle(
    val seasonal: Result<List<MediaItem>>?,
    val airing: Result<List<MediaItem>>?,
    val suggestedAnime: Result<List<MediaItem>>?,
    val upcoming: Result<List<MediaItem>>?,
    val topAnime: Result<List<MediaItem>>?,
    val popularAnime: Result<List<MediaItem>>?,
    val topManga: Result<List<MediaItem>>?,
    val popularManga: Result<List<MediaItem>>?,
    val news: Result<List<NewsArticle>>?,
    val extraRankings: List<Pair<ExtraRankingSpec, Result<List<MediaItem>>>> = emptyList(),
)
