package com.quantavil.aniarc.feature.explore

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.formatCompactCount
import com.quantavil.aniarc.core.designsystem.components.ConnectedChoiceGroup
import com.quantavil.aniarc.core.designsystem.components.ExpressiveEmptyState
import com.quantavil.aniarc.core.designsystem.components.ExpressivePageHeader
import com.quantavil.aniarc.core.designsystem.components.MediaOmnibox
import com.quantavil.aniarc.core.designsystem.components.SkeletonBox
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
import com.quantavil.aniarc.core.domain.model.GenreCategory
import com.quantavil.aniarc.core.domain.model.MediaGenre
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull

private val GENRE_CARD_SHAPE = RoundedCornerShape(22.dp)
private val GENRE_SEEDS = listOf(
    GenreSeedAction,
    GenreSeedFantasy,
    GenreSeedSciFi,
    GenreSeedRomance,
    GenreSeedMystery,
    GenreSeedSliceOfLife,
    GenreSeedSports,
    GenreSeedComedy,
    GenreSeedHorror,
    GenreSeedSeason,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GenresScreen(
    mediaType: MediaType,
    initialGenreId: Int?,
    initialGenreName: String?,
    onBack: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GenresViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val enteredDirectory = rememberSaveable(initialGenreId, initialGenreName) {
        initialGenreId == null && initialGenreName.isNullOrBlank()
    }

    LaunchedEffect(mediaType, initialGenreId, initialGenreName) {
        viewModel.initialize(mediaType, initialGenreId, initialGenreName)
    }

    QuickAddSnackbarEffect(
        events = viewModel.events,
        snackbarHostState = snackbarHostState,
        onOpenDetail = onOpenDetail,
    )

    val handleBack = {
        if (enteredDirectory && uiState.selectedGenreId != null) {
            viewModel.clearSelectedGenre()
        } else {
            onBack()
        }
    }

    BackHandler(enabled = enteredDirectory && uiState.selectedGenreId != null) {
        viewModel.clearSelectedGenre()
    }

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = navBottomInset + 16.dp),
            )
        },
    ) { innerPadding ->
        if (uiState.selectedGenreId == null && !uiState.isResolvingGenre) {
            GenresDirectoryContent(
                uiState = uiState,
                navBottomInset = navBottomInset,
                onBack = handleBack,
                onMediaTypeChange = viewModel::onMediaTypeChange,
                onCategoryChange = viewModel::onCategoryChange,
                onFilterQueryChange = viewModel::onFilterQueryChange,
                onSelectGenre = viewModel::selectGenre,
                onRetry = viewModel::retryGenres,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            )
        } else {
            GenreBrowseContent(
                uiState = uiState,
                navBottomInset = navBottomInset,
                onBack = handleBack,
                onOrderByChange = viewModel::onOrderByChange,
                onLoadNextPage = viewModel::loadNextPage,
                onRetry = viewModel::retryItems,
                onOpenDetail = onOpenDetail,
                onQuickAdd = viewModel::quickAdd,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GenresDirectoryContent(
    uiState: GenresUiState,
    navBottomInset: Dp,
    onBack: () -> Unit,
    onMediaTypeChange: (MediaType) -> Unit,
    onCategoryChange: (GenreCategory) -> Unit,
    onFilterQueryChange: (String) -> Unit,
    onSelectGenre: (MediaGenre) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scopeLabel = stringResource(
        if (uiState.mediaType == MediaType.ANIME) {
            R.string.explore_scope_anime
        } else {
            R.string.explore_scope_manga
        },
    )
    val categories = remember(uiState.allowNsfw) {
        buildList {
            add(GenreCategory.GENRES)
            add(GenreCategory.THEMES)
            add(GenreCategory.DEMOGRAPHICS)
            if (uiState.allowNsfw) add(GenreCategory.EXPLICIT)
        }
    }
    val trimmedFilter = uiState.filterQuery.trim()
    val filteredGenres = remember(uiState.genres, trimmedFilter) {
        if (trimmedFilter.isEmpty()) {
            uiState.genres
        } else {
            uiState.genres.filter { it.name.contains(trimmedFilter, ignoreCase = true) }
        }
    }
    val subtitle = if (uiState.isLoadingGenres && uiState.genres.isEmpty()) {
        stringResource(R.string.genres_subtitle_loading)
    } else {
        pluralStringResource(
            R.plurals.genres_count,
            filteredGenres.size,
            scopeLabel,
            filteredGenres.size,
        )
    }

    val focusManager = LocalFocusManager.current
    var isFilterFocused by remember { mutableStateOf(false) }
    val filterPlaceholder = stringResource(
        if (uiState.mediaType == MediaType.ANIME) {
            R.string.genres_filter_placeholder_anime
        } else {
            R.string.genres_filter_placeholder_manga
        },
    )

    val dark = isDarkPage
    val schemeCache = remember(dark) {
        GENRE_SEEDS.associateWith { seed -> artworkColorScheme(seed, dark) }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(bottom = navBottomInset + 32.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier,
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
            ) {
                ExpressivePageHeader(
                    title = stringResource(R.string.genres_title),
                    subtitle = subtitle,
                    onBackClick = onBack,
                    backContentDescription = stringResource(R.string.genres_back_cd),
                )

                MediaOmnibox(
                    query = uiState.filterQuery,
                    mediaType = uiState.mediaType,
                    placeholder = filterPlaceholder,
                    clearContentDescription = stringResource(R.string.genres_filter_clear_cd),
                    isFocused = isFilterFocused,
                    onFocusChange = { isFilterFocused = it },
                    onQueryChange = onFilterQueryChange,
                    onClearSearch = { onFilterQueryChange("") },
                    onSelectMediaType = onMediaTypeChange,
                    onSearch = { focusManager.clearFocus() },
                    inputTestTag = "genres_search_input",
                    animeSegmentTestTag = "genres_segment_anime",
                    mangaSegmentTestTag = "genres_segment_manga",
                    modifier = Modifier.padding(horizontal = 16.dp),
                )

                ConnectedChoiceGroup(
                    options = categories,
                    selected = uiState.selectedCategory,
                    label = { categoryLabel(it) },
                    onSelect = onCategoryChange,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }

        when {
            uiState.isLoadingGenres && uiState.genres.isEmpty() -> {
                itemsIndexed(List(12) { it }, key = { idx, _ -> "genre_skel_$idx" }) { index, _ ->
                    SkeletonBox(
                        shape = GENRE_CARD_SHAPE,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = if (index % 2 == 0) 16.dp else 0.dp,
                                end = if (index % 2 == 1) 16.dp else 0.dp,
                            )
                            .height(96.dp),
                    )
                }
            }

            uiState.hasGenresError && uiState.genres.isEmpty() -> {
                item(key = "genres_error", span = { GridItemSpan(maxLineSpan) }) {
                    ExpressiveEmptyState(
                        icon = Icons.Rounded.ErrorOutline,
                        title = stringResource(R.string.genres_error_title),
                        body = uiState.genresError ?: stringResource(R.string.genres_error_body),
                        action = {
                            Button(
                                onClick = onRetry,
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

            filteredGenres.isEmpty() -> {
                item(key = "genres_empty", span = { GridItemSpan(maxLineSpan) }) {
                    if (trimmedFilter.isNotEmpty()) {
                        ExpressiveEmptyState(
                            icon = Icons.Rounded.SearchOff,
                            title = stringResource(R.string.genres_filter_empty_title),
                            body = stringResource(R.string.genres_filter_empty_body, trimmedFilter),
                        )
                    } else {
                        ExpressiveEmptyState(
                            icon = Icons.Rounded.Category,
                            title = stringResource(R.string.genres_empty_title),
                            body = stringResource(R.string.genres_empty_body),
                        )
                    }
                }
            }

            else -> {
                itemsIndexed(
                    items = filteredGenres,
                    key = { _, genre -> "${uiState.mediaType}_${genre.category}_${genre.id}" },
                ) { index, genre ->
                    val seed = genreSeedColor(genre)
                    val tileScheme = schemeCache[seed] ?: artworkColorScheme(seed, dark)
                    GenreDirectoryCard(
                        genre = genre,
                        tileScheme = tileScheme,
                        onClick = { onSelectGenre(genre) },
                        modifier = Modifier.padding(
                            start = if (index % 2 == 0) 16.dp else 0.dp,
                            end = if (index % 2 == 1) 16.dp else 0.dp,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun GenreDirectoryCard(
    genre: MediaGenre,
    tileScheme: ColorScheme,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val icon = remember(genre.name, genre.category) { genreIconFor(genre) }
    val containerColor = tileScheme.primaryContainer
    val onContainerColor = tileScheme.onPrimaryContainer
    val secondarySheen = tileScheme.secondaryContainer.copy(alpha = 0.35f)
    val gradient = remember(containerColor, secondarySheen) {
        Brush.linearGradient(
            colors = listOf(
                containerColor,
                containerColor.copy(alpha = 0.85f),
                secondarySheen,
            ),
        )
    }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = GENRE_CARD_SHAPE,
        color = containerColor,
        contentColor = onContainerColor,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp)
            .expressiveSquish(interactionSource, 0.96f),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = onContainerColor.copy(alpha = 0.11f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 6.dp, y = 8.dp)
                    .size(48.dp),
            )

            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(onContainerColor.copy(alpha = 0.12f)),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = onContainerColor,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text = genre.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = onContainerColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (genre.count > 0) {
                    Text(
                        text = stringResource(R.string.genres_title_count, formatCompactCount(genre.count)),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = onContainerColor.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

private val GENRE_SEED_RULES: List<Pair<List<String>, Color>> = listOf(
    listOf("action", "martial", "combat", "samurai", "military", "war") to GenreSeedAction,
    listOf("fantasy", "magic", "isekai", "myth", "supernatural", "vampire") to GenreSeedFantasy,
    listOf("sci-fi", "mecha", "space", "cyber", "time") to GenreSeedSciFi,
    listOf("romance", "love", "shoujo", "josei", "harem", "ecchi") to GenreSeedRomance,
    listOf("mystery", "psych", "detective", "suspense", "thriller") to GenreSeedMystery,
    listOf("slice of life", "iyashikei", "gourmet", "school", "pet", "child", "music") to GenreSeedSliceOfLife,
    listOf("sport", "racing", "strategy game", "game") to GenreSeedSports,
    listOf("comedy", "parody", "gag", "drama", "award", "idol") to GenreSeedComedy,
    listOf("horror", "gore", "survival", "erotica", "hentai") to GenreSeedHorror,
    listOf("adventure", "historical", "seinen", "shounen") to GenreSeedSeason,
)

private val GENRE_ICON_RULES: List<Pair<List<String>, ImageVector>> = listOf(
    listOf("action", "survival", "gore") to Icons.Rounded.LocalFireDepartment,
    listOf("fantasy", "magic", "supernatural", "isekai", "myth") to Icons.Rounded.AutoAwesome,
    listOf("sci-fi", "space", "mecha") to Icons.Rounded.RocketLaunch,
    listOf("romance", "love", "harem") to Icons.Rounded.Favorite,
    listOf("mystery", "psych", "detective", "thriller") to Icons.Rounded.Psychology,
    listOf("slice of life", "gourmet", "iyashikei") to Icons.Rounded.Coffee,
    listOf("adventure", "historical") to Icons.Rounded.Explore,
    listOf("comedy", "gag", "parody") to Icons.Rounded.SentimentVerySatisfied,
    listOf("suspense", "horror") to Icons.Rounded.Visibility,
    listOf("sport", "martial", "combat", "samurai") to Icons.Rounded.SportsMartialArts,
    listOf("school") to Icons.Rounded.School,
    listOf("music", "idol", "performing") to Icons.Rounded.MusicNote,
    listOf("award") to Icons.Rounded.WorkspacePremium,
    listOf("team", "shounen", "seinen", "shoujo", "josei") to Icons.Rounded.Groups,
    listOf("drama", "theat", "showbiz") to Icons.Rounded.TheaterComedy,
    listOf("vampire", "dark", "noire") to Icons.Rounded.DarkMode,
    listOf("science", "time", "medical") to Icons.Rounded.Science,
    listOf("pet", "anthropomorphic") to Icons.Rounded.Pets,
    listOf("kids", "child") to Icons.Rounded.ChildCare,
)

private fun genreSeedColor(genre: MediaGenre): Color {
    val name = genre.name.lowercase()
    return GENRE_SEED_RULES.firstOrNull { (keys, _) -> keys.any { it in name } }?.second
        ?: GENRE_SEEDS[kotlin.math.abs(genre.name.hashCode()) % GENRE_SEEDS.size]
}

private fun genreIconFor(genre: MediaGenre): ImageVector {
    val name = genre.name.lowercase()
    return GENRE_ICON_RULES.firstOrNull { (keys, _) -> keys.any { it in name } }?.second
        ?: when (genre.category) {
            GenreCategory.GENRES -> Icons.Rounded.Category
            GenreCategory.THEMES -> Icons.Rounded.Style
            GenreCategory.DEMOGRAPHICS -> Icons.Rounded.Groups
            GenreCategory.EXPLICIT -> Icons.Rounded.WarningAmber
        }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GenreBrowseContent(
    uiState: GenresUiState,
    navBottomInset: Dp,
    onBack: () -> Unit,
    onOrderByChange: (String) -> Unit,
    onLoadNextPage: () -> Unit,
    onRetry: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    onQuickAdd: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val distinctItems = remember(uiState.items) {
        uiState.items.distinctBy { it.mediaType to it.malId }
    }
    val scopeLabel = stringResource(
        if (uiState.mediaType == MediaType.ANIME) {
            R.string.explore_scope_anime
        } else {
            R.string.explore_scope_manga
        },
    )
    val subtitle = if (uiState.isLoadingItems && distinctItems.isEmpty()) {
        stringResource(R.string.genres_browse_subtitle_loading)
    } else {
        pluralStringResource(
            R.plurals.genres_browse_subtitle_count,
            distinctItems.size,
            scopeLabel,
            distinctItems.size,
        )
    }

    val canLoadMore = uiState.hasNextPage && distinctItems.isNotEmpty()
    val isBusy = uiState.isLoadingItems || uiState.isLoadingMore
    LaunchedEffect(listState, distinctItems.size, canLoadMore, isBusy) {
        if (!canLoadMore || isBusy) {
            return@LaunchedEffect
        }
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { lastVisible ->
                if (lastVisible >= distinctItems.lastIndex - 3) {
                    onLoadNextPage()
                }
            }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = navBottomInset + 32.dp),
        modifier = modifier,
    ) {
        item(key = "header", contentType = "header") {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
            ) {
                ExpressivePageHeader(
                    title = uiState.selectedGenreName ?: stringResource(R.string.genres_title),
                    subtitle = subtitle,
                    onBackClick = onBack,
                    backContentDescription = stringResource(R.string.genres_back_cd),
                )

                ConnectedChoiceGroup(
                    options = listOf(GenresViewModel.ORDER_MEMBERS, GenresViewModel.ORDER_SCORE),
                    selected = uiState.orderBy,
                    label = { order ->
                        stringResource(
                            if (order == GenresViewModel.ORDER_MEMBERS) {
                                R.string.genres_sort_popular
                            } else {
                                R.string.genres_sort_score
                            },
                        )
                    },
                    onSelect = onOrderByChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                )
            }
        }

        when {
            uiState.isLoadingItems && distinctItems.isEmpty() -> {
                itemsIndexed(
                    items = List(7) { it },
                    key = { _, idx -> "genre_row_skel_$idx" },
                    contentType = { _, _ -> "skeleton_row" },
                ) { index, _ ->
                    BannerFadeSkeletonRow(
                        showRankSlot = false,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .padding(top = if (index == 0) 0.dp else 9.dp),
                    )
                }
            }

            uiState.hasItemsError && distinctItems.isEmpty() -> {
                item(key = "items_error", contentType = "error") {
                    ExpressiveEmptyState(
                        icon = Icons.Rounded.ErrorOutline,
                        title = stringResource(R.string.genres_error_title),
                        body = uiState.itemsError ?: stringResource(R.string.genres_error_body),
                        action = {
                            Button(
                                onClick = onRetry,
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

            distinctItems.isEmpty() -> {
                item(key = "items_empty", contentType = "empty") {
                    ExpressiveEmptyState(
                        icon = Icons.Rounded.Category,
                        title = stringResource(R.string.genres_empty_title),
                        body = stringResource(
                            if (!uiState.allowNsfw) {
                                R.string.genres_empty_nsfw_body
                            } else {
                                R.string.genres_empty_body
                            },
                        ),
                    )
                }
            }

            else -> {
                itemsIndexed(
                    items = distinctItems,
                    key = { _, item -> "genre_${item.mediaType}_${item.malId}" },
                    contentType = { _, _ -> "genre_result" },
                ) { index, item ->
                    BannerFadeMediaRow(
                        item = item,
                        enrichment = uiState.enrichmentFor(item),
                        entry = uiState.libraryEntriesMap[item.malId],
                        titleLanguage = uiState.titleLanguage,
                        onClick = { onOpenDetail(item.malId, item.mediaType) },
                        onQuickAdd = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onQuickAdd(item)
                        },
                        testTagPrefix = "genres_add",
                        rank = null,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .padding(top = if (index == 0) 0.dp else 9.dp),
                    )
                }

                if (uiState.isLoadingMore) {
                    item(key = "loading_more", contentType = "loading_more") {
                        LinearWavyProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 18.dp),
                        )
                    }
                } else if (uiState.hasNextPage) {
                    item(key = "load_more_btn", contentType = "load_more") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                        ) {
                            FilledTonalButton(
                                onClick = onLoadNextPage,
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Text(
                                    text = stringResource(R.string.genres_load_more),
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun categoryLabel(category: GenreCategory): String = when (category) {
    GenreCategory.GENRES -> stringResource(R.string.genres_cat_genres)
    GenreCategory.THEMES -> stringResource(R.string.genres_cat_themes)
    GenreCategory.DEMOGRAPHICS -> stringResource(R.string.genres_cat_demographics)
    GenreCategory.EXPLICIT -> stringResource(R.string.genres_cat_explicit)
}
