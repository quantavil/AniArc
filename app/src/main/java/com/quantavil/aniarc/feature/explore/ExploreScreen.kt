package com.quantavil.aniarc.feature.explore

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ExpressiveEmptyState
import com.quantavil.aniarc.core.designsystem.components.ExpressivePageHeader
import com.quantavil.aniarc.core.designsystem.components.MediaOmnibox
import com.quantavil.aniarc.core.designsystem.components.isDarkPage
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedAction
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedAdventure
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedComedy
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedDrama
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedFantasy
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedMecha
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedMystery
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedRomance
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedSciFi
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedSeason
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedSliceOfLife
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedSuspense
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.AnimeSeason
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.OpenDetailCallback
import com.quantavil.aniarc.core.domain.model.TrackerProvider

@Immutable
private data class ExploreGenreTileData(val matchName: String, val labelRes: Int, val icon: ImageVector, val seedColor: Color)

private val EXPLORE_GENRE_TILES_MAL: List<ExploreGenreTileData> = listOf(
    ExploreGenreTileData("Action", R.string.explore_category_action, Icons.Rounded.LocalFireDepartment, GenreSeedAction),
    ExploreGenreTileData("Fantasy", R.string.explore_category_fantasy, Icons.Rounded.AutoAwesome, GenreSeedFantasy),
    ExploreGenreTileData("Sci-Fi", R.string.explore_category_scifi, Icons.Rounded.RocketLaunch, GenreSeedSciFi),
    ExploreGenreTileData("Romance", R.string.explore_category_romance, Icons.Rounded.Favorite, GenreSeedRomance),
    ExploreGenreTileData("Mystery", R.string.explore_category_mystery, Icons.Rounded.Psychology, GenreSeedMystery),
    ExploreGenreTileData("Slice of Life", R.string.explore_category_slice, Icons.Rounded.Coffee, GenreSeedSliceOfLife),
    ExploreGenreTileData("Adventure", R.string.explore_category_adventure, Icons.Rounded.Explore, GenreSeedAdventure),
    ExploreGenreTileData("Comedy", R.string.explore_category_comedy, Icons.Rounded.SentimentVerySatisfied, GenreSeedComedy),
    ExploreGenreTileData("Drama", R.string.explore_category_drama, Icons.Rounded.TheaterComedy, GenreSeedDrama),
    ExploreGenreTileData("Suspense", R.string.explore_category_suspense, Icons.Rounded.Visibility, GenreSeedSuspense),
)

private val EXPLORE_GENRE_TILES_ANILIST: List<ExploreGenreTileData> = EXPLORE_GENRE_TILES_MAL.map { tile ->
    if (tile.matchName == "Suspense") {
        tile.copy(matchName = "Thriller", labelRes = R.string.explore_category_thriller)
    } else {
        tile
    }
}

private val EXPLORE_GENRE_MATCH_NAMES_MAL: List<String> = EXPLORE_GENRE_TILES_MAL.map { it.matchName }
private val EXPLORE_GENRE_MATCH_NAMES_ANILIST: List<String> = EXPLORE_GENRE_TILES_ANILIST.map { it.matchName }

private val EXPLORE_GENRE_TILE_ROWS_MAL: List<List<ExploreGenreTileData>> =
    EXPLORE_GENRE_TILES_MAL.chunked(2)
private val EXPLORE_GENRE_TILE_ROWS_ANILIST: List<List<ExploreGenreTileData>> =
    EXPLORE_GENRE_TILES_ANILIST.chunked(2)

