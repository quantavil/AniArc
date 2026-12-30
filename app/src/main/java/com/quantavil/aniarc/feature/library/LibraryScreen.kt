package com.quantavil.aniarc.feature.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.layout
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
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
import com.quantavil.aniarc.core.designsystem.components.AiringCountdownPill
import com.quantavil.aniarc.core.designsystem.components.ConnectedChoiceGroup
import com.quantavil.aniarc.core.designsystem.components.ExpressiveChoicePills
import com.quantavil.aniarc.core.designsystem.components.ExpressiveEmptyState
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.ExpressivePageHeader
import com.quantavil.aniarc.core.designsystem.components.ExpressiveSearchField
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.MediaPosterCard
import com.quantavil.aniarc.core.designsystem.components.ScoreBadge
import com.quantavil.aniarc.core.designsystem.components.SettingsIconButton
import com.quantavil.aniarc.core.designsystem.components.SkeletonBox
import com.quantavil.aniarc.core.designsystem.components.UserScoreBadge
import com.quantavil.aniarc.core.designsystem.components.expressiveSquish
import com.quantavil.aniarc.core.designsystem.components.formatMediaFormatLabel
import com.quantavil.aniarc.core.designsystem.components.formatProgressText
import com.quantavil.aniarc.core.designsystem.components.formatStatusLabel
import com.quantavil.aniarc.core.designsystem.components.groupedPageBackground
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimStart
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.DubStatus
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.TitleLanguage

