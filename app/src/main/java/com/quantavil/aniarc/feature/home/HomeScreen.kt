package com.quantavil.aniarc.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.quantavil.aniarc.core.designsystem.components.SectionHeaderSkeleton
import com.quantavil.aniarc.core.designsystem.components.SkeletonBox
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.domain.model.AnimeSeason
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.NewsArticle
import com.quantavil.aniarc.core.domain.model.OpenDetailCallback
import java.util.Locale

private const val HERO_GONE = 100_000f

private enum class HomeHelp {
    PICK,
    TIME,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    onOpenDetail: OpenDetailCallback,
    onOpenSettings: () -> Unit,
    onCustomizeHome: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenSeasonalChart: (Int, String) -> Unit,
    onOpenRankings: (MediaType, String) -> Unit,
    onOpenNews: (NewsArticle) -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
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

                is HomeEvent.QuickAddSucceeded -> {
                    snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.home_snackbar_added_to_plan, event.title),
                        duration = SnackbarDuration.Short,
                    )
                }

                is HomeEvent.QuickAddFailed -> {
                    snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.home_snackbar_add_failed, event.title),
                        duration = SnackbarDuration.Short,
                    )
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
        onQuickAdd = viewModel::quickAddToPlanning,
        isActive = isActive,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun HomeScreenContent(
    uiState: HomeUiState,
    onRefresh: () -> Unit,
    onOpenDetail: OpenDetailCallback,
    onOpenSettings: () -> Unit,
    onCustomizeHome: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenSeasonalChart: (Int, String) -> Unit,
    onOpenRankings: (MediaType, String) -> Unit,
    onOpenNews: (NewsArticle) -> Unit,
    onTrailerClick: (HeroBannerItem) -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
    onQuickAdd: (MediaItem) -> Unit = {},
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
    val hasAnyPickerSource = remember(
        uiState.planningItems,
        uiState.suggestedAnimeItems,
        uiState.topSeasonalItems,
        uiState.airingCatalogItems,
        uiState.upcomingAnimeItems,
        uiState.topAnimeItems,
        uiState.popularAnimeItems,
        uiState.topMangaItems,
        uiState.popularMangaItems,
        uiState.extraRankingItems,
        uiState.currentAnimeItems,
    ) {
        hasAnyChooseForMeSource(uiState)
    }

    val orderedWithContent = remember(
        orderedSections,
        uiState.heroItems,
        uiState.newsItems,
        uiState.topSeasonalItems,
        hasAnyPickerSource,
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
                HomeSection.CHOOSE_FOR_ME -> hasAnyPickerSource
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
    val chooseForMeEnabled = HomeSection.CHOOSE_FOR_ME in enabled
    val newsEnabled = HomeSection.NEWS in enabled
    val seasonalEnabled = HomeSection.THIS_SEASON in enabled
    val heroIsFirst = orderedWithContent.firstOrNull() == HomeSection.HERO
    val hasAnyContent = orderedWithContent.isNotEmpty()

    val showHeroGlow = heroIsFirst && uiState.heroItems.isNotEmpty()
    val heroPagerState = rememberPagerState(pageCount = { uiState.heroItems.size.coerceAtLeast(1) })
    val scrolled: () -> Float = remember(listState) {
        {
            val heroInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "hero_carousel" }
            if (heroInfo != null) {
                (-heroInfo.offset).coerceAtLeast(0).toFloat()
            } else {
                HERO_GONE
            }
        }
    }
    val railStates = remember { mutableMapOf<String, LazyListState>() }
    val railStateFor: (String) -> LazyListState = remember(railStates) {
        { sectionKey -> railStates.getOrPut(sectionKey) { LazyListState() } }
    }
    val enrichmentLookup = remember(uiState.enrichmentsByKey) {
        EnrichmentLookup.fromPairMap(uiState.enrichmentsByKey)
    }
    var activeHelp by rememberSaveable { mutableStateOf<HomeHelp?>(null) }
    var lastHelp by rememberSaveable { mutableStateOf(HomeHelp.PICK) }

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
                .padding(innerPadding),
        ) {
            if (showHeroGlow) {
                HomeHeroGlow(
                    items = uiState.heroItems,
                    pager = heroPagerState,
                    scrolled = scrolled,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }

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
                        item(key = "top_spacer_hidden", contentType = "top_bar") {
                            HomeOverlayTopBar(
                                username = uiState.username,
                                avatarUrl = uiState.avatarUrl,
                                pendingSyncCount = uiState.pendingSyncCount,
                                isScrolled = true,
                                onOpenSettings = onOpenSettings,
                            )
                        }
                        item(key = "home_all_hidden", contentType = "empty_state") {
                            HomeAllHiddenState(
                                onCustomizeHome = onCustomizeHome,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 120.dp, start = 24.dp, end = 24.dp),
                            )
                        }
                    } else if (uiState.isLoading) {
                        if (heroEnabled) {
                            item(key = "skeleton_hero", contentType = "skeleton_hero") {
                                HeroBannerSkeleton()
                            }
                        } else {
                            item(key = "skeleton_top_spacer", contentType = "top_bar") {
                                HomeOverlayTopBar(
                                    username = uiState.username,
                                    avatarUrl = uiState.avatarUrl,
                                    pendingSyncCount = uiState.pendingSyncCount,
                                    isScrolled = true,
                                    onOpenSettings = onOpenSettings,
                                )
                            }
                        }
                        if (seasonalEnabled) {
                            item(key = "skeleton_seasonal", contentType = "skeleton_rail") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(top = 20.dp),
                                ) {
                                    SectionHeaderSkeleton()
                                    MediaRailSkeleton(cardWidth = RAIL_CARD_WIDTH)
                                }
                            }
                        }
                        if (chooseForMeEnabled) {
                            item(key = "skeleton_choose_for_me", contentType = "skeleton_choose_for_me") {
                                ChooseForMeSkeleton(
                                    modifier = Modifier.padding(top = 20.dp),
                                )
                            }
                        }
                        if (newsEnabled) {
                            item(key = "skeleton_news", contentType = "skeleton_news") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(top = 28.dp),
                                ) {
                                    SectionHeaderSkeleton(width = 128.dp)
                                    NewsRailSkeleton()
                                }
                            }
                        }
                    } else if (!hasAnyContent) {
                        item(key = "top_spacer_empty", contentType = "top_bar") {
                            HomeOverlayTopBar(
                                username = uiState.username,
                                avatarUrl = uiState.avatarUrl,
                                pendingSyncCount = uiState.pendingSyncCount,
                                isScrolled = true,
                                onOpenSettings = onOpenSettings,
                            )
                        }
                        item(key = "home_empty", contentType = "empty_state") {
                            HomeEmptyState(
                                onOpenExplore = onOpenExplore,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 120.dp, start = 24.dp, end = 24.dp),
                            )
                        }
                    } else {
                        if (!heroIsFirst) {
                            item(key = "top_spacer", contentType = "top_bar") {
                                HomeOverlayTopBar(
                                    username = uiState.username,
                                    avatarUrl = uiState.avatarUrl,
                                    pendingSyncCount = uiState.pendingSyncCount,
                                    isScrolled = true,
                                    onOpenSettings = onOpenSettings,
                                )
                            }
                        }

                        if (!heroIsFirst && uiState.isOffline) {
                            item(key = "offline_banner", contentType = "offline_banner") {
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

                        fun androidx.compose.foundation.lazy.LazyListScope.posterRailItem(
                            section: HomeSection,
                            isFirst: Boolean,
                            key: String,
                            keyPrefix: String,
                            titleRes: Int,
                            subtitleRes: Int,
                            items: List<com.quantavil.aniarc.core.domain.model.MediaItem>,
                            mediaType: MediaType,
                            onActionClick: (() -> Unit)?,
                        ) {
                            item(key = key, contentType = "poster_rail") {
                                HomePosterRail(
                                    keyPrefix = keyPrefix,
                                    title = stringResource(titleRes),
                                    subtitle = stringResource(subtitleRes),
                                    items = items,
                                    mediaType = mediaType,
                                    titleLanguage = uiState.titleLanguage,
                                    enrichmentLookup = enrichmentLookup,
                                    entriesByKey = if (mediaType == MediaType.ANIME) {
                                        uiState.entriesByAnimeKey
                                    } else {
                                        uiState.entriesByMangaKey
                                    },
                                    topPadding = if (isFirst) 12.dp else 32.dp,
                                    onActionClick = onActionClick,
                                    onOpenDetail = onOpenDetail,
                                    listState = railStateFor(section.name),
                                )
                            }
                        }

                        orderedWithContent.forEachIndexed { index, section ->
                            val isFirst = index == 0
                            when (section) {
                                HomeSection.HERO -> {
                                    item(key = "hero_carousel", contentType = "hero") {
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
                                                fadeWithArtworkGlow = isFirst,
                                                loadingTrailerMalId = uiState.loadingTrailerMalId,
                                                loadingTrailerKey = uiState.loadingTrailerKey,
                                                onDetailsClick = { item ->
                                                    onOpenDetail(
                                                        item.malId,
                                                        item.mediaType,
                                                        item.mediaKey.takeIf { it.isNotBlank() },
                                                        item.anilistId,
                                                    )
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
                                    if (heroIsFirst && uiState.isOffline) {
                                        item(key = "offline_banner", contentType = "offline_banner") {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(
                                                        top = 14.dp,
                                                        start = AniArcSpacing.ScreenHorizontal,
                                                        end = AniArcSpacing.ScreenHorizontal,
                                                    ),
                                            ) {
                                                OfflineBannerPill(message = stringResource(R.string.offline_banner))
                                            }
                                        }
                                    }
                                }

                                HomeSection.NEWS -> {
                                    item(key = "news_rail", contentType = "news_rail") {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.padding(top = if (isFirst) 12.dp else 28.dp),
                                        ) {
                                            SectionHeader(
                                                title = stringResource(R.string.home_news_title),
                                                subtitle = stringResource(R.string.home_news_subtitle),
                                            )
                                            LazyRow(
                                                state = railStateFor(HomeSection.NEWS.name),
                                                contentPadding = PaddingValues(
                                                    horizontal = AniArcSpacing.ScreenHorizontal,
                                                ),
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                items(
                                                    items = uiState.newsItems,
                                                    key = { "news_${it.id}" },
                                                    contentType = { "news_card" },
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

                                HomeSection.THIS_SEASON -> posterRailItem(
                                    section = section,
                                    isFirst = isFirst,
                                    key = "top_seasonal_rail",
                                    keyPrefix = "seasonal",
                                    titleRes = R.string.home_top_seasonal_title,
                                    subtitleRes = R.string.home_top_seasonal_subtitle,
                                    items = uiState.topSeasonalItems,
                                    mediaType = MediaType.ANIME,
                                    onActionClick = {
                                        val season = AnimeSeason.current()
                                        onOpenSeasonalChart(season.year, season.season)
                                    },
                                )

                                HomeSection.CHOOSE_FOR_ME -> {
                                    item(key = "choose_for_me_cards", contentType = "choose_for_me") {
                                        ChooseForMeCards(
                                            onPickClick = {
                                                lastHelp = HomeHelp.PICK
                                                activeHelp = HomeHelp.PICK
                                            },
                                            onTimeClick = {
                                                lastHelp = HomeHelp.TIME
                                                activeHelp = HomeHelp.TIME
                                            },
                                            modifier = Modifier.padding(top = if (isFirst) 12.dp else 28.dp),
                                        )
                                    }
                                }

                                HomeSection.AIRING_THIS_WEEK -> {
                                    item(key = "airing_rail", contentType = "airing_rail") {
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
                                                state = railStateFor(HomeSection.AIRING_THIS_WEEK.name),
                                                contentPadding = PaddingValues(
                                                    horizontal = AniArcSpacing.ScreenHorizontal,
                                                ),
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                items(
                                                    items = uiState.airingCatalogItems,
                                                    key = { "airing_${it.mediaKey}_${it.mediaType}" },
                                                    contentType = { "airing_card" },
                                                ) { media ->
                                                    val enrichment = enrichmentLookup[media.mediaKey, media.mediaType]
                                                    val fallbackUrls = remember(enrichment?.hdCoverUrl, media.posterUrl) {
                                                        listOfNotNull(enrichment?.hdCoverUrl, media.posterUrl)
                                                            .filter { it.isNotBlank() }
                                                    }
                                                    LandscapeBannerCard(
                                                        malId = media.malId,
                                                        title = media.displayTitle(uiState.titleLanguage),
                                                        imageUrl = enrichment?.bannerUrl
                                                            ?: enrichment?.hdCoverUrl
                                                            ?: media.posterUrl,
                                                        fallbackImageUrls = fallbackUrls,
                                                        coverAccentHex = enrichment?.coverAccentHex,
                                                        meanScore = media.meanScore,
                                                        nextEpisodeNumber = enrichment?.nextEpisodeNumber,
                                                        nextAiringAtEpochSec = enrichment?.nextAiringAtEpochSec,
                                                        subtitle = formatAiringMeta(media),
                                                        onClick = {
                                                            onOpenDetail(
                                                                media.malId,
                                                                media.mediaType,
                                                                media.mediaKey,
                                                                media.anilistId,
                                                            )
                                                        },
                                                        modifier = Modifier.width(LANDSCAPE_CARD_WIDTH),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                HomeSection.SUGGESTED_ANIME -> posterRailItem(
                                    section = section,
                                    isFirst = isFirst,
                                    key = "suggested_anime_rail",
                                    keyPrefix = "suggested",
                                    titleRes = R.string.home_suggested_title,
                                    subtitleRes = R.string.home_suggested_subtitle,
                                    items = uiState.suggestedAnimeItems,
                                    mediaType = MediaType.ANIME,
                                    onActionClick = null,
                                )

                                HomeSection.UPCOMING_ANIME -> posterRailItem(
                                    section = section,
                                    isFirst = isFirst,
                                    key = "upcoming_anime_rail",
                                    keyPrefix = "upcoming",
                                    titleRes = R.string.home_upcoming_title,
                                    subtitleRes = R.string.home_upcoming_subtitle,
                                    items = uiState.upcomingAnimeItems,
                                    mediaType = MediaType.ANIME,
                                    onActionClick = { onOpenRankings(MediaType.ANIME, HomeViewModel.UPCOMING_RANKING) },
                                )

                                HomeSection.TOP_ANIME -> posterRailItem(
                                    section = section,
                                    isFirst = isFirst,
                                    key = "top_anime_rail",
                                    keyPrefix = "top_anime",
                                    titleRes = R.string.home_top_anime_title,
                                    subtitleRes = R.string.home_top_anime_subtitle,
                                    items = uiState.topAnimeItems,
                                    mediaType = MediaType.ANIME,
                                    onActionClick = { onOpenRankings(MediaType.ANIME, HomeViewModel.ALL_RANKING) },
                                )

                                HomeSection.POPULAR_ANIME -> posterRailItem(
                                    section = section,
                                    isFirst = isFirst,
                                    key = "popular_anime_rail",
                                    keyPrefix = "pop_anime",
                                    titleRes = R.string.home_popular_anime_title,
                                    subtitleRes = R.string.home_popular_anime_subtitle,
                                    items = uiState.popularAnimeItems,
                                    mediaType = MediaType.ANIME,
                                    onActionClick = { onOpenRankings(MediaType.ANIME, HomeViewModel.POPULAR_RANKING) },
                                )

                                HomeSection.TOP_MANGA -> posterRailItem(
                                    section = section,
                                    isFirst = isFirst,
                                    key = "top_manga_rail",
                                    keyPrefix = "top_manga",
                                    titleRes = R.string.home_top_manga_title,
                                    subtitleRes = R.string.home_top_manga_subtitle,
                                    items = uiState.topMangaItems,
                                    mediaType = MediaType.MANGA,
                                    onActionClick = { onOpenRankings(MediaType.MANGA, HomeViewModel.ALL_RANKING) },
                                )

                                HomeSection.POPULAR_MANGA -> posterRailItem(
                                    section = section,
                                    isFirst = isFirst,
                                    key = "popular_manga_rail",
                                    keyPrefix = "manga",
                                    titleRes = R.string.home_popular_manga_title,
                                    subtitleRes = R.string.home_popular_manga_subtitle,
                                    items = uiState.popularMangaItems,
                                    mediaType = MediaType.MANGA,
                                    onActionClick = { onOpenRankings(MediaType.MANGA, HomeViewModel.POPULAR_RANKING) },
                                )

                                else -> {
                                    val extraMeta = extraRankingRailMeta(section)
                                    val itemsForSection = uiState.extraRankingItems[section].orEmpty()
                                    if (extraMeta != null && itemsForSection.isNotEmpty()) {
                                        posterRailItem(
                                            section = section,
                                            isFirst = isFirst,
                                            key = "extra_rail_${section.name}",
                                            keyPrefix = section.name.lowercase(Locale.US),
                                            titleRes = extraMeta.titleRes,
                                            subtitleRes = extraMeta.subtitleRes,
                                            items = itemsForSection,
                                            mediaType = extraMeta.mediaType,
                                            onActionClick = { onOpenRankings(extraMeta.mediaType, extraMeta.rankingType) },
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "customize_home_footer", contentType = "footer") {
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
            HomeStatusScrim(
                listState = listState,
                modifier = Modifier.align(Alignment.TopCenter),
            )

            AnimatedVisibility(
                visible = activeHelp != null,
                enter = fadeIn(ExpressiveMotion.finiteEffectsSpec()) +
                    scaleIn(initialScale = 0.96f, animationSpec = ExpressiveMotion.finiteEffectsSpec()),
                exit = fadeOut(ExpressiveMotion.finiteEffectsSpec()) +
                    scaleOut(targetScale = 0.96f, animationSpec = ExpressiveMotion.finiteEffectsSpec()),
                modifier = Modifier.fillMaxSize(),
            ) {
                when (lastHelp) {
                    HomeHelp.PICK -> PickForMeOverlay(
                        uiState = uiState,
                        enrichmentLookup = enrichmentLookup,
                        navBottomInset = navBottomInset,
                        isActive = isActive && activeHelp != null,
                        onClose = { activeHelp = null },
                        onOpenDetail = onOpenDetail,
                        onQuickAdd = onQuickAdd,
                    )

                    HomeHelp.TIME -> TimeToSpareOverlay(
                        uiState = uiState,
                        enrichmentLookup = enrichmentLookup,
                        navBottomInset = navBottomInset,
                        isActive = isActive && activeHelp != null,
                        onClose = { activeHelp = null },
                        onOpenDetail = onOpenDetail,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChooseForMeSkeleton(modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AniArcSpacing.ScreenHorizontal),
    ) {
        SkeletonBox(
            modifier = Modifier
                .weight(1f)
                .height(104.dp),
            shape = RoundedCornerShape(
                topStart = 32.dp,
                bottomStart = 32.dp,
                topEnd = 10.dp,
                bottomEnd = 10.dp,
            ),
        )
        SkeletonBox(
            modifier = Modifier
                .weight(1f)
                .height(104.dp),
            shape = RoundedCornerShape(
                topStart = 10.dp,
                bottomStart = 10.dp,
                topEnd = 32.dp,
                bottomEnd = 32.dp,
            ),
        )
    }
}

private class StatusScrimBrushCache {
    var color: Color = Color.Unspecified
    var height: Float = -1f
    var brush: Brush? = null

    fun getOrCreate(color: Color, height: Float): Brush {
        val current = brush
        if (current != null && this.color == color && this.height == height) {
            return current
        }
        return Brush.verticalGradient(
            0f to color,
            0.78f to color.copy(alpha = color.alpha * 0.92f),
            1f to Color.Transparent,
            startY = 0f,
            endY = height,
        ).also {
            this.color = color
            this.height = height
            this.brush = it
        }
    }
}

@Composable
private fun HomeStatusScrim(listState: LazyListState, modifier: Modifier = Modifier) {
    val isScrolledPastHero by remember(listState) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 300
        }
    }
    val statusScrimColor = animateColorAsState(
        targetValue = if (isScrolledPastHero) {
            MaterialTheme.colorScheme.background.copy(alpha = 0.98f)
        } else {
            Color.Transparent
        },
        animationSpec = ExpressiveMotion.fastEffectsSpec(),
        label = "homeStatusScrim",
    )
    val brushCache = remember { StatusScrimBrushCache() }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val color = statusScrimColor.value
                if (color.alpha <= 0.001f || size.height <= 0f) return@drawBehind
                drawRect(brush = brushCache.getOrCreate(color, size.height))
            }
            .statusBarsPadding()
            .height(20.dp),
    )
}
