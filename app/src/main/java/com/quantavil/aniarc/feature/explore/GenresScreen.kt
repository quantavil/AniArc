package com.quantavil.aniarc.feature.explore

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.GenreCategory
import com.quantavil.aniarc.core.domain.model.MediaGenre
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull

private val FEATURED_GENRE_HEIGHT = 132.dp
private val FEATURED_GENRE_CORNER = 32.dp
private val PAIR_GENRE_HEIGHT = 112.dp
private val PAIR_GENRE_CORNER = 26.dp
private val BENTO_GAP = 8.dp
private val FEATURED_SKELETON_SHAPE = RoundedCornerShape(FEATURED_GENRE_CORNER)
private val PAIR_SKELETON_SHAPE = RoundedCornerShape(PAIR_GENRE_CORNER)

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

    val genreArtwork = remember(filteredGenres, uiState.cachedArtworkItems, uiState.enrichmentsMap) {
        resolveGenreDirectoryArtwork(
            genres = filteredGenres,
            cachedArtworkItems = uiState.cachedArtworkItems,
            enrichmentsMap = uiState.enrichmentsMap,
        )
    }
    val (artGenres, chipGenres) = remember(filteredGenres, genreArtwork) {
        filteredGenres.partition { genreArtwork.containsKey(it.id) }
    }
    val artColors = remember(artGenres) {
        resolveGenreDirectoryColors(artGenres)
    }
    val chipColors = remember(chipGenres) {
        resolveGenreDirectoryColors(chipGenres)
    }
    val featuredGenre = artGenres.firstOrNull()
    val remainingRows = remember(artGenres) {
        if (artGenres.size > 1) artGenres.drop(1).chunked(2) else emptyList()
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = navBottomInset + 32.dp),
        modifier = modifier,
    ) {
        item(key = "header", contentType = "header") {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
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
                item(key = "genre_skel_featured", contentType = "skeleton_featured") {
                    SkeletonBox(
                        shape = FEATURED_SKELETON_SHAPE,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(FEATURED_GENRE_HEIGHT),
                    )
                }
                itemsIndexed(
                    items = List(5) { it },
                    key = { _, rowIndex -> "genre_skel_row_$rowIndex" },
                    contentType = { _, _ -> "skeleton_pair" },
                ) { rowIndex, _ ->
                    val leftWeight = if (rowIndex % 2 == 0) 1.25f else 1f
                    val rightWeight = if (rowIndex % 2 == 0) 1f else 1.25f
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(BENTO_GAP),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(top = BENTO_GAP),
                    ) {
                        SkeletonBox(
                            shape = PAIR_SKELETON_SHAPE,
                            modifier = Modifier
                                .weight(leftWeight)
                                .height(PAIR_GENRE_HEIGHT),
                        )
                        SkeletonBox(
                            shape = PAIR_SKELETON_SHAPE,
                            modifier = Modifier
                                .weight(rightWeight)
                                .height(PAIR_GENRE_HEIGHT),
                        )
                    }
                }
            }

            uiState.hasGenresError && uiState.genres.isEmpty() -> {
                item(key = "genres_error", contentType = "error") {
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
                item(key = "genres_empty", contentType = "empty") {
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
                if (featuredGenre != null) {
                    item(
                        key = "featured_${uiState.mediaType}_${featuredGenre.category}_${featuredGenre.id}",
                        contentType = "genre_featured",
                    ) {
                        GenreBentoTile(
                            title = featuredGenre.name,
                            seedColor = artColors[0],
                            dark = dark,
                            art = genreArtwork[featuredGenre.id],
                            height = FEATURED_GENRE_HEIGHT,
                            cornerRadius = FEATURED_GENRE_CORNER,
                            topEndLabel = featuredGenre.count.takeIf { it > 0 }?.let { formatCompactCount(it) },
                            isFeatured = true,
                            titleStyle = MaterialTheme.typography.headlineSmall,
                            onClick = { onSelectGenre(featuredGenre) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        )
                    }

                    itemsIndexed(
                        items = remainingRows,
                        key = { _, pair ->
                            val first = pair.first()
                            "row_${uiState.mediaType}_${first.category}_${first.id}"
                        },
                        contentType = { _, _ -> "genre_pair" },
                    ) { rowIndex, pair ->
                        val baseIndex = 1 + rowIndex * 2
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(BENTO_GAP),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = BENTO_GAP),
                        ) {
                            pair.forEachIndexed { colIndex, genre ->
                                val isWide = pair.size == 2 && colIndex == rowIndex % 2
                                GenreBentoTile(
                                    title = genre.name,
                                    seedColor = artColors[baseIndex + colIndex],
                                    dark = dark,
                                    art = genreArtwork[genre.id],
                                    height = PAIR_GENRE_HEIGHT,
                                    cornerRadius = PAIR_GENRE_CORNER,
                                    topEndLabel = genre.count.takeIf { it > 0 }?.let { formatCompactCount(it) },
                                    titleStyle = MaterialTheme.typography.titleMedium,
                                    onClick = { onSelectGenre(genre) },
                                    modifier = Modifier.weight(if (isWide) 1.25f else 1f),
                                )
                            }
                        }
                    }
                }

                if (chipGenres.isNotEmpty()) {
                    item(
                        key = "chips_${uiState.mediaType}_${uiState.selectedCategory}",
                        contentType = "genre_chips",
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = if (artGenres.isNotEmpty()) 16.dp else 0.dp),
                        ) {
                            chipGenres.forEachIndexed { index, genre ->
                                GenreTonalChip(
                                    genre = genre,
                                    seedColor = chipColors[index],
                                    dark = dark,
                                    onClick = { onSelectGenre(genre) },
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
private fun GenreTonalChip(
    genre: MediaGenre,
    seedColor: Color,
    dark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val scheme = remember(seedColor, dark) { genreTileColorScheme(seedColor, dark) }
    val countLabel = remember(genre.count) {
        genre.count.takeIf { it > 0 }?.let { formatCompactCount(it) }
    }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = CircleShape,
        color = scheme.primaryContainer,
        contentColor = scheme.onPrimaryContainer,
        modifier = modifier.expressiveSquish(interaction, 0.95f),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                text = genre.name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            if (countLabel != null) {
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onPrimaryContainer.copy(alpha = 0.72f),
                    maxLines = 1,
                )
            }
        }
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
    val showRanks = uiState.orderBy == GenresViewModel.ORDER_SCORE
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
                    options = listOf(
                        GenresViewModel.ORDER_MEMBERS,
                        GenresViewModel.ORDER_SCORE,
                        GenresViewModel.ORDER_NEWEST,
                    ),
                    selected = uiState.orderBy,
                    label = { order ->
                        stringResource(
                            when (order) {
                                GenresViewModel.ORDER_SCORE -> R.string.genres_sort_score
                                GenresViewModel.ORDER_NEWEST -> R.string.genres_sort_newest
                                else -> R.string.genres_sort_popular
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
                        showRankSlot = showRanks,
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
                        rank = if (showRanks) index + 1 else null,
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
