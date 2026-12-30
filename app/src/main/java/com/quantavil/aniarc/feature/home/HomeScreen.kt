package com.quantavil.aniarc.feature.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.openYoutubeUrl
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.HeroBannerCarousel
import com.quantavil.aniarc.core.designsystem.components.HeroBannerItem
import com.quantavil.aniarc.core.designsystem.components.HeroBannerSkeleton
import com.quantavil.aniarc.core.designsystem.components.LandscapeBannerCard
import com.quantavil.aniarc.core.designsystem.components.MediaRailSkeleton
import com.quantavil.aniarc.core.designsystem.components.OfflineBannerPill
import com.quantavil.aniarc.core.designsystem.components.SectionHeader
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.domain.model.AnimeSeason
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.NewsArticle
import java.util.Locale

private const val HERO_GONE = 100_000f

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    onOpenDetail: (Int, MediaType) -> Unit,
    onOpenSettings: () -> Unit,
    onCustomizeHome: () -> Unit,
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
                    openYoutubeUrl(context, event.url)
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
        onCustomizeHome = onCustomizeHome,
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
    onCustomizeHome: () -> Unit,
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
    val orderedSections = remember(uiState.sectionOrder, enabled) {
        val base = (uiState.sectionOrder + HomeSection.entries.filterNot { it in uiState.sectionOrder })
            .distinct()
        base.filter { it in enabled }
    }
    val orderedWithContent = remember(
        orderedSections,
        uiState.heroItems,
        uiState.newsItems,
        uiState.topSeasonalItems,
        uiState.airingCatalogItems,
        uiState.suggestedAnimeItems,
        uiState.upcomingAnimeItems,
        uiState.topAnimeItems,
        uiState.popularAnimeItems,
        uiState.topMangaItems,
        uiState.popularMangaItems,
        uiState.extraRankingItems,
    ) {
        orderedSections.filter { section ->
            when (section) {
                HomeSection.HERO -> uiState.heroItems.isNotEmpty()
                HomeSection.NEWS -> uiState.newsItems.isNotEmpty()
                HomeSection.THIS_SEASON -> uiState.topSeasonalItems.isNotEmpty()
                HomeSection.AIRING_THIS_WEEK -> uiState.airingCatalogItems.isNotEmpty()
                HomeSection.SUGGESTED_ANIME -> uiState.suggestedAnimeItems.isNotEmpty()
                HomeSection.UPCOMING_ANIME -> uiState.upcomingAnimeItems.isNotEmpty()
                HomeSection.TOP_ANIME -> uiState.topAnimeItems.isNotEmpty()
                HomeSection.POPULAR_ANIME -> uiState.popularAnimeItems.isNotEmpty()
                HomeSection.TOP_MANGA -> uiState.topMangaItems.isNotEmpty()
                HomeSection.POPULAR_MANGA -> uiState.popularMangaItems.isNotEmpty()
                else -> uiState.extraRankingItems[section].orEmpty().isNotEmpty()
            }
        }
    }

    val heroEnabled = HomeSection.HERO in enabled
    val newsEnabled = HomeSection.NEWS in enabled
    val seasonalEnabled = HomeSection.THIS_SEASON in enabled
    val heroIsFirst = orderedWithContent.firstOrNull() == HomeSection.HERO
    val hasAnyContent = orderedWithContent.isNotEmpty()

    val showHeroGlow = heroIsFirst && uiState.heroItems.isNotEmpty()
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
                    contentPadding = PaddingValues(bottom = navBottomInset + AniArcSpacing.DockClearance),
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
                                onCustomizeHome = onCustomizeHome,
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
                        if (!heroIsFirst) {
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

                        orderedWithContent.forEachIndexed { index, section ->
                            val isFirst = index == 0
                            when (section) {
                                HomeSection.HERO -> {
                                    item(key = "hero_carousel") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .then(
                                                    if (isFirst) {
                                                        Modifier
                                                    } else {
                                                        Modifier
                                                            .padding(top = 20.dp)
                                                            .clip(RoundedCornerShape(28.dp))
                                                    },
                                                ),
                                        ) {
                                            HeroBannerCarousel(
                                                items = uiState.heroItems,
                                                pagerState = heroPagerState,
                                                scrolled = if (isFirst) scrolled else ({ 0f }),
                                                loadingTrailerMalId = uiState.loadingTrailerMalId,
                                                onDetailsClick = { item ->
                                                    onOpenDetail(item.malId, item.mediaType)
                                                },
                                                onTrailerClick = onTrailerClick,
                                                modifier = Modifier.testTag("home_hero_carousel"),
                                            )
                                            if (isFirst) {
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
                                    }
                                }

                                HomeSection.NEWS -> {
                                    item(key = "news_rail") {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.padding(top = if (isFirst) 12.dp else 28.dp),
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

                                HomeSection.THIS_SEASON -> {
                                    item(key = "top_seasonal_rail") {
                                        HomePosterRail(
                                            keyPrefix = "seasonal",
                                            title = stringResource(R.string.home_top_seasonal_title),
                                            subtitle = stringResource(R.string.home_top_seasonal_subtitle),
                                            items = uiState.topSeasonalItems,
                                            mediaType = MediaType.ANIME,
                                            titleLanguage = uiState.titleLanguage,
                                            enrichmentsByKey = uiState.enrichmentsByKey,
                                            entriesById = uiState.entriesByAnimeId,
                                            topPadding = if (isFirst) 12.dp else 32.dp,
                                            onActionClick = {
                                                val season = AnimeSeason.current()
                                                onOpenSeasonalChart(season.year, season.season)
                                            },
                                            onOpenDetail = onOpenDetail,
                                        )
                                    }
                                }

                                HomeSection.AIRING_THIS_WEEK -> {
                                    item(key = "airing_rail") {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.padding(top = if (isFirst) 12.dp else 32.dp),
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
                                                        meanScore = media.meanScore,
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

                                HomeSection.SUGGESTED_ANIME -> {
                                    item(key = "suggested_anime_rail") {
                                        HomePosterRail(
                                            keyPrefix = "suggested",
                                            title = stringResource(R.string.home_suggested_title),
                                            subtitle = stringResource(R.string.home_suggested_subtitle),
                                            items = uiState.suggestedAnimeItems,
                                            mediaType = MediaType.ANIME,
                                            titleLanguage = uiState.titleLanguage,
                                            enrichmentsByKey = uiState.enrichmentsByKey,
                                            entriesById = uiState.entriesByAnimeId,
                                            topPadding = if (isFirst) 12.dp else 32.dp,
                                            onActionClick = null,
                                            onOpenDetail = onOpenDetail,
                                        )
                                    }
                                }

                                HomeSection.UPCOMING_ANIME -> {
                                    item(key = "upcoming_anime_rail") {
                                        HomePosterRail(
                                            keyPrefix = "upcoming",
                                            title = stringResource(R.string.home_upcoming_title),
                                            subtitle = stringResource(R.string.home_upcoming_subtitle),
                                            items = uiState.upcomingAnimeItems,
                                            mediaType = MediaType.ANIME,
                                            titleLanguage = uiState.titleLanguage,
                                            enrichmentsByKey = uiState.enrichmentsByKey,
                                            entriesById = uiState.entriesByAnimeId,
                                            topPadding = if (isFirst) 12.dp else 32.dp,
                                            onActionClick = {
                                                onOpenRankings(MediaType.ANIME, HomeViewModel.UPCOMING_RANKING)
                                            },
                                            onOpenDetail = onOpenDetail,
                                        )
                                    }
                                }

                                HomeSection.TOP_ANIME -> {
                                    item(key = "top_anime_rail") {
                                        HomePosterRail(
                                            keyPrefix = "top_anime",
                                            title = stringResource(R.string.home_top_anime_title),
                                            subtitle = stringResource(R.string.home_top_anime_subtitle),
                                            items = uiState.topAnimeItems,
                                            mediaType = MediaType.ANIME,
                                            titleLanguage = uiState.titleLanguage,
                                            enrichmentsByKey = uiState.enrichmentsByKey,
                                            entriesById = uiState.entriesByAnimeId,
                                            topPadding = if (isFirst) 12.dp else 32.dp,
                                            onActionClick = {
                                                onOpenRankings(MediaType.ANIME, HomeViewModel.ALL_RANKING)
                                            },
                                            onOpenDetail = onOpenDetail,
                                        )
                                    }
                                }

                                HomeSection.POPULAR_ANIME -> {
                                    item(key = "popular_anime_rail") {
                                        HomePosterRail(
                                            keyPrefix = "pop_anime",
                                            title = stringResource(R.string.home_popular_anime_title),
                                            subtitle = stringResource(R.string.home_popular_anime_subtitle),
                                            items = uiState.popularAnimeItems,
                                            mediaType = MediaType.ANIME,
                                            titleLanguage = uiState.titleLanguage,
                                            enrichmentsByKey = uiState.enrichmentsByKey,
                                            entriesById = uiState.entriesByAnimeId,
                                            topPadding = if (isFirst) 12.dp else 32.dp,
                                            onActionClick = {
                                                onOpenRankings(MediaType.ANIME, HomeViewModel.POPULAR_RANKING)
                                            },
                                            onOpenDetail = onOpenDetail,
                                        )
                                    }
                                }

                                HomeSection.TOP_MANGA -> {
                                    item(key = "top_manga_rail") {
                                        HomePosterRail(
                                            keyPrefix = "top_manga",
                                            title = stringResource(R.string.home_top_manga_title),
                                            subtitle = stringResource(R.string.home_top_manga_subtitle),
                                            items = uiState.topMangaItems,
                                            mediaType = MediaType.MANGA,
                                            titleLanguage = uiState.titleLanguage,
                                            enrichmentsByKey = uiState.enrichmentsByKey,
                                            entriesById = uiState.entriesByMangaId,
                                            topPadding = if (isFirst) 12.dp else 32.dp,
                                            onActionClick = {
                                                onOpenRankings(MediaType.MANGA, HomeViewModel.ALL_RANKING)
                                            },
                                            onOpenDetail = onOpenDetail,
                                        )
                                    }
                                }

                                HomeSection.POPULAR_MANGA -> {
                                    item(key = "popular_manga_rail") {
                                        HomePosterRail(
                                            keyPrefix = "manga",
                                            title = stringResource(R.string.home_popular_manga_title),
                                            subtitle = stringResource(R.string.home_popular_manga_subtitle),
                                            items = uiState.popularMangaItems,
                                            mediaType = MediaType.MANGA,
                                            titleLanguage = uiState.titleLanguage,
                                            enrichmentsByKey = uiState.enrichmentsByKey,
                                            entriesById = uiState.entriesByMangaId,
                                            topPadding = if (isFirst) 12.dp else 32.dp,
                                            onActionClick = {
                                                onOpenRankings(MediaType.MANGA, HomeViewModel.POPULAR_RANKING)
                                            },
                                            onOpenDetail = onOpenDetail,
                                        )
                                    }
                                }

                                else -> {
                                    val extraMeta = extraRankingRailMeta(section)
                                    val itemsForSection = uiState.extraRankingItems[section].orEmpty()
                                    if (extraMeta != null && itemsForSection.isNotEmpty()) {
                                        item(key = "extra_rail_${section.name}") {
                                            HomePosterRail(
                                                keyPrefix = section.name.lowercase(Locale.US),
                                                title = stringResource(extraMeta.titleRes),
                                                subtitle = stringResource(extraMeta.subtitleRes),
                                                items = itemsForSection,
                                                mediaType = extraMeta.mediaType,
                                                titleLanguage = uiState.titleLanguage,
                                                enrichmentsByKey = uiState.enrichmentsByKey,
                                                entriesById = if (extraMeta.mediaType == MediaType.ANIME) {
                                                    uiState.entriesByAnimeId
                                                } else {
                                                    uiState.entriesByMangaId
                                                },
                                                topPadding = if (isFirst) 12.dp else 32.dp,
                                                onActionClick = {
                                                    onOpenRankings(extraMeta.mediaType, extraMeta.rankingType)
                                                },
                                                onOpenDetail = onOpenDetail,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "customize_home_footer") {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 28.dp, bottom = 8.dp),
                            ) {
                                FilledTonalButton(
                                    onClick = onCustomizeHome,
                                    shape = AniArcShapeTokens.Pill,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.home_customize_feed),
                                        fontWeight = FontWeight.SemiBold,
                                    )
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