private val DOCK_CLEARANCE = 112.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExploreScreen(
    onOpenDetail: OpenDetailCallback,
    onOpenSeasonalChart: (Int, String) -> Unit,
    onOpenRankings: (MediaType, String) -> Unit,
    onOpenGenreBrowse: (MediaType, Int?, String?) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
    viewModel: ExploreViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    val darkPage = isDarkPage

    QuickAddSnackbarEffect(
        events = viewModel.events,
        snackbarHostState = snackbarHostState,
        onOpenDetail = onOpenDetail,
    )

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var isSearchFocused by remember { mutableStateOf(false) }
    val trimmedQuery = uiState.query.trim()
    val isSearchActive = trimmedQuery.isNotEmpty()
    val matchingRecent = remember(uiState.recentSearches, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            uiState.recentSearches
        } else {
            uiState.recentSearches.filter {
                it.contains(trimmedQuery, ignoreCase = true) && !it.equals(trimmedQuery, ignoreCase = true)
            }
        }
    }
    val showRecentDropdown = isSearchFocused && matchingRecent.isNotEmpty() &&
        (!isSearchActive || uiState.isSearching || uiState.searchResults.isEmpty())
    val searchPlaceholder = stringResource(
        if (uiState.mediaType == MediaType.ANIME) {
            R.string.explore_search_placeholder_anime
        } else {
            R.string.explore_search_placeholder_manga
        },
    )

    LaunchedEffect(Unit) {
        val currentSeason = AnimeSeason.current()
        viewModel.initializeSeasonalChart(currentSeason.year, currentSeason.season)
    }

    LaunchedEffect(isActive) {
        if (!isActive && isSearchFocused) {
            focusManager.clearFocus(force = true)
            isSearchFocused = false
        }
    }

    BackHandler(enabled = isActive && isSearchFocused) {
        focusManager.clearFocus()
    }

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
            item(key = "header", contentType = "header") {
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
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = stringResource(R.string.explore_settings_cd),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                    )

                    MediaOmnibox(
                        query = uiState.query,
                        mediaType = uiState.mediaType,
                        placeholder = searchPlaceholder,
                        clearContentDescription = stringResource(R.string.explore_search_clear_cd),
                        isFocused = isSearchFocused,
                        onFocusChange = { isSearchFocused = it },
                        onQueryChange = viewModel::onQueryChange,
                        onClearSearch = viewModel::clearQuery,
                        onSelectMediaType = viewModel::onMediaTypeChange,
                        onSearch = {
                            viewModel.submitSearch()
                            focusManager.clearFocus()
                        },
                        inputTestTag = "explore_search_input",
                        animeSegmentTestTag = "explore_segment_anime",
                        mangaSegmentTestTag = "explore_segment_manga",
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )

                    AnimatedVisibility(
                        visible = showRecentDropdown,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        RecentSearchesDropdown(
                            recent = matchingRecent,
                            highlightQuery = trimmedQuery,
                            onSelect = { query ->
                                focusManager.clearFocus()
                                viewModel.submitSearch(query)
                            },
                            onFill = { query ->
                                viewModel.onQueryChange(query)
                            },
                            onRemove = viewModel::removeRecentSearch,
                            onClearAll = viewModel::clearRecentSearches,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(top = 8.dp),
                        )
                    }
                }
            }

            if (isSearchActive) {
                item(key = "search_indicator", contentType = "search_indicator") {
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
                    uiState.hasSearchError -> {
                        item(key = "search_error", contentType = "search_error") {
                            ExpressiveEmptyState(
                                icon = Icons.Rounded.ErrorOutline,
                                title = stringResource(R.string.explore_error_title),
                                body = uiState.searchError ?: stringResource(R.string.explore_search_error_body),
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
                        item(key = "search_empty", contentType = "search_empty") {
                            ExpressiveEmptyState(
                                icon = Icons.Rounded.SearchOff,
                                title = stringResource(R.string.explore_empty_results_title),
                                body = stringResource(R.string.explore_empty_results_body, uiState.query.trim()),
                            )
                        }
                    }

                    uiState.searchResults.isNotEmpty() -> {
                        item(key = "results_count", contentType = "results_count") {
                            Text(
                                text = pluralStringResource(
                                    R.plurals.explore_results_count,
                                    uiState.searchResults.size,
                                    uiState.searchResults.size,
                                ),
                                style = MaterialTheme.typography.labelLarge.tabular(),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                            )
                        }

                        val distinctResults = uiState.searchResults.distinctBy { it.mediaKey to it.mediaType }
                        itemsIndexed(
                            items = distinctResults,
                            key = { _, item -> "res_${item.mediaType}_${item.mediaKey}" },
                            contentType = { _, _ -> "search_result" },
                        ) { index, item ->
                            ExploreResultRow(
                                item = item,
                                index = index,
                                count = distinctResults.size,
                                enrichment = uiState.enrichmentFor(item),
                                entry = uiState.libraryEntriesMap[item.mediaKey],
                                titleLanguage = uiState.titleLanguage,
                                onClick = { onOpenDetail(item.malId, item.mediaType, item.mediaKey, item.anilistId) },
                                onQuickAdd = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.quickAdd(item)
                                },
                                modifier = Modifier
                                    .padding(horizontal = 16.dp)
                                    .padding(top = if (index == 0) 4.dp else ListItemDefaults.SegmentedGap),
                            )
                        }
                    }
                }
            } else if (!isSearchFocused || matchingRecent.isEmpty()) {
                // Idle Browse Experience (OpenStream SearchScreen + GenreWall)
                // Recent searches only appear in the Google/Chrome-style dropdown when the search bar is focused.
                item(key = "genre_wall", contentType = "genre_wall") {
                    val seasonalLabel = seasonLabel(uiState.seasonalSeason, uiState.seasonalYear)
                    val isAniList = uiState.activeTracker == TrackerProvider.ANILIST
                    val genreMatchNames = if (isAniList) EXPLORE_GENRE_MATCH_NAMES_ANILIST else EXPLORE_GENRE_MATCH_NAMES_MAL
                    val genreTileRows = if (isAniList) EXPLORE_GENRE_TILE_ROWS_ANILIST else EXPLORE_GENRE_TILE_ROWS_MAL
                    val artworkKey = uiState.mediaType to uiState.activeTracker
                    val seasonKey = "${uiState.seasonalYear}_${uiState.seasonalSeason}"
                    val previousArtwork = uiState.cachedTileArtwork[artworkKey]
                    val tileArtwork = remember(
                        artworkKey,
                        previousArtwork,
                        uiState.seasonalItems,
                        uiState.cachedArtworkItems,
                        uiState.enrichmentsMap,
                    ) {
                        if (previousArtwork != null && previousArtwork.isCompleteFor(genreMatchNames)) {
                            previousArtwork
                        } else {
                            val fresh = resolveExploreTileArtwork(
                                mediaType = uiState.mediaType,
                                seasonalItems = uiState.seasonalItems,
                                cachedArtworkItems = uiState.cachedArtworkItems,
                                enrichmentsMap = uiState.enrichmentsMap,
                                genreMatchNames = genreMatchNames,
                            )
                            mergeStableExploreTileArtwork(previousArtwork, fresh)
                        }
                    }

                    LaunchedEffect(artworkKey, seasonKey, tileArtwork) {
                        val hasAnyArt = tileArtwork.seasonal != null ||
                            tileArtwork.rankings != null ||
                            tileArtwork.genreArts.isNotEmpty()
                        if (hasAnyArt && tileArtwork != previousArtwork) {
                            viewModel.persistTileArtwork(
                                mediaType = uiState.mediaType,
                                tracker = uiState.activeTracker,
                                seasonKey = seasonKey,
                                artwork = tileArtwork,
                            )
                        }
                    }

                    val dividerStart = MaterialTheme.colorScheme.primary.copy(alpha = 0.34f)
                    val dividerMid = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
                    val dividerEnd = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.12f)

                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(top = 20.dp),
                    ) {
                        // Dual launch cards: Seasonal + Rankings
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            GenreBentoTile(
                                title = stringResource(R.string.explore_seasonal_card_title),
                                subtitle = seasonalLabel,
                                icon = Icons.Rounded.CalendarMonth,
                                seedColor = GenreSeedSeason,
                                dark = darkPage,
                                art = tileArtwork.seasonal,
                                height = 122.dp,
                                cornerRadius = 28.dp,
                                onClick = { onOpenSeasonalChart(uiState.seasonalYear, uiState.seasonalSeason) },
                                modifier = Modifier.weight(1f),
                            )
                            GenreBentoTile(
                                title = stringResource(R.string.explore_rankings_card_title),
                                subtitle = stringResource(R.string.explore_rankings_card_subtitle),
                                icon = Icons.Rounded.Leaderboard,
                                seedColor = GenreSeedMecha,
                                dark = darkPage,
                                art = tileArtwork.rankings,
                                height = 122.dp,
                                cornerRadius = 28.dp,
                                onClick = {
                                    onOpenRankings(
                                        uiState.mediaType,
                                        RankingCategories.rankingIdsFor(uiState.mediaType).first(),
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }

                        // Subtle gradient divider separating primary launchers from Genres.
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 2.dp)
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        0f to dividerStart,
                                        0.45f to dividerMid,
                                        1f to dividerEnd,
                                    ),
                                ),
                        )

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.explore_categories_title),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.semantics { heading() },
                            )
                            TextButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    onOpenGenreBrowse(uiState.mediaType, null, null)
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.genres_all_btn),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

                        // Asymmetric alternating pairs (OpenStream GenreWall rhythm: 1.25f : 1f)
                        genreTileRows.forEachIndexed { rowIndex, pair ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                pair.forEachIndexed { colIndex, tile ->
                                    val isWide = pair.size == 2 && colIndex == rowIndex % 2
                                    val label = stringResource(tile.labelRes)
                                    GenreBentoTile(
                                        title = label,
                                        icon = tile.icon,
                                        seedColor = tile.seedColor,
                                        dark = darkPage,
                                        art = tileArtwork.genreArts[tile.matchName],
                                        height = 114.dp,
                                        cornerRadius = 28.dp,
                                        onClick = {
                                            focusManager.clearFocus()
                                            onOpenGenreBrowse(
                                                uiState.mediaType,
                                                null,
                                                tile.matchName,
                                            )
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
private fun RecentSearchesDropdown(
    recent: List<String>,
    highlightQuery: String,
    onSelect: (String) -> Unit,
    onFill: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            recent.forEachIndexed { index, query ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(query) }
                        .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                        .heightIn(min = 44.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    val annotated = remember(query, highlightQuery) {
                        val idx = if (highlightQuery.isNotEmpty()) {
                            query.indexOf(highlightQuery, ignoreCase = true)
                        } else {
                            -1
                        }
                        if (idx >= 0) {
                            buildAnnotatedString {
                                append(query.substring(0, idx))
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                    append(query.substring(idx, idx + highlightQuery.length))
                                }
                                append(query.substring(idx + highlightQuery.length))
                            }
                        } else {
                            buildAnnotatedString { append(query) }
                        }
                    }

                    Text(
                        text = annotated,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )

                    IconButton(
                        onClick = { onRemove(query) },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.explore_remove_recent_cd, query),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    IconButton(
                        onClick = { onFill(query) },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NorthWest,
                            contentDescription = stringResource(R.string.explore_fill_recent_cd, query),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                if (index < recent.lastIndex) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                        modifier = Modifier.padding(start = 60.dp, end = 16.dp),
                    )
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.explore_recent_searches),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onClearAll) {
                    Text(
                        text = stringResource(R.string.explore_clear_all),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun seasonLabel(season: String, year: Int): String = when (season.lowercase()) {
    ExploreViewModel.SEASON_SPRING -> stringResource(R.string.explore_season_spring_year, year)
    ExploreViewModel.SEASON_SUMMER -> stringResource(R.string.explore_season_summer_year, year)
    ExploreViewModel.SEASON_FALL -> stringResource(R.string.explore_season_fall_year, year)
    else -> stringResource(R.string.explore_season_winter_year, year)
}
