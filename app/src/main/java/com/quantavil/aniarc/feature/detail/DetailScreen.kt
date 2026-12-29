package com.quantavil.aniarc.feature.detail

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.AiringCountdownPill
import com.quantavil.aniarc.core.designsystem.components.ExpressiveChoicePills
import com.quantavil.aniarc.core.designsystem.components.ExpressiveEmptyState
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.MediaPosterCard
import com.quantavil.aniarc.core.designsystem.components.MediaRailSkeleton
import com.quantavil.aniarc.core.designsystem.components.MeltingArtwork
import com.quantavil.aniarc.core.designsystem.components.SectionHeader
import com.quantavil.aniarc.core.designsystem.components.SkeletonBox
import com.quantavil.aniarc.core.designsystem.components.formatScore
import com.quantavil.aniarc.core.designsystem.components.onArtwork
import com.quantavil.aniarc.core.designsystem.components.pressScale
import com.quantavil.aniarc.core.designsystem.components.rememberArtworkScheme
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimMid
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimStart
import com.quantavil.aniarc.core.designsystem.theme.LocalOverArtworkStatusBar
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.DubStatus
import com.quantavil.aniarc.core.domain.model.ExternalMediaLink
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaCharacter
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaReview
import com.quantavil.aniarc.core.domain.model.MediaScoreStats
import com.quantavil.aniarc.core.domain.model.MediaThemeSongs
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.core.domain.model.ScoreDistributionBucket
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.model.VoiceActorCredit
import java.util.Locale

