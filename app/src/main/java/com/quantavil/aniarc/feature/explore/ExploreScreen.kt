package com.quantavil.aniarc.feature.explore

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ExpressiveEmptyState
import com.quantavil.aniarc.core.designsystem.components.ExpressivePageHeader
import com.quantavil.aniarc.core.designsystem.components.MediaOmnibox
import com.quantavil.aniarc.core.designsystem.components.expressiveSquish
import com.quantavil.aniarc.core.designsystem.components.isDarkPage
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
import com.quantavil.aniarc.core.designsystem.theme.artworkColorScheme
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.AnimeSeason
import com.quantavil.aniarc.core.domain.model.MediaType

@Immutable
private data class ExploreGenreTileData(
    val animeGenreId: Int,
    val mangaGenreId: Int,
    val matchName: String,
    val labelRes: Int,
    val icon: ImageVector,
    val seedColor: Color,
) {
    fun genreIdFor(mediaType: MediaType): Int = if (mediaType == MediaType.ANIME) animeGenreId else mangaGenreId
}

@Immutable
private data class ExploreTileArtwork(
    val seasonalUrl: String?,
    val rankingsUrl: String?,
    val genreUrls: Map<String, String>,
)

private val EXPLORE_GENRE_TILES: List<ExploreGenreTileData> = listOf(
    ExploreGenreTileData(1, 1, "Action", R.string.explore_category_action, Icons.Rounded.LocalFireDepartment, GenreSeedAction),
    ExploreGenreTileData(10, 10, "Fantasy", R.string.explore_category_fantasy, Icons.Rounded.AutoAwesome, GenreSeedFantasy),
    ExploreGenreTileData(24, 24, "Sci-Fi", R.string.explore_category_scifi, Icons.Rounded.RocketLaunch, GenreSeedSciFi),
    ExploreGenreTileData(22, 22, "Romance", R.string.explore_category_romance, Icons.Rounded.Favorite, GenreSeedRomance),
    ExploreGenreTileData(7, 7, "Mystery", R.string.explore_category_mystery, Icons.Rounded.Psychology, GenreSeedMystery),
    ExploreGenreTileData(36, 36, "Slice of Life", R.string.explore_category_slice, Icons.Rounded.Coffee, GenreSeedSliceOfLife),
    ExploreGenreTileData(2, 2, "Adventure", R.string.explore_category_adventure, Icons.Rounded.Explore, GenreSeedSports),
    ExploreGenreTileData(4, 4, "Comedy", R.string.explore_category_comedy, Icons.Rounded.SentimentVerySatisfied, GenreSeedComedy),
    ExploreGenreTileData(8, 8, "Drama", R.string.explore_category_drama, Icons.Rounded.Visibility, GenreSeedHorror),
    // Suspense is 41 on Anime and 45 on Manga (41 on Manga is Seinen).
    ExploreGenreTileData(41, 45, "Suspense", R.string.explore_category_suspense, Icons.Rounded.SportsMartialArts, GenreSeedMystery),
)

private val EXPLORE_GENRE_TILE_ROWS: List<List<ExploreGenreTileData>> =
    EXPLORE_GENRE_TILES.chunked(2)

private val ALL_EXPLORE_TILE_SEEDS: List<Color> = listOf(
    GenreSeedSeason,
    GenreSeedAction,
    GenreSeedFantasy,
    GenreSeedSciFi,
    GenreSeedRomance,
    GenreSeedMystery,
    GenreSeedSliceOfLife,
    GenreSeedSports,
    GenreSeedComedy,
    GenreSeedHorror,
)

private val lightExploreTileSchemes: Map<Color, ColorScheme> by lazy {
    ALL_EXPLORE_TILE_SEEDS.associateWith { artworkColorScheme(it, dark = false) }
}

private val darkExploreTileSchemes: Map<Color, ColorScheme> by lazy {
    ALL_EXPLORE_TILE_SEEDS.associateWith { artworkColorScheme(it, dark = true) }
}

