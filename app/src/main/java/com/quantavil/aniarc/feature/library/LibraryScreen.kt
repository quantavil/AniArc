package com.quantavil.aniarc.feature.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.MediaPosterCard
import com.quantavil.aniarc.core.designsystem.components.MediaPosterCardSkeleton
import com.quantavil.aniarc.core.designsystem.components.PendingSyncDot
import com.quantavil.aniarc.core.designsystem.components.SkeletonBox
import com.quantavil.aniarc.core.designsystem.components.StatusBadge
import com.quantavil.aniarc.core.designsystem.components.UserScoreBadge
import com.quantavil.aniarc.core.designsystem.components.formatProgressText
import com.quantavil.aniarc.core.designsystem.components.formatStatusLabel
import com.quantavil.aniarc.core.designsystem.components.pressScale
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.TitleLanguage

@Composable
fun LibraryScreen(
    onOpenDetail: (Int, MediaType) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptics = LocalHapticFeedback.current
    val undoLabel = stringResource(R.string.action_undo)
    val completedTemplate = stringResource(R.string.library_snackbar_completed)
    val updateFailedFallback = stringResource(R.string.library_snackbar_update_failed)

    var quickActionItem by remember { mutableStateOf<LibraryItem?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is LibraryUiEvent.ShowUndoAutoComplete -> {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    val result = snackbarHostState.showSnackbar(
                        message = String.format(completedTemplate, event.title),
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoAutoComplete(event.previousEntry)
                    }
                }

                is LibraryUiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(
                        message = event.message.ifBlank { updateFailedFallback },
                        duration = SnackbarDuration.Short,
                    )
                }
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LibraryStickyHeader(
                uiState = uiState,
                onSelectMediaType = viewModel::selectMediaType,
                onToggleGridMode = viewModel::toggleGridMode,
                onOpenFilters = viewModel::openFilterSheet,
                onOpenSettings = onOpenSettings,
                onQueryChange = viewModel::onQueryChange,
                onSelectStatus = viewModel::selectStatus,
            )

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    uiState.isLoading -> {
                        LibraryLoadingContent(gridMode = uiState.gridMode)
                    }

                    uiState.filteredItems.isEmpty() -> {
                        val hasItemsInStatus = (uiState.statusCounts[uiState.filter.status] ?: 0) > 0
                        val hasActiveSearchOrFilter = uiState.filter.query.isNotBlank() ||
                            uiState.filter.activeFilterCount > 0
                        LibraryEmptyState(
                            isFilterEmpty = hasItemsInStatus && hasActiveSearchOrFilter,
                            onClearFilters = viewModel::clearAllFilters,
                        )
                    }

                    uiState.gridMode -> {
                        LibraryPosterGrid(
                            items = uiState.filteredItems,
                            titleLanguage = uiState.titleLanguage,
                            onOpenDetail = onOpenDetail,
                            onLongClick = { quickActionItem = it },
                        )
                    }

                    else -> {
                        LibraryCompactList(
                            items = uiState.filteredItems,
                            titleLanguage = uiState.titleLanguage,
                            onOpenDetail = onOpenDetail,
                            onLongClick = { quickActionItem = it },
                            onIncrementProgress = viewModel::incrementProgress,
                            onIncrementVolume = viewModel::incrementVolume,
                        )
                    }
                }
            }
        }
    }

    if (uiState.isFilterSheetOpen) {
        FilterBottomSheet(
            draftFilter = uiState.draftFilter,
            matchCount = uiState.draftMatchCount,
            availableFormats = uiState.availableFormats,
            availableGenres = uiState.availableGenres,
            onSortFieldSelect = viewModel::setDraftSortField,
            onToggleSortDirection = viewModel::toggleDraftSortDirection,
            onUseMalScoreChange = viewModel::setDraftUseMalScore,
            onScoreRangeChange = viewModel::setDraftScoreRange,
            onYearRangeChange = viewModel::setDraftYearRange,
            onToggleFormat = viewModel::toggleDraftFormat,
            onToggleGenre = viewModel::toggleDraftGenre,
            onResetAll = viewModel::resetDraftFilter,
            onApply = viewModel::applyFilterSheet,
            onDismiss = viewModel::dismissFilterSheet,
        )
    }

    quickActionItem?.let { item ->
        LibraryQuickActionDialog(
            item = item,
            titleLanguage = uiState.titleLanguage,
            onDismiss = { quickActionItem = null },
            onIncrementProgress = {
                viewModel.incrementProgress(item)
                quickActionItem = null
            },
            onSelectStatus = { status ->
                viewModel.updateStatus(item, status)
                quickActionItem = null
            },
            onSelectScore = { score ->
                viewModel.updateScore(item, score)
                quickActionItem = null
            },
            onOpenDetail = {
                quickActionItem = null
                onOpenDetail(item.media.malId, item.media.mediaType)
            },
            onDelete = {
                viewModel.deleteEntry(item)
                quickActionItem = null
            },
        )
    }
}

