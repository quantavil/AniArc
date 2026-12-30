package com.quantavil.aniarc.feature.home

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.HeroBannerCarousel
import com.quantavil.aniarc.core.designsystem.components.HeroBannerItem
import com.quantavil.aniarc.core.designsystem.components.HeroBannerSkeleton
import com.quantavil.aniarc.core.designsystem.components.LandscapeBannerCard
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.MediaRailSkeleton
import com.quantavil.aniarc.core.designsystem.components.OfflineBannerPill
import com.quantavil.aniarc.core.designsystem.components.PendingSyncDot
import com.quantavil.aniarc.core.designsystem.components.ScoreBadge
import com.quantavil.aniarc.core.designsystem.components.SectionHeader
import com.quantavil.aniarc.core.designsystem.components.SkeletonBox
import com.quantavil.aniarc.core.designsystem.components.formatScore
import com.quantavil.aniarc.core.designsystem.components.heroBannerHeight
import com.quantavil.aniarc.core.designsystem.components.pressScale
import com.quantavil.aniarc.core.designsystem.components.rememberArtworkScheme
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimStart
import com.quantavil.aniarc.core.designsystem.theme.LocalOledBlack
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.AnimeSeason
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.NewsArticle
import java.util.Locale

private val RAIL_CARD_WIDTH = 132.dp
private val NEWS_CARD_WIDTH = 288.dp
private val LANDSCAPE_CARD_WIDTH = 286.dp
private val BOTTOM_NAV_CLEARANCE = 108.dp
private val NEWS_CARD_SHAPE = RoundedCornerShape(20.dp)
private const val HERO_GONE = 100_000f

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    onOpenDetail: (Int, MediaType) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenSeasonalChart: (Int, String) -> Unit,
    onOpenRankings: (MediaType, String) -> Unit,
    onOpenNews: (NewsArticle) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val pullToRefreshState = rememberPullToRefreshState()
    val context = LocalContext.current
    val resources = LocalResources.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                HomeEvent.ShowNoTrailer -> {
                    snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.home_snackbar_no_trailer),
                        duration = SnackbarDuration.Short,
                    )
                }

                is HomeEvent.OpenYouTube -> {
                    openYouTubeUrl(context, event.url)
                }
            }
        }
    }

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    HomeScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        listState = listState,
        pullToRefreshState = pullToRefreshState,
        navBottomInset = navBottomInset,
        onRefresh = viewModel::onRefresh,
        onOpenDetail = onOpenDetail,
        onOpenSettings = onOpenSettings,
        onOpenExplore = onOpenExplore,
        onOpenSeasonalChart = onOpenSeasonalChart,
        onOpenRankings = onOpenRankings,
        onOpenNews = onOpenNews,
        onTrailerClick = viewModel::onTrailerClick,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun HomeScreenContent(
    uiState: HomeUiState,
    onRefresh: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenSeasonalChart: (Int, String) -> Unit,
    onOpenRankings: (MediaType, String) -> Unit,
    onOpenNews: (NewsArticle) -> Unit,
    onTrailerClick: (HeroBannerItem) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    listState: LazyListState = rememberLazyListState(),
    pullToRefreshState: PullToRefreshState = rememberPullToRefreshState(),
    navBottomInset: Dp = 0.dp,
) {
    val enabled = uiState.enabledSections
    val heroEnabled = HomeSection.HERO in enabled
    val newsEnabled = HomeSection.NEWS in enabled
    val seasonalEnabled = HomeSection.THIS_SEASON in enabled
    val airingEnabled = HomeSection.AIRING_THIS_WEEK in enabled
    val upcomingEnabled = HomeSection.UPCOMING_ANIME in enabled
    val popularAnimeEnabled = HomeSection.POPULAR_ANIME in enabled
    val popularMangaEnabled = HomeSection.POPULAR_MANGA in enabled

    val hasAnyContent = (heroEnabled && uiState.heroItems.isNotEmpty()) ||
        (newsEnabled && uiState.newsItems.isNotEmpty()) ||
        (seasonalEnabled && uiState.topSeasonalItems.isNotEmpty()) ||
        (airingEnabled && uiState.airingCatalogItems.isNotEmpty()) ||
        (upcomingEnabled && uiState.upcomingAnimeItems.isNotEmpty()) ||
        (popularAnimeEnabled && uiState.popularAnimeItems.isNotEmpty()) ||
        (popularMangaEnabled && uiState.popularMangaItems.isNotEmpty())

    val showHeroGlow = heroEnabled && uiState.heroItems.isNotEmpty()
    val heroPagerState = rememberPagerState(pageCount = { uiState.heroItems.size.coerceAtLeast(1) })
    val scrolled: () -> Float = {
        if (listState.firstVisibleItemIndex == 0) {
            listState.firstVisibleItemScrollOffset.toFloat()
        } else {
            HERO_GONE
        }
    }
    val glowDraw: DrawScope.() -> Unit = if (showHeroGlow) {
        rememberHeroGlow(uiState.heroItems, heroPagerState, scrolled)
    } else {
        {}
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = navBottomInset + 88.dp),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(if (showHeroGlow) Modifier.drawBehind(glowDraw) else Modifier),
        ) {
            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = onRefresh,
                state = pullToRefreshState,
                indicator = {
                    PullToRefreshDefaults.LoadingIndicator(
                        state = pullToRefreshState,
                        isRefreshing = uiState.isRefreshing,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding(),
                    )
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(bottom = navBottomInset + BOTTOM_NAV_CLEARANCE),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (enabled.isEmpty()) {
                        item(key = "top_spacer_hidden") {
                            HomeOverlayTopBar(
                                username = uiState.username,
                                avatarUrl = uiState.avatarUrl,
                                pendingSyncCount = uiState.pendingSyncCount,
                                isScrolled = true,
                                onOpenSettings = onOpenSettings,
                            )
                        }
                        item(key = "home_all_hidden") {
                            HomeAllHiddenState(
                                onOpenSettings = onOpenSettings,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 120.dp, start = 24.dp, end = 24.dp),
                            )
                        }
                    } else if (uiState.isLoading) {
                        if (heroEnabled) {
                            item(key = "skeleton_hero") {
                                Box(modifier = Modifier.padding(top = 96.dp)) {
                                    HeroBannerSkeleton()
                                }
                            }
                        } else {
                            item(key = "skeleton_top_spacer") {
                                HomeOverlayTopBar(
                                    username = uiState.username,
                                    avatarUrl = uiState.avatarUrl,
                                    pendingSyncCount = uiState.pendingSyncCount,
                                    isScrolled = true,
                                    onOpenSettings = onOpenSettings,
                                )
                            }
                        }
                        if (newsEnabled) {
                            item(key = "skeleton_news") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(top = 28.dp),
                                ) {
                                    SectionHeader(title = stringResource(R.string.home_news_title))
                                    NewsRailSkeleton()
                                }
                            }
                        }
                        if (seasonalEnabled) {
                            item(key = "skeleton_seasonal") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(top = 28.dp),
                                ) {
                                    SectionHeader(title = stringResource(R.string.home_top_seasonal_title))
                                    MediaRailSkeleton(cardWidth = RAIL_CARD_WIDTH)
                                }
                            }
                        }
                    } else if (!hasAnyContent) {
                        item(key = "top_spacer_empty") {
                            HomeOverlayTopBar(
                                username = uiState.username,
                                avatarUrl = uiState.avatarUrl,
                                pendingSyncCount = uiState.pendingSyncCount,
                                isScrolled = true,
                                onOpenSettings = onOpenSettings,
                            )
                        }
                        item(key = "home_empty") {
                            HomeEmptyState(
                                onOpenExplore = onOpenExplore,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 120.dp, start = 24.dp, end = 24.dp),
                            )
                        }
                    } else {
                        // Section 1 — Full-Bleed Portrait Hero Carousel
                        if (heroEnabled && uiState.heroItems.isNotEmpty()) {
                            item(key = "hero_carousel") {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    HeroBannerCarousel(
                                        items = uiState.heroItems,
                                        pagerState = heroPagerState,
                                        scrolled = scrolled,
                                        loadingTrailerMalId = uiState.loadingTrailerMalId,
                                        onDetailsClick = { item ->
                                            onOpenDetail(item.malId, item.mediaType)
                                        },
                                        onTrailerClick = onTrailerClick,
                                        modifier = Modifier.testTag("home_hero_carousel"),
                                    )
                                    HomeOverlayTopBar(
                                        username = uiState.username,
                                        avatarUrl = uiState.avatarUrl,
                                        pendingSyncCount = uiState.pendingSyncCount,
                                        isScrolled = false,
                                        onOpenSettings = onOpenSettings,
                                        modifier = Modifier.align(Alignment.TopCenter),
                                    )
                                }
                            }
                        } else {
                            item(key = "top_spacer") {
                                HomeOverlayTopBar(
                                    username = uiState.username,
                                    avatarUrl = uiState.avatarUrl,
                                    pendingSyncCount = uiState.pendingSyncCount,
                                    isScrolled = true,
                                    onOpenSettings = onOpenSettings,
                                )
                            }
                        }

                        if (uiState.isOffline) {
                            item(key = "offline_banner") {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            top = 16.dp,
                                            start = AniArcSpacing.ScreenHorizontal,
                                            end = AniArcSpacing.ScreenHorizontal,
                                        ),
                                ) {
                                    OfflineBannerPill(message = stringResource(R.string.offline_banner))
                                }
                            }
                        }

                        // Section 2 — News (Variant A2: 16:9 Magazine Banner Cards)
                        if (newsEnabled && uiState.newsItems.isNotEmpty()) {
                            item(key = "news_rail") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(top = 24.dp),
                                ) {
                                    SectionHeader(
                                        title = stringResource(R.string.home_news_title),
                                        subtitle = stringResource(R.string.home_news_subtitle),
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(
                                            horizontal = AniArcSpacing.ScreenHorizontal,
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(
                                            items = uiState.newsItems,
                                            key = { "news_${it.id}" },
                                        ) { article ->
                                            NewsBannerCard(
                                                article = article,
                                                onClick = { onOpenNews(article) },
                                                modifier = Modifier.width(NEWS_CARD_WIDTH),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Section 3 — This Season (Anime Only, Clean Read-Only Poster Rail)
                        if (seasonalEnabled && uiState.topSeasonalItems.isNotEmpty()) {
                            item(key = "top_seasonal_rail") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(top = 32.dp),
                                ) {
                                    SectionHeader(
                                        title = stringResource(R.string.home_top_seasonal_title),
                                        subtitle = stringResource(R.string.home_top_seasonal_subtitle),
                                        onActionClick = {
                                            val season = AnimeSeason.current()
                                            onOpenSeasonalChart(season.year, season.season)
                                        },
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(
                                            horizontal = AniArcSpacing.ScreenHorizontal,
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(
                                            items = uiState.topSeasonalItems,
                                            key = { "seasonal_${it.malId}" },
                                        ) { media ->
                                            val enrichment = uiState.enrichmentsByKey[media.malId to MediaType.ANIME]
                                            val entry = uiState.entriesByAnimeId[media.malId]
                                            DiscoveryPosterCard(
                                                media = media,
                                                title = media.displayTitle(uiState.titleLanguage),
                                                posterUrl = enrichment?.hdCoverUrl ?: media.posterUrl,
                                                coverAccentHex = enrichment?.coverAccentHex,
                                                libraryStatus = entry?.status,
                                                onClick = { onOpenDetail(media.malId, MediaType.ANIME) },
                                                modifier = Modifier.width(RAIL_CARD_WIDTH),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Section 4 — Airing This Week (Global Catalog with Countdowns)
                        if (airingEnabled && uiState.airingCatalogItems.isNotEmpty()) {
                            item(key = "airing_rail") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(top = 32.dp),
                                ) {
                                    SectionHeader(
                                        title = stringResource(R.string.home_airing_title),
                                        subtitle = stringResource(R.string.home_airing_subtitle),
                                        onActionClick = {
                                            onOpenRankings(MediaType.ANIME, HomeViewModel.AIRING_RANKING)
                                        },
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(
                                            horizontal = AniArcSpacing.ScreenHorizontal,
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(
                                            items = uiState.airingCatalogItems,
                                            key = { "airing_${it.malId}" },
                                        ) { media ->
                                            val enrichment = uiState.enrichmentsByKey[media.malId to MediaType.ANIME]
                                            LandscapeBannerCard(
                                                malId = media.malId,
                                                title = media.displayTitle(uiState.titleLanguage),
                                                imageUrl = enrichment?.bannerUrl
                                                    ?: enrichment?.hdCoverUrl
                                                    ?: media.posterUrl,
                                                coverAccentHex = enrichment?.coverAccentHex,
                                                nextEpisodeNumber = enrichment?.nextEpisodeNumber,
                                                nextAiringAtEpochSec = enrichment?.nextAiringAtEpochSec,
                                                subtitle = formatAiringMeta(media),
                                                onClick = {
                                                    onOpenDetail(media.malId, media.mediaType)
                                                },
                                                modifier = Modifier.width(LANDSCAPE_CARD_WIDTH),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Section 5 — Upcoming Anime
                        if (upcomingEnabled && uiState.upcomingAnimeItems.isNotEmpty()) {
                            item(key = "upcoming_anime_rail") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(top = 32.dp),
                                ) {
                                    SectionHeader(
                                        title = stringResource(R.string.home_upcoming_title),
                                        subtitle = stringResource(R.string.home_upcoming_subtitle),
                                        onActionClick = {
                                            onOpenRankings(MediaType.ANIME, HomeViewModel.UPCOMING_RANKING)
                                        },
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(
                                            horizontal = AniArcSpacing.ScreenHorizontal,
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(
                                            items = uiState.upcomingAnimeItems,
                                            key = { "upcoming_${it.malId}" },
                                        ) { media ->
                                            val enrichment = uiState.enrichmentsByKey[media.malId to MediaType.ANIME]
                                            val entry = uiState.entriesByAnimeId[media.malId]
                                            DiscoveryPosterCard(
                                                media = media,
                                                title = media.displayTitle(uiState.titleLanguage),
                                                posterUrl = enrichment?.hdCoverUrl ?: media.posterUrl,
                                                coverAccentHex = enrichment?.coverAccentHex,
                                                libraryStatus = entry?.status,
                                                onClick = { onOpenDetail(media.malId, MediaType.ANIME) },
                                                modifier = Modifier.width(RAIL_CARD_WIDTH),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Section 6 — Popular Anime (before Popular Manga)
                        if (popularAnimeEnabled && uiState.popularAnimeItems.isNotEmpty()) {
                            item(key = "popular_anime_rail") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(top = 32.dp),
                                ) {
                                    SectionHeader(
                                        title = stringResource(R.string.home_popular_anime_title),
                                        subtitle = stringResource(R.string.home_popular_anime_subtitle),
                                        onActionClick = {
                                            onOpenRankings(MediaType.ANIME, HomeViewModel.POPULAR_RANKING)
                                        },
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(
                                            horizontal = AniArcSpacing.ScreenHorizontal,
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(
                                            items = uiState.popularAnimeItems,
                                            key = { "pop_anime_${it.malId}" },
                                        ) { media ->
                                            val enrichment = uiState.enrichmentsByKey[media.malId to MediaType.ANIME]
                                            val entry = uiState.entriesByAnimeId[media.malId]
                                            DiscoveryPosterCard(
                                                media = media,
                                                title = media.displayTitle(uiState.titleLanguage),
                                                posterUrl = enrichment?.hdCoverUrl ?: media.posterUrl,
                                                coverAccentHex = enrichment?.coverAccentHex,
                                                libraryStatus = entry?.status,
                                                onClick = { onOpenDetail(media.malId, MediaType.ANIME) },
                                                modifier = Modifier.width(RAIL_CARD_WIDTH),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Section 7 — Popular Manga
                        if (popularMangaEnabled && uiState.popularMangaItems.isNotEmpty()) {
                            item(key = "popular_manga_rail") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(top = 32.dp),
                                ) {
                                    SectionHeader(
                                        title = stringResource(R.string.home_popular_manga_title),
                                        subtitle = stringResource(R.string.home_popular_manga_subtitle),
                                        onActionClick = {
                                            onOpenRankings(MediaType.MANGA, HomeViewModel.POPULAR_RANKING)
                                        },
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(
                                            horizontal = AniArcSpacing.ScreenHorizontal,
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(
                                            items = uiState.popularMangaItems,
                                            key = { "manga_${it.malId}" },
                                        ) { media ->
                                            val enrichment = uiState.enrichmentsByKey[media.malId to MediaType.MANGA]
                                            val entry = uiState.entriesByMangaId[media.malId]
                                            DiscoveryPosterCard(
                                                media = media,
                                                title = media.displayTitle(uiState.titleLanguage),
                                                posterUrl = enrichment?.hdCoverUrl ?: media.posterUrl,
                                                coverAccentHex = enrichment?.coverAccentHex,
                                                libraryStatus = entry?.status,
                                                onClick = { onOpenDetail(media.malId, MediaType.MANGA) },
                                                modifier = Modifier.width(RAIL_CARD_WIDTH),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Soft top scrim behind status bar icons once scrolled past the hero banner
            val isScrolledPastHero by remember {
                derivedStateOf {
                    listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 300
                }
            }
            val statusScrimColor by animateColorAsState(
                targetValue = if (isScrolledPastHero) {
                    MaterialTheme.colorScheme.background.copy(alpha = 0.88f)
                } else {
                    Color.Transparent
                },
                animationSpec = ExpressiveMotion.fastEffectsSpec(),
                label = "homeStatusScrim",
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0f to statusScrimColor,
                            0.72f to statusScrimColor.copy(alpha = statusScrimColor.alpha * 0.65f),
                            1f to Color.Transparent,
                        ),
                    )
                    .statusBarsPadding()
                    .height(20.dp)
                    .align(Alignment.TopCenter),
            )
        }
    }
}

/**
 * Subtle tonal glow behind the hero that interpolates smoothly across slides and fades
 * quickly below the hero so OLED dark surfaces stay pure black.
 */
@Composable
private fun rememberHeroGlow(
    items: List<HeroBannerItem>,
    pager: PagerState,
    scrolled: () -> Float,
): DrawScope.() -> Unit {
    val background = MaterialTheme.colorScheme.background
    val isOled = LocalOledBlack.current
    val strength = if (isOled) 0.18f else 0.56f
    val fadeBelow = if (isOled) 160.dp else 260.dp
    val glows = items.map { item ->
        key(item.malId, item.mediaType) {
            val scheme = rememberArtworkScheme(item.coverAccentHex)
            animateColorAsState(
                targetValue = if (item.coverAccentHex != null) {
                    lerp(background, scheme.primaryContainer, strength)
                } else {
                    background
                },
                animationSpec = ExpressiveMotion.effectsSpec(),
                label = "heroGlowColor",
            )
        }
    }
    val height = heroBannerHeight
    return glow@{
        if (glows.isEmpty()) return@glow
        val heroPx = height.toPx()
        val endPx = heroPx + fadeBelow.toPx()
        val topPx = -scrolled()
        if (topPx + endPx <= 0f) return@glow
        val at = (pager.currentPage + pager.currentPageOffsetFraction)
            .coerceIn(0f, glows.lastIndex.toFloat())
        val from = at.toInt()
        val to = (from + 1).coerceAtMost(glows.lastIndex)
        val color = lerp(glows[from].value, glows[to].value, at - from)
        drawRect(
            brush = Brush.verticalGradient(
                0f to color,
                (heroPx / endPx).coerceIn(0f, 1f) to color,
                1f to color.copy(alpha = 0f),
                startY = topPx,
                endY = topPx + endPx,
            ),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HomeOverlayTopBar(
    username: String?,
    avatarUrl: String?,
    pendingSyncCount: Int,
    isScrolled: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val topColor by animateColorAsState(
        targetValue = if (isScrolled) {
            MaterialTheme.colorScheme.background.copy(alpha = 0.92f)
        } else {
            HeroScrimEnd.copy(alpha = 0.62f)
        },
        animationSpec = ExpressiveMotion.fastEffectsSpec(),
        label = "homeTopBarTop",
    )
    val midColor by animateColorAsState(
        targetValue = if (isScrolled) {
            MaterialTheme.colorScheme.background.copy(alpha = 0.85f)
        } else {
            HeroScrimEnd.copy(alpha = 0.28f)
        },
        animationSpec = ExpressiveMotion.fastEffectsSpec(),
        label = "homeTopBarMid",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isScrolled) MaterialTheme.colorScheme.onBackground else OnScrimColor,
        animationSpec = ExpressiveMotion.fastEffectsSpec(),
        label = "homeTopBarContent",
    )
    val avatarBorderColor = if (isScrolled) {
        MaterialTheme.colorScheme.outlineVariant
    } else {
        OnScrimColor.copy(alpha = 0.22f)
    }
    val settingsLabel = stringResource(R.string.home_cd_settings)
    val initial = remember(username) {
        username?.trim()?.firstOrNull()?.uppercaseChar()?.toString()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to topColor,
                    0.55f to midColor,
                    1f to HeroScrimStart,
                ),
            )
            .statusBarsPadding()
            .windowInsetsPadding(
                WindowInsets.navigationBars
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Horizontal),
            )
            .padding(start = 20.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = contentColor,
            )

            // Outer unclipped Box keeps PendingSyncDot crisp above the avatar border.
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .semantics { contentDescription = settingsLabel }
                    .clickable(onClick = onOpenSettings, role = Role.Button),
            ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(
                                if (isScrolled) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    HeroScrimEnd.copy(alpha = 0.48f)
                                },
                            )
                            .border(
                                width = 1.dp,
                                color = avatarBorderColor,
                                shape = CircleShape,
                            ),
                    ) {
                        if (!avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = avatarUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else if (!initial.isNullOrBlank()) {
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = contentColor,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    if (pendingSyncCount > 0) {
                        PendingSyncDot(
                            size = 9.dp,
                            borderColor = if (isScrolled) {
                                MaterialTheme.colorScheme.background
                            } else {
                                HeroScrimEnd
                            },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 1.dp, y = (-1).dp),
                        )
                    }
                }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NewsBannerCard(
    article: NewsArticle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val openArticleLabel = stringResource(R.string.home_cd_open_article)
    val metaLine = remember(article.source, article.publishedAt) {
        listOfNotNull(
            article.source.takeIf { it.isNotBlank() },
            article.publishedAt?.takeIf { it.isNotBlank() },
        ).joinToString("  ·  ")
    }

    Surface(
        shape = NEWS_CARD_SHAPE,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
        modifier = modifier
            .pressScale(interactionSource, targetScale = 0.97f)
            .clip(NEWS_CARD_SHAPE)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = openArticleLabel,
                onClick = onClick,
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.surfaceContainerHighest,
                            ),
                        ),
                    ),
            ) {
                if (!article.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = article.imageUrl,
                        contentDescription = article.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Newspaper,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(40.dp),
                    )
                }

                if (article.category.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .clip(AniArcShapeTokens.Pill)
                            .background(HeroScrimEnd.copy(alpha = 0.78f))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = article.category.uppercase(Locale.US),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = OnScrimColor,
                            maxLines = 1,
                        )
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
            ) {
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (article.summary.isNotBlank()) {
                    Text(
                        text = article.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (metaLine.isNotEmpty()) {
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun NewsRailSkeleton(
    modifier: Modifier = Modifier,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = AniArcSpacing.ScreenHorizontal),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false,
        modifier = modifier,
    ) {
        items(2) {
            Surface(
                shape = NEWS_CARD_SHAPE,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .width(NEWS_CARD_WIDTH)
                    .clearAndSetSemantics { },
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SkeletonBox(
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f),
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        SkeletonBox(
                            shape = AniArcShapeTokens.Chip,
                            modifier = Modifier
                                .fillMaxWidth(0.92f)
                                .height(14.dp),
                        )
                        SkeletonBox(
                            shape = AniArcShapeTokens.Chip,
                            modifier = Modifier
                                .fillMaxWidth(0.66f)
                                .height(12.dp),
                        )
                        SkeletonBox(
                            shape = AniArcShapeTokens.Chip,
                            modifier = Modifier
                                .fillMaxWidth(0.45f)
                                .height(10.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clean read-only discovery poster card: artwork with optional score pill top-left and
 * quiet library status dot top-right, title + compact format/year metadata beneath.
 * Zero mutation actions or progress bars.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DiscoveryPosterCard(
    media: MediaItem,
    title: String,
    posterUrl: String?,
    coverAccentHex: Int?,
    libraryStatus: ListStatus?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) 24.dp else 16.dp,
        animationSpec = ExpressiveMotion.spatialSpec(),
        label = "discoveryPosterCorner",
    )
    val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
    val metaLine = remember(media.format, media.season, media.releaseYear) {
        buildList {
            media.format.takeIf { it.isNotBlank() }?.let { add(it.uppercase(Locale.US)) }
            media.releaseYear?.let { add(it.toString()) }
        }.joinToString("  ·  ")
    }
    val inLibraryLabel = stringResource(R.string.home_cd_in_library)

    Column(
        modifier = modifier
            .pressScale(interactionSource, targetScale = 0.955f)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.16f),
                    shape = shape,
                ),
        ) {
            MediaArtwork(
                malId = media.malId,
                imageUrl = posterUrl,
                contentDescription = null,
                coverAccentHex = coverAccentHex,
                crossfadeMs = 200,
                modifier = Modifier.fillMaxSize(),
            )

            media.meanScore?.takeIf { it > 0f }?.let { score ->
                ScoreBadge(
                    score = score,
                    compact = true,
                    onScrim = true,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp),
                )
            }

            if (libraryStatus != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(statusColor(libraryStatus))
                        .border(
                            width = 1.5.dp,
                            color = HeroScrimEnd.copy(alpha = 0.85f),
                            shape = CircleShape,
                        )
                        .semantics { contentDescription = inLibraryLabel },
                )
            }
        }

        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            minLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp),
        )

        if (metaLine.isNotEmpty()) {
            Text(
                text = metaLine,
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp, start = 2.dp, end = 2.dp),
            )
        }
    }
}

private fun formatAiringMeta(media: MediaItem): String? =
    buildList {
        media.format.takeIf { it.isNotBlank() }?.let { add(it.uppercase(Locale.US)) }
        media.meanScore?.takeIf { it > 0f }?.let { add("★ ${formatScore(it)}") }
    }.joinToString("  ·  ").ifBlank { null }

private fun openYouTubeUrl(context: Context, url: String) {
    if (url.isBlank()) return
    val uri = url.toUri()
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: ActivityNotFoundException) {
        openUrlInCustomTabOrBrowser(context, url)
    }
}

private fun openUrlInCustomTabOrBrowser(context: Context, url: String) {
    if (url.isBlank()) return
    val uri = url.toUri()
    val openedCustomTab = runCatching {
        CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()
            .launchUrl(context, uri)
    }.isSuccess
    if (!openedCustomTab) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
            // No browser installed on device.
        }
    }
}

@Composable
private fun HomeAllHiddenState(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(64.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.VisibilityOff,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        Text(
            text = stringResource(R.string.home_all_hidden_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.home_all_hidden_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(
            onClick = onOpenSettings,
            shape = AniArcShapeTokens.Pill,
            modifier = Modifier.padding(top = 6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(text = stringResource(R.string.home_all_hidden_cta))
        }
    }
}

@Composable
private fun HomeEmptyState(
    onOpenExplore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(64.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        Text(
            text = stringResource(R.string.home_empty_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.home_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(
            onClick = onOpenExplore,
            shape = AniArcShapeTokens.Pill,
            modifier = Modifier.padding(top = 6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Explore,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(text = stringResource(R.string.home_empty_cta))
        }
    }
}
