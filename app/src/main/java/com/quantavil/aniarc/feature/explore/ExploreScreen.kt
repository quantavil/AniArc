package com.quantavil.aniarc.feature.explore

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ConnectedChoiceGroup
import com.quantavil.aniarc.core.designsystem.components.ExpressiveChoicePills
import com.quantavil.aniarc.core.designsystem.components.ExpressiveEmptyState
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.ExpressivePageHeader
import com.quantavil.aniarc.core.designsystem.components.ExpressiveSearchField
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.MediaRailSkeleton
import com.quantavil.aniarc.core.designsystem.components.RankedPosterCard
import com.quantavil.aniarc.core.designsystem.components.SectionHeader
import com.quantavil.aniarc.core.designsystem.components.SeedColorTheme
import com.quantavil.aniarc.core.designsystem.components.SkeletonBox
import com.quantavil.aniarc.core.designsystem.components.expressiveSquish
import com.quantavil.aniarc.core.designsystem.components.formatStatusLabel
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedAction
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedComedy
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedFantasy
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedHorror
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedMystery
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedRomance
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedSciFi
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedSeason
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedSliceOfLife
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedSports
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.feature.library.formatMediaFormatLabel

@Immutable
private data class ExploreGenreTileData(
    val query: String,
    val labelRes: Int,
    val icon: ImageVector,
    val seedColor: Color,
)

private val EXPLORE_GENRE_TILES: List<ExploreGenreTileData> = listOf(
    ExploreGenreTileData("Action", R.string.explore_category_action, Icons.Rounded.LocalFireDepartment, GenreSeedAction),
    ExploreGenreTileData("Fantasy", R.string.explore_category_fantasy, Icons.Rounded.AutoAwesome, GenreSeedFantasy),
    ExploreGenreTileData("Sci-Fi", R.string.explore_category_scifi, Icons.Rounded.RocketLaunch, GenreSeedSciFi),
    ExploreGenreTileData("Romance", R.string.explore_category_romance, Icons.Rounded.Favorite, GenreSeedRomance),
    ExploreGenreTileData("Mystery", R.string.explore_category_mystery, Icons.Rounded.Psychology, GenreSeedMystery),
    ExploreGenreTileData("Slice of Life", R.string.explore_category_slice, Icons.Rounded.Coffee, GenreSeedSliceOfLife),
    ExploreGenreTileData("Adventure", R.string.explore_category_adventure, Icons.Rounded.Explore, GenreSeedSports),
    ExploreGenreTileData("Comedy", R.string.explore_category_comedy, Icons.Rounded.SentimentVerySatisfied, GenreSeedComedy),
    ExploreGenreTileData("Drama", R.string.explore_category_drama, Icons.Rounded.Visibility, GenreSeedHorror),
    ExploreGenreTileData("Thriller", R.string.explore_category_thriller, Icons.Rounded.SportsMartialArts, GenreSeedMystery),
)