private val STATUS_TAB_ORDER: List<ListStatus?> = listOf(
    ListStatus.CURRENT,
    ListStatus.PLANNING,
    ListStatus.COMPLETED,
    ListStatus.PAUSED,
    ListStatus.DROPPED,
    null,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    val errorFallback = stringResource(R.string.library_snackbar_update_failed)
    var quickActionItem by remember { mutableStateOf<LibraryItem?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is LibraryUiEvent.ShowUndoAutoComplete -> {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    val result = snackbarHostState.showSnackbar(
                        message = String.format(completedTemplate, event.title),
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoAutoComplete(event.previousEntry)
                    }
                }

                is LibraryUiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(
                        message = event.message.ifBlank { errorFallback },
                        duration = SnackbarDuration.Short,
                    )
                }
            }
        }
    }

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val totalCount = uiState.statusCounts[null] ?: 0
    val currentCount = uiState.statusCounts[ListStatus.CURRENT] ?: 0
    val activeVerb = if (uiState.mediaType == MediaType.ANIME) {
        stringResource(R.string.status_watching).lowercase()
    } else {
        stringResource(R.string.status_reading).lowercase()
    }
    val subtitle = when {
        totalCount == 0 -> null
        currentCount > 0 -> "$totalCount titles • $currentCount $activeVerb"
        totalCount == 1 -> "1 title"
        else -> "$totalCount titles"
    }

    val activeFilterCount = uiState.filter.activeFilterCount
    val hasActiveQueryOrFilters = uiState.filter.query.isNotBlank() || activeFilterCount > 0

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = if (uiState.gridMode) {
            MaterialTheme.colorScheme.background
        } else {
            groupedPageBackground()
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = navBottomInset + 92.dp),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Fixed top editorial chrome collapses smoothly inside scrollable content when using grid/list
            val fade = ExpressiveMotion.finiteEffectsSpec()
            AnimatedContent(
                targetState = uiState.gridMode,
                transitionSpec = { fadeIn(fade) togetherWith fadeOut(fade) },
                label = "libraryLayoutMode",
                modifier = Modifier.fillMaxSize(),
            ) { isGrid ->
                if (isGrid) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 114.dp),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = navBottomInset + AniArcSpacing.DockClearance,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                            LibraryTopSection(
                                subtitle = subtitle,
                                mediaType = uiState.mediaType,
                                gridMode = uiState.gridMode,
                                query = uiState.filter.query,
                                activeFilterCount = activeFilterCount,
                                selectedStatus = uiState.filter.status,
                                statusCounts = uiState.statusCounts,
                                onSelectMediaType = viewModel::selectMediaType,
                                onToggleGridMode = viewModel::toggleGridMode,
                                onOpenFilters = viewModel::openFilterSheet,
                                onOpenSettings = onOpenSettings,
                                onQueryChange = viewModel::onQueryChange,
                                onSelectStatus = viewModel::selectStatus,
                                bleedHorizontal = 16.dp,
                            )
                        }

                        when {
                            uiState.isLoading -> {
                                items(9, key = { "skel_$it" }) {
                                    SkeletonBox(
                                        shape = RoundedCornerShape(20.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(0.54f),
                                    )
                                }
                            }

                            uiState.filteredItems.isEmpty() -> {
                                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                                    LibraryEmptySection(
                                        hasActiveFilters = hasActiveQueryOrFilters,
                                        onClearFilters = {
                                            viewModel.onQueryChange("")
                                            viewModel.clearAllFilters()
                                        },
                                    )
                                }
                            }

                            else -> {
                                items(
                                    items = uiState.filteredItems,
                                    key = { "${it.media.mediaType}_${it.media.malId}" },
                                ) { item ->
                                    LibraryPosterGridCard(
                                        item = item,
                                        titleLanguage = uiState.titleLanguage,
                                        showDubBadge = uiState.showDubBadge,
                                        dubStatus = uiState.dubIndex.statusFor(item.media.malId, item.media.mediaType),
                                        onClick = { onOpenDetail(item.media.malId, item.media.mediaType) },
                                        onLongClick = { quickActionItem = item },
                                        onDecrement = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.decrementProgress(item)
                                        },
                                        onPlusOne = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.incrementProgress(item)
                                        },
                                        modifier = Modifier
                                            .testTag("library_card_${item.media.mediaType}_${item.media.malId}"),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            bottom = navBottomInset + AniArcSpacing.DockClearance,
                        ),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item(key = "header") {
                            LibraryTopSection(
                                subtitle = subtitle,
                                mediaType = uiState.mediaType,
                                gridMode = uiState.gridMode,
                                query = uiState.filter.query,
                                activeFilterCount = activeFilterCount,
                                selectedStatus = uiState.filter.status,
                                statusCounts = uiState.statusCounts,
                                onSelectMediaType = viewModel::selectMediaType,
                                onToggleGridMode = viewModel::toggleGridMode,
                                onOpenFilters = viewModel::openFilterSheet,
                                onOpenSettings = onOpenSettings,
                                onQueryChange = viewModel::onQueryChange,
                                onSelectStatus = viewModel::selectStatus,
                                bleedHorizontal = 0.dp,
                            )
                        }

                        when {
                            uiState.isLoading -> {
                                items(7, key = { "list_skel_$it" }) {
                                    SkeletonBox(
                                        shape = RoundedCornerShape(24.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 4.dp)
                                            .height(92.dp),
                                    )
                                }
                            }

                            uiState.filteredItems.isEmpty() -> {
                                item(key = "empty") {
                                    LibraryEmptySection(
                                        hasActiveFilters = hasActiveQueryOrFilters,
                                        onClearFilters = {
                                            viewModel.onQueryChange("")
                                            viewModel.clearAllFilters()
                                        },
                                    )
                                }
                            }

                            else -> {
                                itemsIndexed(
                                    items = uiState.filteredItems,
                                    key = { _, it -> "${it.media.mediaType}_${it.media.malId}" },
                                ) { index, item ->
                                    LibrarySegmentedListRow(
                                        item = item,
                                        index = index,
                                        count = uiState.filteredItems.size,
                                        titleLanguage = uiState.titleLanguage,
                                        showDubBadge = uiState.showDubBadge,
                                        dubStatus = uiState.dubIndex.statusFor(item.media.malId, item.media.mediaType),
                                        onClick = { onOpenDetail(item.media.malId, item.media.mediaType) },
                                        onLongClick = { quickActionItem = item },
                                        onDecrement = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.decrementProgress(item)
                                        },
                                        onPlusOne = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.incrementProgress(item)
                                        },
                                        onDecrementVolume = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.decrementVolume(item)
                                        },
                                        onPlusOneVolume = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.incrementVolume(item)
                                        },
                                        modifier = Modifier
                                            .padding(horizontal = 16.dp)
                                            .padding(top = if (index == 0) 4.dp else ListItemDefaults.SegmentedGap)
                                            .testTag("library_card_${item.media.mediaType}_${item.media.malId}"),
                                    )
                                }
                            }
                        }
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

    val activeQuickItem = quickActionItem
    if (activeQuickItem != null) {
        LibraryQuickEditSheet(
            item = activeQuickItem,
            titleLanguage = uiState.titleLanguage,
            onPlusOne = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.incrementProgress(activeQuickItem)
                quickActionItem = null
            },
            onStatusSelect = { status ->
                viewModel.updateStatus(activeQuickItem, status)
                quickActionItem = null
            },
            onScoreSelect = { score ->
                viewModel.updateScore(activeQuickItem, score)
                quickActionItem = null
            },
            onOpenDetail = {
                quickActionItem = null
                onOpenDetail(activeQuickItem.media.malId, activeQuickItem.media.mediaType)
            },
            onDelete = {
                viewModel.deleteEntry(activeQuickItem)
                quickActionItem = null
            },
            onDismiss = { quickActionItem = null },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LibraryTopSection(
    subtitle: String?,
    mediaType: MediaType,
    gridMode: Boolean,
    query: String,
    activeFilterCount: Int,
    selectedStatus: ListStatus?,
    statusCounts: Map<ListStatus?, Int>,
    onSelectMediaType: (MediaType) -> Unit,
    onToggleGridMode: () -> Unit,
    onOpenFilters: () -> Unit,
    onOpenSettings: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectStatus: (ListStatus?) -> Unit,
    bleedHorizontal: androidx.compose.ui.unit.Dp,
) {
    val bleedModifier = if (bleedHorizontal > 0.dp) {
        Modifier.fillMaxWidth().let { base ->
            base.layoutBleedHorizontal(bleedHorizontal)
        }
    } else {
        Modifier.fillMaxWidth()
    }
    Column(modifier = bleedModifier.padding(bottom = 8.dp)) {
        ExpressivePageHeader(
            title = "Library",
            subtitle = subtitle,
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalIconButton(
                        onClick = onToggleGridMode,
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = if (gridMode) {
                                Icons.AutoMirrored.Rounded.ViewList
                            } else {
                                Icons.Rounded.GridView
                            },
                            contentDescription = stringResource(
                                if (gridMode) R.string.library_toggle_list_view else R.string.library_toggle_grid_view,
                            ),
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    BadgedBox(
                        badge = {
                            if (activeFilterCount > 0) {
                                Badge {
                                    Text(
                                        text = activeFilterCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                    )
                                }
                            }
                        },
                    ) {
                        FilledTonalIconButton(
                            onClick = onOpenFilters,
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (activeFilterCount > 0) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (activeFilterCount > 0) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            ),
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("library_filter_btn")
                                .semantics {
                                    if (activeFilterCount > 0) {
                                        contentDescription = "$activeFilterCount active filters"
                                    }
                                },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FilterList,
                                contentDescription = stringResource(R.string.library_open_filters),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    SettingsIconButton(onClick = onOpenSettings)
                }
            },
        )

        ConnectedChoiceGroup(
            options = listOf(MediaType.ANIME, MediaType.MANGA),
            selected = mediaType,
            label = { type ->
                stringResource(if (type == MediaType.ANIME) R.string.media_anime else R.string.media_manga)
            },
            onSelect = onSelectMediaType,
            testTagFor = { type ->
                if (type == MediaType.ANIME) "library_segment_anime" else "library_segment_manga"
            },
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        Spacer(Modifier.height(12.dp))

        ExpressiveSearchField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = stringResource(R.string.library_search_placeholder),
            clearContentDescription = stringResource(R.string.library_clear_search),
            fieldModifier = Modifier.testTag("library_search_input"),
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        Spacer(Modifier.height(12.dp))

        ExpressiveChoicePills(
            options = STATUS_TAB_ORDER,
            selected = selectedStatus,
            keyFor = { it?.name ?: "ALL" },
            label = { status ->
                val count = statusCounts[status] ?: 0
                val baseLabel = if (status == null) {
                    stringResource(R.string.status_all)
                } else {
                    formatStatusLabel(status, mediaType)
                }
                stringResource(R.string.library_status_count_format, baseLabel, count)
            },
            onSelect = onSelectStatus,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LibraryPosterGridCard(
    item: LibraryItem,
    titleLanguage: TitleLanguage,
    showDubBadge: Boolean,
    dubStatus: DubStatus,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDecrement: () -> Unit,
    onPlusOne: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayTitle = item.media.displayTitle(titleLanguage)
    val posterUrl = item.enrichment?.hdCoverUrl ?: item.media.posterUrl
    val statusTone = statusColor(item.entry.status)
    val totalUnits = item.media.totalUnits?.takeIf { it > 0 }
    val isCompleted = item.entry.status == ListStatus.COMPLETED ||
        (totalUnits != null && item.entry.progress >= totalUnits)
    val canDecrement = item.entry.progress > 0
    val canIncrement = !isCompleted
    val animatedProgress by animateFloatAsState(
        targetValue = item.progressFraction,
        animationSpec = ExpressiveMotion.spatialSpec(),
        label = "libGridProgress",
    )
    val interactionSource = remember { MutableInteractionSource() }
    val minusInteraction = remember { MutableInteractionSource() }
    val plusInteraction = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val decrementContentDescription = if (item.media.mediaType == MediaType.ANIME) {
        stringResource(R.string.library_decrement_episode_cd, displayTitle)
    } else {
        stringResource(R.string.library_decrement_chapter_cd, displayTitle)
    }
    val plusOneContentDescription = when {
        isCompleted -> stringResource(R.string.library_completed_cd, displayTitle)
        item.media.mediaType == MediaType.ANIME -> stringResource(R.string.library_increment_episode_cd, displayTitle)
        else -> stringResource(R.string.library_increment_chapter_cd, displayTitle)
    }
    val scheme = MaterialTheme.colorScheme
    val countAnnotated = remember(item.entry.progress, totalUnits, isCompleted, scheme.onSurface, scheme.onSurfaceVariant, statusTone) {
        buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = if (isCompleted) statusTone else scheme.onSurface,
                    fontWeight = FontWeight.Bold,
                ),
            ) {
                append(item.entry.progress.toString())
            }
            withStyle(
                SpanStyle(
                    color = if (isCompleted) statusTone.copy(alpha = 0.8f) else scheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                ),
            ) {
                append("/")
                append(totalUnits?.toString() ?: "?")
            }
        }
    }

    val cardShape = RoundedCornerShape(20.dp)
    val posterShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)

    Surface(
        shape = cardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        modifier = modifier
            .fillMaxWidth()
            .expressiveSquish(interactionSource, 0.96f)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.68f)
                    .clip(posterShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                MediaArtwork(
                    malId = item.media.malId,
                    imageUrl = posterUrl,
                    contentDescription = displayTitle,
                    coverAccentHex = item.enrichment?.coverAccentHex,
                    crossfadeMs = 0,
                    modifier = Modifier.fillMaxSize(),
                )

                val hasSyncBadge = item.entry.syncState == SyncState.PENDING_UPDATE ||
                    item.entry.syncState == SyncState.SYNC_FAILED
                val showDubPill = showDubBadge &&
                    item.media.mediaType == MediaType.ANIME &&
                    (dubStatus == DubStatus.DUBBED || dubStatus == DubStatus.PARTIAL_DUB)

                // Subtle bottom gradient scrim so badges and the flat progress bar pop cleanly
                if (hasSyncBadge || showDubPill || animatedProgress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.30f)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(HeroScrimStart, HeroScrimEnd.copy(alpha = 0.72f)),
                                ),
                            ),
                    )
                }

                // Community rating badge (top-left)
                val communityScore = item.media.meanScore
                if (communityScore != null && communityScore > 0f) {
                    ScoreBadge(
                        score = communityScore,
                        compact = true,
                        onScrim = true,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp),
                    )
                }

                // User score badge (top-right)
                if (item.entry.score > 0) {
                    UserScoreBadge(
                        score = item.entry.score,
                        compact = true,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                    )
                }

                // Sync state icon & dub status pill (bottom-left above flat progress bar)
                if (hasSyncBadge || showDubPill) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 6.dp, end = 6.dp, bottom = 8.dp),
                    ) {
                        if (hasSyncBadge) {
                            LibrarySyncBadge(syncState = item.entry.syncState)
                        }
                        if (showDubPill) {
                            Surface(
                                shape = CircleShape,
                                color = HeroScrimEnd.copy(alpha = 0.78f),
                                contentColor = OnScrimColor,
                            ) {
                                Text(
                                    text = if (dubStatus == DubStatus.DUBBED) "DUB" else "DUB~",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = OnScrimColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }

                // Crisp flat status-colored progress bar flush along bottom edge
                if (animatedProgress > 0f) {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        color = statusTone,
                        trackColor = OnScrimColor.copy(alpha = 0.24f),
                        strokeCap = StrokeCap.Butt,
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .align(Alignment.BottomCenter),
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )

                val fontScale = LocalDensity.current.fontScale
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val stackStepper = fontScale >= 1.3f && maxWidth < 120.dp
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isCompleted) {
                            statusTone.copy(alpha = 0.08f)
                        } else {
                            scheme.surfaceContainerHigh
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isCompleted) {
                                statusTone.copy(alpha = 0.30f)
                            } else {
                                scheme.outlineVariant.copy(alpha = 0.28f)
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (stackStepper) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = countAnnotated,
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 38.dp),
                                ) {
                                    Surface(
                                        onClick = onDecrement,
                                        enabled = canDecrement,
                                        interactionSource = minusInteraction,
                                        shape = RoundedCornerShape(bottomStart = 9.dp),
                                        color = scheme.surfaceContainerHigh.copy(alpha = 0f),
                                        contentColor = if (canDecrement) {
                                            scheme.onSurfaceVariant
                                        } else {
                                            scheme.onSurfaceVariant.copy(alpha = 0.32f)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 38.dp)
                                            .expressiveSquish(minusInteraction, 0.86f)
                                            .testTag("library_grid_minus_one_${item.media.malId}"),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Remove,
                                                contentDescription = decrementContentDescription,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                    Surface(
                                        onClick = onPlusOne,
                                        enabled = canIncrement,
                                        interactionSource = plusInteraction,
                                        shape = RoundedCornerShape(bottomEnd = 9.dp),
                                        color = if (isCompleted) {
                                            statusTone.copy(alpha = 0f)
                                        } else {
                                            statusTone.copy(alpha = 0.14f)
                                        },
                                        contentColor = statusTone,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 38.dp)
                                            .expressiveSquish(plusInteraction, 0.86f)
                                            .testTag("library_grid_plus_one_${item.media.malId}"),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (isCompleted) Icons.Rounded.Check else Icons.Rounded.Add,
                                                contentDescription = plusOneContentDescription,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 40.dp),
                            ) {
                                Surface(
                                    onClick = onDecrement,
                                    enabled = canDecrement,
                                    interactionSource = minusInteraction,
                                    shape = RoundedCornerShape(topStart = 9.dp, bottomStart = 9.dp),
                                    color = scheme.surfaceContainerHigh.copy(alpha = 0f),
                                    contentColor = if (canDecrement) {
                                        scheme.onSurfaceVariant
                                    } else {
                                        scheme.onSurfaceVariant.copy(alpha = 0.32f)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .widthIn(min = 32.dp)
                                        .heightIn(min = 40.dp)
                                        .expressiveSquish(minusInteraction, 0.86f)
                                        .testTag("library_grid_minus_one_${item.media.malId}"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Remove,
                                            contentDescription = decrementContentDescription,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 2.dp),
                                ) {
                                    Text(
                                        text = countAnnotated,
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                Surface(
                                    onClick = onPlusOne,
                                    enabled = canIncrement,
                                    interactionSource = plusInteraction,
                                    shape = RoundedCornerShape(topEnd = 9.dp, bottomEnd = 9.dp),
                                    color = if (isCompleted) {
                                        statusTone.copy(alpha = 0f)
                                    } else {
                                        statusTone.copy(alpha = 0.14f)
                                    },
                                    contentColor = statusTone,
                                    modifier = Modifier
                                        .weight(1f)
                                        .widthIn(min = 32.dp)
                                        .heightIn(min = 40.dp)
                                        .expressiveSquish(plusInteraction, 0.86f)
                                        .testTag("library_grid_plus_one_${item.media.malId}"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isCompleted) Icons.Rounded.Check else Icons.Rounded.Add,
                                            contentDescription = plusOneContentDescription,
                                            modifier = Modifier.size(15.dp),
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

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LibrarySegmentedListRow(
    item: LibraryItem,
    index: Int,
    count: Int,
    titleLanguage: TitleLanguage,
    showDubBadge: Boolean,
    dubStatus: DubStatus,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDecrement: () -> Unit,
    onPlusOne: () -> Unit,
    onDecrementVolume: () -> Unit,
    onPlusOneVolume: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayTitle = item.media.displayTitle(titleLanguage)
    val posterUrl = item.enrichment?.hdCoverUrl ?: item.media.posterUrl
    val isManga = item.media.mediaType == MediaType.MANGA
    var useVolumeMode by remember(item.media.malId, isManga) { mutableStateOf(false) }
    val statusTone = statusColor(item.entry.status)
    val animatedProgress by animateFloatAsState(
        targetValue = item.progressFraction,
        animationSpec = ExpressiveMotion.spatialSpec(),
        label = "libRowProgress",
    )
    val haptics = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val shape = ListItemDefaults.segmentedShapes(index = index, count = count).shape

    val metaText = remember(item.media.format, item.media.releaseYear) {
        buildList {
            if (item.media.format.isNotBlank()) add(formatMediaFormatLabel(item.media.format))
            item.media.releaseYear?.let { add(it.toString()) }
        }.joinToString(" • ")
    }

    val isVolumeStep = isManga && useVolumeMode
    val progressText = if (isVolumeStep) {
        val totalVol = item.media.totalVolumes?.toString() ?: "?"
        "Vol ${item.entry.volumesProgress}/$totalVol"
    } else {
        formatProgressText(item.entry.progress, item.media.totalUnits, item.media.mediaType)
    }

    val communityScore = item.media.meanScore?.takeIf { it > 0f }
    val userScore = item.entry.score.takeIf { it > 0 }
    val totalStepMax = if (isVolumeStep) {
        item.media.totalVolumes?.takeIf { it > 0 }
    } else {
        item.media.totalUnits?.takeIf { it > 0 }
    }
    val currentStepValue = if (isVolumeStep) item.entry.volumesProgress else item.entry.progress
    val isCompleted = if (isVolumeStep) {
        totalStepMax != null && currentStepValue >= totalStepMax
    } else {
        item.entry.status == ListStatus.COMPLETED || (totalStepMax != null && currentStepValue >= totalStepMax)
    }
    val canDecrement = currentStepValue > 0
    val canIncrement = !isCompleted
    val minusContentDescription = when {
        isVolumeStep -> stringResource(R.string.library_decrement_volume_cd, displayTitle)
        isManga -> stringResource(R.string.library_decrement_chapter_cd, displayTitle)
        else -> stringResource(R.string.library_decrement_episode_cd, displayTitle)
    }
    val plusContentDescription = when {
        isCompleted -> stringResource(R.string.library_completed_cd, displayTitle)
        isVolumeStep -> stringResource(R.string.library_increment_volume_cd, displayTitle)
        isManga -> stringResource(R.string.library_increment_chapter_cd, displayTitle)
        else -> stringResource(R.string.library_increment_episode_cd, displayTitle)
    }

    Surface(
        shape = shape,
        color = scheme.surfaceContainerHigh,
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(84.dp)
                    .clip(RoundedCornerShape(14.dp)),
            ) {
                MediaArtwork(
                    malId = item.media.malId,
                    imageUrl = posterUrl,
                    contentDescription = displayTitle,
                    coverAccentHex = item.enrichment?.coverAccentHex,
                    crossfadeMs = 0,
                    modifier = Modifier.fillMaxSize(),
                )
                if (item.entry.syncState == SyncState.PENDING_UPDATE ||
                    item.entry.syncState == SyncState.SYNC_FAILED
                ) {
                    LibrarySyncBadge(
                        syncState = item.entry.syncState,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp),
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (communityScore != null || userScore != null || metaText.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (communityScore != null) {
                            ScoreBadge(
                                score = communityScore,
                                compact = true,
                                onScrim = false,
                            )
                        }
                        if (userScore != null) {
                            UserScoreBadge(
                                score = userScore,
                                compact = true,
                            )
                        }
                        if (metaText.isNotBlank()) {
                            Text(
                                text = metaText,
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatStatusLabel(item.entry.status, item.media.mediaType),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusTone,
                    )
                    Text(
                        text = progressText,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = scheme.onSurfaceVariant,
                    )
                    if (isManga) {
                        val toggleCd = if (useVolumeMode) {
                            "Switch to chapters for $displayTitle"
                        } else {
                            "Switch to volumes for $displayTitle"
                        }
                        Surface(
                            onClick = { useVolumeMode = !useVolumeMode },
                            shape = CircleShape,
                            color = scheme.surfaceContainerHighest,
                            border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .heightIn(min = 32.dp)
                                .semantics { contentDescription = toggleCd },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = if (useVolumeMode) "Vol" else "Ch",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }
                    if (showDubBadge &&
                        item.media.mediaType == MediaType.ANIME &&
                        (dubStatus == DubStatus.DUBBED || dubStatus == DubStatus.PARTIAL_DUB)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = scheme.secondaryContainer,
                            contentColor = scheme.onSecondaryContainer,
                        ) {
                            Text(
                                text = if (dubStatus == DubStatus.DUBBED) "DUB" else "PARTIAL DUB",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (item.entry.status == ListStatus.CURRENT && item.media.mediaType == MediaType.ANIME) {
                        AiringCountdownPill(
                            nextEpisodeNumber = item.enrichment?.nextEpisodeNumber,
                            nextAiringAtEpochSec = item.enrichment?.nextAiringAtEpochSec,
                            compact = true,
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    color = statusTone,
                    trackColor = statusTone.copy(alpha = 0.18f),
                    strokeCap = StrokeCap.Butt,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp)
                        .height(4.dp),
                )
            }

            val minusInteraction = remember { MutableInteractionSource() }
            val plusInteraction = remember { MutableInteractionSource() }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.width(48.dp),
            ) {
                Surface(
                    onClick = if (isVolumeStep) onDecrementVolume else onDecrement,
                    enabled = canDecrement,
                    interactionSource = minusInteraction,
                    shape = RoundedCornerShape(12.dp),
                    color = scheme.surfaceContainerHighest.copy(alpha = 0.7f),
                    contentColor = if (canDecrement) {
                        scheme.onSurfaceVariant
                    } else {
                        scheme.onSurfaceVariant.copy(alpha = 0.32f)
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = scheme.outlineVariant.copy(alpha = 0.28f),
                    ),
                    modifier = Modifier
                        .size(width = 48.dp, height = 44.dp)
                        .expressiveSquish(minusInteraction, 0.88f)
                        .testTag("library_list_minus_one_${item.media.malId}"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = minusContentDescription,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Surface(
                    onClick = if (isVolumeStep) onPlusOneVolume else onPlusOne,
                    enabled = canIncrement,
                    interactionSource = plusInteraction,
                    shape = RoundedCornerShape(12.dp),
                    color = if (isCompleted) {
                        statusTone.copy(alpha = 0.08f)
                    } else {
                        statusTone.copy(alpha = 0.16f)
                    },
                    contentColor = statusTone,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isCompleted) {
                            statusTone.copy(alpha = 0.30f)
                        } else {
                            statusTone.copy(alpha = 0.22f)
                        },
                    ),
                    modifier = Modifier
                        .size(width = 48.dp, height = 44.dp)
                        .expressiveSquish(plusInteraction, 0.88f)
                        .testTag("library_list_plus_one_${item.media.malId}"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isCompleted) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = plusContentDescription,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LibraryEmptySection(
    hasActiveFilters: Boolean,
    onClearFilters: () -> Unit,
) {
    ExpressiveEmptyState(
        icon = if (hasActiveFilters) {
            Icons.Rounded.FilterListOff
        } else {
            Icons.Rounded.CollectionsBookmark
        },
        title = stringResource(
            if (hasActiveFilters) R.string.library_empty_filter_title else R.string.library_empty_status_title,
        ),
        body = stringResource(
            if (hasActiveFilters) R.string.library_empty_filter_body else R.string.library_empty_status_body,
        ),
        action = {
            if (hasActiveFilters) {
                FilledTonalButton(
                    onClick = onClearFilters,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = stringResource(R.string.library_clear_filters),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun LibraryQuickEditSheet(
    item: LibraryItem,
    titleLanguage: TitleLanguage,
    onPlusOne: () -> Unit,
    onStatusSelect: (ListStatus) -> Unit,
    onScoreSelect: (Int) -> Unit,
    onOpenDetail: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val displayTitle = item.media.displayTitle(titleLanguage)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MediaPosterCard(
                    malId = item.media.malId,
                    title = displayTitle,
                    posterUrl = item.enrichment?.hdCoverUrl ?: item.media.posterUrl,
                    coverAccentHex = item.enrichment?.coverAccentHex,
                    showTitle = false,
                    onClick = onOpenDetail,
                    modifier = Modifier.width(62.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = formatProgressText(item.entry.progress, item.media.totalUnits, item.media.mediaType),
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onPlusOne,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.library_quick_plus_one), fontWeight = FontWeight.Bold)
                }
                FilledTonalButton(
                    onClick = onOpenDetail,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.heightIn(min = 52.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.library_quick_details), fontWeight = FontWeight.Bold)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.library_quick_change_status),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ListStatus.entries.forEach { status ->
                        val selected = item.entry.status == status
                        ToggleButton(
                            checked = selected,
                            onCheckedChange = { onStatusSelect(status) },
                            colors = ToggleButtonDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        ) {
                            Text(
                                text = formatStatusLabel(status, item.media.mediaType),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.library_quick_rate),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (score in 1..10) {
                        val selected = item.entry.score == score
                        ToggleButton(
                            checked = selected,
                            onCheckedChange = { onScoreSelect(if (selected) 0 else score) },
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            colors = ToggleButtonDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                checkedContainerColor = MaterialTheme.colorScheme.primary,
                                checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            Text(
                                text = score.toString(),
                                style = MaterialTheme.typography.labelLarge.tabular(),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            TextButton(
                onClick = {
                    if (confirmDelete) onDelete() else confirmDelete = true
                },
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
                modifier = Modifier.align(Alignment.End),
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(
                        if (confirmDelete) R.string.library_quick_delete_confirm else R.string.library_quick_delete,
                    ),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun LibrarySyncBadge(
    syncState: SyncState,
    modifier: Modifier = Modifier,
) {
    val isFailed = syncState == SyncState.SYNC_FAILED
    val containerColor = if (isFailed) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.94f)
    } else {
        HeroScrimEnd.copy(alpha = 0.80f)
    }
    val tint = if (isFailed) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.tertiary
    }
    val description = if (isFailed) "Sync failed" else "Pending sync"
    Surface(
        shape = CircleShape,
        color = containerColor,
        contentColor = tint,
        modifier = modifier
            .size(18.dp)
            .semantics { contentDescription = description },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (isFailed) Icons.Rounded.CloudOff else Icons.Rounded.Sync,
                contentDescription = null,
                modifier = Modifier.size(11.dp),
            )
        }
    }
}

private fun Modifier.layoutBleedHorizontal(horizontal: androidx.compose.ui.unit.Dp): Modifier =
    layout { measurable, constraints ->
        val extra = horizontal.roundToPx() * 2
        val placeable = measurable.measure(
            constraints.copy(
                minWidth = constraints.minWidth + extra,
                maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + extra else constraints.maxWidth,
            ),
        )
        layout(placeable.width - extra, placeable.height) {
            placeable.place(-horizontal.roundToPx(), 0)
        }
    }
