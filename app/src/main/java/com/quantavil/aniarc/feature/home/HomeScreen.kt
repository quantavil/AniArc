package com.quantavil.aniarc.feature.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ContinueTrackingDeck
import com.quantavil.aniarc.core.designsystem.components.ContinueTrackingRailSkeleton
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.HeroBannerCarousel
import com.quantavil.aniarc.core.designsystem.components.HeroBannerItem
import com.quantavil.aniarc.core.designsystem.components.HeroBannerSkeleton
import com.quantavil.aniarc.core.designsystem.components.LandscapeBannerCard
import com.quantavil.aniarc.core.designsystem.components.MediaPosterCard
import com.quantavil.aniarc.core.designsystem.components.MediaRailSkeleton
import com.quantavil.aniarc.core.designsystem.components.OfflineBannerPill
import com.quantavil.aniarc.core.designsystem.components.PendingSyncDot
import com.quantavil.aniarc.core.designsystem.components.RankedPosterCard
import com.quantavil.aniarc.core.designsystem.components.SectionHeader
import com.quantavil.aniarc.core.designsystem.components.heroBannerHeight
import com.quantavil.aniarc.core.designsystem.components.rememberArtworkScheme
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimStart
import com.quantavil.aniarc.core.designsystem.theme.LocalOledBlack
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.domain.model.MediaType