private val DOCK_CLEARANCE = 112.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExploreScreen(
    onOpenDetail: (Int, MediaType) -> Unit,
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
    val context = LocalContext.current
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

                        val distinctResults = uiState.searchResults.distinctBy { it.mediaType to it.malId }
                        itemsIndexed(
                            items = distinctResults,
                            key = { _, item -> "res_${item.mediaType}_${item.malId}" },
                            contentType = { _, _ -> "search_result" },
                        ) { index, item ->
                            ExploreResultRow(
                                item = item,
                                index = index,
                                count = distinctResults.size,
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
                    val tileArtwork = remember(uiState.seasonalItems, uiState.enrichmentsMap) {
                        val artPool = uiState.seasonalItems.mapNotNull { item ->
                            val enrich = uiState.enrichmentFor(item)
                            val url = enrich?.bannerUrl ?: enrich?.hdCoverUrl ?: item.posterUrl
                            url?.takeIf { it.isNotBlank() }?.let { item to it }
                        }
                        val usedUrls = HashSet<String>()
                        val seasonalUrl = artPool.firstOrNull()?.second?.also { usedUrls.add(it) }
                        val rankingsUrl = artPool.firstOrNull { it.second !in usedUrls }?.second?.also { usedUrls.add(it) }
                            ?: artPool.getOrNull(1)?.second
                        val urlsOnly = artPool.map { it.second }
                        val genreUrls = LinkedHashMap<String, String>(EXPLORE_GENRE_TILES.size)
                        EXPLORE_GENRE_TILES.forEachIndexed { index, tile ->
                            val matched = artPool.firstOrNull { (item, url) ->
                                url !in usedUrls && item.genres.any { it.equals(tile.matchName, ignoreCase = true) }
                            }?.second
                            val fallback = artPool.firstOrNull { it.second !in usedUrls }?.second
                                ?: if (urlsOnly.isNotEmpty()) urlsOnly[(index + 2) % urlsOnly.size] else null
                            val chosen = matched ?: fallback
                            if (chosen != null) {
                                usedUrls.add(chosen)
                                genreUrls[tile.matchName] = chosen
                            }
                        }
                        ExploreTileArtwork(
                            seasonalUrl = seasonalUrl,
                            rankingsUrl = rankingsUrl,
                            genreUrls = genreUrls,
                        )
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
                            MeltingBentoTile(
                                title = stringResource(R.string.explore_seasonal_card_title),
                                subtitle = seasonalLabel,
                                icon = Icons.Rounded.CalendarMonth,
                                seedColor = GenreSeedSeason,
                                dark = darkPage,
                                context = context,
                                imageUrl = tileArtwork.seasonalUrl,
                                height = 122.dp,
                                cornerRadius = 28.dp,
                                onClick = { onOpenSeasonalChart(uiState.seasonalYear, uiState.seasonalSeason) },
                                modifier = Modifier.weight(1f),
                            )
                            MeltingBentoTile(
                                title = stringResource(R.string.explore_rankings_card_title),
                                subtitle = stringResource(R.string.explore_rankings_card_subtitle),
                                icon = Icons.Rounded.Leaderboard,
                                seedColor = GenreSeedFantasy,
                                dark = darkPage,
                                context = context,
                                imageUrl = tileArtwork.rankingsUrl,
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
                        EXPLORE_GENRE_TILE_ROWS.forEachIndexed { rowIndex, pair ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                pair.forEachIndexed { colIndex, tile ->
                                    val isWide = pair.size == 2 && colIndex == rowIndex % 2
                                    val label = stringResource(tile.labelRes)
                                    MeltingBentoTile(
                                        title = label,
                                        subtitle = null,
                                        icon = tile.icon,
                                        seedColor = tile.seedColor,
                                        dark = darkPage,
                                        context = context,
                                        imageUrl = tileArtwork.genreUrls[tile.matchName],
                                        height = 114.dp,
                                        cornerRadius = 28.dp,
                                        onClick = {
                                            focusManager.clearFocus()
                                            onOpenGenreBrowse(
                                                uiState.mediaType,
                                                tile.genreIdFor(uiState.mediaType),
                                                label,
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
private fun MeltingBentoTile(
    title: String,
    subtitle: String?,
    icon: ImageVector,
    seedColor: Color,
    dark: Boolean,
    context: Context,
    imageUrl: String?,
    height: Dp,
    cornerRadius: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val scheme = remember(seedColor, dark) {
        val cache = if (dark) darkExploreTileSchemes else lightExploreTileSchemes
        cache[seedColor] ?: artworkColorScheme(seedColor, dark)
    }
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
                val imageRequest = remember(context, imageUrl) {
                    ImageRequest.Builder(context)
                        .data(imageUrl)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = imageRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .fillMaxWidth(0.72f)
                        .drawWithCache {
                            val horizontalScrim = Brush.horizontalGradient(
                                0f to container,
                                0.72f to Color.Transparent,
                            )
                            val verticalScrim = Brush.verticalGradient(
                                0.25f to Color.Transparent,
                                1f to container.copy(alpha = 0.88f),
                            )
                            onDrawWithContent {
                                drawContent()
                                drawRect(horizontalScrim)
                                drawRect(verticalScrim)
                            }
                        },
                )
            }

            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = content.copy(alpha = 0.9f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp)
                    .size(22.dp),
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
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
                        modifier = Modifier.size(36.dp),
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
                        modifier = Modifier.size(36.dp),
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
