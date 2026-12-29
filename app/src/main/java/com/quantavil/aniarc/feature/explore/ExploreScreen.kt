package com.quantavil.aniarc.feature.explore

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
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
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.FormatChipPill
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.MediaPosterCard
import com.quantavil.aniarc.core.designsystem.components.MediaRailSkeleton
import com.quantavil.aniarc.core.designsystem.components.ScoreBadge
import com.quantavil.aniarc.core.designsystem.components.SectionHeader
import com.quantavil.aniarc.core.designsystem.components.SkeletonBox
import com.quantavil.aniarc.core.designsystem.components.StatusBadge
import com.quantavil.aniarc.core.designsystem.components.pressScale
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimMid
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.OnScrimMutedColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry

@Immutable
private data class BrowseCategory(
    val query: String,
    val titleRes: Int,
    val subtitleRes: Int,
    val icon: ImageVector,
    val tone: CategoryTone,
)

private enum class CategoryTone {
    PRIMARY,
    SECONDARY,
    TERTIARY,
}

private val BrowseCategories: List<BrowseCategory> = listOf(
    BrowseCategory("Action", R.string.explore_category_action, R.string.explore_category_action_sub, Icons.Rounded.SportsMartialArts, CategoryTone.PRIMARY),
    BrowseCategory("Fantasy", R.string.explore_category_fantasy, R.string.explore_category_fantasy_sub, Icons.Rounded.AutoAwesome, CategoryTone.SECONDARY),
    BrowseCategory("Sci-Fi", R.string.explore_category_scifi, R.string.explore_category_scifi_sub, Icons.Rounded.RocketLaunch, CategoryTone.TERTIARY),
    BrowseCategory("Romance", R.string.explore_category_romance, R.string.explore_category_romance_sub, Icons.Rounded.Favorite, CategoryTone.TERTIARY),
    BrowseCategory("Mystery", R.string.explore_category_mystery, R.string.explore_category_mystery_sub, Icons.Rounded.Visibility, CategoryTone.PRIMARY),
    BrowseCategory("Slice of Life", R.string.explore_category_slice, R.string.explore_category_slice_sub, Icons.Rounded.Coffee, CategoryTone.SECONDARY),
    BrowseCategory("Adventure", R.string.explore_category_adventure, R.string.explore_category_adventure_sub, Icons.Rounded.Explore, CategoryTone.SECONDARY),
    BrowseCategory("Comedy", R.string.explore_category_comedy, R.string.explore_category_comedy_sub, Icons.Rounded.SentimentVerySatisfied, CategoryTone.PRIMARY),
    BrowseCategory("Drama", R.string.explore_category_drama, R.string.explore_category_drama_sub, Icons.Rounded.LocalFireDepartment, CategoryTone.TERTIARY),
    BrowseCategory("Thriller", R.string.explore_category_thriller, R.string.explore_category_thriller_sub, Icons.Rounded.Psychology, CategoryTone.PRIMARY),
)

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

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            ExploreHeader(
                onOpenSettings = onOpenSettings,
                modifier = Modifier.padding(
                    start = AniArcSpacing.ScreenHorizontal,
                    end = AniArcSpacing.ScreenHorizontal,
                    top = 8.dp,
                    bottom = 12.dp,
                ),
            )

            PillSearchBar(
                query = uiState.query,
                mediaType = uiState.mediaType,
                onQueryChange = viewModel::onQueryChange,
                onClear = {
                    viewModel.clearQuery()
                    focusManager.clearFocus()
                },
                onSearch = {
                    focusManager.clearFocus()
                    viewModel.submitSearch()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AniArcSpacing.ScreenHorizontal),
            )

            MediaScopeToggle(
                selectedType = uiState.mediaType,
                onSelect = viewModel::onMediaTypeChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = AniArcSpacing.ScreenHorizontal,
                        vertical = 12.dp,
                    ),
            )

            AnimatedContent(
                targetState = uiState.query.isBlank(),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "exploreContentMode",
                modifier = Modifier.weight(1f),
            ) { isIdle ->
                if (isIdle) {
                    ExploreIdleContent(
                        uiState = uiState,
                        onRecentClick = { recent ->
                            focusManager.clearFocus()
                            viewModel.submitSearch(recent)
                        },
                        onRemoveRecent = viewModel::removeRecentSearch,
                        onClearRecents = viewModel::clearRecentSearches,
                        onOpenSeasonalChart = onOpenSeasonalChart,
                        onSelectRanking = viewModel::selectRanking,
                        onRetryRankings = viewModel::retryRankings,
                        onCategoryClick = { query ->
                            focusManager.clearFocus()
                            viewModel.submitSearch(query)
                        },
                        onOpenDetail = onOpenDetail,
                        onQuickAdd = { item ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.quickAdd(item)
                        },
                    )
                } else {
                    ExploreSearchResultsContent(
                        uiState = uiState,
                        onRetry = viewModel::retrySearch,
                        onClearQuery = {
                            viewModel.clearQuery()
                            focusManager.clearFocus()
                        },
                        onOpenDetail = onOpenDetail,
                        onQuickAdd = { item ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.quickAdd(item)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ExploreHeader(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(R.string.explore_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        FilledTonalIconButton(
            onClick = onOpenSettings,
            shape = CircleShape,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier.size(44.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.explore_settings_cd),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun PillSearchBar(
    query: String,
    mediaType: MediaType,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val placeholder = if (mediaType == MediaType.ANIME) {
        stringResource(R.string.explore_search_placeholder_anime)
    } else {
        stringResource(R.string.explore_search_placeholder_manga)
    }
    Surface(
        shape = AniArcShapeTokens.Pill,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 1.dp,
        modifier = modifier.heightIn(min = 52.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp),
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("explore_search_input"),
                )
            }
            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.explore_search_clear_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaScopeToggle(
    selectedType: MediaType,
    onSelect: (MediaType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf(
        MediaType.ANIME to stringResource(R.string.explore_scope_anime),
        MediaType.MANGA to stringResource(R.string.explore_scope_manga),
    )
    SingleChoiceSegmentedButtonRow(modifier = modifier) {
        options.forEachIndexed { index, (type, label) ->
            SegmentedButton(
                selected = selectedType == type,
                onClick = { onSelect(type) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                },
            )
        }
    }
}

@Composable
private fun ExploreIdleContent(
    uiState: ExploreUiState,
    onRecentClick: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecents: () -> Unit,
    onOpenSeasonalChart: (Int, String) -> Unit,
    onSelectRanking: (String) -> Unit,
    onRetryRankings: () -> Unit,
    onCategoryClick: (String) -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    onQuickAdd: (MediaItem) -> Unit,
) {
    val topSeasonal = uiState.seasonalItems.firstOrNull()
    val categoryRows = remember { BrowseCategories.chunked(2) }

    LazyColumn(
        contentPadding = PaddingValues(top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(AniArcSpacing.SectionVertical),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (uiState.recentSearches.isNotEmpty()) {
            item(key = "recent_searches") {
                RecentSearchesSection(
                    searches = uiState.recentSearches,
                    onSearchClick = onRecentClick,
                    onRemoveClick = onRemoveRecent,
                    onClearAll = onClearRecents,
                )
            }
        }

        item(key = "featured_seasonal") {
            FeaturedSeasonalCard(
                featuredItem = topSeasonal,
                titleLanguage = uiState.titleLanguage,
                onOpenWinter = {
                    onOpenSeasonalChart(
                        ExploreViewModel.DEFAULT_SEASONAL_YEAR,
                        ExploreViewModel.SEASON_WINTER,
                    )
                },
                onOpenFall = {
                    onOpenSeasonalChart(
                        ExploreViewModel.FALL_PREVIEW_YEAR,
                        ExploreViewModel.SEASON_FALL,
                    )
                },
                modifier = Modifier.padding(horizontal = AniArcSpacing.ScreenHorizontal),
            )
        }

        item(key = "rankings") {
            RankingsSection(
                mediaType = uiState.mediaType,
                titleLanguage = uiState.titleLanguage,
                selectedRanking = uiState.selectedRanking,
                items = uiState.rankingItems,
                isLoading = uiState.isLoadingRankings,
                error = uiState.rankingError,
                libraryEntriesMap = uiState.libraryEntriesMap,
                onSelectRanking = onSelectRanking,
                onRetry = onRetryRankings,
                onOpenSeasonal = {
                    onOpenSeasonalChart(uiState.seasonalYear, uiState.seasonalSeason)
                },
                onOpenDetail = onOpenDetail,
                onQuickAdd = onQuickAdd,
            )
        }

        item(key = "categories_header") {
            SectionHeader(title = stringResource(R.string.explore_categories_title))
        }

        items(
            items = categoryRows,
            key = { row -> row.joinToString("-") { it.query } },
        ) { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AniArcSpacing.ScreenHorizontal),
            ) {
                row.forEach { category ->
                    BrowseCategoryCard(
                        category = category,
                        onClick = { onCategoryClick(category.query) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (row.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun RecentSearchesSection(
    searches: List<String>,
    onSearchClick: (String) -> Unit,
    onRemoveClick: (String) -> Unit,
    onClearAll: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AniArcSpacing.ScreenHorizontal),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.explore_recent_searches),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            TextButton(onClick = onClearAll) {
                Text(
                    text = stringResource(R.string.explore_clear_all),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = AniArcSpacing.ScreenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                items = searches,
                key = { it },
            ) { term ->
                val removeCd = stringResource(R.string.explore_remove_recent_cd, term)
                InputChip(
                    selected = false,
                    onClick = { onSearchClick(term) },
                    shape = AniArcShapeTokens.Chip,
                    label = {
                        Text(
                            text = term,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = removeCd,
                            modifier = Modifier
                                .size(InputChipDefaults.IconSize)
                                .clickable { onRemoveClick(term) },
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun FeaturedSeasonalCard(
    featuredItem: MediaItem?,
    titleLanguage: TitleLanguage,
    onOpenWinter: () -> Unit,
    onOpenFall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val subtitle = featuredItem?.let {
        stringResource(R.string.explore_seasonal_subtitle_with_top, it.displayTitle(titleLanguage))
    } ?: stringResource(R.string.explore_seasonal_subtitle_default)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interactionSource, targetScale = 0.985f)
            .clip(AniArcShapeTokens.HeroCard)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onOpenWinter,
            ),
    ) {
        MediaArtwork(
            malId = featuredItem?.malId ?: 202701,
            imageUrl = featuredItem?.posterUrl,
            contentDescription = null,
            isHero = true,
            modifier = Modifier
                .fillMaxWidth()
                .height(188.dp),
        )

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            HeroScrimMid.copy(alpha = 0.35f),
                            HeroScrimMid,
                            HeroScrimEnd,
                        ),
                    ),
                ),
        )

        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .matchParentSize()
                .padding(18.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(AniArcShapeTokens.Pill)
                    .background(OnScrimColor.copy(alpha = 0.18f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = OnScrimColor,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = stringResource(R.string.explore_seasonal_badge),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = OnScrimColor,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.explore_seasonal_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = OnScrimColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = OnScrimMutedColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = onOpenWinter,
                        shape = AniArcShapeTokens.Pill,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 38.dp),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.explore_season_winter_year,
                                ExploreViewModel.DEFAULT_SEASONAL_YEAR,
                            ),
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    FilledTonalButton(
                        onClick = onOpenFall,
                        shape = AniArcShapeTokens.Pill,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = OnScrimColor.copy(alpha = 0.2f),
                            contentColor = OnScrimColor,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 38.dp),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.explore_season_fall_year,
                                ExploreViewModel.FALL_PREVIEW_YEAR,
                            ),
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RankingsSection(
    mediaType: MediaType,
    titleLanguage: TitleLanguage,
    selectedRanking: String,
    items: List<MediaItem>,
    isLoading: Boolean,
    error: String?,
    libraryEntriesMap: Map<Int, UserEntry>,
    onSelectRanking: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenSeasonal: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    onQuickAdd: (MediaItem) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(
            title = if (mediaType == MediaType.ANIME) {
                stringResource(R.string.explore_rankings_anime_title)
            } else {
                stringResource(R.string.explore_rankings_manga_title)
            },
            actionLabel = if (mediaType == MediaType.ANIME) {
                stringResource(R.string.explore_rankings_see_season)
            } else {
                null
            },
            onActionClick = if (mediaType == MediaType.ANIME) onOpenSeasonal else null,
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = AniArcSpacing.ScreenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                items = ExploreViewModel.RANKING_IDS,
                key = { it },
            ) { rankingId ->
                FilterChip(
                    selected = selectedRanking == rankingId,
                    onClick = { onSelectRanking(rankingId) },
                    shape = AniArcShapeTokens.Chip,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    label = {
                        Text(
                            text = rankingLabel(rankingId, mediaType),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    },
                )
            }
        }

        when {
            isLoading && items.isEmpty() -> {
                MediaRailSkeleton(cardWidth = 136.dp)
            }

            error != null && items.isEmpty() -> {
                InlineStateCard(
                    icon = Icons.Rounded.ErrorOutline,
                    title = stringResource(R.string.explore_rankings_error),
                    body = error,
                    actionLabel = stringResource(R.string.explore_retry),
                    onAction = onRetry,
                    modifier = Modifier.padding(horizontal = AniArcSpacing.ScreenHorizontal),
                )
            }

            items.isEmpty() -> {
                Text(
                    text = stringResource(R.string.explore_rankings_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = AniArcSpacing.ScreenHorizontal),
                )
            }

            else -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = AniArcSpacing.ScreenHorizontal),
                    horizontalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter),
                ) {
                    items(
                        items = items,
                        key = { "${it.mediaType}-${it.malId}" },
                    ) { item ->
                        val entry = libraryEntriesMap[item.malId]
                        ExplorePosterRailItem(
                            item = item,
                            entry = entry,
                            titleLanguage = titleLanguage,
                            onOpenDetail = { onOpenDetail(item.malId, item.mediaType) },
                            onQuickAdd = { onQuickAdd(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExplorePosterRailItem(
    item: MediaItem,
    entry: UserEntry?,
    titleLanguage: TitleLanguage,
    onOpenDetail: () -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.width(136.dp),
    ) {
        MediaPosterCard(
            malId = item.malId,
            title = item.displayTitle(titleLanguage),
            posterUrl = item.posterUrl,
            mediaType = item.mediaType,
            meanScore = item.meanScore,
            userScore = entry?.score?.takeIf { it > 0 },
            progress = entry?.progress,
            totalUnits = item.totalUnits,
            status = entry?.status,
            syncState = entry?.syncState ?: SyncState.SYNCED,
            format = item.format,
            onClick = onOpenDetail,
            modifier = Modifier.fillMaxWidth(),
        )

        if (entry != null) {
            StatusBadge(
                status = entry.status,
                mediaType = item.mediaType,
                compact = true,
                onScrim = false,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            FilledTonalButton(
                onClick = onQuickAdd,
                shape = AniArcShapeTokens.Pill,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 36.dp)
                    .testTag("explore_add_${item.malId}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.explore_add_btn),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun BrowseCategoryCard(
    category: BrowseCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val (container, content, iconBg) = when (category.tone) {
        CategoryTone.PRIMARY -> Triple(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            MaterialTheme.colorScheme.onPrimaryContainer,
            MaterialTheme.colorScheme.primaryContainer,
        )

        CategoryTone.SECONDARY -> Triple(
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
            MaterialTheme.colorScheme.onSecondaryContainer,
            MaterialTheme.colorScheme.secondaryContainer,
        )

        CategoryTone.TERTIARY -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
            MaterialTheme.colorScheme.onTertiaryContainer,
            MaterialTheme.colorScheme.tertiaryContainer,
        )
    }

    Surface(
        shape = AniArcShapeTokens.PosterCard,
        color = container,
        modifier = modifier
            .heightIn(min = 96.dp)
            .pressScale(interactionSource)
            .clip(AniArcShapeTokens.PosterCard)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(AniArcShapeTokens.Chip)
                    .background(iconBg),
            ) {
                Icon(
                    imageVector = category.icon,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(19.dp),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(category.titleRes),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(category.subtitleRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ExploreSearchResultsContent(
    uiState: ExploreUiState,
    onRetry: () -> Unit,
    onClearQuery: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    onQuickAdd: (MediaItem) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = uiState.isSearching && uiState.searchResults.isNotEmpty()) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AniArcSpacing.ScreenHorizontal, vertical = 4.dp),
            )
        }

        when {
            uiState.isSearching && uiState.searchResults.isEmpty() -> {
                SearchResultsSkeleton()
            }

            uiState.searchError != null && uiState.searchResults.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = AniArcSpacing.ScreenHorizontal),
                ) {
                    InlineStateCard(
                        icon = Icons.Rounded.ErrorOutline,
                        title = stringResource(R.string.explore_error_title),
                        body = uiState.searchError,
                        actionLabel = stringResource(R.string.explore_retry),
                        onAction = onRetry,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 16.dp),
                    )
                }
            }

            !uiState.isSearching && uiState.searchResults.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = AniArcSpacing.ScreenHorizontal),
                ) {
                    InlineStateCard(
                        icon = Icons.Rounded.Search,
                        title = stringResource(R.string.explore_empty_results_title),
                        body = stringResource(R.string.explore_empty_results_body, uiState.query.trim()),
                        actionLabel = stringResource(R.string.explore_search_clear_cd),
                        onAction = onClearQuery,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 16.dp),
                    )
                }
            }

            else -> {
                val countLabel = if (uiState.searchResults.size == 1) {
                    stringResource(R.string.explore_results_count_one, uiState.searchResults.size)
                } else {
                    stringResource(R.string.explore_results_count_many, uiState.searchResults.size)
                }

                LazyColumn(
                    contentPadding = PaddingValues(
                        start = AniArcSpacing.ScreenHorizontal,
                        end = AniArcSpacing.ScreenHorizontal,
                        top = 4.dp,
                        bottom = 104.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(key = "results_count") {
                        Text(
                            text = countLabel,
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }

                    items(
                        items = uiState.searchResults,
                        key = { "${it.mediaType}-${it.malId}" },
                    ) { item ->
                        SearchResultCard(
                            item = item,
                            entry = uiState.libraryEntriesMap[item.malId],
                            titleLanguage = uiState.titleLanguage,
                            onClick = { onOpenDetail(item.malId, item.mediaType) },
                            onQuickAdd = { onQuickAdd(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultCard(
    item: MediaItem,
    entry: UserEntry?,
    titleLanguage: TitleLanguage,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val title = item.displayTitle(titleLanguage)
    val unitsLabel = item.totalUnits?.let { units ->
        if (item.mediaType == MediaType.ANIME) {
            stringResource(R.string.explore_units_anime, units)
        } else {
            stringResource(R.string.explore_units_manga, units)
        }
    }
    val inListDescription = stringResource(R.string.explore_in_list_badge)

    Surface(
        shape = AniArcShapeTokens.PosterCard,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interactionSource, targetScale = 0.985f)
            .clip(AniArcShapeTokens.PosterCard)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
        ) {
            MediaArtwork(
                malId = item.malId,
                imageUrl = item.posterUrl,
                contentDescription = title,
                crossfadeMs = 0,
                modifier = Modifier
                    .width(72.dp)
                    .aspectRatio(2f / 3f)
                    .clip(AniArcShapeTokens.Chip),
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 104.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (item.format.isNotBlank()) {
                        FormatChipPill(label = item.format, onScrim = false)
                    }
                    item.releaseYear?.let { year ->
                        Text(
                            text = year.toString(),
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!unitsLabel.isNullOrBlank()) {
                        Text(
                            text = unitsLabel,
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (item.genres.isNotEmpty()) {
                    Text(
                        text = item.genres.take(3).joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (item.meanScore != null && item.meanScore > 0f) {
                        ScoreBadge(
                            score = item.meanScore,
                            compact = true,
                            onScrim = false,
                        )
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    if (entry != null) {
                        StatusBadge(
                            status = entry.status,
                            mediaType = item.mediaType,
                            compact = true,
                            onScrim = false,
                            modifier = Modifier.semantics {
                                contentDescription = inListDescription
                            },
                        )
                    } else {
                        FilledTonalButton(
                            onClick = onQuickAdd,
                            shape = AniArcShapeTokens.Pill,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .testTag("explore_add_${item.malId}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.explore_add_btn),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultsSkeleton() {
    LazyColumn(
        contentPadding = PaddingValues(
            start = AniArcSpacing.ScreenHorizontal,
            end = AniArcSpacing.ScreenHorizontal,
            top = 8.dp,
            bottom = 104.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        userScrollEnabled = false,
        modifier = Modifier.fillMaxSize(),
    ) {
        items(6) {
            Surface(
                shape = AniArcShapeTokens.PosterCard,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(10.dp),
                ) {
                    SkeletonBox(
                        shape = AniArcShapeTokens.Chip,
                        modifier = Modifier
                            .width(72.dp)
                            .aspectRatio(2f / 3f),
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        SkeletonBox(
                            shape = AniArcShapeTokens.Chip,
                            modifier = Modifier
                                .fillMaxWidth(0.85f)
                                .height(16.dp),
                        )
                        SkeletonBox(
                            shape = AniArcShapeTokens.Chip,
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height(13.dp),
                        )
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            SkeletonBox(
                                shape = AniArcShapeTokens.Pill,
                                modifier = Modifier
                                    .width(58.dp)
                                    .height(24.dp),
                            )
                            SkeletonBox(
                                shape = AniArcShapeTokens.Pill,
                                modifier = Modifier
                                    .width(72.dp)
                                    .height(34.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineStateCard(
    icon: ImageVector,
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = AniArcShapeTokens.PosterCard,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(
                onClick = onAction,
                shape = AniArcShapeTokens.Pill,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun rankingLabel(rankingId: String, mediaType: MediaType): String = when (mediaType) {
    MediaType.ANIME -> when (rankingId) {
        ExploreViewModel.RANKING_AIRING -> stringResource(R.string.explore_ranking_airing_anime)
        ExploreViewModel.RANKING_UPCOMING -> stringResource(R.string.explore_ranking_upcoming_anime)
        ExploreViewModel.RANKING_ALL -> stringResource(R.string.explore_ranking_all_anime)
        ExploreViewModel.RANKING_POPULAR -> stringResource(R.string.explore_ranking_popular_anime)
        else -> rankingId
    }

    MediaType.MANGA -> when (rankingId) {
        ExploreViewModel.RANKING_AIRING -> stringResource(R.string.explore_ranking_airing_manga)
        ExploreViewModel.RANKING_UPCOMING -> stringResource(R.string.explore_ranking_upcoming_manga)
        ExploreViewModel.RANKING_ALL -> stringResource(R.string.explore_ranking_all_manga)
        ExploreViewModel.RANKING_POPULAR -> stringResource(R.string.explore_ranking_popular_manga)
        else -> rankingId
    }
}