private val DOCK_CLEARANCE = 112.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExploreScreen(
    onOpenDetail: (Int, MediaType) -> Unit,
    onOpenSeasonalChart: (Int, String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExploreViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    val resources = LocalResources.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ExploreEvent.AddedToLibrary -> {
                    val result = snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.explore_added_snackbar, event.title),
                        actionLabel = resources.getString(R.string.explore_open_action),
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        onOpenDetail(event.malId, event.mediaType)
                    }
                }

                is ExploreEvent.AddFailed -> {
                    snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.explore_add_failed_snackbar, event.title),
                        duration = SnackbarDuration.Short,
                    )
                }
            }
        }
    }

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val isSearchActive = uiState.query.trim().isNotEmpty()
    val searchPlaceholder = stringResource(
        if (uiState.mediaType == MediaType.ANIME) {
            R.string.explore_search_placeholder_anime
        } else {
            R.string.explore_search_placeholder_manga
        },
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = navBottomInset + 92.dp),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(bottom = navBottomInset + DOCK_CLEARANCE),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            item(key = "header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ExpressivePageHeader(
                        title = stringResource(R.string.explore_title),
                        trailing = {
                            FilledTonalIconButton(
                                onClick = onOpenSettings,
                                shapes = IconButtonDefaults.shapes(),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = stringResource(R.string.explore_settings_cd),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                    )

                    ExpressiveSearchField(
                        value = uiState.query,
                        onValueChange = viewModel::onQueryChange,
                        placeholder = searchPlaceholder,
                        clearContentDescription = stringResource(R.string.explore_search_clear_cd),
                        onSearch = { viewModel.submitSearch() },
                        onClear = viewModel::clearQuery,
                        fieldModifier = Modifier.testTag("explore_search_input"),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )

                    Spacer(Modifier.height(12.dp))

                    ConnectedChoiceGroup(
                        options = listOf(MediaType.ANIME, MediaType.MANGA),
                        selected = uiState.mediaType,
                        label = { type ->
                            stringResource(if (type == MediaType.ANIME) R.string.explore_scope_anime else R.string.explore_scope_manga)
                        },
                        onSelect = viewModel::onMediaTypeChange,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            if (isSearchActive) {
                item(key = "search_indicator") {
                    if (uiState.isSearching) {
                        LinearWavyProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 14.dp),
                        )
                    } else {
                        Spacer(Modifier.height(16.dp))
                    }
                }

                when {
                    uiState.searchError != null -> {
                        item(key = "search_error") {
                            ExpressiveEmptyState(
                                icon = Icons.Rounded.ErrorOutline,
                                title = stringResource(R.string.explore_error_title),
                                body = uiState.searchError.orEmpty(),
                                action = {
                                    Button(
                                        onClick = viewModel::retrySearch,
                                        shapes = ButtonDefaults.shapes(),
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.explore_retry), fontWeight = FontWeight.Bold)
                                    }
                                },
                            )
                        }
                    }

                    !uiState.isSearching && uiState.searchResults.isEmpty() -> {
                        item(key = "search_empty") {
                            ExpressiveEmptyState(
                                icon = Icons.Rounded.SearchOff,
                                title = stringResource(R.string.explore_empty_results_title),
                                body = stringResource(R.string.explore_empty_results_body, uiState.query.trim()),
                            )
                        }
                    }

                    uiState.searchResults.isNotEmpty() -> {
                        val topResult = uiState.searchResults.first()
                        val topEnrichment = uiState.enrichmentFor(topResult)
                        item(key = "top_result") {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = if (uiState.searchResults.size == 1) {
                                        stringResource(R.string.explore_results_count_one, 1)
                                    } else {
                                        stringResource(R.string.explore_results_count_many, uiState.searchResults.size)
                                    },
                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 4.dp),
                                )
                                ExploreTopResultCard(
                                    item = topResult,
                                    enrichment = topEnrichment,
                                    entry = uiState.libraryEntriesMap[topResult.malId],
                                    titleLanguage = uiState.titleLanguage,
                                    onClick = { onOpenDetail(topResult.malId, topResult.mediaType) },
                                    onQuickAdd = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.quickAdd(topResult)
                                    },
                                )
                            }
                        }

                        val remaining = uiState.searchResults.drop(1)
                        itemsIndexed(
                            items = remaining,
                            key = { _, item -> "res_${item.mediaType}_${item.malId}" },
                        ) { index, item ->
                            ExploreResultRow(
                                item = item,
                                index = index,
                                count = remaining.size,
                                enrichment = uiState.enrichmentFor(item),
                                entry = uiState.libraryEntriesMap[item.malId],
                                titleLanguage = uiState.titleLanguage,
                                onClick = { onOpenDetail(item.malId, item.mediaType) },
                                onQuickAdd = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.quickAdd(item)
                                },
                                modifier = Modifier
                                    .padding(horizontal = 16.dp)
                                    .padding(top = if (index == 0) 14.dp else ListItemDefaults.SegmentedGap),
                            )
                        }
                    }
                }
            } else {
                // Idle Browse Experience (OpenStream SearchScreen + GenreWall)
                if (uiState.recentSearches.isNotEmpty()) {
                    item(key = "recent_searches") {
                        RecentSearchesSection(
                            recent = uiState.recentSearches,
                            onSelect = { query ->
                                focusManager.clearFocus()
                                viewModel.submitSearch(query)
                            },
                            onRemove = viewModel::removeRecentSearch,
                            onClearAll = viewModel::clearRecentSearches,
                        )
                    }
                }

                // Cinematic Artwork-Backed Rankings Section (OpenStream RankedPosterCard numerals!)
                item(key = "rankings") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(top = 24.dp),
                    ) {
                        SectionHeader(
                            title = stringResource(
                                if (uiState.mediaType == MediaType.ANIME) {
                                    R.string.explore_rankings_anime_title
                                } else {
                                    R.string.explore_rankings_manga_title
                                },
                            ),
                            onActionClick = if (uiState.mediaType == MediaType.ANIME) {
                                { onOpenSeasonalChart(uiState.seasonalYear, uiState.seasonalSeason) }
                            } else {
                                null
                            },
                        )

                        ExpressiveChoicePills(
                            options = ExploreViewModel.rankingIdsFor(uiState.mediaType),
                            selected = uiState.selectedRanking,
                            label = { id -> rankingLabel(id, uiState.mediaType) },
                            onSelect = viewModel::selectRanking,
                        )

                        if (uiState.rankingError != null && uiState.rankingItems.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.explore_rankings_error),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f),
                                )
                                FilledTonalButton(onClick = viewModel::retryRankings) {
                                    Text(stringResource(R.string.explore_retry))
                                }
                            }
                        }

                        val fade = ExpressiveMotion.finiteEffectsSpec()
                        AnimatedContent(
                            targetState = Triple(uiState.isLoadingRankings, uiState.rankingError, uiState.rankingItems),
                            transitionSpec = { fadeIn(fade) togetherWith fadeOut(fade) },
                            label = "exploreRankingsContent",
                        ) { (isLoading, error, items) ->
                            when {
                                isLoading && items.isEmpty() -> {
                                    MediaRailSkeleton(cardWidth = 132.dp)
                                }

                                error != null && items.isEmpty() -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.explore_rankings_error),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f),
                                        )
                                        FilledTonalButton(onClick = viewModel::retryRankings) {
                                            Text(stringResource(R.string.explore_retry))
                                        }
                                    }
                                }

                                items.isNotEmpty() -> {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = AniArcSpacing.ScreenHorizontal),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        itemsIndexed(
                                            items = items.take(12),
                                            key = { _, item -> "rank_${item.mediaType}_${item.malId}" },
                                        ) { index, item ->
                                            val enrichment = uiState.enrichmentFor(item)
                                            RankedPosterCard(
                                                rank = index + 1,
                                                malId = item.malId,
                                                title = item.displayTitle(uiState.titleLanguage),
                                                posterUrl = enrichment?.hdCoverUrl ?: item.posterUrl,
                                                coverAccentHex = enrichment?.coverAccentHex,
                                                posterWidth = 132.dp,
                                                onClick = { onOpenDetail(item.malId, item.mediaType) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // OpenStream GenreWall — full-width Seasonal Hero + asymmetric alternating candy bento tiles
                item(key = "genre_wall") {
                    val topSeasonal = uiState.seasonalItems.firstOrNull()
                    val topSeasonalArt = topSeasonal?.let {
                        val enrich = uiState.enrichmentFor(it)
                        enrich?.bannerUrl
                            ?: enrich?.hdCoverUrl
                            ?: it.posterUrl
                    }
                    val seasonalLabel = seasonLabel(uiState.seasonalSeason, uiState.seasonalYear)
                    val artPool = remember(uiState.rankingItems, uiState.enrichmentsMap) {
                        uiState.rankingItems.mapNotNull { item ->
                            val enrich = uiState.enrichmentFor(item)
                            enrich?.bannerUrl ?: enrich?.hdCoverUrl ?: item.posterUrl
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(top = 28.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.explore_categories_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .padding(start = 4.dp, bottom = 4.dp)
                                .semantics { heading() },
                        )

                        // Full-width hero tile for Seasonal Chart
                        MeltingBentoTile(
                            title = stringResource(R.string.explore_seasonal_title),
                            subtitle = if (topSeasonal != null) {
                                "$seasonalLabel • ${topSeasonal.displayTitle(uiState.titleLanguage)}"
                            } else {
                                seasonalLabel
                            },
                            icon = Icons.Rounded.CalendarMonth,
                            seedColor = GenreSeedSeason,
                            imageUrl = topSeasonalArt,
                            height = 152.dp,
                            cornerRadius = 38.dp,
                            isHero = true,
                            onClick = { onOpenSeasonalChart(uiState.seasonalYear, uiState.seasonalSeason) },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        // Asymmetric alternating pairs (OpenStream GenreWall rhythm: 1.25f : 1f)
                        EXPLORE_GENRE_TILES.chunked(2).forEachIndexed { rowIndex, pair ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                pair.forEachIndexed { colIndex, tile ->
                                    val isWide = pair.size == 2 && colIndex == rowIndex % 2
                                    val artUrl = if (artPool.isNotEmpty()) {
                                        artPool[(rowIndex * 2 + colIndex + 1) % artPool.size]
                                    } else {
                                        null
                                    }
                                    MeltingBentoTile(
                                        title = stringResource(tile.labelRes),
                                        subtitle = null,
                                        icon = tile.icon,
                                        seedColor = tile.seedColor,
                                        imageUrl = artUrl,
                                        height = 114.dp,
                                        cornerRadius = 28.dp,
                                        isHero = false,
                                        onClick = {
                                            focusManager.clearFocus()
                                            viewModel.submitSearch(tile.query)
                                        },
                                        modifier = Modifier.weight(if (isWide) 1.25f else 1f),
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

@Composable
private fun MeltingBentoTile(
    title: String,
    subtitle: String?,
    icon: ImageVector,
    seedColor: Color,
    imageUrl: String?,
    height: Dp,
    cornerRadius: Dp,
    isHero: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    SeedColorTheme(seedColor = seedColor) {
        val scheme = MaterialTheme.colorScheme
        val container = scheme.primaryContainer
        val content = scheme.onPrimaryContainer
        Surface(
            onClick = onClick,
            interactionSource = interaction,
            shape = RoundedCornerShape(cornerRadius),
            color = container,
            contentColor = content,
            modifier = modifier
                .height(height)
                .expressiveSquish(interaction, 0.96f),
        ) {
            Box(Modifier.fillMaxSize()) {
                if (!imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .fillMaxWidth(if (isHero) 0.78f else 0.72f)
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        0f to Color.Transparent,
                                        0.72f to Color.Black,
                                    ),
                                    blendMode = BlendMode.DstIn,
                                )
                            },
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.25f to Color.Transparent,
                                    1f to container.copy(alpha = 0.88f),
                                ),
                            ),
                    )
                }

                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = content.copy(alpha = 0.9f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp)
                        .size(if (isHero) 28.dp else 22.dp),
                )

                if (isHero) {
                    Surface(
                        shape = CircleShape,
                        color = scheme.primary,
                        contentColor = scheme.onPrimary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp)
                            .size(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = title,
                        style = if (isHero) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = content.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecentSearchesSection(
    recent: List<String>,
    onSelect: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClearAll: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 18.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.explore_recent_searches),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp),
            )
            TextButton(onClick = onClearAll) {
                Text(stringResource(R.string.explore_clear_all), fontWeight = FontWeight.Bold)
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            recent.forEach { query ->
                InputChip(
                    selected = false,
                    onClick = { onSelect(query) },
                    shape = CircleShape,
                    colors = InputChipDefaults.inputChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                    border = null,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    trailingIcon = {
                        Surface(
                            onClick = { onRemove(query) },
                            shape = CircleShape,
                            color = Color.Transparent,
                            modifier = Modifier.size(20.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.explore_remove_recent_cd, query),
                                modifier = Modifier.padding(2.dp),
                            )
                        }
                    },
                    label = { Text(query, fontWeight = FontWeight.Medium) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExploreTopResultCard(
    item: MediaItem,
    enrichment: AiringEnrichment?,
    entry: UserEntry?,
    titleLanguage: TitleLanguage,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit,
) {
    val displayTitle = item.displayTitle(titleLanguage)
    val bannerUrl = enrichment?.bannerUrl ?: enrichment?.hdCoverUrl ?: item.posterUrl
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .expressiveSquish(interaction, 0.97f),
    ) {
        Box(Modifier.fillMaxSize()) {
            MediaArtwork(
                malId = item.malId,
                imageUrl = bannerUrl,
                contentDescription = displayTitle,
                coverAccentHex = enrichment?.coverAccentHex,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.1f to Color.Transparent,
                            1f to MaterialTheme.colorScheme.scrim.copy(alpha = 0.88f),
                        ),
                    ),
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(18.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        color = OnScrimColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = buildList {
                        item.meanScore?.let { add("★ ${String.format(java.util.Locale.US, "%.2f", it)}") }
                        if (item.format.isNotBlank()) add(formatMediaFormatLabel(item.format))
                        item.releaseYear?.let { add(it.toString()) }
                    }.joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = OnScrimColor.copy(alpha = 0.82f),
                        )
                    }
                }
                if (entry != null) {
                    Surface(
                        shape = CircleShape,
                        color = statusColor(entry.status).copy(alpha = 0.92f),
                    ) {
                        Text(
                            text = formatStatusLabel(entry.status, item.mediaType),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                } else {
                    Button(
                        onClick = onQuickAdd,
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("explore_add_${item.malId}"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.explore_add_btn), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExploreResultRow(
    item: MediaItem,
    index: Int,
    count: Int,
    enrichment: AiringEnrichment?,
    entry: UserEntry?,
    titleLanguage: TitleLanguage,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayTitle = item.displayTitle(titleLanguage)
    val posterUrl = enrichment?.hdCoverUrl ?: item.posterUrl
    val shape = ListItemDefaults.segmentedShapes(index = index, count = count).shape

    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(82.dp)
                    .clip(RoundedCornerShape(14.dp)),
            ) {
                MediaArtwork(
                    malId = item.malId,
                    imageUrl = posterUrl,
                    contentDescription = displayTitle,
                    coverAccentHex = enrichment?.coverAccentHex,
                    crossfadeMs = 0,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = buildList {
                    if (item.format.isNotBlank()) add(formatMediaFormatLabel(item.format))
                    item.releaseYear?.let { add(it.toString()) }
                    item.totalUnits?.let { units ->
                        add(if (item.mediaType == MediaType.ANIME) "$units ep" else "$units ch")
                    }
                }.joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item.meanScore?.let { score ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = String.format(java.util.Locale.US, "%.2f", score),
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (entry != null) {
                Surface(
                    shape = CircleShape,
                    color = statusColor(entry.status).copy(alpha = 0.16f),
                ) {
                    Text(
                        text = formatStatusLabel(entry.status, item.mediaType),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor(entry.status),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            } else {
                FilledTonalButton(
                    onClick = onQuickAdd,
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .testTag("explore_add_${item.malId}"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.explore_add_btn),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun rankingLabel(id: String, type: MediaType): String = when (id) {
    ExploreViewModel.RANKING_AIRING -> stringResource(R.string.explore_ranking_airing_anime)
    ExploreViewModel.RANKING_UPCOMING -> stringResource(R.string.explore_ranking_upcoming_anime)
    ExploreViewModel.RANKING_ALL -> stringResource(R.string.explore_ranking_all_anime)
    ExploreViewModel.RANKING_MANGA -> stringResource(R.string.explore_ranking_airing_manga)
    ExploreViewModel.RANKING_NOVELS -> stringResource(R.string.explore_ranking_upcoming_manga)
    ExploreViewModel.RANKING_MANHWA -> stringResource(R.string.explore_ranking_all_manga)
    else -> stringResource(
        if (type == MediaType.ANIME) R.string.explore_ranking_popular_anime else R.string.explore_ranking_popular_manga,
    )
}

@Composable
private fun seasonLabel(season: String, year: Int): String = when (season.lowercase()) {
    ExploreViewModel.SEASON_SPRING -> stringResource(R.string.explore_season_spring_year, year)
    ExploreViewModel.SEASON_SUMMER -> stringResource(R.string.explore_season_summer_year, year)
    ExploreViewModel.SEASON_FALL -> stringResource(R.string.explore_season_fall_year, year)
    else -> stringResource(R.string.explore_season_winter_year, year)
}
