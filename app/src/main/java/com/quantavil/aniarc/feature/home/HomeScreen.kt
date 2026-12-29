package com.quantavil.aniarc.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.quantavil.aniarc.core.designsystem.components.ContinueTrackingCard
import com.quantavil.aniarc.core.designsystem.components.ContinueTrackingRailSkeleton
import com.quantavil.aniarc.core.designsystem.components.HeroBannerCarousel
import com.quantavil.aniarc.core.designsystem.components.HeroBannerSkeleton
import com.quantavil.aniarc.core.designsystem.components.MediaPosterCard
import com.quantavil.aniarc.core.designsystem.components.MediaRailSkeleton
import com.quantavil.aniarc.core.designsystem.components.OfflineBannerPill
import com.quantavil.aniarc.core.designsystem.components.PendingSyncDot
import com.quantavil.aniarc.core.designsystem.components.SectionHeader
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimStart
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState

private val RAIL_CARD_WIDTH = 128.dp
private val BOTTOM_NAV_CLEARANCE = 104.dp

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
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 120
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

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = navBottomInset + 84.dp),
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = viewModel::onRefresh,
                state = pullToRefreshState,
                indicator = {
                    PullToRefreshDefaults.Indicator(
                        state = pullToRefreshState,
                        isRefreshing = uiState.isRefreshing,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 56.dp),
                    )
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(bottom = navBottomInset + BOTTOM_NAV_CLEARANCE),
                    verticalArrangement = Arrangement.spacedBy(AniArcSpacing.SectionVertical),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (uiState.isLoading) {
                        item(key = "skeleton_hero") {
                            Box(modifier = Modifier.padding(top = 96.dp)) {
                                HeroBannerSkeleton()
                            }
                        }
                        item(key = "skeleton_continue") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                SectionHeader(title = stringResource(R.string.home_continue_title))
                                ContinueTrackingRailSkeleton()
                            }
                        }
                        item(key = "skeleton_seasonal") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                        // Section 1 — Full-Bleed Seasonal Hero Carousel
                        if (uiState.heroItems.isNotEmpty()) {
                            item(key = "hero_carousel") {
                                HeroBannerCarousel(
                                    items = uiState.heroItems,
                                    onDetailsClick = { item ->
                                        onOpenDetail(item.malId, item.mediaType)
                                    },
                                    onQuickActionClick = viewModel::onHeroQuickAction,
                                    contentPadding = PaddingValues(horizontal = 0.dp),
                                    pageSpacing = 0.dp,
                                    modifier = Modifier.testTag("home_hero_carousel"),
                                )
                            }
                        } else {
                            item(key = "top_spacer") {
                                Spacer(
                                    modifier = Modifier
                                        .statusBarsPadding()
                                        .height(64.dp),
                                )
                            }
                        }

                        // Non-blocking Offline Banner Pill
                        if (uiState.isOffline) {
                            item(key = "offline_banner") {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = AniArcSpacing.ScreenHorizontal),
                                ) {
                                    OfflineBannerPill(
                                        message = stringResource(R.string.offline_banner),
                                    )
                                }
                            }
                        }

                        // Section 2 — Continue Watching / Reading Rail
                        if (uiState.continueItems.isNotEmpty() || uiState.continueFilter != null) {
                            item(key = "continue_rail") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                        LazyRow(
                                            contentPadding = PaddingValues(
                                                horizontal = AniArcSpacing.ScreenHorizontal,
                                            ),
                                            horizontalArrangement = Arrangement.spacedBy(
                                                AniArcSpacing.CardGutter,
                                            ),
                                        ) {
                                            items(
                                                items = uiState.continueItems,
                                                key = { "${it.media.mediaType}_${it.media.malId}" },
                                            ) { item ->
                                                ContinueTrackingCard(
                                                    item = item,
                                                    titleLanguage = uiState.titleLanguage,
                                                    onCardClick = {
                                                        onOpenDetail(item.media.malId, item.media.mediaType)
                                                    },
                                                    onPlusOneClick = {
                                                        viewModel.onIncrementProgress(
                                                            item.media.malId,
                                                            item.media.mediaType,
                                                        )
                                                    },
                                                    plusOneModifier = Modifier.testTag(
                                                        "continue_plus_one_${item.media.malId}",
                                                    ),
                                                )
                                            }
                                        }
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

                        // Section 3 — Airing This Week Rail
                        if (uiState.airingItems.isNotEmpty()) {
                            item(key = "airing_rail") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SectionHeader(
                                        title = stringResource(R.string.home_airing_title),
                                        subtitle = stringResource(R.string.home_airing_subtitle),
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(
                                            horizontal = AniArcSpacing.ScreenHorizontal,
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(
                                            AniArcSpacing.CardGutter,
                                        ),
                                    ) {
                                        items(
                                            items = uiState.airingItems,
                                            key = { "airing_${it.media.malId}" },
                                        ) { item ->
                                            MediaPosterCard(
                                                item = item,
                                                titleLanguage = uiState.titleLanguage,
                                                onClick = {
                                                    onOpenDetail(item.media.malId, item.media.mediaType)
                                                },
                                                modifier = Modifier.width(RAIL_CARD_WIDTH),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Section 4a — Top Seasonal Anime Rail
                        if (uiState.topSeasonalItems.isNotEmpty()) {
                            item(key = "top_seasonal_rail") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SectionHeader(
                                        title = stringResource(R.string.home_top_seasonal_title),
                                        actionLabel = stringResource(R.string.home_see_all),
                                        onActionClick = onOpenExplore,
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(
                                            horizontal = AniArcSpacing.ScreenHorizontal,
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(
                                            AniArcSpacing.CardGutter,
                                        ),
                                    ) {
                                        items(
                                            items = uiState.topSeasonalItems,
                                            key = { "seasonal_${it.malId}" },
                                        ) { media ->
                                            val entry = uiState.entriesByAnimeId[media.malId]
                                            MediaPosterCard(
                                                malId = media.malId,
                                                title = media.displayTitle(uiState.titleLanguage),
                                                posterUrl = media.posterUrl,
                                                mediaType = MediaType.ANIME,
                                                meanScore = media.meanScore,
                                                userScore = entry?.score?.takeIf { it > 0 },
                                                progress = entry?.progress,
                                                totalUnits = media.totalUnits,
                                                status = entry?.status,
                                                syncState = entry?.syncState ?: SyncState.SYNCED,
                                                format = media.format,
                                                onClick = { onOpenDetail(media.malId, MediaType.ANIME) },
                                                modifier = Modifier.width(RAIL_CARD_WIDTH),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Section 4b — Popular Manga Rail
                        if (uiState.popularMangaItems.isNotEmpty()) {
                            item(key = "popular_manga_rail") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SectionHeader(
                                        title = stringResource(R.string.home_popular_manga_title),
                                        actionLabel = stringResource(R.string.home_see_all),
                                        onActionClick = onOpenExplore,
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(
                                            horizontal = AniArcSpacing.ScreenHorizontal,
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(
                                            AniArcSpacing.CardGutter,
                                        ),
                                    ) {
                                        items(
                                            items = uiState.popularMangaItems,
                                            key = { "manga_${it.malId}" },
                                        ) { media ->
                                            val entry = uiState.entriesByMangaId[media.malId]
                                            MediaPosterCard(
                                                malId = media.malId,
                                                title = media.displayTitle(uiState.titleLanguage),
                                                posterUrl = media.posterUrl,
                                                mediaType = MediaType.MANGA,
                                                meanScore = media.meanScore,
                                                userScore = entry?.score?.takeIf { it > 0 },
                                                progress = entry?.progress,
                                                totalUnits = media.totalUnits,
                                                status = entry?.status,
                                                syncState = entry?.syncState ?: SyncState.SYNCED,
                                                format = media.format,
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

            // Transparent gradient top overlay bar over hero banner
            HomeOverlayTopBar(
                username = uiState.username,
                avatarUrl = uiState.avatarUrl,
                pendingSyncCount = uiState.pendingSyncCount,
                isScrolled = isScrolledPastHero,
                onOpenSettings = onOpenSettings,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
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
            MaterialTheme.colorScheme.background.copy(alpha = 0.94f)
        } else {
            HeroScrimEnd.copy(alpha = 0.65f)
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "homeTopBarTopColor",
    )
    val bottomColor by animateColorAsState(
        targetValue = if (isScrolled) {
            MaterialTheme.colorScheme.background.copy(alpha = 0.72f)
        } else {
            HeroScrimStart
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "homeTopBarBottomColor",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isScrolled) {
            MaterialTheme.colorScheme.onBackground
        } else {
            OnScrimColor
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "homeTopBarContentColor",
    )

    val settingsLabel = stringResource(R.string.home_cd_settings)
    val initial = remember(username) {
        username?.trim()?.firstOrNull()?.uppercaseChar()?.toString()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(colors = listOf(topColor, bottomColor)))
            .statusBarsPadding()
            .padding(horizontal = AniArcSpacing.ScreenHorizontal, vertical = 6.dp),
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
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = contentColor,
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = settingsLabel,
                        onClick = onOpenSettings,
                    )
                    .semantics { contentDescription = settingsLabel },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (isScrolled) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                HeroScrimEnd.copy(alpha = 0.55f)
                            },
                        )
                        .border(
                            width = 1.dp,
                            color = contentColor.copy(alpha = 0.35f),
                            shape = CircleShape,
                        ),
                ) {
                    when {
                        !avatarUrl.isNullOrBlank() -> {
                            AsyncImage(
                                model = avatarUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        initial != null -> {
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isScrolled) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    OnScrimColor
                                },
                            )
                        }

                        else -> {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = pendingSyncCount > 0,
                    enter = fadeIn() + slideInVertically { -it },
                    exit = fadeOut() + slideOutVertically { -it },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 5.dp, end = 5.dp),
                ) {
                    PendingSyncDot(
                        size = 10.dp,
                        borderColor = if (isScrolled) {
                            MaterialTheme.colorScheme.background
                        } else {
                            HeroScrimEnd
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ContinueFilterPills(
    selected: MediaType?,
    onSelect: (MediaType?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf(
        null to stringResource(R.string.home_filter_all),
        MediaType.ANIME to stringResource(R.string.home_filter_anime),
        MediaType.MANGA to stringResource(R.string.home_filter_manga),
    )
    Surface(
        shape = AniArcShapeTokens.Pill,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(3.dp),
        ) {
            options.forEach { (type, label) ->
                val isSelected = selected == type
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        Color.Transparent
                    },
                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                    label = "continueFilterBg",
                )
                val fgColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                    label = "continueFilterFg",
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(AniArcShapeTokens.Pill)
                        .background(bgColor)
                        .clickable(role = Role.Tab) { onSelect(type) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = fgColor,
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
        verticalArrangement = Arrangement.spacedBy(14.dp),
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
                    modifier = Modifier.size(30.dp),
                )
            }
        }
        Text(
            text = stringResource(R.string.home_empty_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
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
            modifier = Modifier.padding(top = 4.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Explore,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.home_empty_cta),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}
