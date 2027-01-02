package com.quantavil.aniarc.feature.explore

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.formatCompactCount
import com.quantavil.aniarc.core.designsystem.components.ConnectedChoiceGroup
import com.quantavil.aniarc.core.designsystem.components.ExpressiveBackButton
import com.quantavil.aniarc.core.designsystem.components.ExpressiveEmptyState
import com.quantavil.aniarc.core.designsystem.components.ExpressivePageHeader
import com.quantavil.aniarc.core.designsystem.components.SkeletonBox
import com.quantavil.aniarc.core.designsystem.components.isDarkPage
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.GenreCategory
import com.quantavil.aniarc.core.domain.model.MediaGenre
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.OpenDetailCallback
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

private val FEATURED_GENRE_HEIGHT = 128.dp
private val FEATURED_GENRE_CORNER = 30.dp
private val PAIR_GENRE_HEIGHT = 108.dp
private val PAIR_GENRE_CORNER = 24.dp
private val TAG_BOX_HEIGHT = 56.dp
private val TAG_BOX_CORNER = 16.dp
private val BENTO_GAP = 8.dp
private val GENRE_HERO_HEIGHT = 310.dp
private val FEATURED_SKELETON_SHAPE = RoundedCornerShape(FEATURED_GENRE_CORNER)
private val PAIR_SKELETON_SHAPE = RoundedCornerShape(PAIR_GENRE_CORNER)
private val TAG_BOX_SHAPE = RoundedCornerShape(TAG_BOX_CORNER)
private val ALPHA_RAIL_SHAPE = RoundedCornerShape(12.dp)
private val ALPHA_RAIL_END_PADDING = 28.dp
private val ALPHA_RAIL_WIDTH = 22.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GenresScreen(
    mediaType: MediaType,
    initialGenreId: Int?,
    initialGenreName: String?,
    onBack: () -> Unit,
    onOpenDetail: OpenDetailCallback,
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
        if (enteredDirectory && uiState.selectedGenreKey != null) {
            viewModel.clearSelectedGenre()
        } else {
            onBack()
        }
    }

    BackHandler(enabled = enteredDirectory && uiState.selectedGenreKey != null) {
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
        if (uiState.selectedGenreKey == null && !uiState.isResolvingGenre) {
            GenresDirectoryContent(
                uiState = uiState,
                navBottomInset = navBottomInset,
                onBack = handleBack,
                onMediaTypeChange = viewModel::onMediaTypeChange,
                onCategoryChange = viewModel::onCategoryChange,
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
    val categories = uiState.availableCategories
    val allGenres = uiState.genres
    val subtitle = if (uiState.isLoadingGenres && allGenres.isEmpty()) {
        stringResource(R.string.genres_subtitle_loading)
    } else {
        pluralStringResource(
            R.plurals.genres_count,
            allGenres.size,
            scopeLabel,
            allGenres.size,
        )
    }

    val dark = isDarkPage
    val isTagsCategory = uiState.selectedCategory == GenreCategory.TAGS
    val bentoColors = remember(allGenres) {
        resolveGenreDirectoryColors(allGenres)
    }
    val tagRows = remember(allGenres, bentoColors, isTagsCategory) {
        if (!isTagsCategory) {
            emptyList()
        } else {
            val colorByKey = allGenres.indices.associate { allGenres[it].key to bentoColors[it] }
            buildList {
                allGenres
                    .groupBy { genre ->
                        val first = genre.name.firstOrNull()?.uppercaseChar()
                        if (first != null && first in 'A'..'Z') first.toString() else "#"
                    }
                    .entries
                    .sortedBy { (letter, _) -> if (letter == "#") "\u0000" else letter }
                    .forEach { (letter, items) ->
                        add(TagDirectoryRow.Header(letter))
                        items.chunked(2).forEachIndexed { rowIndex, pair ->
                            val seededPair = pair.map { genre ->
                                genre to (colorByKey[genre.key] ?: resolveGenreSeedColor(genre.name))
                            }
                            add(TagDirectoryRow.Pair(letter = letter, rowIndex = rowIndex, genres = seededPair))
                        }
                    }
            }
        }
    }
    val featuredGenre = if (isTagsCategory) null else allGenres.firstOrNull()
    val remainingRows = remember(allGenres, isTagsCategory) {
        if (isTagsCategory || allGenres.size <= 1) emptyList() else allGenres.drop(1).chunked(2)
    }
    val letterIndices = remember(tagRows) {
        tagRows.mapIndexedNotNull { index, row ->
            if (row is TagDirectoryRow.Header) row.letter to (index + 1) else null
        }
    }
    val showAlphaRail = isTagsCategory && letterIndices.size > 1
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val activeLetter by remember(letterIndices) {
        derivedStateOf {
            if (letterIndices.isEmpty()) {
                null
            } else {
                val firstVisible = listState.firstVisibleItemIndex
                letterIndices.lastOrNull { it.second <= firstVisible }?.first ?: letterIndices.first().first
            }
        }
    }
    val itemEndPadding = if (showAlphaRail) ALPHA_RAIL_END_PADDING else 16.dp

    Box(modifier = modifier) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = navBottomInset + 32.dp),
            modifier = Modifier.fillMaxSize(),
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

                    ConnectedChoiceGroup(
                        options = listOf(MediaType.ANIME, MediaType.MANGA),
                        selected = uiState.mediaType,
                        label = { type ->
                            stringResource(
                                if (type == MediaType.ANIME) {
                                    R.string.explore_scope_anime
                                } else {
                                    R.string.explore_scope_manga
                                },
                            )
                        },
                        onSelect = onMediaTypeChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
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

                allGenres.isEmpty() -> {
                    item(key = "genres_empty", contentType = "empty") {
                        ExpressiveEmptyState(
                            icon = Icons.Rounded.Category,
                            title = stringResource(R.string.genres_empty_title),
                            body = stringResource(R.string.genres_empty_body),
                        )
                    }
                }

                isTagsCategory -> {
                    itemsIndexed(
                        items = tagRows,
                        key = { _, row ->
                            when (row) {
                                is TagDirectoryRow.Header -> "tag_hdr_${uiState.mediaType}_${row.letter}"
                                is TagDirectoryRow.Pair -> "tag_row_${uiState.mediaType}_${row.letter}_${row.rowIndex}"
                            }
                        },
                        contentType = { _, row ->
                            when (row) {
                                is TagDirectoryRow.Header -> "tag_header"
                                is TagDirectoryRow.Pair -> "tag_bento_row"
                            }
                        },
                    ) { index, row ->
                        when (row) {
                            is TagDirectoryRow.Header -> {
                                Text(
                                    text = row.letter,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 20.dp, end = itemEndPadding)
                                        .padding(top = if (index == 0) 0.dp else 18.dp, bottom = 6.dp)
                                        .semantics { heading() },
                                )
                            }

                            is TagDirectoryRow.Pair -> {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(BENTO_GAP),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = itemEndPadding)
                                        .padding(top = if (row.rowIndex == 0) 0.dp else BENTO_GAP),
                                ) {
                                    val isSingle = row.genres.size == 1
                                    row.genres.forEachIndexed { colIndex, (genre, seedColor) ->
                                        val isWide = isSingle || colIndex == row.rowIndex % 2
                                        TagBentoBox(
                                            name = genre.name,
                                            seedColor = seedColor,
                                            dark = dark,
                                            onClick = { onSelectGenre(genre) },
                                            modifier = Modifier.weight(
                                                when {
                                                    isSingle -> 1f
                                                    isWide -> 1.28f
                                                    else -> 1f
                                                },
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    if (featuredGenre != null) {
                        item(
                            key = "featured_${uiState.mediaType}_${featuredGenre.category}_${featuredGenre.key}",
                            contentType = "genre_featured",
                        ) {
                            GenreBentoTile(
                                title = featuredGenre.name,
                                seedColor = bentoColors[0],
                                dark = dark,
                                art = null,
                                height = FEATURED_GENRE_HEIGHT,
                                cornerRadius = FEATURED_GENRE_CORNER,
                                topEndLabel = featuredGenre.count.takeIf { it > 0 }?.let { formatCompactCount(it) },
                                isFeatured = true,
                                titleStyle = MaterialTheme.typography.headlineMedium,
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
                                "row_${uiState.mediaType}_${first.category}_${first.key}"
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
                                val isSingle = pair.size == 1
                                pair.forEachIndexed { colIndex, genre ->
                                    val isWide = isSingle || colIndex == rowIndex % 2
                                    GenreBentoTile(
                                        title = genre.name,
                                        seedColor = bentoColors[baseIndex + colIndex],
                                        dark = dark,
                                        art = null,
                                        height = if (isSingle) FEATURED_GENRE_HEIGHT else PAIR_GENRE_HEIGHT,
                                        cornerRadius = if (isSingle) FEATURED_GENRE_CORNER else PAIR_GENRE_CORNER,
                                        topEndLabel = genre.count.takeIf { it > 0 }?.let { formatCompactCount(it) },
                                        isFeatured = isSingle,
                                        titleStyle = if (isSingle) {
                                            MaterialTheme.typography.headlineMedium
                                        } else {
                                            MaterialTheme.typography.titleLarge
                                        },
                                        onClick = { onSelectGenre(genre) },
                                        modifier = Modifier.weight(
                                            when {
                                                isSingle -> 1f
                                                isWide -> 1.25f
                                                else -> 1f
                                            },
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showAlphaRail) {
            AlphabetJumpRail(
                letters = letterIndices,
                activeLetter = activeLetter,
                onJump = { targetIndex ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    coroutineScope.launch { listState.scrollToItem(targetIndex) }
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .statusBarsPadding()
                    .padding(top = 72.dp, bottom = navBottomInset + 16.dp, end = 3.dp),
            )
        }
    }
}

@Composable
private fun AlphabetJumpRail(
    letters: List<Pair<String, Int>>,
    activeLetter: String?,
    onJump: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = ALPHA_RAIL_SHAPE,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
        modifier = modifier.width(ALPHA_RAIL_WIDTH),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 4.dp),
        ) {
            letters.forEach { (letter, targetIndex) ->
                val isActive = letter == activeLetter
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onJump(targetIndex) }
                        .padding(vertical = 1.dp),
                ) {
                    Text(
                        text = letter,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (isActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private sealed interface TagDirectoryRow {
    data class Header(val letter: String) : TagDirectoryRow
    data class Pair(val letter: String, val rowIndex: Int, val genres: List<kotlin.Pair<MediaGenre, Color>>) : TagDirectoryRow
}

@Composable
private fun TagBentoBox(name: String, seedColor: Color, dark: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = remember(seedColor, dark) { genreTileColorScheme(seedColor, dark) }
    val container = scheme.primaryContainer
    val content = scheme.onPrimaryContainer
    val secondaryBlend = remember(container, scheme.secondaryContainer) {
        lerp(container, scheme.secondaryContainer, 0.48f)
    }
    val gradient = remember(container, secondaryBlend) {
        Brush.linearGradient(colors = listOf(container, secondaryBlend))
    }
    Surface(
        onClick = onClick,
        shape = TAG_BOX_SHAPE,
        color = container,
        contentColor = content,
        modifier = modifier.height(TAG_BOX_HEIGHT),
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxSize()
                .background(gradient)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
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
    onOpenDetail: OpenDetailCallback,
    onQuickAdd: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val distinctItems = remember(uiState.items) {
        uiState.items.distinctBy { it.mediaKey to it.mediaType }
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

    val heroItem = distinctItems.firstOrNull()
    val heroEnrichment = heroItem?.let { uiState.enrichmentFor(it) }
    val heroImageUrl = if (uiState.isLoadingItems && distinctItems.isEmpty()) {
        null
    } else {
        heroEnrichment?.bannerUrl ?: heroItem?.posterUrl ?: heroEnrichment?.hdCoverUrl
    }
    val genreName = uiState.selectedGenreName ?: stringResource(R.string.genres_title)
    val dark = isDarkPage
    val genreSeed = remember(genreName, heroEnrichment?.coverAccentHex) {
        heroEnrichment?.coverAccentHex?.let { Color(it) } ?: resolveGenreSeedColor(genreName)
    }
    val heroScheme = remember(genreSeed, dark) { genreTileColorScheme(genreSeed, dark) }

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
                GenreHeroBanner(
                    title = genreName,
                    subtitle = subtitle,
                    imageUrl = heroImageUrl,
                    containerColor = heroScheme.primaryContainer,
                    accentColor = heroScheme.primary,
                    onContainerColor = heroScheme.onPrimaryContainer,
                    onBack = onBack,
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
                    key = { _, item -> "genre_${item.mediaType}_${item.mediaKey}" },
                    contentType = { _, _ -> "genre_result" },
                ) { index, item ->
                    BannerFadeMediaRow(
                        item = item,
                        enrichment = uiState.enrichmentFor(item),
                        entry = uiState.libraryEntriesMap[item.mediaKey],
                        titleLanguage = uiState.titleLanguage,
                        onClick = { onOpenDetail(item.malId, item.mediaType, item.mediaKey, item.anilistId) },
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
private fun GenreHeroBanner(
    title: String,
    subtitle: String,
    imageUrl: String?,
    containerColor: Color,
    accentColor: Color,
    onContainerColor: Color,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val pageBackground = MaterialTheme.colorScheme.background
    val hasArtwork = !imageUrl.isNullOrBlank()
    val heroTitleColor = if (hasArtwork) accentColor else onContainerColor
    val subtitleColor = if (hasArtwork) {
        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f)
    } else {
        onContainerColor.copy(alpha = 0.78f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(GENRE_HERO_HEIGHT)
            .background(containerColor),
    ) {
        if (hasArtwork) {
            val request = remember(context, imageUrl) {
                ImageRequest.Builder(context)
                    .data(imageUrl)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to containerColor.copy(alpha = 0.22f),
                            0.38f to Color.Transparent,
                            0.74f to pageBackground.copy(alpha = 0.78f),
                            1f to pageBackground,
                        ),
                    ),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to containerColor,
                            0.75f to containerColor.copy(alpha = 0.85f),
                            1f to pageBackground,
                        ),
                    ),
            )
        }

        ExpressiveBackButton(
            onClick = onBack,
            contentDescription = stringResource(R.string.genres_back_cd),
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = 16.dp, top = 8.dp),
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = 44.sp,
                    lineHeight = 46.sp,
                    letterSpacing = (-1.2).sp,
                ),
                fontWeight = FontWeight.Black,
                color = heroTitleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )

            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelLarge.tabular(),
                fontWeight = FontWeight.SemiBold,
                color = subtitleColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun categoryLabel(category: GenreCategory): String = when (category) {
    GenreCategory.GENRES -> stringResource(R.string.genres_cat_genres)
    GenreCategory.THEMES -> stringResource(R.string.genres_cat_themes)
    GenreCategory.DEMOGRAPHICS -> stringResource(R.string.genres_cat_demographics)
    GenreCategory.EXPLICIT -> stringResource(R.string.genres_cat_explicit)
    GenreCategory.TAGS -> stringResource(R.string.genres_cat_tags)
}