private val HERO_HEIGHT = 280.dp
private val POSTER_WIDTH = 110.dp
private val POSTER_HEIGHT = 165.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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

    // Derive full tonal artwork ColorScheme (surfaces, containers, outlines, and accents).
    val baseScheme = MaterialTheme.colorScheme
    val isDark = baseScheme.background.luminance() < 0.5f
    val accentArgb = if (state.perTitleAccentEnabled) state.enrichment?.coverAccentHex else null
    val detailScheme = rememberArtworkScheme(accentHex = accentArgb, dark = isDark)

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
            val containerSize = LocalWindowInfo.current.containerSize
            val widthDp = with(density) { containerSize.width.toDp() }
            val heightDp = with(density) { containerSize.height.toDp() }
            val wide = widthDp >= 600.dp
            val detailHeroHeight = remember(heightDp, widthDp) {
                if (widthDp < 600.dp) {
                    minOf(heightDp * 0.58f, widthDp * 1.38f)
                } else {
                    (heightDp * 0.58f).coerceIn(320.dp, 540.dp)
                }
            }
            val heroHeightPx = remember(density, detailHeroHeight) { with(density) { detailHeroHeight.toPx() } }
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
                            val activeEntry = state.entry
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(bottom = 48.dp),
                                modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                            ) {
                                // Tall MeltingArtwork hero with centered title, language pill, facts, dub pill & airing pill
                                item(key = "hero_and_header") {
                                    val heroImage = if (wide) {
                                        state.enrichment?.bannerUrl ?: state.enrichment?.hdCoverUrl ?: media.posterUrl
                                    } else {
                                        state.enrichment?.hdCoverUrl ?: media.posterUrl ?: state.enrichment?.bannerUrl
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(detailHeroHeight),
                                    ) {
                                        MeltingArtwork(
                                            modifier = Modifier.fillMaxSize(),
                                            meltFrom = if (wide) 0.30f else 0.44f,
                                        ) {
                                            MediaArtwork(
                                                malId = media.malId,
                                                imageUrl = heroImage,
                                                contentDescription = displayTitle,
                                                coverAccentHex = state.enrichment?.coverAccentHex,
                                                isHero = true,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .graphicsLayer {
                                                        val scrollOffset = if (listState.firstVisibleItemIndex == 0) {
                                                            listState.firstVisibleItemScrollOffset.toFloat()
                                                        } else {
                                                            heroHeightPx
                                                        }
                                                        translationY = scrollOffset * 0.38f
                                                    },
                                            )
                                        }

                                        Column(
                                            horizontalAlignment = if (wide) Alignment.Start else Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .align(if (wide) Alignment.BottomStart else Alignment.BottomCenter)
                                                .padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
                                        ) {
                                            Text(
                                                text = displayTitle,
                                                style = MaterialTheme.typography.displaySmall,
                                                fontWeight = FontWeight.Black,
                                                color = onArtwork,
                                                textAlign = if (wide) TextAlign.Start else TextAlign.Center,
                                                maxLines = 3,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    onClick = viewModel::cycleTitleLanguage,
                                                ),
                                            )

                                            val factsLine = remember(media) {
                                                buildList {
                                                    media.meanScore?.takeIf { it > 0f }?.let { add("★ ${formatScore(it)}") }
                                                    media.releaseYear?.let { add(it.toString()) }
                                                    media.format.takeIf { it.isNotBlank() }?.let(::add)
                                                    val unitSuffix = if (media.mediaType == MediaType.ANIME) "eps" else "ch"
                                                    media.totalUnits?.let { add("$it $unitSuffix") }
                                                }.joinToString("  ·  ")
                                            }
                                            if (factsLine.isNotEmpty()) {
                                                Text(
                                                    text = factsLine,
                                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = onArtwork.copy(alpha = 0.88f),
                                                    textAlign = if (wide) TextAlign.Start else TextAlign.Center,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(top = 10.dp),
                                                )
                                            }

                                            // Badges row: Dub/Sub pill + Title Language Switcher pill + Airing Countdown
                                            val showDub = state.showDubBadge &&
                                                media.mediaType == MediaType.ANIME &&
                                                state.dubStatus != DubStatus.UNKNOWN
                                            val showAiring = state.enrichment?.nextEpisodeNumber != null &&
                                                state.enrichment?.nextAiringAtEpochSec != null
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(
                                                    space = 8.dp,
                                                    alignment = if (wide) Alignment.Start else Alignment.CenterHorizontally,
                                                ),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.padding(top = 10.dp),
                                            ) {
                                                if (showDub) {
                                                    DubStatusPill(
                                                        dubStatus = state.dubStatus,
                                                        onScrim = true,
                                                    )
                                                }
                                                TitleLanguagePill(
                                                    language = state.effectiveTitleLanguage,
                                                    onClick = viewModel::openTitleLanguagePicker,
                                                )
                                                if (showAiring) {
                                                    AiringCountdownPill(
                                                        nextEpisodeNumber = state.enrichment?.nextEpisodeNumber,
                                                        nextAiringAtEpochSec = state.enrichment?.nextAiringAtEpochSec,
                                                        onScrim = true,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Primary full-width pill button + circular tonal action buttons
                                item(key = "primary_actions") {
                                    DetailActionStack(
                                        media = media,
                                        entry = activeEntry,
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

                                // DailyAL-inspired scrollable tab pills
                                item(key = "detail_tabs") {
                                    val overviewLabel = stringResource(R.string.detail_tab_overview)
                                    val reviewsLabel = stringResource(R.string.detail_tab_reviews)
                                    val charactersLabel = stringResource(R.string.detail_tab_characters)
                                    val statsMediaLabel = stringResource(R.string.detail_tab_stats_media)
                                    ExpressiveChoicePills(
                                        options = DetailTab.entries,
                                        selected = state.selectedTab,
                                        label = { tab ->
                                            when (tab) {
                                                DetailTab.OVERVIEW -> overviewLabel
                                                DetailTab.REVIEWS -> reviewsLabel
                                                DetailTab.CHARACTERS -> charactersLabel
                                                DetailTab.MEDIA_STATS -> statsMediaLabel
                                            }
                                        },
                                        onSelect = viewModel::selectTab,
                                        keyFor = { it.name },
                                        contentPadding = PaddingValues(horizontal = 20.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp, bottom = 18.dp),
                                    )
                                }

                                when (state.selectedTab) {
                                    DetailTab.OVERVIEW -> {
                                        // Expandable Synopsis
                                        if (!media.synopsis.isNullOrBlank()) {
                                            item(key = "synopsis") {
                                                DetailSynopsisSection(
                                                    synopsis = media.synopsis.orEmpty(),
                                                    expanded = state.isSynopsisExpanded,
                                                    onToggle = viewModel::toggleSynopsis,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 20.dp)
                                                        .padding(bottom = 18.dp),
                                                )
                                            }
                                        }

                                        // Outlined genre & studio chips
                                        if (media.genres.isNotEmpty() || media.studiosOrAuthors.isNotEmpty()) {
                                            item(key = "genres") {
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 20.dp)
                                                        .padding(bottom = 24.dp),
                                                ) {
                                                    media.genres.forEach { genre ->
                                                        Surface(
                                                            shape = AniArcShapeTokens.Pill,
                                                            color = Color.Transparent,
                                                            border = BorderStroke(
                                                                1.dp,
                                                                MaterialTheme.colorScheme.outline.copy(alpha = 0.48f),
                                                            ),
                                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                                        ) {
                                                            Text(
                                                                text = genre,
                                                                style = MaterialTheme.typography.labelLarge,
                                                                maxLines = 1,
                                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                                            )
                                                        }
                                                    }
                                                    media.studiosOrAuthors.take(2).forEach { creator ->
                                                        Surface(
                                                            shape = AniArcShapeTokens.Pill,
                                                            color = Color.Transparent,
                                                            border = BorderStroke(
                                                                1.dp,
                                                                MaterialTheme.colorScheme.outline.copy(alpha = 0.48f),
                                                            ),
                                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        ) {
                                                            Text(
                                                                text = "By $creator",
                                                                style = MaterialTheme.typography.labelLarge,
                                                                maxLines = 1,
                                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                                            )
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
                                                    .padding(horizontal = 20.dp)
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
                                                        contentPadding = PaddingValues(horizontal = 20.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter),
                                                    ) {
                                                        items(
                                                            items = state.relations,
                                                            key = { "${it.targetType}_${it.targetMalId}_${it.relationType}" },
                                                        ) { relation ->
                                                            val relEnrich = state.enrichmentsMap[relation.targetMalId to relation.targetType]
                                                            RelationCard(
                                                                relation = relation,
                                                                posterUrlOverride = relEnrich?.hdCoverUrl ?: relation.targetPosterUrl,
                                                                coverAccentHex = relEnrich?.coverAccentHex,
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
                                                        contentPadding = PaddingValues(horizontal = 20.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter),
                                                    ) {
                                                        items(
                                                            items = state.recommendations,
                                                            key = { "${it.mediaType}_${it.malId}" },
                                                        ) { rec ->
                                                            val recEnrich = state.enrichmentsMap[rec.malId to rec.mediaType]
                                                            MediaPosterCard(
                                                                malId = rec.malId,
                                                                title = rec.displayTitle(state.effectiveTitleLanguage),
                                                                posterUrl = recEnrich?.hdCoverUrl ?: rec.posterUrl,
                                                                coverAccentHex = recEnrich?.coverAccentHex,
                                                                mediaType = rec.mediaType,
                                                                showTrackingOverlay = false,
                                                                onClick = { onOpenDetail(rec.malId, rec.mediaType) },
                                                                modifier = Modifier.width(128.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    DetailTab.REVIEWS -> {
                                        when {
                                            state.isReviewsLoading -> {
                                                item(key = "reviews_loading") {
                                                    TabLoadingIndicator()
                                                }
                                            }

                                            state.reviewsError != null && state.reviews.isEmpty() -> {
                                                item(key = "reviews_error") {
                                                    TabErrorState(
                                                        title = stringResource(R.string.detail_reviews_error_title),
                                                        message = state.reviewsError.orEmpty(),
                                                        onRetry = viewModel::retryReviews,
                                                    )
                                                }
                                            }

                                            state.reviews.isEmpty() -> {
                                                item(key = "reviews_empty") {
                                                    ExpressiveEmptyState(
                                                        icon = Icons.Rounded.RateReview,
                                                        title = stringResource(R.string.detail_reviews_empty_title),
                                                        body = stringResource(R.string.detail_reviews_empty_body),
                                                    )
                                                }
                                            }

                                            else -> {
                                                items(
                                                    items = state.reviews,
                                                    key = { "review_${it.malId}" },
                                                ) { review ->
                                                    ReviewCard(
                                                        review = review,
                                                        onOpenUrl = { url -> openUrlSafely(context, url) },
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 20.dp)
                                                            .padding(bottom = 14.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    DetailTab.CHARACTERS -> {
                                        when {
                                            state.isCharactersLoading -> {
                                                item(key = "characters_loading") {
                                                    TabLoadingIndicator()
                                                }
                                            }

                                            state.charactersError != null && state.characters.isEmpty() -> {
                                                item(key = "characters_error") {
                                                    TabErrorState(
                                                        title = stringResource(R.string.detail_characters_error_title),
                                                        message = state.charactersError.orEmpty(),
                                                        onRetry = viewModel::retryCharacters,
                                                    )
                                                }
                                            }

                                            state.characters.isEmpty() -> {
                                                item(key = "characters_empty") {
                                                    ExpressiveEmptyState(
                                                        icon = Icons.Rounded.People,
                                                        title = stringResource(R.string.detail_characters_empty_title),
                                                        body = stringResource(R.string.detail_characters_empty_body),
                                                    )
                                                }
                                            }

                                            else -> {
                                                items(
                                                    items = state.characters,
                                                    key = { "char_${it.malId}" },
                                                ) { character ->
                                                    CharacterVaCard(
                                                        character = character,
                                                        showVoiceActors = media.mediaType == MediaType.ANIME,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 20.dp)
                                                            .padding(bottom = 12.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    DetailTab.MEDIA_STATS -> {
                                        val hasStats = state.scoreStats != null &&
                                            (state.scoreStats?.total ?: 0) > 0
                                        val hasVideos = media.mediaType == MediaType.ANIME && state.videos.isNotEmpty()
                                        val hasThemes = media.mediaType == MediaType.ANIME &&
                                            (state.themes?.openings?.isNotEmpty() == true || state.themes?.endings?.isNotEmpty() == true)
                                        val hasLinks = state.externalLinks.isNotEmpty()
                                        val isAllEmpty = !hasStats && !hasVideos && !hasThemes && !hasLinks

                                        when {
                                            state.isMediaStatsLoading -> {
                                                item(key = "media_stats_loading") {
                                                    TabLoadingIndicator()
                                                }
                                            }

                                            state.mediaStatsError != null && isAllEmpty -> {
                                                item(key = "media_stats_error") {
                                                    TabErrorState(
                                                        title = stringResource(R.string.detail_stats_error_title),
                                                        message = state.mediaStatsError.orEmpty(),
                                                        onRetry = viewModel::retryMediaStats,
                                                    )
                                                }
                                            }

                                            isAllEmpty -> {
                                                item(key = "media_stats_empty") {
                                                    ExpressiveEmptyState(
                                                        icon = Icons.Rounded.BarChart,
                                                        title = stringResource(R.string.detail_stats_empty_title),
                                                        body = stringResource(R.string.detail_stats_empty_body),
                                                    )
                                                }
                                            }

                                            else -> {
                                                val stats = state.scoreStats
                                                if (stats != null && stats.total > 0) {
                                                    item(key = "score_stats") {
                                                        ScoreDistributionSection(
                                                            stats = stats,
                                                            mediaType = media.mediaType,
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 20.dp)
                                                                .padding(bottom = AniArcSpacing.SectionVertical),
                                                        )
                                                    }
                                                }

                                                if (hasVideos) {
                                                    item(key = "videos") {
                                                        VideosSection(
                                                            videos = state.videos,
                                                            onOpenVideo = { url -> openUrlSafely(context, url) },
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(bottom = AniArcSpacing.SectionVertical),
                                                        )
                                                    }
                                                }

                                                val themes = state.themes
                                                if (hasThemes && themes != null) {
                                                    item(key = "themes") {
                                                        ThemeSongsSection(
                                                            themes = themes,
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 20.dp)
                                                                .padding(bottom = AniArcSpacing.SectionVertical),
                                                        )
                                                    }
                                                }

                                                if (hasLinks) {
                                                    item(key = "external_links") {
                                                        ExternalLinksSection(
                                                            links = state.externalLinks,
                                                            onOpenLink = { url -> openUrlSafely(context, url) },
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 20.dp)
                                                                .padding(bottom = AniArcSpacing.SectionVertical),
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

                    // Floating top overlay bar (Back + Share/Open-in-MAL)
                    DetailTopOverlayBar(
                        title = displayTitle,
                        showBackground = showCollapsedBar,
                        onBack = onBack,
                        onShare = { shareMedia(context, displayTitle, malUrl) },
                        onOpenInMal = { openUrlSafely(context, malUrl) },
                        modifier = Modifier.align(Alignment.TopCenter),
                    )

                    // Snackbar host
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                    )
                }
            }

            // Title language picker bottom sheet (DailyAL-style)
            if (state.isTitleLangSheetOpen && media != null) {
                TitleLanguagePickerSheet(
                    media = media,
                    activeLanguage = state.effectiveTitleLanguage,
                    defaultLanguage = state.titleLanguage,
                    onSelect = { lang, persistAsDefault ->
                        viewModel.selectTitleLanguage(lang, persistAsDefault)
                    },
                    onDismiss = viewModel::dismissTitleLanguagePicker,
                )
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
private fun DubStatusPill(
    dubStatus: DubStatus,
    onScrim: Boolean,
    modifier: Modifier = Modifier,
) {
    val (labelRes, icon) = when (dubStatus) {
        DubStatus.DUBBED -> R.string.detail_dub_sub_and_dub to Icons.Rounded.RecordVoiceOver
        DubStatus.PARTIAL_DUB -> R.string.detail_dub_partial to Icons.Rounded.Headphones
        DubStatus.SUB_ONLY -> R.string.detail_dub_sub_only to Icons.Rounded.Subtitles
        DubStatus.UNKNOWN -> return
    }
    val container = if (onScrim) {
        when (dubStatus) {
            DubStatus.DUBBED -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
            DubStatus.PARTIAL_DUB -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f)
            else -> HeroScrimEnd.copy(alpha = 0.56f)
        }
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val content = if (onScrim) {
        when (dubStatus) {
            DubStatus.DUBBED -> MaterialTheme.colorScheme.onPrimaryContainer
            DubStatus.PARTIAL_DUB -> MaterialTheme.colorScheme.onSecondaryContainer
            else -> OnScrimColor
        }
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        shape = AniArcShapeTokens.Pill,
        color = container,
        contentColor = content,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TitleLanguagePill(
    language: TitleLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(
        when (language) {
            TitleLanguage.ENGLISH -> R.string.detail_lang_short_en
            TitleLanguage.ROMAJI -> R.string.detail_lang_short_romaji
            TitleLanguage.NATIVE -> R.string.detail_lang_short_jp
        },
    )
    val cd = stringResource(R.string.detail_lang_switch_cd)
    Surface(
        shape = AniArcShapeTokens.Pill,
        color = HeroScrimEnd.copy(alpha = 0.56f),
        contentColor = OnScrimColor,
        border = BorderStroke(1.dp, OnScrimColor.copy(alpha = 0.24f)),
        modifier = modifier
            .clip(AniArcShapeTokens.Pill)
            .clickable(onClick = onClick)
            .semantics { contentDescription = cd },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Translate,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TitleLanguagePickerSheet(
    media: MediaItem,
    activeLanguage: TitleLanguage,
    defaultLanguage: TitleLanguage,
    onSelect: (TitleLanguage, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    var persistAsDefault by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = stringResource(R.string.detail_lang_picker_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )

            val options = listOf(
                TitleLanguage.ENGLISH to R.string.detail_lang_english,
                TitleLanguage.ROMAJI to R.string.detail_lang_romaji,
                TitleLanguage.NATIVE to R.string.detail_lang_native,
            )
            options.forEach { (lang, labelRes) ->
                val isSelected = lang == activeLanguage
                val previewTitle = media.displayTitle(lang)
                Surface(
                    shape = AniArcShapeTokens.PosterCard,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    border = if (isSelected) {
                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AniArcShapeTokens.PosterCard)
                        .clickable { onSelect(lang, persistAsDefault) },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            Text(
                                text = previewTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.84f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (isSelected) {
                            Spacer(modifier = Modifier.width(12.dp))
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        } else if (lang == defaultLanguage) {
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.detail_lang_set_default),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(AniArcShapeTokens.Chip)
                    .clickable { persistAsDefault = !persistAsDefault }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.detail_lang_set_default),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            if (persistAsDefault) {
                                R.string.detail_lang_set_default
                            } else {
                                R.string.detail_lang_this_title_only
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = persistAsDefault,
                    onCheckedChange = { persistAsDefault = it },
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
            .windowInsetsPadding(
                WindowInsets.statusBars
                    .union(WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)),
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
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
        media.meanScore?.takeIf { it > 0f }?.let {
            add(stringResource(R.string.detail_meta_score) to formatScore(it))
        }
        media.rank?.takeIf { it > 0 }?.let {
            add(stringResource(R.string.detail_meta_rank) to "#$it")
        }
        media.popularity?.takeIf { it > 0 }?.let {
            add(stringResource(R.string.detail_meta_popularity) to "#$it")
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun ReviewCard(
    review: MediaReview,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var spoilerRevealed by remember(review.malId) { mutableStateOf(!review.isSpoiler) }
    var expanded by remember(review.malId) { mutableStateOf(false) }

    Surface(
        shape = AniArcShapeTokens.PosterCard,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
        modifier = modifier.animateContentSize(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            // Header: Avatar + Username + Date + Score Pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                ) {
                    val initials = remember(review.username) {
                        review.username.take(2).uppercase(Locale.US)
                    }
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    if (!review.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = review.avatarUrl,
                            contentDescription = review.username,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = review.username,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val datePart = review.date?.take(10)?.takeIf { it.isNotBlank() }
                    val epPart = review.episodesWatched?.takeIf { it > 0 }?.let {
                        stringResource(R.string.detail_reviews_ep_watched, it)
                    }
                    val subtitle = listOfNotNull(datePart, epPart).joinToString(" · ")
                    if (subtitle.isNotEmpty()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }

                if (review.score > 0) {
                    Surface(
                        shape = AniArcShapeTokens.Pill,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = stringResource(R.string.detail_reviews_score, review.score),
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Tags row
            val displayTags = remember(review.tags, review.isPreliminary, review.isSpoiler) {
                review.tags.distinct()
            }
            if (displayTags.isNotEmpty() || review.isPreliminary || review.isSpoiler) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    displayTags.forEach { tag ->
                        val lower = tag.lowercase(Locale.US)
                        val isPositive = "recommended" in lower && "not" !in lower
                        val isNegative = "not recommended" in lower
                        val chipBg = when {
                            isPositive -> MaterialTheme.colorScheme.tertiaryContainer
                            isNegative -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                        val chipFg = when {
                            isPositive -> MaterialTheme.colorScheme.onTertiaryContainer
                            isNegative -> MaterialTheme.colorScheme.onErrorContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(
                            shape = AniArcShapeTokens.Chip,
                            color = chipBg,
                            contentColor = chipFg,
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    if (review.isPreliminary) {
                        Surface(
                            shape = AniArcShapeTokens.Chip,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.detail_reviews_tag_preliminary),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    if (review.isSpoiler && displayTags.none { it.equals("Spoiler", ignoreCase = true) }) {
                        Surface(
                            shape = AniArcShapeTokens.Chip,
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.detail_reviews_tag_spoiler),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }

            // Spoiler banner or body
            if (!spoilerRevealed) {
                Surface(
                    shape = AniArcShapeTokens.Chip,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AniArcShapeTokens.Chip)
                        .clickable { spoilerRevealed = true },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.detail_reviews_spoiler_banner),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            } else {
                Text(
                    text = review.reviewText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (expanded) Int.MAX_VALUE else 6,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(AniArcShapeTokens.Chip)
                        .clickable { expanded = !expanded },
                )
                if (review.reviewText.length > 260) {
                    TextButton(
                        onClick = { expanded = !expanded },
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                        modifier = Modifier.heightIn(min = 32.dp),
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

            // Footer: helpful count + View on MAL
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ThumbUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(
                            R.string.detail_reviews_helpful,
                            formatCompactCount(review.helpfulCount),
                        ),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                val url = review.url
                if (!url.isNullOrBlank()) {
                    TextButton(
                        onClick = { onOpenUrl(url) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.heightIn(min = 32.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.detail_reviews_view_on_mal),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CharacterVaCard(
    character: MediaCharacter,
    showVoiceActors: Boolean,
    modifier: Modifier = Modifier,
) {
    val jpVa = remember(character.voiceActors) {
        character.voiceActors.firstOrNull { it.language.equals("Japanese", ignoreCase = true) }
    }
    val enVa = remember(character.voiceActors) {
        character.voiceActors.firstOrNull { it.language.equals("English", ignoreCase = true) }
    }

    Surface(
        shape = AniArcShapeTokens.PosterCard,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            // Character thumbnail
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(56.dp)
                    .height(74.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                Text(
                    text = character.name.take(2).uppercase(Locale.US),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!character.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = character.imageUrl,
                        contentDescription = character.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // Character name, role pill, favorites
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = character.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (character.role.isNotBlank()) {
                        val isMain = character.role.equals("Main", ignoreCase = true)
                        Surface(
                            shape = AniArcShapeTokens.Chip,
                            color = if (isMain) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            contentColor = if (isMain) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        ) {
                            Text(
                                text = character.role,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (character.favorites > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = formatCompactCount(character.favorites),
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Paired right-aligned JP & EN voice actors
            if (showVoiceActors && (jpVa != null || enVa != null)) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.weight(1f),
                ) {
                    if (jpVa != null) {
                        VoiceActorRow(
                            actor = jpVa,
                            langBadge = stringResource(R.string.detail_va_lang_jp),
                        )
                    }
                    if (enVa != null) {
                        VoiceActorRow(
                            actor = enVa,
                            langBadge = stringResource(R.string.detail_va_lang_en),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceActorRow(
    actor: VoiceActorCredit,
    langBadge: String,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.weight(1f, fill = false),
        ) {
            Text(
                text = actor.name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
            )
            Text(
                text = langBadge,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            Text(
                text = actor.name.take(1).uppercase(Locale.US),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!actor.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = actor.imageUrl,
                    contentDescription = actor.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScoreDistributionSection(
    stats: MediaScoreStats,
    mediaType: MediaType,
    modifier: Modifier = Modifier,
) {
    val bucketsByScore = remember(stats.scores) {
        val map = stats.scores.associateBy { it.score }
        (1..10).map { s -> map[s] ?: ScoreDistributionBucket(score = s, votes = 0, percentage = 0f) }
    }
    val maxVotes = remember(bucketsByScore) {
        bucketsByScore.maxOfOrNull { it.votes }?.coerceAtLeast(1) ?: 1
    }
    var selectedScore by remember { mutableStateOf(bucketsByScore.maxByOrNull { it.votes }?.score ?: 10) }
    val selectedBucket = remember(selectedScore, bucketsByScore) {
        bucketsByScore.firstOrNull { it.score == selectedScore }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.detail_stats_score_dist),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.detail_stats_total_votes, formatCompactCount(stats.total)),
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Surface(
            shape = AniArcShapeTokens.PosterCard,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                if (selectedBucket != null) {
                    Text(
                        text = stringResource(
                            R.string.detail_stats_selected_score,
                            selectedBucket.score,
                            formatCompactCount(selectedBucket.votes),
                            selectedBucket.percentage,
                        ),
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                ) {
                    bucketsByScore.forEach { bucket ->
                        val isSelected = bucket.score == selectedScore
                        val targetFraction = (bucket.votes.toFloat() / maxVotes.toFloat()).coerceIn(0.04f, 1f)
                        val animatedFraction by animateFloatAsState(
                            targetValue = targetFraction,
                            label = "scoreBar_${bucket.score}",
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedScore = bucket.score },
                        ) {
                            Box(
                                contentAlignment = Alignment.BottomCenter,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.76f)
                                        .fillMaxHeight(animatedFraction)
                                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                                        .background(
                                            if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.34f)
                                            },
                                        ),
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = bucket.score.toString(),
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }

        // Status breakdown chips
        val isAnime = mediaType == MediaType.ANIME
        val breakdown = listOf(
            stringResource(if (isAnime) R.string.detail_stats_watching else R.string.detail_stats_reading) to stats.watching,
            stringResource(R.string.detail_stats_completed) to stats.completed,
            stringResource(R.string.detail_stats_on_hold) to stats.onHold,
            stringResource(R.string.detail_stats_dropped) to stats.dropped,
            stringResource(if (isAnime) R.string.detail_stats_plan_watch else R.string.detail_stats_plan_read) to stats.planToWatch,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            breakdown.forEach { (label, count) ->
                Surface(
                    shape = AniArcShapeTokens.Pill,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = formatCompactCount(count),
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideosSection(
    videos: List<MediaVideo>,
    onOpenVideo: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        SectionHeader(title = stringResource(R.string.detail_media_videos))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter),
        ) {
            items(
                items = videos,
                key = { "${it.kind}_${it.title}_${it.watchUrl.orEmpty()}" },
            ) { video ->
                val watchUrl = video.watchUrl
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .width(240.dp)
                        .clickable(enabled = !watchUrl.isNullOrBlank()) {
                            if (!watchUrl.isNullOrBlank()) {
                                onOpenVideo(watchUrl)
                            }
                        },
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(AniArcShapeTokens.PosterCard)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        if (!video.thumbnailUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = video.thumbnailUrl,
                                contentDescription = video.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(HeroScrimEnd.copy(alpha = 0.34f)),
                        )
                        Surface(
                            shape = CircleShape,
                            color = HeroScrimEnd.copy(alpha = 0.72f),
                            contentColor = OnScrimColor,
                            modifier = Modifier.size(46.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = video.title,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                        Surface(
                            shape = AniArcShapeTokens.Chip,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp),
                        ) {
                            Text(
                                text = video.kind,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeSongsSection(
    themes: MediaThemeSongs,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.detail_media_themes),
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
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                if (themes.openings.isNotEmpty()) {
                    ThemeSongGroup(
                        header = stringResource(R.string.detail_media_openings),
                        songs = themes.openings,
                    )
                }
                if (themes.openings.isNotEmpty() && themes.endings.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                }
                if (themes.endings.isNotEmpty()) {
                    ThemeSongGroup(
                        header = stringResource(R.string.detail_media_endings),
                        songs = themes.endings,
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeSongGroup(
    header: String,
    songs: List<String>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = header,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        songs.forEachIndexed { index, song ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "${index + 1}.",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = song,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExternalLinksSection(
    links: List<ExternalMediaLink>,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.detail_media_links),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            links.forEach { link ->
                Surface(
                    shape = AniArcShapeTokens.Pill,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .clip(AniArcShapeTokens.Pill)
                        .clickable { onOpenLink(link.url) },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = link.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabLoadingIndicator() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 56.dp),
    ) {
        CircularProgressIndicator(modifier = Modifier.size(36.dp))
    }
}

@Composable
private fun TabErrorState(
    title: String,
    message: String,
    onRetry: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 40.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        if (message.isNotBlank()) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        FilledTonalButton(
            onClick = onRetry,
            shape = AniArcShapeTokens.Pill,
            modifier = Modifier.heightIn(min = 44.dp),
        ) {
            Text(stringResource(R.string.action_retry))
        }
    }
}

@Composable
private fun RelationCard(
    relation: MediaRelation,
    posterUrlOverride: String?,
    coverAccentHex: Int?,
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
            imageUrl = posterUrlOverride,
            contentDescription = relation.targetTitle,
            coverAccentHex = coverAccentHex,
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

/**
 * Detail primary action stack:
 * one generous 58.dp full-width pill CTA (+1 Episode / Add to Library) followed by
 * crisp circular tonal action buttons with short labels underneath.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DetailActionStack(
    media: MediaItem,
    entry: UserEntry?,
    onAddCurrent: () -> Unit,
    onAddPlanning: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onEditClick: () -> Unit,
    onShare: () -> Unit,
    onOpenInMal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val buttonHeight = 58.dp
    val canIncrement = entry != null && (media.totalUnits == null || entry.progress < media.totalUnits)

    Column(
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier,
    ) {
        if (entry == null) {
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onAddCurrent()
                },
                shapes = ButtonDefaults.shapesFor(buttonHeight),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = buttonHeight),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (media.mediaType == MediaType.ANIME) "Start Watching" else "Start Reading",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth(),
            ) {
                DetailCircleAction(
                    icon = Icons.Rounded.BookmarkAdd,
                    label = "Plan",
                    onClick = onAddPlanning,
                )
                DetailCircleAction(
                    icon = Icons.Rounded.Share,
                    label = "Share",
                    onClick = onShare,
                )
                DetailCircleAction(
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    label = "MAL",
                    onClick = onOpenInMal,
                )
            }
        } else {
            val primaryText = when {
                canIncrement -> "Mark ${if (media.mediaType == MediaType.ANIME) "Ep" else "Ch"} ${entry.progress + 1}  (${entry.progress}/${media.totalUnits ?: "?"})"
                else -> "Completed  (${entry.progress}/${media.totalUnits ?: entry.progress})"
            }
            Button(
                onClick = {
                    if (canIncrement) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onIncrement()
                    } else {
                        onEditClick()
                    }
                },
                shapes = ButtonDefaults.shapesFor(buttonHeight),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = buttonHeight)
                    .testTag("detail_fab_plus_one"),
            ) {
                Icon(
                    imageVector = if (canIncrement) Icons.Rounded.Add else Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = primaryText,
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }

            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth(),
            ) {
                DetailCircleAction(
                    icon = Icons.Rounded.Remove,
                    label = "-1",
                    enabled = entry.progress > 0,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDecrement()
                    },
                )
                DetailCircleAction(
                    icon = Icons.Rounded.Star,
                    label = if (entry.score > 0) "${entry.score}/10" else "Rate",
                    onClick = onEditClick,
                )
                DetailCircleAction(
                    icon = Icons.Rounded.Edit,
                    label = "Edit",
                    onClick = onEditClick,
                    modifier = Modifier.testTag("detail_fab_edit"),
                )
                DetailCircleAction(
                    icon = Icons.Rounded.Share,
                    label = "Share",
                    onClick = onShare,
                )
            }
        }
    }
}

@Composable
private fun DetailCircleAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .pressScale(interaction, targetScale = 0.92f)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(
                alpha = if (enabled) 0.9f else 0.42f,
            ),
            contentColor = MaterialTheme.colorScheme.onSurface.copy(
                alpha = if (enabled) 1f else 0.45f,
            ),
            modifier = Modifier.size(56.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.tabular(),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                alpha = if (enabled) 1f else 0.45f,
            ),
            maxLines = 1,
        )
    }
}

private fun shareMedia(context: Context, title: String, url: String) {
    val shareText = if (title.isNotBlank()) "$title\n$url" else url
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    try {
        context.startActivity(Intent.createChooser(intent, title.ifBlank { url }))
    } catch (_: ActivityNotFoundException) {
        // No share target installed on device.
    }
}

private fun openUrlSafely(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, url.toUri())
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // No browser installed on device.
    }
}

private fun formatCompactCount(value: Int): String = when {
    value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000f)
    value >= 1_000 -> String.format(Locale.US, "%.1fk", value / 1_000f)
    else -> value.toString()
}