private val RAIL_CARD_WIDTH = 132.dp
private val RANKED_POSTER_WIDTH = 138.dp
private val LANDSCAPE_CARD_WIDTH = 286.dp
private val BOTTOM_NAV_CLEARANCE = 108.dp
private const val HERO_GONE = 100_000f

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    onOpenDetail: (Int, MediaType) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExplore: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val pullToRefreshState = rememberPullToRefreshState()
    val resources = LocalResources.current
    val haptics = LocalHapticFeedback.current

    val isScrolledPastHero by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 280
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeEvent.ShowUndoProgress -> {
                    if (event.autoCompleted) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    val message = if (event.autoCompleted) {
                        resources.getString(R.string.home_snackbar_completed, event.title)
                    } else {
                        resources.getString(R.string.home_snackbar_started, event.title)
                    }
                    val result = snackbarHostState.showSnackbar(
                        message = message,
                        actionLabel = resources.getString(R.string.action_undo),
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.onUndo(event.previousEntry)
                    }
                }

                is HomeEvent.ShowAddedToPlan -> {
                    snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.home_snackbar_added, event.title),
                        duration = SnackbarDuration.Short,
                    )
                }

                HomeEvent.ShowUpdateError -> {
                    snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.home_snackbar_error),
                        duration = SnackbarDuration.Short,
                    )
                }
            }
        }
    }

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hasAnyContent = uiState.heroItems.isNotEmpty() ||
        uiState.continueItems.isNotEmpty() ||
        uiState.airingItems.isNotEmpty() ||
        uiState.topSeasonalItems.isNotEmpty() ||
        uiState.popularMangaItems.isNotEmpty()

    val heroPagerState = rememberPagerState(pageCount = { uiState.heroItems.size.coerceAtLeast(1) })
    val scrolled: () -> Float = {
        if (listState.firstVisibleItemIndex == 0) {
            listState.firstVisibleItemScrollOffset.toFloat()
        } else {
            HERO_GONE
        }
    }
    val glowDraw: DrawScope.() -> Unit = if (uiState.heroItems.isNotEmpty()) {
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
                .then(if (uiState.heroItems.isNotEmpty()) Modifier.drawBehind(glowDraw) else Modifier),
        ) {
            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = viewModel::onRefresh,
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
                    if (uiState.isLoading) {
                        item(key = "skeleton_hero") {
                            Box(modifier = Modifier.padding(top = 96.dp)) {
                                HeroBannerSkeleton()
                            }
                        }
                        item(key = "skeleton_continue") {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(top = 28.dp),
                            ) {
                                SectionHeader(title = stringResource(R.string.home_continue_title))
                                ContinueTrackingRailSkeleton()
                            }
                        }
                        item(key = "skeleton_seasonal") {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(top = 28.dp),
                            ) {
                                SectionHeader(title = stringResource(R.string.home_top_seasonal_title))
                                MediaRailSkeleton(cardWidth = RAIL_CARD_WIDTH)
                            }
                        }
                    } else if (!hasAnyContent) {
                        item(key = "home_empty") {
                            HomeEmptyState(
                                onOpenExplore = onOpenExplore,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 148.dp, start = 24.dp, end = 24.dp),
                            )
                        }
                    } else {
                        // Section 1 — Full-Bleed Portrait Hero Carousel with scrolling HomeOverlayTopBar
                        if (uiState.heroItems.isNotEmpty()) {
                            item(key = "hero_carousel") {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    HeroBannerCarousel(
                                        items = uiState.heroItems,
                                        pagerState = heroPagerState,
                                        scrolled = scrolled,
                                        onDetailsClick = { item ->
                                            onOpenDetail(item.malId, item.mediaType)
                                        },
                                        onQuickActionClick = viewModel::onHeroQuickAction,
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
                                        .padding(top = 16.dp, start = AniArcSpacing.ScreenHorizontal, end = AniArcSpacing.ScreenHorizontal),
                                ) {
                                    OfflineBannerPill(message = stringResource(R.string.offline_banner))
                                }
                            }
                        }

                        // Section 2 — Continue Watching / Reading Stacked Deck
                        if (uiState.continueItems.isNotEmpty() || uiState.continueFilter != null) {
                            item(key = "continue_rail") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(top = 28.dp),
                                ) {
                                    SectionHeader(
                                        title = stringResource(R.string.home_continue_title),
                                        subtitle = stringResource(R.string.home_continue_subtitle),
                                        trailingContent = {
                                            ContinueFilterPills(
                                                selected = uiState.continueFilter,
                                                onSelect = viewModel::onContinueFilterChanged,
                                            )
                                        },
                                    )
                                    if (uiState.continueItems.isNotEmpty()) {
                                        ContinueTrackingDeck(
                                            items = uiState.continueItems,
                                            titleLanguage = uiState.titleLanguage,
                                            onCardClick = { item ->
                                                onOpenDetail(item.media.malId, item.media.mediaType)
                                            },
                                            onPlusOneClick = { item ->
                                                viewModel.onIncrementProgress(
                                                    item.media.malId,
                                                    item.media.mediaType,
                                                )
                                            },
                                            plusOneTestTag = { "continue_plus_one_${it.media.malId}" },
                                        )
                                    } else {
                                        Text(
                                            text = stringResource(R.string.home_continue_empty),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(
                                                horizontal = AniArcSpacing.ScreenHorizontal,
                                                vertical = 8.dp,
                                            ),
                                        )
                                    }
                                }
                            }
                        }

                        // Section 3 — Ranked Top Seasonal Rail (Giant Cutout Numerals)
                        if (uiState.topSeasonalItems.isNotEmpty()) {
                            item(key = "top_seasonal_rail") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(top = 32.dp),
                                ) {
                                    SectionHeader(
                                        title = stringResource(R.string.home_top_seasonal_title),
                                        onActionClick = onOpenExplore,
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(
                                            horizontal = AniArcSpacing.ScreenHorizontal,
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        itemsIndexed(
                                            items = uiState.topSeasonalItems.take(10),
                                            key = { _, media -> "seasonal_${media.malId}" },
                                        ) { index, media ->
                                            val enrichment = uiState.enrichmentsByKey[media.malId to MediaType.ANIME]
                                            RankedPosterCard(
                                                rank = index + 1,
                                                malId = media.malId,
                                                title = media.displayTitle(uiState.titleLanguage),
                                                posterUrl = enrichment?.hdCoverUrl ?: media.posterUrl,
                                                coverAccentHex = enrichment?.coverAccentHex,
                                                posterWidth = RANKED_POSTER_WIDTH,
                                                onClick = { onOpenDetail(media.malId, MediaType.ANIME) },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Section 4 — Airing This Week (Wide 16:9 Landscape Banners)
                        if (uiState.airingItems.isNotEmpty()) {
                            item(key = "airing_rail") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(top = 32.dp),
                                ) {
                                    SectionHeader(
                                        title = stringResource(R.string.home_airing_title),
                                        subtitle = stringResource(R.string.home_airing_subtitle),
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(
                                            horizontal = AniArcSpacing.ScreenHorizontal,
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(
                                            items = uiState.airingItems,
                                            key = { "airing_${it.media.malId}" },
                                        ) { item ->
                                            LandscapeBannerCard(
                                                malId = item.media.malId,
                                                title = item.media.displayTitle(uiState.titleLanguage),
                                                imageUrl = item.enrichment?.bannerUrl
                                                    ?: item.enrichment?.hdCoverUrl
                                                    ?: item.media.posterUrl,
                                                coverAccentHex = item.enrichment?.coverAccentHex,
                                                nextEpisodeNumber = item.enrichment?.nextEpisodeNumber,
                                                nextAiringAtEpochSec = item.enrichment?.nextAiringAtEpochSec,
                                                subtitle = "Ep ${item.entry.progress} watched",
                                                onClick = {
                                                    onOpenDetail(item.media.malId, item.media.mediaType)
                                                },
                                                modifier = Modifier.width(LANDSCAPE_CARD_WIDTH),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Section 5 — Popular Manga (Clean Unobstructed Posters, Title Below)
                        if (uiState.popularMangaItems.isNotEmpty()) {
                            item(key = "popular_manga_rail") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(top = 32.dp),
                                ) {
                                    SectionHeader(
                                        title = stringResource(R.string.home_popular_manga_title),
                                        onActionClick = onOpenExplore,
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
                                            MediaPosterCard(
                                                malId = media.malId,
                                                title = media.displayTitle(uiState.titleLanguage),
                                                posterUrl = enrichment?.hdCoverUrl ?: media.posterUrl,
                                                coverAccentHex = enrichment?.coverAccentHex,
                                                mediaType = MediaType.MANGA,
                                                progress = entry?.progress,
                                                totalUnits = media.totalUnits,
                                                status = entry?.status,
                                                showTrackingOverlay = false,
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
        }
    }
}

/**
 * Lights the top of Home with the active hero slide's tonal color scheme, interpolating
 * smoothly as the user swipes between hero slides and scrolling away with the artwork.
 */
@Composable
private fun rememberHeroGlow(
    items: List<HeroBannerItem>,
    pager: PagerState,
    scrolled: () -> Float,
): DrawScope.() -> Unit {
    val background = MaterialTheme.colorScheme.background
    val strength = if (LocalOledBlack.current) 0.30f else 0.62f
    val glows = items.map { item ->
        key("${item.mediaType}_${item.malId}") {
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
        val endPx = heroPx + 420.dp.toPx()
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

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = onOpenSettings,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (isScrolled) {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        } else {
                            HeroScrimEnd.copy(alpha = 0.34f)
                        },
                        contentColor = contentColor,
                    ),
                    modifier = Modifier.semantics { contentDescription = settingsLabel },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (isScrolled) {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            } else {
                                HeroScrimEnd.copy(alpha = 0.42f)
                            },
                        )
                        .clickable(onClick = onOpenSettings, role = Role.Button),
                ) {
                    if (!avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = avatarUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                        )
                    } else if (!initial.isNullOrBlank()) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.titleSmall,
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

                    if (pendingSyncCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(2.dp),
                        ) {
                            PendingSyncDot(
                                size = 8.dp,
                                borderColor = HeroScrimEnd,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueFilterPills(
    selected: MediaType?,
    onSelect: (MediaType?) -> Unit,
) {
    val options = listOf(
        null to R.string.home_filter_all,
        MediaType.ANIME to R.string.media_anime,
        MediaType.MANGA to R.string.media_manga,
    )
    Surface(
        shape = AniArcShapeTokens.Pill,
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(3.dp),
        ) {
            options.forEach { (type, labelRes) ->
                val isSelected = selected == type
                val bg by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        Color.Transparent
                    },
                    animationSpec = ExpressiveMotion.fastEffectsSpec(),
                    label = "continueFilterBg",
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = ExpressiveMotion.fastEffectsSpec(),
                    label = "continueFilterFg",
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(AniArcShapeTokens.Pill)
                        .background(bg)
                        .clickable { onSelect(type) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                    )
                }
            }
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
