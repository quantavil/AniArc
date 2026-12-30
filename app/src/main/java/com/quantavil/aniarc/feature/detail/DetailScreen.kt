package com.quantavil.aniarc.feature.detail

import android.app.Activity
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.rememberArtworkScheme
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.LocalOverArtworkStatusBar
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaReview
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.feature.detail.components.DetailActionStack
import com.quantavil.aniarc.feature.detail.components.DetailHeroHeader
import com.quantavil.aniarc.feature.detail.components.DetailLoadingSkeleton
import com.quantavil.aniarc.feature.detail.components.DetailTopOverlayBar
import com.quantavil.aniarc.feature.detail.components.FloatingQuickTrackPill
import com.quantavil.aniarc.feature.detail.components.ReviewReaderSheet
import com.quantavil.aniarc.feature.detail.components.TitleLanguagePickerSheet
import com.quantavil.aniarc.feature.detail.components.buildMalMediaUrl
import com.quantavil.aniarc.feature.detail.components.copyToClipboard
import com.quantavil.aniarc.feature.detail.components.isYoutubeUrl
import com.quantavil.aniarc.feature.detail.components.openUrlSafely
import com.quantavil.aniarc.feature.detail.components.openYoutubeUrl
import com.quantavil.aniarc.feature.detail.components.openYoutubeVideo
import com.quantavil.aniarc.feature.detail.components.shareMedia
import com.quantavil.aniarc.feature.detail.tabs.DetailMetadataSection
import com.quantavil.aniarc.feature.detail.tabs.DetailSectionHeading
import com.quantavil.aniarc.feature.detail.tabs.OverviewTabContent
import com.quantavil.aniarc.feature.detail.tabs.StatsMediaTabContent
import com.quantavil.aniarc.feature.detail.tabs.charactersSectionItemCount
import com.quantavil.aniarc.feature.detail.tabs.charactersSectionItems
import com.quantavil.aniarc.feature.detail.tabs.computeFilteredCharacters
import com.quantavil.aniarc.feature.detail.tabs.computeFilteredReviews
import com.quantavil.aniarc.feature.detail.tabs.reviewsSectionItemCount
import com.quantavil.aniarc.feature.detail.tabs.reviewsSectionItems
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalFoundationApi::class,
)
@Composable
fun DetailScreen(
    malId: Int,
    mediaType: MediaType,
    onBack: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(malId, mediaType) {
        viewModel.load(malId, mediaType)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val undoLabel = stringResource(R.string.action_undo)
    val msgAdded = stringResource(R.string.detail_snackbar_added)
    val msgSaved = stringResource(R.string.detail_snackbar_saved)
    val msgDeleted = stringResource(R.string.detail_snackbar_deleted)
    val msgRestored = stringResource(R.string.detail_snackbar_restored)
    val msgCompleted = stringResource(R.string.detail_snackbar_completed)
    val msgMovedWatching = stringResource(R.string.detail_snackbar_moved_watching)
    val msgMovedReading = stringResource(R.string.detail_snackbar_moved_reading)
    val msgError = stringResource(R.string.detail_snackbar_error)
    val msgCopied = stringResource(R.string.detail_action_copied)
    val preliminaryTag = stringResource(R.string.detail_reviews_tag_preliminary)

    // Sheet-level ephemeral UI state
    var readerReviews by remember { mutableStateOf<List<MediaReview>?>(null) }
    var readerInitialIndex by remember { mutableIntStateOf(0) }

    // Continuous-scroll section filter & expand state (saveable per stacked destination)
    var reviewSort by rememberSaveable { mutableStateOf(ReviewSort.HELPFUL) }
    var selectedReviewScore by rememberSaveable { mutableStateOf<Int?>(null) }
    var selectedReviewTag by rememberSaveable { mutableStateOf<String?>(null) }
    var reviewsExpanded by rememberSaveable { mutableStateOf(false) }

    var characterRoleFilter by rememberSaveable { mutableStateOf(CharacterRoleFilter.ALL) }
    var vaLanguageFilter by rememberSaveable { mutableStateOf(VaLanguageFilter.JP) }
    var charactersGridMode by rememberSaveable { mutableStateOf(false) }
    var charactersExpanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is DetailEvent.AutoCompleted -> {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    val res = snackbarHostState.showSnackbar(
                        message = msgCompleted,
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Short,
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.undo(event.previousEntry)
                    }
                }

                is DetailEvent.MovedToCurrent -> {
                    snackbarHostState.showSnackbar(
                        message = if (event.mediaType == MediaType.ANIME) msgMovedWatching else msgMovedReading,
                        duration = SnackbarDuration.Short,
                    )
                }

                is DetailEvent.EntryDeleted -> {
                    val res = snackbarHostState.showSnackbar(
                        message = msgDeleted,
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Short,
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.undo(event.previousEntry)
                    }
                }

                DetailEvent.AddedToLibrary -> {
                    snackbarHostState.showSnackbar(msgAdded, duration = SnackbarDuration.Short)
                }

                DetailEvent.EntrySaved -> {
                    snackbarHostState.showSnackbar(msgSaved, duration = SnackbarDuration.Short)
                }

                DetailEvent.EntryRestored -> {
                    snackbarHostState.showSnackbar(msgRestored, duration = SnackbarDuration.Short)
                }

                is DetailEvent.Error -> {
                    snackbarHostState.showSnackbar(event.message ?: msgError, duration = SnackbarDuration.Short)
                }
            }
        }
    }

    val baseScheme = MaterialTheme.colorScheme
    val isDark = baseScheme.background.luminance() < 0.5f
    val accentArgb = if (state.perTitleAccentEnabled) state.enrichment?.coverAccentHex else null
    val detailScheme = rememberArtworkScheme(accentHex = accentArgb, dark = isDark)

    val view = LocalView.current
    val density = LocalDensity.current
    val containerSize = LocalWindowInfo.current.containerSize
    val widthDp = with(density) { containerSize.width.toDp() }
    val heightDp = with(density) { containerSize.height.toDp() }
    val wide = widthDp >= 600.dp

    val listState = rememberLazyListState()
    val wideListState = rememberLazyListState()
    val activeListState = if (wide) wideListState else listState

    val detailHeroHeight = remember(heightDp, widthDp, wide) {
        if (wide) {
            (heightDp * 0.50f).coerceIn(300.dp, 460.dp)
        } else {
            minOf(heightDp * 0.56f, widthDp * 1.34f)
        }
    }
    val heroHeightPx = remember(density, detailHeroHeight) { with(density) { detailHeroHeight.toPx() } }

    var topOverlayHeightPx by remember { mutableIntStateOf(0) }
    var inlineTabBarHeightPx by remember { mutableIntStateOf(0) }
    var pinnedTabBarHeightPx by remember { mutableIntStateOf(0) }
    val pinnedTabChromeExtraPx = remember(density) { with(density) { 17.dp.roundToPx() } }
    val effectiveTabBarHeightPx = if (pinnedTabBarHeightPx > 0) {
        pinnedTabBarHeightPx
    } else if (inlineTabBarHeightPx > 0) {
        inlineTabBarHeightPx + pinnedTabChromeExtraPx
    } else {
        0
    }
    val stickyTopOffsetPx = topOverlayHeightPx + effectiveTabBarHeightPx
    val anchorLineSlopPx = remember(density) { with(density) { 48.dp.roundToPx() } }
    val anchorCorrectionSlopPx = remember(density) { with(density) { 8.dp.roundToPx() } }

    // Precompute filtered lists & exact section anchor indices so LazyColumn and scroll-spy stay 100% in sync.
    val filteredReviews = remember(state.reviews, reviewSort, selectedReviewScore, selectedReviewTag, preliminaryTag) {
        computeFilteredReviews(
            reviews = state.reviews,
            sort = reviewSort,
            selectedScore = selectedReviewScore,
            selectedTag = selectedReviewTag,
            preliminaryTag = preliminaryTag,
        )
    }
    val filteredCharacters = remember(state.characters, characterRoleFilter) {
        computeFilteredCharacters(
            characters = state.characters,
            roleFilter = characterRoleFilter,
        )
    }

    val hasActiveReviewFilter = selectedReviewScore != null || selectedReviewTag != null
    val reviewsItemCount = remember(
        state.reviews.size,
        filteredReviews.size,
        state.isReviewsLoading,
        state.reviewsError,
        reviewsExpanded,
        hasActiveReviewFilter,
    ) {
        reviewsSectionItemCount(
            reviewsCount = state.reviews.size,
            filteredCount = filteredReviews.size,
            isLoading = state.isReviewsLoading,
            error = state.reviewsError,
            expanded = reviewsExpanded,
            hasActiveFilter = hasActiveReviewFilter,
        )
    }
    val charactersItemCount = remember(
        state.characters.size,
        filteredCharacters.size,
        state.isCharactersLoading,
        state.charactersError,
        charactersGridMode,
        charactersExpanded,
        characterRoleFilter,
    ) {
        charactersSectionItemCount(
            charactersCount = state.characters.size,
            filteredCount = filteredCharacters.size,
            isLoading = state.isCharactersLoading,
            error = state.charactersError,
            isGridMode = charactersGridMode,
            expanded = charactersExpanded,
            roleFilter = characterRoleFilter,
        )
    }

    val overviewIndex = if (wide) 0 else 3
    val reviewsIndex = overviewIndex + 1
    val charactersIndex = reviewsIndex + reviewsItemCount
    val statsMediaIndex = charactersIndex + charactersItemCount

    var activeSectionTab by remember { mutableStateOf(state.selectedTab) }
    var pendingTargetTab by remember { mutableStateOf<DetailTab?>(null) }
    var isProgrammaticScroll by remember { mutableStateOf(false) }
    var scrollRequestId by remember { mutableIntStateOf(0) }

    val indexForTab: (DetailTab) -> Int = { tab ->
        when (tab) {
            DetailTab.OVERVIEW -> overviewIndex
            DetailTab.REVIEWS -> reviewsIndex
            DetailTab.CHARACTERS -> charactersIndex
            DetailTab.MEDIA_STATS -> statsMediaIndex
        }
    }
    val hasLoadingAboveTab: (DetailTab) -> Boolean = { tab ->
        when (tab) {
            DetailTab.OVERVIEW, DetailTab.REVIEWS -> false
            DetailTab.CHARACTERS -> state.isReviewsLoading
            DetailTab.MEDIA_STATS -> state.isReviewsLoading || state.isCharactersLoading
        }
    }
    val activeTargetIndex = pendingTargetTab?.let(indexForTab)
    val currentStickyTopOffsetPx by rememberUpdatedState(stickyTopOffsetPx)
    val currentHasLoadingAbove by rememberUpdatedState(hasLoadingAboveTab)

    // Cancel any pending tab jump as soon as the user begins dragging the list.
    LaunchedEffect(activeListState) {
        activeListState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                pendingTargetTab = null
                isProgrammaticScroll = false
                scrollRequestId++
            }
        }
    }

    // Drive programmatic tab jumps reactively so expanding sections above the viewport
    // re-snap smoothly to the live anchor index instead of landing at a stale offset.
    LaunchedEffect(pendingTargetTab, scrollRequestId, activeTargetIndex, wide) {
        val target = pendingTargetTab ?: return@LaunchedEffect
        val targetIdx = activeTargetIndex ?: return@LaunchedEffect
        val reqId = scrollRequestId
        isProgrammaticScroll = true
        try {
            val offset = if (wide) 0 else -currentStickyTopOffsetPx
            activeListState.animateScrollToItem(
                index = targetIdx,
                scrollOffset = offset,
            )
            if (!wide && activeListState.canScrollForward) {
                val visible = activeListState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIdx }
                if (visible != null && abs(visible.offset - currentStickyTopOffsetPx) > anchorCorrectionSlopPx) {
                    activeListState.animateScrollToItem(
                        index = targetIdx,
                        scrollOffset = -currentStickyTopOffsetPx,
                    )
                }
            }
        } finally {
            if (scrollRequestId == reqId) {
                isProgrammaticScroll = false
            }
        }
        if (currentHasLoadingAbove(target)) {
            delay(1_500L)
        }
        if (scrollRequestId == reqId && pendingTargetTab == target) {
            pendingTargetTab = null
        }
    }

    val showCollapsedBar by remember(heroHeightPx, wide) {
        derivedStateOf {
            !wide && (
                listState.firstVisibleItemIndex > 0 ||
                    listState.firstVisibleItemScrollOffset > heroHeightPx * 0.65f
                )
        }
    }
    val showPinnedTabBar by remember(wide) {
        derivedStateOf {
            if (wide) {
                false
            } else {
                val tabsInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "detail_tabs" }
                when {
                    listState.firstVisibleItemIndex > 2 -> true
                    tabsInfo != null -> tabsInfo.offset <= topOverlayHeightPx
                    else -> false
                }
            }
        }
    }
    val showQuickTrackPill by remember(wide) {
        derivedStateOf {
            !wide && listState.firstVisibleItemIndex >= 2
        }
    }

    // Auto-highlight the currently visible section tab as the user scrolls continuously.
    LaunchedEffect(
        activeListState,
        wide,
        overviewIndex,
        reviewsIndex,
        charactersIndex,
        statsMediaIndex,
        stickyTopOffsetPx,
        anchorLineSlopPx,
    ) {
        val sectionAnchors = listOf(
            DetailTab.OVERVIEW to overviewIndex,
            DetailTab.REVIEWS to reviewsIndex,
            DetailTab.CHARACTERS to charactersIndex,
            DetailTab.MEDIA_STATS to statsMediaIndex,
        )
        snapshotFlow {
            val layoutInfo = activeListState.layoutInfo
            val firstVisible = activeListState.firstVisibleItemIndex
            val atBottom = layoutInfo.totalItemsCount > 0 &&
                !activeListState.canScrollForward &&
                firstVisible > overviewIndex
            when {
                atBottom -> DetailTab.MEDIA_STATS
                firstVisible == 0 && activeListState.firstVisibleItemScrollOffset == 0 -> DetailTab.OVERVIEW
                else -> {
                    val thresholdY = (if (wide) 0 else stickyTopOffsetPx) + anchorLineSlopPx
                    val visibleOffsets = layoutInfo.visibleItemsInfo.associate { it.index to it.offset }
                    var active = DetailTab.OVERVIEW
                    for ((tab, index) in sectionAnchors) {
                        val itemOffset = visibleOffsets[index]
                        if (index < firstVisible || (itemOffset != null && itemOffset <= thresholdY)) {
                            active = tab
                        }
                    }
                    active
                }
            }
        }
            .distinctUntilChanged()
            .collect { detectedTab ->
                if (!isProgrammaticScroll && pendingTargetTab == null) {
                    activeSectionTab = detectedTab
                    viewModel.selectTab(detectedTab)
                }
            }
    }

    // Scroll-aware status bar icon contrast: light icons over dark hero scrim, dark icons on light collapsed bar.
    if (!view.isInEditMode) {
        val previousLightStatus = remember(view) {
            val window = (view.context as? Activity)?.window
            window?.let { WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars }
        }
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark && (wide || showCollapsedBar || state.media == null)
        }
        DisposableEffect(view) {
            onDispose {
                val window = (view.context as? Activity)?.window ?: return@onDispose
                if (previousLightStatus != null) {
                    WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = previousLightStatus
                }
            }
        }
    }

    val onSelectTab: (DetailTab) -> Unit = { tab ->
        activeSectionTab = tab
        viewModel.selectTab(tab)
        pendingTargetTab = tab
        scrollRequestId++
    }

    val onOpenUrl: (String) -> Unit = { url ->
        if (isYoutubeUrl(url)) {
            openYoutubeUrl(context, url)
        } else {
            openUrlSafely(context, url)
        }
    }

    val onPlayVideo: (MediaVideo) -> Unit = { video ->
        openYoutubeVideo(
            context = context,
            youtubeId = video.youtubeId,
            watchUrl = video.watchUrl,
        )
    }

    val onCopyText: (String) -> Unit = { text ->
        if (copyToClipboard(context, label = "AniArc", text = text)) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(msgCopied, duration = SnackbarDuration.Short)
            }
        }
    }

    CompositionLocalProvider(LocalOverArtworkStatusBar provides (state.media != null && !showCollapsedBar && !wide)) {
        MaterialExpressiveTheme(
            colorScheme = detailScheme,
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
            motionScheme = MaterialTheme.motionScheme,
        ) {
            val media = state.media
            val displayTitle = media?.displayTitle(state.effectiveTitleLanguage).orEmpty()
            val malUrl = remember(malId, mediaType) { buildMalMediaUrl(mediaType, malId) }

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                modifier = modifier.fillMaxSize(),
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    when {
                        state.isLoading && media == null -> {
                            DetailLoadingSkeleton(
                                heroHeight = detailHeroHeight,
                                wide = wide,
                            )
                        }

                        state.error != null && media == null -> {
                            DetailErrorState(
                                message = state.error ?: stringResource(R.string.detail_error_default),
                                onRetry = viewModel::retry,
                            )
                        }

                        media != null && wide -> {
                            WideDetailLayout(
                                state = state,
                                media = media,
                                displayTitle = displayTitle,
                                heroHeight = detailHeroHeight,
                                rightListState = wideListState,
                                selectedTab = activeSectionTab,
                                filteredReviews = filteredReviews,
                                reviewSort = reviewSort,
                                selectedReviewScore = selectedReviewScore,
                                selectedReviewTag = selectedReviewTag,
                                reviewsExpanded = reviewsExpanded,
                                preliminaryTag = preliminaryTag,
                                filteredCharacters = filteredCharacters,
                                characterRoleFilter = characterRoleFilter,
                                vaLanguageFilter = vaLanguageFilter,
                                charactersGridMode = charactersGridMode,
                                charactersExpanded = charactersExpanded,
                                onSelectTab = onSelectTab,
                                onCycleTitleLanguage = viewModel::cycleTitleLanguage,
                                onOpenTitleLanguagePicker = viewModel::openTitleLanguagePicker,
                                onAddCurrent = { viewModel.addToLibrary(ListStatus.CURRENT) },
                                onAddPlanning = { viewModel.addToLibrary(ListStatus.PLANNING) },
                                onIncrement = viewModel::incrementProgress,
                                onDecrement = viewModel::decrementProgress,
                                onEditClick = viewModel::openEditor,
                                onShare = { shareMedia(context, displayTitle, malUrl) },
                                onOpenInMal = { openUrlSafely(context, malUrl) },
                                onToggleSynopsis = viewModel::toggleSynopsis,
                                onOpenDetail = onOpenDetail,
                                onReviewSortChange = { reviewSort = it },
                                onReviewScoreChange = { selectedReviewScore = it },
                                onReviewTagChange = { selectedReviewTag = it },
                                onClearReviewFilters = {
                                    selectedReviewScore = null
                                    selectedReviewTag = null
                                },
                                onToggleReviewsExpanded = { reviewsExpanded = !reviewsExpanded },
                                onRetryReviews = viewModel::retryReviews,
                                onCharacterRoleFilterChange = { characterRoleFilter = it },
                                onVaLanguageFilterChange = { vaLanguageFilter = it },
                                onToggleCharactersGridMode = { charactersGridMode = !charactersGridMode },
                                onToggleCharactersExpanded = { charactersExpanded = !charactersExpanded },
                                onRetryCharacters = viewModel::retryCharacters,
                                onRetryScoreStats = viewModel::retryScoreStats,
                                onRetryVideos = viewModel::retryVideos,
                                onRetryThemes = viewModel::retryThemes,
                                onRetryExternalLinks = viewModel::retryExternalLinks,
                                onRetryMediaStats = viewModel::retryMediaStats,
                                onOpenUrl = onOpenUrl,
                                onOpenReviewReader = { reviews, idx ->
                                    readerReviews = reviews
                                    readerInitialIndex = idx
                                },
                                onPlayVideo = onPlayVideo,
                                onCopyText = onCopyText,
                            )
                        }

                        media != null -> {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(bottom = 112.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .navigationBarsPadding(),
                            ) {
                                // 0: Hero
                                item(key = "hero_and_header") {
                                    DetailHeroHeader(
                                        media = media,
                                        enrichment = state.enrichment,
                                        displayTitle = displayTitle,
                                        effectiveTitleLanguage = state.effectiveTitleLanguage,
                                        dubStatus = state.dubStatus,
                                        showDubBadge = state.showDubBadge,
                                        heroHeight = detailHeroHeight,
                                        wide = false,
                                        parallaxOffsetProvider = {
                                            if (listState.firstVisibleItemIndex == 0) {
                                                listState.firstVisibleItemScrollOffset * 0.36f
                                            } else {
                                                heroHeightPx * 0.36f
                                            }
                                        },
                                        onCycleTitleLanguage = viewModel::cycleTitleLanguage,
                                        onOpenTitleLanguagePicker = viewModel::openTitleLanguagePicker,
                                    )
                                }

                                // 1: Actions bar
                                item(key = "primary_actions") {
                                    DetailActionStack(
                                        media = media,
                                        entry = state.entry,
                                        onAddCurrent = { viewModel.addToLibrary(ListStatus.CURRENT) },
                                        onAddPlanning = { viewModel.addToLibrary(ListStatus.PLANNING) },
                                        onIncrement = viewModel::incrementProgress,
                                        onDecrement = viewModel::decrementProgress,
                                        onEditClick = viewModel::openEditor,
                                        onShare = { shareMedia(context, displayTitle, malUrl) },
                                        onOpenInMal = { openUrlSafely(context, malUrl) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 14.dp),
                                    )
                                }

                                // 2: Inline anchor tab bar (hands off seamlessly to pinned bar below collapsed top bar)
                                item(key = "detail_tabs") {
                                    DetailTabBar(
                                        selectedTab = activeSectionTab,
                                        onSelectTab = onSelectTab,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer {
                                                alpha = if (showPinnedTabBar) 0f else 1f
                                            }
                                            .padding(top = 4.dp, bottom = 14.dp)
                                            .onGloballyPositioned { coords ->
                                                inlineTabBarHeightPx = coords.size.height
                                            },
                                    )
                                }

                                // 3: Overview
                                item(key = "anchor_overview") {
                                    OverviewTabContent(
                                        media = media,
                                        sourceMaterial = state.sourceMaterial,
                                        broadcastInfo = state.broadcastInfo,
                                        serialization = state.serialization,
                                        membersCount = state.scoreStats?.total,
                                        relations = state.relations,
                                        recommendations = state.recommendations,
                                        enrichmentsMap = state.enrichmentsMap,
                                        effectiveTitleLanguage = state.effectiveTitleLanguage,
                                        isSynopsisExpanded = state.isSynopsisExpanded,
                                        onToggleSynopsis = viewModel::toggleSynopsis,
                                        onOpenDetail = onOpenDetail,
                                        showMetadata = true,
                                    )
                                }

                                // Reviews section (anchor + bounded preview + expand toggle)
                                reviewsSectionItems(
                                    reviews = state.reviews,
                                    filteredReviews = filteredReviews,
                                    isLoading = state.isReviewsLoading,
                                    error = state.reviewsError,
                                    sort = reviewSort,
                                    selectedScore = selectedReviewScore,
                                    selectedTag = selectedReviewTag,
                                    expanded = reviewsExpanded,
                                    preliminaryTag = preliminaryTag,
                                    onSortChange = { reviewSort = it },
                                    onScoreChange = { selectedReviewScore = it },
                                    onTagChange = { selectedReviewTag = it },
                                    onClearFilters = {
                                        selectedReviewScore = null
                                        selectedReviewTag = null
                                    },
                                    onToggleExpanded = { reviewsExpanded = !reviewsExpanded },
                                    onRetry = viewModel::retryReviews,
                                    onOpenUrl = onOpenUrl,
                                    onOpenReader = { reviews, idx ->
                                        readerReviews = reviews
                                        readerInitialIndex = idx
                                    },
                                )

                                // Characters section (anchor + bounded preview + expand toggle)
                                charactersSectionItems(
                                    malId = media.malId,
                                    mediaType = media.mediaType,
                                    characters = state.characters,
                                    filteredCharacters = filteredCharacters,
                                    isLoading = state.isCharactersLoading,
                                    error = state.charactersError,
                                    roleFilter = characterRoleFilter,
                                    vaFilter = vaLanguageFilter,
                                    isGridMode = charactersGridMode,
                                    expanded = charactersExpanded,
                                    onRoleFilterChange = { characterRoleFilter = it },
                                    onVaFilterChange = { vaLanguageFilter = it },
                                    onToggleGridMode = { charactersGridMode = !charactersGridMode },
                                    onToggleExpanded = { charactersExpanded = !charactersExpanded },
                                    onRetry = viewModel::retryCharacters,
                                    onOpenUrl = onOpenUrl,
                                )

                                // Stats & Media section
                                item(key = "anchor_stats_media") {
                                    DetailSectionHeading(
                                        title = stringResource(R.string.detail_section_stats_media),
                                        showTopDivider = true,
                                        modifier = Modifier.padding(top = 12.dp, bottom = 14.dp),
                                    )
                                }
                                item(key = "stats_media_body") {
                                    StatsMediaTabContent(
                                        mediaType = media.mediaType,
                                        scoreStats = state.scoreStats,
                                        isScoreStatsLoading = state.isScoreStatsLoading,
                                        scoreStatsError = state.scoreStatsError,
                                        onRetryScoreStats = viewModel::retryScoreStats,
                                        videos = state.videos,
                                        isVideosLoading = state.isVideosLoading,
                                        videosError = state.videosError,
                                        onRetryVideos = viewModel::retryVideos,
                                        themes = state.themes,
                                        isThemesLoading = state.isThemesLoading,
                                        themesError = state.themesError,
                                        onRetryThemes = viewModel::retryThemes,
                                        externalLinks = state.externalLinks,
                                        isExternalLinksLoading = state.isExternalLinksLoading,
                                        externalLinksError = state.externalLinksError,
                                        onRetryExternalLinks = viewModel::retryExternalLinks,
                                        onRetryAllFailed = viewModel::retryMediaStats,
                                        onOpenUrl = onOpenUrl,
                                        onPlayVideo = onPlayVideo,
                                        onCopyText = onCopyText,
                                    )
                                }
                            }
                        }
                    }

                    // Top overlay bar + opaque pinned anchor tab bar when scrolled (compact mode)
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth(),
                    ) {
                        DetailTopOverlayBar(
                            title = displayTitle,
                            showBackground = showCollapsedBar,
                            onBack = onBack,
                            onShare = { shareMedia(context, displayTitle, malUrl) },
                            onOpenInMal = { openUrlSafely(context, malUrl) },
                            modifier = Modifier.onGloballyPositioned { coords ->
                                topOverlayHeightPx = coords.size.height
                            },
                        )

                        if (showPinnedTabBar && media != null && !wide) {
                            Surface(
                                color = MaterialTheme.colorScheme.background,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { coords ->
                                        pinnedTabBarHeightPx = coords.size.height
                                    },
                            ) {
                                Column {
                                    DetailTabBar(
                                        selectedTab = activeSectionTab,
                                        onSelectTab = onSelectTab,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                    )
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
                                    )
                                }
                            }
                        }
                    }

                    // Scroll-revealed compact quick-track pill
                    if (media != null && !wide) {
                        FloatingQuickTrackPill(
                            visible = showQuickTrackPill,
                            media = media,
                            entry = state.entry,
                            onAddCurrent = { viewModel.addToLibrary(ListStatus.CURRENT) },
                            onIncrement = viewModel::incrementProgress,
                            onEditClick = viewModel::openEditor,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .navigationBarsPadding()
                                .padding(end = 20.dp, bottom = 20.dp),
                        )
                    }

                    // Snackbar host
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(
                                start = 20.dp,
                                end = 20.dp,
                                bottom = if (showQuickTrackPill && !wide) 82.dp else 16.dp,
                            ),
                    )
                }
            }

            // Title language picker bottom sheet
            if (state.isTitleLangSheetOpen && media != null) {
                TitleLanguagePickerSheet(
                    media = media,
                    activeLanguage = state.effectiveTitleLanguage,
                    defaultLanguage = state.titleLanguage,
                    onSelect = viewModel::selectTitleLanguage,
                    onDismiss = viewModel::dismissTitleLanguagePicker,
                )
            }

            // Entry editor bottom sheet
            val activeEntry = state.entry
            if (state.isEditorOpen && media != null && activeEntry != null) {
                EntryEditorSheet(
                    media = media,
                    entry = activeEntry,
                    displayTitle = displayTitle,
                    onSave = viewModel::saveEntry,
                    onRequestDelete = viewModel::requestDelete,
                    onDismiss = viewModel::dismissEditor,
                )
            }

            // Full review reader sheet
            val activeReaderReviews = readerReviews
            if (!activeReaderReviews.isNullOrEmpty()) {
                ReviewReaderSheet(
                    reviews = activeReaderReviews,
                    initialIndex = readerInitialIndex,
                    mediaTitle = displayTitle,
                    onDismiss = { readerReviews = null },
                )
            }

            // Delete confirmation dialog
            if (state.isDeleteDialogOpen) {
                AlertDialog(
                    onDismissRequest = viewModel::dismissDelete,
                    title = { Text(stringResource(R.string.detail_delete_title)) },
                    text = {
                        Text(
                            stringResource(
                                R.string.detail_delete_message,
                                displayTitle.ifBlank { media?.titleRomaji.orEmpty() },
                            ),
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = viewModel::confirmDelete,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                            shape = AniArcShapeTokens.Pill,
                        ) {
                            Text(stringResource(R.string.detail_delete_confirm))
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = viewModel::dismissDelete,
                            shape = AniArcShapeTokens.Pill,
                        ) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun WideDetailLayout(
    state: DetailUiState,
    media: MediaItem,
    displayTitle: String,
    heroHeight: Dp,
    rightListState: androidx.compose.foundation.lazy.LazyListState,
    selectedTab: DetailTab,
    filteredReviews: List<MediaReview>,
    reviewSort: ReviewSort,
    selectedReviewScore: Int?,
    selectedReviewTag: String?,
    reviewsExpanded: Boolean,
    preliminaryTag: String,
    filteredCharacters: List<com.quantavil.aniarc.core.domain.model.MediaCharacter>,
    characterRoleFilter: CharacterRoleFilter,
    vaLanguageFilter: VaLanguageFilter,
    charactersGridMode: Boolean,
    charactersExpanded: Boolean,
    onSelectTab: (DetailTab) -> Unit,
    onCycleTitleLanguage: () -> Unit,
    onOpenTitleLanguagePicker: () -> Unit,
    onAddCurrent: () -> Unit,
    onAddPlanning: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onEditClick: () -> Unit,
    onShare: () -> Unit,
    onOpenInMal: () -> Unit,
    onToggleSynopsis: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    onReviewSortChange: (ReviewSort) -> Unit,
    onReviewScoreChange: (Int?) -> Unit,
    onReviewTagChange: (String?) -> Unit,
    onClearReviewFilters: () -> Unit,
    onToggleReviewsExpanded: () -> Unit,
    onRetryReviews: () -> Unit,
    onCharacterRoleFilterChange: (CharacterRoleFilter) -> Unit,
    onVaLanguageFilterChange: (VaLanguageFilter) -> Unit,
    onToggleCharactersGridMode: () -> Unit,
    onToggleCharactersExpanded: () -> Unit,
    onRetryCharacters: () -> Unit,
    onRetryScoreStats: () -> Unit,
    onRetryVideos: () -> Unit,
    onRetryThemes: () -> Unit,
    onRetryExternalLinks: () -> Unit,
    onRetryMediaStats: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenReviewReader: (List<MediaReview>, Int) -> Unit,
    onPlayVideo: (MediaVideo) -> Unit,
    onCopyText: (String) -> Unit,
) {
    Row(modifier = Modifier.fillMaxSize()) {
        // Left fixed scrollable summary pane
        Column(
            modifier = Modifier
                .width(376.dp)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 32.dp),
        ) {
            DetailHeroHeader(
                media = media,
                enrichment = state.enrichment,
                displayTitle = displayTitle,
                effectiveTitleLanguage = state.effectiveTitleLanguage,
                dubStatus = state.dubStatus,
                showDubBadge = state.showDubBadge,
                heroHeight = heroHeight,
                wide = true,
                parallaxOffsetProvider = { 0f },
                onCycleTitleLanguage = onCycleTitleLanguage,
                onOpenTitleLanguagePicker = onOpenTitleLanguagePicker,
            )
            DetailActionStack(
                media = media,
                entry = state.entry,
                onAddCurrent = onAddCurrent,
                onAddPlanning = onAddPlanning,
                onIncrement = onIncrement,
                onDecrement = onDecrement,
                onEditClick = onEditClick,
                onShare = onShare,
                onOpenInMal = onOpenInMal,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            )
            DetailMetadataSection(
                media = media,
                sourceMaterial = state.sourceMaterial,
                broadcastInfo = state.broadcastInfo,
                serialization = state.serialization,
                membersCount = state.scoreStats?.total,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 8.dp),
            )
        }

        VerticalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
            modifier = Modifier.fillMaxHeight(),
        )

        // Right continuous vertical content pane with sticky anchor tabs above the scroll viewport
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding(),
        ) {
            Spacer(modifier = Modifier.height(52.dp))
            DetailTabBar(
                selectedTab = selectedTab,
                onSelectTab = onSelectTab,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 10.dp),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f))

            LazyColumn(
                state = rightListState,
                contentPadding = PaddingValues(top = 18.dp, bottom = 48.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            ) {
                // 0: Overview
                item(key = "anchor_overview") {
                    OverviewTabContent(
                        media = media,
                        sourceMaterial = state.sourceMaterial,
                        broadcastInfo = state.broadcastInfo,
                        serialization = state.serialization,
                        membersCount = state.scoreStats?.total,
                        relations = state.relations,
                        recommendations = state.recommendations,
                        enrichmentsMap = state.enrichmentsMap,
                        effectiveTitleLanguage = state.effectiveTitleLanguage,
                        isSynopsisExpanded = state.isSynopsisExpanded,
                        onToggleSynopsis = onToggleSynopsis,
                        onOpenDetail = onOpenDetail,
                        showMetadata = false,
                    )
                }

                // Reviews section
                reviewsSectionItems(
                    reviews = state.reviews,
                    filteredReviews = filteredReviews,
                    isLoading = state.isReviewsLoading,
                    error = state.reviewsError,
                    sort = reviewSort,
                    selectedScore = selectedReviewScore,
                    selectedTag = selectedReviewTag,
                    expanded = reviewsExpanded,
                    preliminaryTag = preliminaryTag,
                    onSortChange = onReviewSortChange,
                    onScoreChange = onReviewScoreChange,
                    onTagChange = onReviewTagChange,
                    onClearFilters = onClearReviewFilters,
                    onToggleExpanded = onToggleReviewsExpanded,
                    onRetry = onRetryReviews,
                    onOpenUrl = onOpenUrl,
                    onOpenReader = onOpenReviewReader,
                )

                // Characters section
                charactersSectionItems(
                    malId = media.malId,
                    mediaType = media.mediaType,
                    characters = state.characters,
                    filteredCharacters = filteredCharacters,
                    isLoading = state.isCharactersLoading,
                    error = state.charactersError,
                    roleFilter = characterRoleFilter,
                    vaFilter = vaLanguageFilter,
                    isGridMode = charactersGridMode,
                    expanded = charactersExpanded,
                    onRoleFilterChange = onCharacterRoleFilterChange,
                    onVaFilterChange = onVaLanguageFilterChange,
                    onToggleGridMode = onToggleCharactersGridMode,
                    onToggleExpanded = onToggleCharactersExpanded,
                    onRetry = onRetryCharacters,
                    onOpenUrl = onOpenUrl,
                )

                // Stats & Media section
                item(key = "anchor_stats_media") {
                    DetailSectionHeading(
                        title = stringResource(R.string.detail_section_stats_media),
                        showTopDivider = true,
                        modifier = Modifier.padding(top = 12.dp, bottom = 14.dp),
                    )
                }
                item(key = "stats_media_body") {
                    StatsMediaTabContent(
                        mediaType = media.mediaType,
                        scoreStats = state.scoreStats,
                        isScoreStatsLoading = state.isScoreStatsLoading,
                        scoreStatsError = state.scoreStatsError,
                        onRetryScoreStats = onRetryScoreStats,
                        videos = state.videos,
                        isVideosLoading = state.isVideosLoading,
                        videosError = state.videosError,
                        onRetryVideos = onRetryVideos,
                        themes = state.themes,
                        isThemesLoading = state.isThemesLoading,
                        themesError = state.themesError,
                        onRetryThemes = onRetryThemes,
                        externalLinks = state.externalLinks,
                        isExternalLinksLoading = state.isExternalLinksLoading,
                        externalLinksError = state.externalLinksError,
                        onRetryExternalLinks = onRetryExternalLinks,
                        onRetryAllFailed = onRetryMediaStats,
                        onOpenUrl = onOpenUrl,
                        onPlayVideo = onPlayVideo,
                        onCopyText = onCopyText,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailTabBar(
    selectedTab: DetailTab,
    onSelectTab: (DetailTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val overviewLabel = stringResource(R.string.detail_tab_overview)
    val reviewsLabel = stringResource(R.string.detail_tab_reviews)
    val charactersLabel = stringResource(R.string.detail_tab_characters)
    val statsMediaLabel = stringResource(R.string.detail_tab_stats_media)
    val scrollState = rememberScrollState()
    var viewportWidthPx by remember { mutableIntStateOf(0) }
    val tabBounds = remember { mutableMapOf<DetailTab, Pair<Int, Int>>() }

    LaunchedEffect(selectedTab, viewportWidthPx) {
        val bounds = tabBounds[selectedTab] ?: return@LaunchedEffect
        if (viewportWidthPx <= 0) return@LaunchedEffect
        val (left, width) = bounds
        val targetScroll = (left - (viewportWidthPx - width) / 2).coerceIn(0, scrollState.maxValue)
        scrollState.animateScrollTo(targetScroll)
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords -> viewportWidthPx = coords.size.width }
            .horizontalScroll(scrollState)
            .padding(horizontal = 16.dp),
    ) {
        DetailTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            val label = when (tab) {
                DetailTab.OVERVIEW -> overviewLabel
                DetailTab.REVIEWS -> reviewsLabel
                DetailTab.CHARACTERS -> charactersLabel
                DetailTab.MEDIA_STATS -> statsMediaLabel
            }
            val bg = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            }
            val fg = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            Surface(
                shape = AniArcShapeTokens.Pill,
                color = bg,
                contentColor = fg,
                onClick = { onSelectTab(tab) },
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .onGloballyPositioned { coords ->
                        tabBounds[tab] = coords.positionInParent().x.toInt() to coords.size.width
                    },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailErrorState(
    message: String,
    onRetry: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
    ) {
        Text(
            text = stringResource(R.string.detail_error_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onRetry,
            shape = AniArcShapeTokens.Pill,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.action_retry))
        }
    }
}