@Composable
private fun LibraryStickyHeader(
    uiState: LibraryUiState,
    onSelectMediaType: (MediaType) -> Unit,
    onToggleGridMode: () -> Unit,
    onOpenFilters: () -> Unit,
    onOpenSettings: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectStatus: (ListStatus?) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val activeFilterCount = uiState.filter.activeFilterCount
    val activeFilterDesc = if (activeFilterCount > 0) {
        stringResource(R.string.library_active_filters_desc, activeFilterCount)
    } else {
        stringResource(R.string.library_open_filters)
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 8.dp, bottom = 10.dp),
        ) {
            // Row 1: Anime / Manga segmented toggle + Grid/List + Filter badge + Settings
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = AniArcSpacing.ScreenHorizontal, end = 6.dp),
            ) {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.weight(1f),
                ) {
                    SegmentedButton(
                        selected = uiState.mediaType == MediaType.ANIME,
                        onClick = { onSelectMediaType(MediaType.ANIME) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("library_segment_anime"),
                        label = {
                            Text(
                                text = stringResource(R.string.media_anime),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                    SegmentedButton(
                        selected = uiState.mediaType == MediaType.MANGA,
                        onClick = { onSelectMediaType(MediaType.MANGA) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("library_segment_manga"),
                        label = {
                            Text(
                                text = stringResource(R.string.media_manga),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(onClick = onToggleGridMode) {
                    Icon(
                        imageVector = if (uiState.gridMode) {
                            Icons.AutoMirrored.Rounded.ViewList
                        } else {
                            Icons.Rounded.GridView
                        },
                        contentDescription = stringResource(
                            if (uiState.gridMode) {
                                R.string.library_toggle_list_view
                            } else {
                                R.string.library_toggle_grid_view
                            },
                        ),
                    )
                }

                IconButton(
                    onClick = onOpenFilters,
                    modifier = Modifier
                        .testTag("library_filter_btn")
                        .semantics { contentDescription = activeFilterDesc },
                ) {
                    BadgedBox(
                        badge = {
                            if (activeFilterCount > 0) {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ) {
                                    Text(
                                        text = activeFilterCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                    )
                                }
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FilterList,
                            contentDescription = null,
                        )
                    }
                }

                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.action_settings),
                    )
                }
            }

            // Row 2: Zero-debounce inline rounded search field
            OutlinedTextField(
                value = uiState.filter.query,
                onValueChange = onQueryChange,
                singleLine = true,
                shape = AniArcShapeTokens.Pill,
                placeholder = {
                    Text(
                        text = stringResource(R.string.library_search_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = if (uiState.filter.query.isNotEmpty()) {
                    {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.library_clear_search),
                            )
                        }
                    }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AniArcSpacing.ScreenHorizontal)
                    .testTag("library_search_input"),
            )

            // Row 3: Scrollable status FilterChip row with live counts
            LazyRow(
                contentPadding = PaddingValues(horizontal = AniArcSpacing.ScreenHorizontal),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val allCount = uiState.statusCounts[null] ?: 0
                item(key = "status_all") {
                    StatusCountChip(
                        label = stringResource(R.string.library_status_count_format, stringResource(R.string.status_all), allCount),
                        selected = uiState.filter.status == null,
                        onClick = { onSelectStatus(null) },
                    )
                }

                items(items = ListStatus.entries, key = { it.name }) { status ->
                    val count = uiState.statusCounts[status] ?: 0
                    val statusLabel = formatStatusLabel(status, uiState.mediaType)
                    StatusCountChip(
                        label = stringResource(R.string.library_status_count_format, statusLabel, count),
                        selected = uiState.filter.status == status,
                        onClick = { onSelectStatus(status) },
                    )
                }
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
}

@Composable
private fun StatusCountChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = AniArcShapeTokens.Pill,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.tabular(),
                maxLines = 1,
            )
        },
    )
}

@Composable
private fun LibraryPosterGrid(
    items: List<LibraryItem>,
    titleLanguage: TitleLanguage,
    onOpenDetail: (Int, MediaType) -> Unit,
    onLongClick: (LibraryItem) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columnCount = when {
            maxWidth < 520.dp -> 3
            maxWidth < 700.dp -> 4
            maxWidth < 900.dp -> 5
            else -> 6
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(columnCount),
            contentPadding = PaddingValues(
                start = AniArcSpacing.ScreenHorizontal,
                end = AniArcSpacing.ScreenHorizontal,
                top = 14.dp,
                bottom = 96.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(
                items = items,
                key = { "${it.media.mediaType.name}_${it.media.malId}" },
            ) { item ->
                MediaPosterCard(
                    item = item,
                    titleLanguage = titleLanguage,
                    onClick = { onOpenDetail(item.media.malId, item.media.mediaType) },
                    onLongClick = { onLongClick(item) },
                    crossfadeMs = 200,
                    modifier = Modifier.testTag("library_card_${item.media.mediaType}_${item.media.malId}"),
                )
            }
        }
    }
}

@Composable
private fun LibraryCompactList(
    items: List<LibraryItem>,
    titleLanguage: TitleLanguage,
    onOpenDetail: (Int, MediaType) -> Unit,
    onLongClick: (LibraryItem) -> Unit,
    onIncrementProgress: (LibraryItem) -> Unit,
    onIncrementVolume: (LibraryItem) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(
            start = AniArcSpacing.ScreenHorizontal,
            end = AniArcSpacing.ScreenHorizontal,
            top = 12.dp,
            bottom = 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(
            items = items,
            key = { "${it.media.mediaType.name}_${it.media.malId}" },
        ) { item ->
            LibraryCompactRow(
                item = item,
                titleLanguage = titleLanguage,
                onClick = { onOpenDetail(item.media.malId, item.media.mediaType) },
                onLongClick = { onLongClick(item) },
                onIncrementProgress = { onIncrementProgress(item) },
                onIncrementVolume = { onIncrementVolume(item) },
                modifier = Modifier.testTag("library_card_${item.media.mediaType}_${item.media.malId}"),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LibraryCompactRow(
    item: LibraryItem,
    titleLanguage: TitleLanguage,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onIncrementProgress: () -> Unit,
    onIncrementVolume: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val rowInteraction = remember { MutableInteractionSource() }
    val plusInteraction = remember { MutableInteractionSource() }
    val totalVolumes = item.media.totalVolumes
    val isMangaWithVolumes = item.media.mediaType == MediaType.MANGA &&
        totalVolumes != null &&
        totalVolumes > 0
    var volumeMode by remember(item.media.malId, item.media.mediaType) { mutableStateOf(false) }

    val progressFraction = if (volumeMode && isMangaWithVolumes && totalVolumes != null) {
        (item.entry.volumesProgress.toFloat() / totalVolumes.toFloat()).coerceIn(0f, 1f)
    } else {
        item.progressFraction
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "libraryRowProgress",
    )

    val canIncrement = if (volumeMode && isMangaWithVolumes) {
        totalVolumes == null || item.entry.volumesProgress < totalVolumes
    } else {
        val total = item.media.totalUnits
        total == null || item.entry.progress < total
    }

    val progressText = if (volumeMode && isMangaWithVolumes) {
        "${stringResource(R.string.library_volume_prefix)} ${item.entry.volumesProgress}/$totalVolumes"
    } else {
        formatProgressText(
            progress = item.entry.progress,
            totalUnits = item.media.totalUnits,
            mediaType = item.media.mediaType,
            includePrefix = true,
            spacedSlash = false,
        )
    }

    val metaParts = buildList {
        if (item.media.format.isNotBlank()) add(formatMediaFormatLabel(item.media.format))
        item.media.releaseYear?.let { add(it.toString()) }
    }.joinToString(" • ")

    Surface(
        shape = AniArcShapeTokens.PosterCard,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .fillMaxWidth()
            .height(88.dp)
            .pressScale(rowInteraction, targetScale = 0.99f)
            .clip(AniArcShapeTokens.PosterCard)
            .combinedClickable(
                interactionSource = rowInteraction,
                indication = null,
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            MediaArtwork(
                malId = item.media.malId,
                imageUrl = item.enrichment?.hdCoverUrl ?: item.media.posterUrl,
                contentDescription = item.media.displayTitle(titleLanguage),
                coverAccentHex = item.enrichment?.coverAccentHex,
                crossfadeMs = 0,
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(2f / 3f)
                    .clip(AniArcShapeTokens.Chip),
            )

            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = item.media.displayTitle(titleLanguage),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.entry.syncState == SyncState.PENDING_UPDATE) {
                        PendingSyncDot(
                            size = 7.dp,
                            borderColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (metaParts.isNotEmpty()) {
                        Text(
                            text = metaParts,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    StatusBadge(
                        status = item.entry.status,
                        mediaType = item.media.mediaType,
                        compact = true,
                        onScrim = false,
                    )
                    if (item.entry.score > 0) {
                        UserScoreBadge(score = item.entry.score, compact = true)
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(AniArcShapeTokens.Pill)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .clip(AniArcShapeTokens.Pill)
                                .background(statusColor(item.entry.status)),
                        )
                    }

                    Text(
                        text = progressText,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }

            if (isMangaWithVolumes) {
                val toggleDesc = stringResource(
                    if (volumeMode) {
                        R.string.library_toggle_chapter_desc
                    } else {
                        R.string.library_toggle_volume_desc
                    },
                )
                Surface(
                    onClick = { volumeMode = !volumeMode },
                    shape = AniArcShapeTokens.Pill,
                    color = if (volumeMode) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    contentColor = if (volumeMode) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 32.dp)
                        .semantics { contentDescription = toggleDesc },
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = stringResource(
                                if (volumeMode) {
                                    R.string.library_volume_prefix
                                } else {
                                    R.string.library_chapter_prefix
                                },
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }

            FilledTonalButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (volumeMode && isMangaWithVolumes) {
                        onIncrementVolume()
                    } else {
                        onIncrementProgress()
                    }
                },
                enabled = canIncrement,
                interactionSource = plusInteraction,
                shape = AniArcShapeTokens.Pill,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 48.dp)
                    .widthIn(min = 52.dp)
                    .pressScale(plusInteraction, targetScale = 0.92f),
            ) {
                Text(
                    text = stringResource(R.string.library_plus_one),
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun LibraryLoadingContent(gridMode: Boolean) {
    if (gridMode) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(
                horizontal = AniArcSpacing.ScreenHorizontal,
                vertical = 14.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            userScrollEnabled = false,
            modifier = Modifier.fillMaxSize(),
        ) {
            items(12) {
                MediaPosterCardSkeleton()
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(
                horizontal = AniArcSpacing.ScreenHorizontal,
                vertical = 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            userScrollEnabled = false,
            modifier = Modifier.fillMaxSize(),
        ) {
            items(8) {
                SkeletonBox(
                    shape = AniArcShapeTokens.PosterCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(88.dp),
                )
            }
        }
    }
}

@Composable
private fun LibraryEmptyState(
    isFilterEmpty: Boolean,
    onClearFilters: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
    ) {
        Icon(
            imageVector = if (isFilterEmpty) {
                Icons.Rounded.FilterListOff
            } else {
                Icons.Rounded.CollectionsBookmark
            },
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(56.dp),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(
                if (isFilterEmpty) {
                    R.string.library_empty_filter_title
                } else {
                    R.string.library_empty_status_title
                },
            ),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(
                if (isFilterEmpty) {
                    R.string.library_empty_filter_body
                } else {
                    R.string.library_empty_status_body
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (isFilterEmpty) {
            Spacer(modifier = Modifier.height(20.dp))
            FilledTonalButton(
                onClick = onClearFilters,
                shape = AniArcShapeTokens.Pill,
            ) {
                Text(text = stringResource(R.string.library_clear_filters))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryQuickActionDialog(
    item: LibraryItem,
    titleLanguage: TitleLanguage,
    onDismiss: () -> Unit,
    onIncrementProgress: () -> Unit,
    onSelectStatus: (ListStatus) -> Unit,
    onSelectScore: (Int) -> Unit,
    onOpenDetail: () -> Unit,
    onDelete: () -> Unit,
) {
    var confirmDelete by remember(item.media.malId, item.media.mediaType) { mutableStateOf(false) }
    val totalUnits = item.media.totalUnits
    val canIncrement = totalUnits == null || item.entry.progress < totalUnits

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.media.displayTitle(titleLanguage),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formatProgressText(
                        progress = item.entry.progress,
                        totalUnits = item.media.totalUnits,
                        mediaType = item.media.mediaType,
                        includePrefix = true,
                        spacedSlash = true,
                    ),
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    FilledTonalButton(
                        onClick = onIncrementProgress,
                        enabled = canIncrement,
                        shape = AniArcShapeTokens.Pill,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.library_quick_plus_one),
                            maxLines = 1,
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenDetail,
                        shape = AniArcShapeTokens.Pill,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = stringResource(R.string.library_quick_open_detail),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.library_quick_change_status),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ListStatus.entries.forEach { status ->
                            FilterChip(
                                selected = item.entry.status == status,
                                onClick = { onSelectStatus(status) },
                                shape = AniArcShapeTokens.Chip,
                                label = { Text(formatStatusLabel(status, item.media.mediaType)) },
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.library_quick_rate),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (item.entry.score > 0) {
                            TextButton(
                                onClick = { onSelectScore(0) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            ) {
                                Text(text = stringResource(R.string.library_quick_clear_score))
                            }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for (score in 1..10) {
                            FilterChip(
                                selected = item.entry.score == score,
                                onClick = { onSelectScore(score) },
                                shape = AniArcShapeTokens.Pill,
                                label = {
                                    Text(
                                        text = score.toString(),
                                        style = MaterialTheme.typography.labelMedium.tabular(),
                                    )
                                },
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                TextButton(
                    onClick = {
                        if (confirmDelete) {
                            onDelete()
                        } else {
                            confirmDelete = true
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (confirmDelete) {
                                R.string.library_quick_delete_confirm
                            } else {
                                R.string.library_quick_delete
                            },
                        ),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_close))
            }
        },
    )
}
