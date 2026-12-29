package com.quantavil.aniarc.feature.detail

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.AiringCountdownPill
import com.quantavil.aniarc.core.designsystem.components.FormatChipPill
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.MediaPosterCard
import com.quantavil.aniarc.core.designsystem.components.MediaRailSkeleton
import com.quantavil.aniarc.core.designsystem.components.SectionHeader
import com.quantavil.aniarc.core.designsystem.components.SkeletonBox
import com.quantavil.aniarc.core.designsystem.components.StatusBadge
import com.quantavil.aniarc.core.designsystem.components.formatScore
import com.quantavil.aniarc.core.designsystem.components.pressScale
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimMid
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimStart
import com.quantavil.aniarc.core.designsystem.theme.LocalOverArtworkStatusBar
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.StatusPausedColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.designsystem.theme.withDetailAccent
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import java.util.Locale

private val HERO_HEIGHT = 280.dp
private val POSTER_WIDTH = 110.dp
private val POSTER_HEIGHT = 165.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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

    // Derive detail accent without re-running AniArcTheme's Activity side effects.
    val baseScheme = MaterialTheme.colorScheme
    val isDark = baseScheme.background.luminance() < 0.5f
    val accentArgb = if (state.perTitleAccentEnabled) state.enrichment?.coverAccentHex else null
    val detailScheme = remember(baseScheme, accentArgb, isDark) {
        baseScheme.withDetailAccent(accentArgb, isDark)
    }

    // Temporarily force light status bar icons over the dark hero artwork scrim and restore on exit.
    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(view, isDark) {
            val window = (view.context as? Activity)?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            val previousLightStatus = controller?.isAppearanceLightStatusBars
            controller?.isAppearanceLightStatusBars = false
            onDispose {
                if (previousLightStatus != null) {
                    controller.isAppearanceLightStatusBars = previousLightStatus
                }
            }
        }
    }

    CompositionLocalProvider(LocalOverArtworkStatusBar provides true) {
        MaterialExpressiveTheme(
            colorScheme = detailScheme,
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
            motionScheme = MaterialTheme.motionScheme,
        ) {
            val listState = rememberLazyListState()
            val density = LocalDensity.current
            val heroHeightPx = remember(density) { with(density) { HERO_HEIGHT.toPx() } }
            val showCollapsedBar by remember(heroHeightPx) {
                derivedStateOf {
                    listState.firstVisibleItemIndex > 0 ||
                        listState.firstVisibleItemScrollOffset > heroHeightPx * 0.65f
                }
            }

            val media = state.media
            val displayTitle = media?.displayTitle(state.effectiveTitleLanguage).orEmpty()
            val malUrl = remember(malId, mediaType) {
                val segment = if (mediaType == MediaType.ANIME) "anime" else "manga"
                "https://myanimelist.net/$segment/$malId"
            }

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                modifier = modifier.fillMaxSize(),
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    when {
                        state.isLoading && media == null -> {
                            DetailLoadingSkeleton()
                        }

                        state.error != null && media == null -> {
                            DetailErrorState(
                                message = state.error ?: stringResource(R.string.detail_error_default),
                                onRetry = viewModel::retry,
                            )
                        }

                        media != null -> {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(bottom = 112.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                // Collapsing parallax hero banner with true overlapping poster & title
                                item(key = "hero_and_header") {
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        // Hero image box (clipped so parallax never bleeds downward)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(HERO_HEIGHT)
                                                .clipToBounds(),
                                        ) {
                                            MediaArtwork(
                                                malId = media.malId,
                                                imageUrl = state.enrichment?.bannerUrl
                                                    ?: state.enrichment?.hdCoverUrl
                                                    ?: media.posterUrl,
                                                contentDescription = displayTitle,
                                                coverAccentHex = state.enrichment?.coverAccentHex,
                                                isHero = true,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .graphicsLayer {
                                                        val scrollOffset = if (listState.firstVisibleItemIndex == 0) {
                                                            listState.firstVisibleItemScrollOffset.toFloat()
                                                        } else {
                                                            heroHeightPx
                                                        }
                                                        translationY = scrollOffset * 0.5f
                                                    },
                                            )
                                            // Top scrim for floating buttons
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(104.dp)
                                                    .align(Alignment.TopCenter)
                                                    .background(
                                                        Brush.verticalGradient(
                                                            colors = listOf(HeroScrimEnd.copy(alpha = 0.72f), HeroScrimStart),
                                                        ),
                                                    ),
                                            )
                                            // Bottom blend scrim into surface background
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(148.dp)
                                                    .align(Alignment.BottomCenter)
                                                    .background(
                                                        Brush.verticalGradient(
                                                            colors = listOf(
                                                                HeroScrimStart,
                                                                HeroScrimMid,
                                                                MaterialTheme.colorScheme.background,
                                                            ),
                                                        ),
                                                    ),
                                            )
                                        }

                                        // Overlapping poster + Title block with real layout bounds
                                        DetailHeaderBlock(
                                            media = media,
                                            displayTitle = displayTitle,
                                            activeLanguage = state.effectiveTitleLanguage,
                                            coverUrl = state.enrichment?.hdCoverUrl ?: media.posterUrl,
                                            coverAccentHex = state.enrichment?.coverAccentHex,
                                            nextEpisodeNumber = state.enrichment?.nextEpisodeNumber,
                                            nextAiringAtEpochSec = state.enrichment?.nextAiringAtEpochSec,
                                            onCycleTitle = viewModel::cycleTitleLanguage,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(
                                                    start = AniArcSpacing.ScreenHorizontal,
                                                    end = AniArcSpacing.ScreenHorizontal,
                                                    top = HERO_HEIGHT - 64.dp,
                                                    bottom = 16.dp,
                                                ),
                                        )
                                    }
                                }

                                // 4-column quick-stat strip
                                item(key = "stats") {
                                    DetailStatStrip(
                                        media = media,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = AniArcSpacing.ScreenHorizontal)
                                            .padding(bottom = 20.dp),
                                    )
                                }

                                // Expandable Synopsis
                                if (!media.synopsis.isNullOrBlank()) {
                                    item(key = "synopsis") {
                                        DetailSynopsisSection(
                                            synopsis = media.synopsis.orEmpty(),
                                            expanded = state.isSynopsisExpanded,
                                            onToggle = viewModel::toggleSynopsis,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = AniArcSpacing.ScreenHorizontal)
                                                .padding(bottom = 20.dp),
                                        )
                                    }
                                }

                                // Genres chips
                                if (media.genres.isNotEmpty()) {
                                    item(key = "genres") {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.padding(bottom = 20.dp),
                                        ) {
                                            SectionHeader(title = stringResource(R.string.detail_genres))
                                            LazyRow(
                                                contentPadding = PaddingValues(horizontal = AniArcSpacing.ScreenHorizontal),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                items(media.genres.toList(), key = { it }) { genre ->
                                                    Surface(
                                                        shape = AniArcShapeTokens.Chip,
                                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                                    ) {
                                                        Text(
                                                            text = genre,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 1,
                                                            modifier = Modifier.padding(
                                                                horizontal = 12.dp,
                                                                vertical = 7.dp,
                                                            ),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Metadata details card
                                item(key = "metadata") {
                                    DetailMetadataSection(
                                        media = media,
                                        sourceMaterial = state.sourceMaterial,
                                        broadcastInfo = state.broadcastInfo,
                                        serialization = state.serialization,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = AniArcSpacing.ScreenHorizontal)
                                            .padding(bottom = AniArcSpacing.SectionVertical),
                                    )
                                }

                                // Relations rail (Anime <-> Manga bridge)
                                if (state.relations.isNotEmpty()) {
                                    item(key = "relations") {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.padding(bottom = AniArcSpacing.SectionVertical),
                                        ) {
                                            SectionHeader(title = stringResource(R.string.detail_relations))
                                            LazyRow(
                                                contentPadding = PaddingValues(horizontal = AniArcSpacing.ScreenHorizontal),
                                                horizontalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter),
                                            ) {
                                                items(
                                                    items = state.relations,
                                                    key = { "${it.targetType}_${it.targetMalId}_${it.relationType}" },
                                                ) { relation ->
                                                    RelationCard(
                                                        relation = relation,
                                                        onClick = { onOpenDetail(relation.targetMalId, relation.targetType) },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Recommendations rail
                                if (state.recommendations.isNotEmpty()) {
                                    item(key = "recommendations") {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.padding(bottom = AniArcSpacing.SectionVertical),
                                        ) {
                                            SectionHeader(title = stringResource(R.string.detail_recommendations))
                                            LazyRow(
                                                contentPadding = PaddingValues(horizontal = AniArcSpacing.ScreenHorizontal),
                                                horizontalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter),
                                            ) {
                                                items(
                                                    items = state.recommendations,
                                                    key = { "${it.mediaType}_${it.malId}" },
                                                ) { rec ->
                                                    MediaPosterCard(
                                                        malId = rec.malId,
                                                        title = rec.displayTitle(state.effectiveTitleLanguage),
                                                        posterUrl = rec.posterUrl,
                                                        mediaType = rec.mediaType,
                                                        meanScore = rec.meanScore,
                                                        format = rec.format,
                                                        onClick = { onOpenDetail(rec.malId, rec.mediaType) },
                                                        modifier = Modifier.width(128.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Floating top overlay bar (Back + Share/Open-in-MAL)
                    DetailTopOverlayBar(
                        title = displayTitle,
                        showBackground = showCollapsedBar,
                        onBack = onBack,
                        onShare = {
                            val shareText = if (displayTitle.isNotBlank()) {
                                "$displayTitle\n$malUrl"
                            } else {
                                malUrl
                            }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            try {
                                context.startActivity(Intent.createChooser(intent, displayTitle.ifBlank { malUrl }))
                            } catch (_: ActivityNotFoundException) {
                                // No share target installed on device.
                            }
                        },
                        onOpenInMal = {
                            val intent = Intent(Intent.ACTION_VIEW, malUrl.toUri())
                            try {
                                context.startActivity(intent)
                            } catch (_: ActivityNotFoundException) {
                                // No browser installed on device.
                            }
                        },
                        modifier = Modifier.align(Alignment.TopCenter),
                    )

                    // Snackbar host positioned above floating action bar
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = AniArcSpacing.ScreenHorizontal)
                            .padding(bottom = 84.dp),
                    )

                    // Sticky floating pill bottom action bar
                    if (media != null) {
                        DetailFloatingActionBar(
                            media = media,
                            entry = state.entry,
                            onAddCurrent = { viewModel.addToLibrary(ListStatus.CURRENT) },
                            onAddPlanning = { viewModel.addToLibrary(ListStatus.PLANNING) },
                            onIncrement = viewModel::incrementProgress,
                            onDecrement = viewModel::decrementProgress,
                            onEditClick = viewModel::openEditor,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = AniArcSpacing.ScreenHorizontal, vertical = 16.dp),
                        )
                    }
                }
            }

            // Full Entry Editor modal bottom sheet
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

            // Delete confirmation AlertDialog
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
private fun DetailTopOverlayBar(
    title: String,
    showBackground: Boolean,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onOpenInMal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val barBg = if (showBackground) {
        MaterialTheme.colorScheme.background.copy(alpha = 0.92f)
    } else {
        Color.Transparent
    }
    val buttonContainer = HeroScrimEnd.copy(alpha = if (showBackground) 0.16f else 0.52f)
    val buttonContent = if (showBackground) MaterialTheme.colorScheme.onBackground else OnScrimColor

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .background(barBg)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        IconButton(
            onClick = onBack,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = buttonContainer,
                contentColor = buttonContent,
            ),
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
            )
        }

        if (showBackground && title.isNotBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = buttonContainer,
                    contentColor = buttonContent,
                ),
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.detail_more_options),
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.detail_share)) },
                    leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onShare()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.detail_open_in_mal)) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onOpenInMal()
                    },
                )
            }
        }
    }
}

@Composable
private fun DetailHeaderBlock(
    media: MediaItem,
    displayTitle: String,
    activeLanguage: TitleLanguage,
    coverUrl: String?,
    coverAccentHex: Int?,
    nextEpisodeNumber: Int?,
    nextAiringAtEpochSec: Long?,
    onCycleTitle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = modifier,
    ) {
        Surface(
            shape = AniArcShapeTokens.PosterCard,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            modifier = Modifier
                .width(POSTER_WIDTH)
                .height(POSTER_HEIGHT),
        ) {
            MediaArtwork(
                malId = media.malId,
                imageUrl = coverUrl,
                contentDescription = displayTitle,
                coverAccentHex = coverAccentHex,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 4.dp),
        ) {
            val titleHint = stringResource(R.string.detail_title_language_hint)
            Text(
                text = displayTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(AniArcShapeTokens.Chip)
                    .clickable(onClick = onCycleTitle)
                    .semantics { contentDescription = "$displayTitle. $titleHint" },
            )

            // Studio / author subtitle
            val creators = remember(media.studiosOrAuthors) {
                media.studiosOrAuthors.take(2).joinToString(" • ")
            }
            if (creators.isNotBlank()) {
                Text(
                    text = creators,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Title language hint chip + airing status
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(AniArcShapeTokens.Pill)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable(onClick = onCycleTitle)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Translate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = stringResource(
                            when (activeLanguage) {
                                TitleLanguage.ROMAJI -> R.string.detail_title_lang_romaji
                                TitleLanguage.ENGLISH -> R.string.detail_title_lang_english
                                TitleLanguage.NATIVE -> R.string.detail_title_lang_native
                            },
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                if (media.format.isNotBlank()) {
                    FormatChipPill(label = media.format)
                }
            }

            // Airing countdown pill when releasing
            AiringCountdownPill(
                nextEpisodeNumber = nextEpisodeNumber,
                nextAiringAtEpochSec = nextAiringAtEpochSec,
            )
        }
    }
}

@Composable
private fun DetailStatStrip(
    media: MediaItem,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = AniArcShapeTokens.PosterCard,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 8.dp),
        ) {
            StatColumn(
                label = stringResource(R.string.detail_stat_score),
                value = media.meanScore?.takeIf { it > 0f }?.let(::formatScore)
                    ?: stringResource(R.string.detail_stat_unranked),
                modifier = Modifier.weight(1f),
            )
            StatDivider()
            StatColumn(
                label = stringResource(R.string.detail_stat_rank),
                value = media.rank?.takeIf { it > 0 }?.let { "#$it" }
                    ?: stringResource(R.string.detail_stat_unranked),
                modifier = Modifier.weight(1f),
            )
            StatDivider()
            StatColumn(
                label = stringResource(R.string.detail_stat_format),
                value = media.format.ifBlank { stringResource(R.string.detail_stat_unranked) }
                    .uppercase(Locale.US),
                modifier = Modifier.weight(1f),
            )
            StatDivider()
            StatColumn(
                label = stringResource(
                    if (media.mediaType == MediaType.ANIME) {
                        R.string.detail_stat_episodes
                    } else {
                        R.string.detail_stat_chapters
                    },
                ),
                value = media.totalUnits?.takeIf { it > 0 }?.toString()
                    ?: stringResource(R.string.detail_stat_ongoing),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StatColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier.padding(horizontal = 4.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.tabular(),
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun StatDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(28.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DetailSynopsisSection(
    synopsis: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .animateContentSize(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()),
    ) {
        Text(
            text = stringResource(R.string.detail_synopsis),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = synopsis,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .clip(AniArcShapeTokens.Chip)
                .clickable(onClick = onToggle),
        )
        TextButton(
            onClick = onToggle,
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
            modifier = Modifier.heightIn(min = 36.dp),
        ) {
            Text(
                text = stringResource(if (expanded) R.string.detail_show_less else R.string.detail_read_more),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun DetailMetadataSection(
    media: MediaItem,
    sourceMaterial: String?,
    broadcastInfo: String?,
    serialization: String?,
    modifier: Modifier = Modifier,
) {
    val seasonYearValue = remember(media.season, media.releaseYear) {
        buildString {
            if (!media.season.isNullOrBlank()) {
                append(media.season.replaceFirstChar { it.uppercase(Locale.US) })
            }
            if (media.releaseYear != null) {
                if (isNotEmpty()) append(' ')
                append(media.releaseYear)
            }
        }.ifBlank { null }
    }
    val airingStatusFormatted = remember(media.airingStatus) {
        media.airingStatus
            .takeIf { it.isNotBlank() }
            ?.replace('_', ' ')
            ?.split(' ')
            ?.joinToString(" ") { word -> word.replaceFirstChar { it.uppercase(Locale.US) } }
    }

    val rows = buildList {
        airingStatusFormatted?.let { add(stringResource(R.string.detail_meta_status) to it) }
        seasonYearValue?.let {
            add(
                stringResource(
                    if (media.season.isNullOrBlank()) R.string.detail_meta_year else R.string.detail_meta_season,
                ) to it,
            )
        }
        if (media.mediaType == MediaType.ANIME && media.averageDurationMin != null && media.averageDurationMin > 0) {
            add(
                stringResource(R.string.detail_meta_duration) to
                    stringResource(R.string.detail_meta_duration_value, media.averageDurationMin),
            )
        }
        if (media.mediaType == MediaType.MANGA && media.totalVolumes != null && media.totalVolumes > 0) {
            add(stringResource(R.string.detail_meta_volumes) to media.totalVolumes.toString())
        }
        sourceMaterial?.takeIf { it.isNotBlank() }?.let {
            add(stringResource(R.string.detail_meta_source) to it.replace('_', ' ').replaceFirstChar { c -> c.uppercase(Locale.US) })
        }
        broadcastInfo?.takeIf { it.isNotBlank() }?.let {
            add(stringResource(R.string.detail_meta_broadcast) to it)
        }
        serialization?.takeIf { it.isNotBlank() }?.let {
            add(stringResource(R.string.detail_meta_serialization) to it)
        }
    }

    if (rows.isEmpty()) return

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.detail_info),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Surface(
            shape = AniArcShapeTokens.PosterCard,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                rows.forEachIndexed { index, (label, value) ->
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                        )
                    }
                    if (index < rows.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RelationCard(
    relation: MediaRelation,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val relationLabel = remember(relation.relationType) {
        relation.relationType.replace('_', ' ').uppercase(Locale.US)
    }

    Box(
        modifier = Modifier
            .width(136.dp)
            .aspectRatio(2f / 3f)
            .pressScale(interactionSource)
            .clip(AniArcShapeTokens.PosterCard)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        MediaArtwork(
            malId = relation.targetMalId,
            imageUrl = relation.targetPosterUrl,
            contentDescription = relation.targetTitle,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(HeroScrimStart, HeroScrimMid, HeroScrimEnd),
                    ),
                ),
        )
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(8.dp),
        ) {
            Text(
                text = relationLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = OnScrimColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(AniArcShapeTokens.Chip)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.90f))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .padding(10.dp),
        ) {
            Text(
                text = stringResource(
                    if (relation.targetType == MediaType.ANIME) R.string.media_anime else R.string.media_manga,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = OnScrimColor.copy(alpha = 0.78f),
            )
            Text(
                text = relation.targetTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = OnScrimColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DetailFloatingActionBar(
    media: MediaItem,
    entry: UserEntry?,
    onAddCurrent: () -> Unit,
    onAddPlanning: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        shadowElevation = 12.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        if (entry == null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAddCurrent()
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.detail_add_to_library),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold,
                    )
                }

                FilledTonalButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAddPlanning()
                    },
                    shape = CircleShape,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (media.mediaType == MediaType.ANIME) {
                                R.string.detail_plan_to_watch
                            } else {
                                R.string.detail_plan_to_read
                            },
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        } else {
            val canDecrement = entry.progress > 0
            val maxUnits = media.totalUnits?.takeIf { it > 0 }
            val canIncrement = maxUnits == null || entry.progress < maxUnits
            val totalText = maxUnits?.toString() ?: "?"

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                // Status Pill (opens editor)
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(CircleShape)
                        .clickable(onClick = onEditClick),
                ) {
                    StatusBadge(
                        status = entry.status,
                        mediaType = media.mediaType,
                        compact = true,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }

                BarVerticalDivider()

                // [-] 8 / 12 [+] stepper
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val minusInteraction = remember { MutableInteractionSource() }
                    val plusInteraction = remember { MutableInteractionSource() }

                    IconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDecrement()
                        },
                        enabled = canDecrement,
                        interactionSource = minusInteraction,
                        modifier = Modifier
                            .size(38.dp)
                            .pressScale(minusInteraction, targetScale = 0.88f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = stringResource(R.string.detail_decrement_progress),
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    Text(
                        text = "${entry.progress} / $totalText",
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )

                    FilledTonalIconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onIncrement()
                        },
                        enabled = canIncrement,
                        interactionSource = plusInteraction,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .size(38.dp)
                            .pressScale(plusInteraction, targetScale = 0.88f)
                            .testTag("detail_fab_plus_one"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.detail_increment_progress),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                BarVerticalDivider()

                // User score pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onEditClick)
                        .padding(horizontal = 5.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = if (entry.score > 0) StatusPausedColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (entry.score > 0) {
                            entry.score.toString()
                        } else {
                            stringResource(R.string.detail_unrated_short)
                        },
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = if (entry.score > 0) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                    )
                }

                // Edit button
                IconButton(
                    onClick = onEditClick,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = statusColor(entry.status).copy(alpha = 0.14f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .testTag("detail_fab_edit"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.detail_edit_entry),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun BarVerticalDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(22.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    )
}

@Composable
private fun DetailLoadingSkeleton() {
    Column(
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        SkeletonBox(
            shape = RectangleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(HERO_HEIGHT),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(horizontal = AniArcSpacing.ScreenHorizontal),
        ) {
            SkeletonBox(
                shape = AniArcShapeTokens.PosterCard,
                modifier = Modifier
                    .width(POSTER_WIDTH)
                    .height(POSTER_HEIGHT),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                SkeletonBox(
                    shape = AniArcShapeTokens.Chip,
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .height(26.dp),
                )
                SkeletonBox(
                    shape = AniArcShapeTokens.Chip,
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(16.dp),
                )
                SkeletonBox(
                    shape = AniArcShapeTokens.Pill,
                    modifier = Modifier
                        .width(110.dp)
                        .height(26.dp),
                )
            }
        }
        SkeletonBox(
            shape = AniArcShapeTokens.PosterCard,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AniArcSpacing.ScreenHorizontal)
                .height(68.dp),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = AniArcSpacing.ScreenHorizontal),
        ) {
            SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.fillMaxWidth().height(14.dp))
            SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.fillMaxWidth(0.92f).height(14.dp))
            SkeletonBox(shape = AniArcShapeTokens.Chip, modifier = Modifier.fillMaxWidth(0.7f).height(14.dp))
        }
        MediaRailSkeleton(itemCount = 3)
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
