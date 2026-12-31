package com.quantavil.aniarc.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterAltOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ConnectedChoiceGroup
import com.quantavil.aniarc.core.designsystem.components.ExpressiveChoicePills
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.ScoreBadge
import com.quantavil.aniarc.core.designsystem.components.SectionHeader
import com.quantavil.aniarc.core.designsystem.components.StatusBadge
import com.quantavil.aniarc.core.designsystem.components.expressiveSquish
import com.quantavil.aniarc.core.designsystem.components.formatMediaFormatLabel
import com.quantavil.aniarc.core.designsystem.components.formatProgressText
import com.quantavil.aniarc.core.designsystem.components.formatScore
import com.quantavil.aniarc.core.designsystem.components.isDarkPage
import com.quantavil.aniarc.core.designsystem.components.rememberArtworkScheme
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

private val CARD_BIG_RADIUS = 32.dp
private val CARD_SMALL_RADIUS = 10.dp
private val CARD_GAP = 4.dp
private val DECK_CARD_WIDTH = 166.dp
private val DECK_CONTAINER_HEIGHT = 270.dp
private val TIME_POSTER_CARD_WIDTH = 132.dp
private const val WIDE_BREAKPOINT_DP = 600
private const val TIME_SLIDER_MIN = 10f
private const val TIME_SLIDER_MAX = 150f
private const val TIME_SLIDER_STEP_MIN = 5
private const val TIME_SLIDER_STEPS = 27
private const val DEFAULT_TIME_BUDGET_MIN = 30
private const val MAX_TIME_SECTION_ITEMS = 16
private const val MOVIE_FORMAT = "MOVIE"

private val TIME_PRESETS_MIN = listOf(15, 25, 30, 45, 60, 90, 120)

internal enum class PickFilter {
    ANYTHING,
    SERIES,
    MOVIES,
    MANGA,
}

@Immutable
private data class PickerPool(
    val distinctItems: List<MediaItem>,
    val weightedItems: List<MediaItem>,
    val planningKeys: Set<String>,
    val suggestedKeys: Set<String>,
)

@Immutable
private data class TimeMatches(
    val continueItems: List<LibraryItem>,
    val planningAnime: List<LibraryItem>,
    val movies: List<MediaItem>,
    val seriesAndShorts: List<MediaItem>,
) {
    val isEmpty: Boolean
        get() = continueItems.isEmpty() &&
            planningAnime.isEmpty() &&
            movies.isEmpty() &&
            seriesAndShorts.isEmpty()

    val leadMedia: MediaItem?
        get() = continueItems.firstOrNull()?.media
            ?: planningAnime.firstOrNull()?.media
            ?: movies.firstOrNull()
            ?: seriesAndShorts.firstOrNull()
}

internal fun mediaItemKey(media: MediaItem): String = "${media.mediaType.name}_${media.malId}"

internal fun estimateDurationMin(media: MediaItem): Int {
    val known = media.averageDurationMin?.takeIf { it > 0 }
    if (known != null) return known
    return when (media.format.trim().uppercase(Locale.US)) {
        MOVIE_FORMAT -> 95
        "SPECIAL" -> 20
        "OVA", "ONA" -> 25
        "MUSIC" -> 5
        else -> 24
    }
}

private fun isEstimatedDuration(media: MediaItem): Boolean = (media.averageDurationMin ?: 0) <= 0

private fun formatMinutes(minutes: Int, compact: Boolean): String = when {
    minutes >= 60 && minutes % 60 == 0 -> "${minutes / 60}h"
    minutes >= 60 -> "${minutes / 60}h ${minutes % 60}m"
    compact -> "${minutes}m"
    else -> "$minutes min"
}

private fun formatDurationBadge(minutes: Int, isEstimated: Boolean): String {
    val prefix = if (isEstimated) "~" else ""
    return "$prefix${formatMinutes(minutes, compact = true)}"
}

private fun formatTimeBudgetLabel(minutes: Int): String = formatMinutes(minutes, compact = false)

internal fun hasAnyChooseForMeSource(uiState: HomeUiState): Boolean = uiState.planningItems.isNotEmpty() ||
    uiState.currentAnimeItems.isNotEmpty() ||
    uiState.suggestedAnimeItems.isNotEmpty() ||
    uiState.topSeasonalItems.isNotEmpty() ||
    uiState.airingCatalogItems.isNotEmpty() ||
    uiState.upcomingAnimeItems.isNotEmpty() ||
    uiState.topAnimeItems.isNotEmpty() ||
    uiState.popularAnimeItems.isNotEmpty() ||
    uiState.topMangaItems.isNotEmpty() ||
    uiState.popularMangaItems.isNotEmpty() ||
    uiState.extraRankingItems.values.any { it.isNotEmpty() }

private fun formatPresetPillLabel(minutes: Int): String = if (minutes == 120) "2h" else "${minutes}m"

private fun matchesPickFilter(media: MediaItem, filter: PickFilter): Boolean = when (filter) {
    PickFilter.ANYTHING -> true
    PickFilter.SERIES -> media.mediaType == MediaType.ANIME && !media.format.equals(MOVIE_FORMAT, ignoreCase = true)
    PickFilter.MOVIES -> media.mediaType == MediaType.ANIME && media.format.equals(MOVIE_FORMAT, ignoreCase = true)
    PickFilter.MANGA -> media.mediaType == MediaType.MANGA
}

private fun buildPickerPool(uiState: HomeUiState, filter: PickFilter): PickerPool {
    val planningKeys = HashSet<String>(uiState.planningItems.size)
    val suggestedKeys = HashSet<String>(uiState.suggestedAnimeItems.size)
    val distinctByKey = LinkedHashMap<String, MediaItem>()

    fun addSource(items: Iterable<MediaItem>, targetKeys: MutableSet<String>? = null) {
        for (media in items) {
            val key = mediaItemKey(media)
            targetKeys?.add(key)
            if (matchesPickFilter(media, filter)) {
                distinctByKey.putIfAbsent(key, media)
            }
        }
    }

    addSource(uiState.planningItems.map { it.media }, planningKeys)
    addSource(uiState.suggestedAnimeItems, suggestedKeys)
    addSource(uiState.topSeasonalItems)
    addSource(uiState.airingCatalogItems)
    addSource(uiState.upcomingAnimeItems)
    addSource(uiState.topAnimeItems)
    addSource(uiState.popularAnimeItems)
    addSource(uiState.topMangaItems)
    addSource(uiState.popularMangaItems)
    uiState.extraRankingItems.values.forEach { addSource(it) }

    val distinct = distinctByKey.values.toList()
    val weighted = buildList(distinct.size + planningKeys.size + suggestedKeys.size) {
        distinct.forEach { media ->
            val key = mediaItemKey(media)
            add(media)
            if (key in planningKeys || key in suggestedKeys) {
                add(media)
            }
        }
    }
    return PickerPool(
        distinctItems = distinct,
        weightedItems = weighted,
        planningKeys = planningKeys,
        suggestedKeys = suggestedKeys,
    )
}

private fun buildTimeMatches(uiState: HomeUiState, selectedMinutes: Int): TimeMatches {
    val shownKeys = HashSet<String>()

    val continueItems = uiState.currentAnimeItems
        .filter { estimateDurationMin(it.media) <= selectedMinutes }
        .onEach { shownKeys.add(mediaItemKey(it.media)) }
        .take(MAX_TIME_SECTION_ITEMS)

    val planningAnime = uiState.planningItems
        .filter {
            it.media.mediaType == MediaType.ANIME &&
                estimateDurationMin(it.media) <= selectedMinutes &&
                shownKeys.add(mediaItemKey(it.media))
        }
        .take(MAX_TIME_SECTION_ITEMS)

    val catalogAnime = LinkedHashMap<String, MediaItem>()
    fun addCatalog(items: Iterable<MediaItem>) {
        for (media in items) {
            val key = mediaItemKey(media)
            if (media.mediaType == MediaType.ANIME && key !in shownKeys) {
                catalogAnime.putIfAbsent(key, media)
            }
        }
    }

    addCatalog(uiState.suggestedAnimeItems)
    addCatalog(uiState.topSeasonalItems)
    addCatalog(uiState.airingCatalogItems)
    addCatalog(uiState.popularAnimeItems)
    addCatalog(uiState.topAnimeItems)
    addCatalog(uiState.upcomingAnimeItems)
    uiState.extraRankingItems.values.forEach { addCatalog(it) }

    val fittingCatalog = catalogAnime.values
        .filter { estimateDurationMin(it) <= selectedMinutes }
        .sortedByDescending { it.meanScore ?: 0f }

    val movies = fittingCatalog
        .filter { it.format.equals(MOVIE_FORMAT, ignoreCase = true) }
        .take(MAX_TIME_SECTION_ITEMS)

    val seriesAndShorts = fittingCatalog
        .filterNot { it.format.equals(MOVIE_FORMAT, ignoreCase = true) }
        .take(MAX_TIME_SECTION_ITEMS)

    return TimeMatches(
        continueItems = continueItems,
        planningAnime = planningAnime,
        movies = movies,
        seriesAndShorts = seriesAndShorts,
    )
}

private fun pickNextItem(pool: PickerPool, excludeKey: String?): MediaItem? {
    if (pool.weightedItems.isEmpty()) return null
    val candidates = if (pool.distinctItems.size > 1 && excludeKey != null) {
        pool.weightedItems.filter { mediaItemKey(it) != excludeKey }
    } else {
        pool.weightedItems
    }
    return candidates[Random.nextInt(candidates.size)]
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ChooseForMeCards(
    onPickClick: () -> Unit,
    onTimeClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AniArcSpacing.ScreenHorizontal),
    ) {
        val isWide = maxWidth.value >= WIDE_BREAKPOINT_DP
        val pickShape = if (isWide) {
            RoundedCornerShape(
                topStart = CARD_BIG_RADIUS,
                bottomStart = CARD_BIG_RADIUS,
                topEnd = CARD_SMALL_RADIUS,
                bottomEnd = CARD_SMALL_RADIUS,
            )
        } else {
            RoundedCornerShape(
                topStart = CARD_BIG_RADIUS,
                topEnd = CARD_BIG_RADIUS,
                bottomStart = CARD_SMALL_RADIUS,
                bottomEnd = CARD_SMALL_RADIUS,
            )
        }
        val timeShape = if (isWide) {
            RoundedCornerShape(
                topStart = CARD_SMALL_RADIUS,
                bottomStart = CARD_SMALL_RADIUS,
                topEnd = CARD_BIG_RADIUS,
                bottomEnd = CARD_BIG_RADIUS,
            )
        } else {
            RoundedCornerShape(
                topStart = CARD_SMALL_RADIUS,
                topEnd = CARD_SMALL_RADIUS,
                bottomStart = CARD_BIG_RADIUS,
                bottomEnd = CARD_BIG_RADIUS,
            )
        }

        if (isWide) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(CARD_GAP),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
            ) {
                ChooseActionCard(
                    title = stringResource(R.string.home_choose_pick_title),
                    body = stringResource(R.string.home_choose_pick_body),
                    icon = Icons.Rounded.Casino,
                    badgeShape = MaterialShapes.Cookie7Sided.toShape(),
                    containerColor = scheme.tertiaryContainer,
                    contentColor = scheme.onTertiaryContainer,
                    badgeContainerColor = scheme.tertiary,
                    badgeContentColor = scheme.onTertiary,
                    shape = pickShape,
                    onClick = onPickClick,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                ChooseActionCard(
                    title = stringResource(R.string.home_choose_time_title),
                    body = stringResource(R.string.home_choose_time_body),
                    icon = Icons.Rounded.Timer,
                    badgeShape = MaterialShapes.Cookie4Sided.toShape(),
                    containerColor = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer,
                    badgeContainerColor = scheme.secondary,
                    badgeContentColor = scheme.onSecondary,
                    shape = timeShape,
                    onClick = onTimeClick,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(CARD_GAP),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ChooseActionCard(
                    title = stringResource(R.string.home_choose_pick_title),
                    body = stringResource(R.string.home_choose_pick_body),
                    icon = Icons.Rounded.Casino,
                    badgeShape = MaterialShapes.Cookie7Sided.toShape(),
                    containerColor = scheme.tertiaryContainer,
                    contentColor = scheme.onTertiaryContainer,
                    badgeContainerColor = scheme.tertiary,
                    badgeContentColor = scheme.onTertiary,
                    shape = pickShape,
                    onClick = onPickClick,
                    modifier = Modifier.fillMaxWidth(),
                )
                ChooseActionCard(
                    title = stringResource(R.string.home_choose_time_title),
                    body = stringResource(R.string.home_choose_time_body),
                    icon = Icons.Rounded.Timer,
                    badgeShape = MaterialShapes.Cookie4Sided.toShape(),
                    containerColor = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer,
                    badgeContainerColor = scheme.secondary,
                    badgeContentColor = scheme.onSecondary,
                    shape = timeShape,
                    onClick = onTimeClick,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ChooseActionCard(
    title: String,
    body: String,
    icon: ImageVector,
    badgeShape: Shape,
    containerColor: Color,
    contentColor: Color,
    badgeContainerColor: Color,
    badgeContentColor: Color,
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
            .expressiveSquish(interactionSource, 0.97f)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(badgeShape)
                    .background(badgeContainerColor),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = badgeContentColor,
                    modifier = Modifier.size(26.dp),
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor.copy(alpha = 0.84f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.65f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PickForMeOverlay(
    uiState: HomeUiState,
    enrichmentLookup: EnrichmentLookup,
    navBottomInset: Dp,
    onClose: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    onQuickAdd: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
) {
    BackHandler(enabled = isActive, onBack = onClose)

    val haptics = LocalHapticFeedback.current
    val reducedMotion = ExpressiveMotion.reducedMotion()
    var filter by rememberSaveable { mutableStateOf(PickFilter.ANYTHING) }
    var pickedKey by rememberSaveable { mutableStateOf<String?>(null) }
    var spinToken by remember { mutableIntStateOf(0) }

    val pool = remember(
        uiState.planningItems,
        uiState.suggestedAnimeItems,
        uiState.topSeasonalItems,
        uiState.airingCatalogItems,
        uiState.upcomingAnimeItems,
        uiState.topAnimeItems,
        uiState.popularAnimeItems,
        uiState.topMangaItems,
        uiState.popularMangaItems,
        uiState.extraRankingItems,
        filter,
    ) {
        buildPickerPool(uiState, filter)
    }

    val initialHadValidKey = remember {
        pickedKey != null && pool.distinctItems.any { mediaItemKey(it) == pickedKey }
    }
    var shouldAnimateDeal by remember { mutableStateOf(!initialHadValidKey) }

    val pickedItem = remember(pool, pickedKey) {
        pool.distinctItems.firstOrNull { mediaItemKey(it) == pickedKey }
    }

    LaunchedEffect(pool, spinToken) {
        val currentValid = pool.distinctItems.any { mediaItemKey(it) == pickedKey }
        if (!currentValid && pool.distinctItems.isNotEmpty()) {
            pickedKey = pickNextItem(pool, excludeKey = null)?.let(::mediaItemKey)
            shouldAnimateDeal = true
        }
    }

    val sideCards = remember(pool, pickedItem, spinToken) {
        if (pickedItem == null) {
            emptyList()
        } else {
            val activeKey = mediaItemKey(pickedItem)
            val others = pool.distinctItems.filter { mediaItemKey(it) != activeKey }
            if (others.isEmpty()) {
                emptyList()
            } else {
                val seed = activeKey.hashCode().toLong() + spinToken * 31L
                others.shuffled(Random(seed)).take(2)
            }
        }
    }

    val dealProgress = remember { Animatable(if (initialHadValidKey || reducedMotion) 1f else 0f) }
    val popScale = remember { Animatable(1f) }

    LaunchedEffect(pickedKey, spinToken, reducedMotion) {
        if (pickedKey == null) return@LaunchedEffect
        if (reducedMotion || !shouldAnimateDeal) {
            dealProgress.snapTo(1f)
            popScale.snapTo(1f)
            return@LaunchedEffect
        }
        shouldAnimateDeal = false
        dealProgress.snapTo(0f)
        popScale.snapTo(0.94f)
        var lastTick = -1
        dealProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520),
        ) {
            val tick = (value * 4f).toInt()
            if (tick in 1..3 && tick != lastTick) {
                lastTick = tick
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
        popScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }

    val pickedEnrichment = pickedItem?.let { enrichmentLookup[it.malId, it.mediaType] }
    val dark = isDarkPage
    val scheme = rememberArtworkScheme(accentHex = pickedEnrichment?.coverAccentHex, dark = dark)

    val spinAgain: () -> Unit = {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val next = pickNextItem(pool, excludeKey = pickedKey)
        shouldAnimateDeal = true
        pickedKey = next?.let(::mediaItemKey)
        spinToken += 1
    }

    val selectFilter: (PickFilter) -> Unit = { next ->
        if (next != filter) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            filter = next
            val nextPool = buildPickerPool(uiState, next)
            shouldAnimateDeal = true
            pickedKey = pickNextItem(nextPool, excludeKey = null)?.let(::mediaItemKey)
            spinToken += 1
        }
    }

    MaterialExpressiveTheme(
        colorScheme = scheme,
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
        motionScheme = MaterialTheme.motionScheme,
    ) {
        val topWash = scheme.primaryContainer.copy(alpha = if (dark) 0.50f else 0.78f)
        val bg = scheme.background

        Surface(
            color = bg,
            modifier = modifier
                .fillMaxSize()
                .semantics { isTraversalGroup = true }
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val gradient = Brush.verticalGradient(
                            0f to topWash,
                            0.48f to bg,
                            1f to bg,
                        )
                        onDrawBehind { drawRect(gradient) }
                    }
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = navBottomInset + AniArcSpacing.DockClearance),
            ) {
                HelperOverlayHeader(
                    title = stringResource(R.string.home_pick_title),
                    subtitle = null,
                    onClose = onClose,
                )

                val filterLabels = mapOf(
                    PickFilter.ANYTHING to stringResource(R.string.home_pick_filter_anything),
                    PickFilter.SERIES to stringResource(R.string.home_pick_filter_series),
                    PickFilter.MOVIES to stringResource(R.string.home_pick_filter_movies),
                    PickFilter.MANGA to stringResource(R.string.home_pick_filter_manga),
                )
                ConnectedChoiceGroup(
                    options = PickFilter.entries,
                    selected = filter,
                    label = { filterLabels[it].orEmpty() },
                    onSelect = selectFilter,
                    modifier = Modifier.padding(
                        horizontal = AniArcSpacing.ScreenHorizontal,
                        vertical = 8.dp,
                    ),
                )

                if (pickedItem == null) {
                    PickEmptyState(
                        isFiltered = filter != PickFilter.ANYTHING,
                        onResetFilter = { selectFilter(PickFilter.ANYTHING) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp, vertical = 64.dp),
                    )
                } else {
                    val entry = if (pickedItem.mediaType == MediaType.ANIME) {
                        uiState.entriesByAnimeId[pickedItem.malId]
                    } else {
                        uiState.entriesByMangaId[pickedItem.malId]
                    }
                    val pickedItemIdKey = mediaItemKey(pickedItem)
                    val isFromPlan = pickedItemIdKey in pool.planningKeys && entry?.status == ListStatus.PLANNING
                    val isSuggested = !isFromPlan && pickedItemIdKey in pool.suggestedKeys

                    Spacer(Modifier.height(14.dp))

                    FannedPosterDeck(
                        picked = pickedItem,
                        pickedEnrichment = pickedEnrichment,
                        sideCards = sideCards,
                        enrichmentLookup = enrichmentLookup,
                        titleLanguage = uiState.titleLanguage,
                        dealProgress = { dealProgress.value },
                        popScale = { popScale.value },
                        onOpenDetail = { onOpenDetail(pickedItem.malId, pickedItem.mediaType) },
                    )

                    Spacer(Modifier.height(20.dp))

                    PickResultDetails(
                        item = pickedItem,
                        titleLanguage = uiState.titleLanguage,
                        entry = entry,
                        isFromPlan = isFromPlan,
                        isSuggested = isSuggested,
                        onOpenDetail = { onOpenDetail(pickedItem.malId, pickedItem.mediaType) },
                        onSpinAgain = spinAgain,
                        onQuickAdd = { onQuickAdd(pickedItem) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AniArcSpacing.ScreenHorizontal + 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FannedPosterDeck(
    picked: MediaItem,
    pickedEnrichment: com.quantavil.aniarc.core.domain.model.AiringEnrichment?,
    sideCards: List<MediaItem>,
    enrichmentLookup: EnrichmentLookup,
    titleLanguage: TitleLanguage,
    dealProgress: () -> Float,
    popScale: () -> Float,
    onOpenDetail: () -> Unit,
) {
    val density = LocalDensity.current
    val slideOffsetPx = with(density) { 46.dp.toPx() }
    val spreadOffsetPx = with(density) { 64.dp.toPx() }
    val shape = AniArcShapeTokens.PosterCard

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(DECK_CONTAINER_HEIGHT),
    ) {
        sideCards.getOrNull(0)?.let { leftItem ->
            val leftEnrich = enrichmentLookup[leftItem.malId, leftItem.mediaType]
            PosterDeckCard(
                media = leftItem,
                imageUrl = leftEnrich?.hdCoverUrl ?: leftItem.posterUrl,
                coverAccentHex = leftEnrich?.coverAccentHex,
                contentDescription = null,
                shape = shape,
                modifier = Modifier
                    .width(DECK_CARD_WIDTH - 24.dp)
                    .aspectRatio(2f / 3f)
                    .graphicsLayer {
                        val t = dealProgress()
                        translationX = -spreadOffsetPx * t
                        translationY = 16f + (1f - t) * 28f
                        rotationZ = -11f * t
                        alpha = 0.25f + 0.62f * t
                        scaleX = 0.90f + 0.04f * t
                        scaleY = 0.90f + 0.04f * t
                    },
            )
        }

        sideCards.getOrNull(1)?.let { rightItem ->
            val rightEnrich = enrichmentLookup[rightItem.malId, rightItem.mediaType]
            PosterDeckCard(
                media = rightItem,
                imageUrl = rightEnrich?.hdCoverUrl ?: rightItem.posterUrl,
                coverAccentHex = rightEnrich?.coverAccentHex,
                contentDescription = null,
                shape = shape,
                modifier = Modifier
                    .width(DECK_CARD_WIDTH - 24.dp)
                    .aspectRatio(2f / 3f)
                    .graphicsLayer {
                        val t = dealProgress()
                        translationX = spreadOffsetPx * t
                        translationY = 16f + (1f - t) * 28f
                        rotationZ = 11f * t
                        alpha = 0.25f + 0.62f * t
                        scaleX = 0.90f + 0.04f * t
                        scaleY = 0.90f + 0.04f * t
                    },
            )
        }

        val cardInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .width(DECK_CARD_WIDTH)
                .aspectRatio(2f / 3f)
                .graphicsLayer {
                    val t = dealProgress()
                    val s = popScale()
                    translationY = (1f - t) * -slideOffsetPx
                    rotationZ = (1f - t) * -6f
                    scaleX = (0.86f + 0.14f * t) * s
                    scaleY = (0.86f + 0.14f * t) * s
                    alpha = 0.3f + 0.7f * t
                }
                .expressiveSquish(cardInteraction, 0.96f)
                .clip(shape)
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onOpenDetail,
                ),
        ) {
            PosterDeckCard(
                media = picked,
                imageUrl = pickedEnrichment?.hdCoverUrl ?: picked.posterUrl,
                coverAccentHex = pickedEnrichment?.coverAccentHex,
                contentDescription = picked.displayTitle(titleLanguage),
                shape = shape,
                elevated = true,
                modifier = Modifier.fillMaxSize(),
            )
            picked.meanScore?.takeIf { it > 0f }?.let { score ->
                ScoreBadge(
                    score = score,
                    compact = true,
                    onScrim = true,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                )
            }
        }
    }
}

@Composable
private fun PosterDeckCard(
    media: MediaItem,
    imageUrl: String?,
    coverAccentHex: Int?,
    contentDescription: String?,
    shape: Shape,
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
) {
    Surface(
        shape = shape,
        shadowElevation = if (elevated) 16.dp else 4.dp,
        border = BorderStroke(
            width = if (elevated) 1.5.dp else 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (elevated) 0.45f else 0.25f),
        ),
        modifier = modifier,
    ) {
        MediaArtwork(
            malId = media.malId,
            imageUrl = imageUrl,
            coverAccentHex = coverAccentHex,
            contentDescription = contentDescription,
            crossfadeMs = 180,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun PickResultDetails(
    item: MediaItem,
    titleLanguage: TitleLanguage,
    entry: UserEntry?,
    isFromPlan: Boolean,
    isSuggested: Boolean,
    onOpenDetail: () -> Unit,
    onSpinAgain: () -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val metaLine = remember(item.format, item.releaseYear, item.meanScore) {
        buildList {
            item.format.takeIf { it.isNotBlank() }?.let { add(formatMediaFormatLabel(it)) }
            item.releaseYear?.takeIf { it > 0 }?.let { add(it.toString()) }
            item.meanScore?.takeIf { it > 0f }?.let { add("★ ${formatScore(it)}") }
        }.joinToString("  ·  ")
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier,
    ) {
        if (isFromPlan || isSuggested) {
            Surface(
                shape = AniArcShapeTokens.Pill,
                color = scheme.primaryContainer,
                contentColor = scheme.onPrimaryContainer,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Icon(
                        imageVector = if (isFromPlan) Icons.Rounded.Bookmark else Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(
                            if (isFromPlan) R.string.home_pick_from_plan else R.string.home_pick_suggested_tag,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Text(
            text = item.displayTitle(titleLanguage),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = scheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        if (metaLine.isNotEmpty()) {
            Text(
                text = metaLine,
                style = MaterialTheme.typography.labelLarge.tabular(),
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        item.synopsis?.trim()?.takeIf { it.isNotEmpty() }?.let { synopsis ->
            Text(
                text = synopsis,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }

        Spacer(Modifier.height(6.dp))

        Button(
            onClick = onOpenDetail,
            shape = AniArcShapeTokens.Pill,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
        ) {
            Text(
                text = stringResource(R.string.home_pick_open_details),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            FilledTonalButton(
                onClick = onSpinAgain,
                shape = AniArcShapeTokens.Pill,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Casino,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.home_pick_spin_again),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (entry != null) {
                Surface(
                    shape = AniArcShapeTokens.Pill,
                    color = scheme.surfaceContainerHigh,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                        StatusBadge(
                            status = entry.status,
                            mediaType = item.mediaType,
                            compact = false,
                            onScrim = false,
                        )
                    }
                }
            } else {
                FilledTonalButton(
                    onClick = onQuickAdd,
                    shape = AniArcShapeTokens.Pill,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.home_pick_add_plan),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PickEmptyState(
    isFiltered: Boolean,
    onResetFilter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        Surface(
            shape = CircleShape,
            color = scheme.surfaceContainerHigh,
            modifier = Modifier.size(64.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.FilterAltOff,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
        Text(
            text = stringResource(R.string.home_pick_empty_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.home_pick_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (isFiltered) {
            FilledTonalButton(
                onClick = onResetFilter,
                shape = AniArcShapeTokens.Pill,
                modifier = Modifier.padding(top = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.home_pick_show_anything),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TimeToSpareOverlay(
    uiState: HomeUiState,
    enrichmentLookup: EnrichmentLookup,
    navBottomInset: Dp,
    onClose: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
) {
    BackHandler(enabled = isActive, onBack = onClose)

    val haptics = LocalHapticFeedback.current
    var selectedMinutes by rememberSaveable { mutableIntStateOf(DEFAULT_TIME_BUDGET_MIN) }

    val matches = remember(
        uiState.currentAnimeItems,
        uiState.planningItems,
        uiState.suggestedAnimeItems,
        uiState.topSeasonalItems,
        uiState.airingCatalogItems,
        uiState.popularAnimeItems,
        uiState.topAnimeItems,
        uiState.upcomingAnimeItems,
        uiState.extraRankingItems,
        selectedMinutes,
    ) {
        buildTimeMatches(uiState, selectedMinutes)
    }

    val sliderState = remember {
        SliderState(
            selectedMinutes.toFloat(),
            TIME_SLIDER_STEPS,
            TIME_SLIDER_MIN..TIME_SLIDER_MAX,
        )
    }
    LaunchedEffect(selectedMinutes) {
        val target = selectedMinutes.toFloat()
        if (abs(sliderState.value - target) >= 0.5f) {
            sliderState.value = target
        }
    }

    val leadAccentHex = matches.leadMedia?.let { enrichmentLookup[it.malId, it.mediaType]?.coverAccentHex }
    val dark = isDarkPage
    val scheme = rememberArtworkScheme(accentHex = leadAccentHex, dark = dark)
    val sliderCd = stringResource(R.string.home_cd_minutes_slider)

    MaterialExpressiveTheme(
        colorScheme = scheme,
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
        motionScheme = MaterialTheme.motionScheme,
    ) {
        val topWash = scheme.secondaryContainer.copy(alpha = if (dark) 0.52f else 0.78f)
        val bg = scheme.background

        Surface(
            color = bg,
            modifier = modifier
                .fillMaxSize()
                .semantics { isTraversalGroup = true }
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = navBottomInset + AniArcSpacing.DockClearance),
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val gradient = Brush.verticalGradient(
                            0f to topWash,
                            0.38f to bg,
                            1f to bg,
                        )
                        onDrawBehind { drawRect(gradient) }
                    }
                    .statusBarsPadding(),
            ) {
                item(key = "time_header") {
                    HelperOverlayHeader(
                        title = stringResource(R.string.home_time_title),
                        subtitle = stringResource(R.string.home_time_subtitle),
                        onClose = onClose,
                    )
                }

                item(key = "time_controls") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 12.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Surface(
                                shape = AniArcShapeTokens.Pill,
                                color = scheme.secondaryContainer,
                                contentColor = scheme.onSecondaryContainer,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Timer,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Text(
                                        text = formatTimeBudgetLabel(selectedMinutes),
                                        style = MaterialTheme.typography.headlineSmall.tabular(),
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        Slider(
                            state = sliderState,
                            onValueChange = { raw ->
                                sliderState.value = raw
                                val snapped = ((raw / TIME_SLIDER_STEP_MIN).roundToInt() * TIME_SLIDER_STEP_MIN)
                                    .coerceIn(TIME_SLIDER_MIN.toInt(), TIME_SLIDER_MAX.toInt())
                                if (snapped != selectedMinutes) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedMinutes = snapped
                                }
                            },
                            thumb = {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(scheme.secondary)
                                        .border(
                                            width = 3.dp,
                                            color = scheme.background,
                                            shape = CircleShape,
                                        ),
                                )
                            },
                            track = { state ->
                                val fraction = (
                                    (state.value - TIME_SLIDER_MIN) /
                                        (TIME_SLIDER_MAX - TIME_SLIDER_MIN)
                                    ).coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(AniArcShapeTokens.Pill)
                                        .background(scheme.surfaceContainerHighest),
                                ) {
                                    if (fraction > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(fraction)
                                                .clip(AniArcShapeTokens.Pill)
                                                .background(scheme.secondary),
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AniArcSpacing.ScreenHorizontal)
                                .semantics { contentDescription = sliderCd },
                        )

                        ExpressiveChoicePills(
                            options = TIME_PRESETS_MIN,
                            selected = selectedMinutes,
                            label = { minutes -> formatPresetPillLabel(minutes) },
                            onSelect = { minutes ->
                                if (minutes != selectedMinutes) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedMinutes = minutes
                                }
                            },
                            keyFor = { it },
                            contentPadding = PaddingValues(horizontal = AniArcSpacing.ScreenHorizontal),
                            accentFor = { if (it == selectedMinutes) scheme.secondary else null },
                            accentContentFor = { if (it == selectedMinutes) scheme.onSecondary else null },
                        )
                    }
                }

                if (matches.isEmpty) {
                    item(key = "time_empty") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 28.dp, vertical = 56.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = scheme.surfaceContainerHigh,
                                modifier = Modifier.size(64.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = scheme.onSurfaceVariant,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                            Text(
                                text = stringResource(
                                    R.string.home_time_empty_title,
                                    formatTimeBudgetLabel(selectedMinutes),
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = stringResource(R.string.home_time_empty_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                if (matches.continueItems.isNotEmpty()) {
                    item(key = "time_section_continue_header") {
                        SectionHeader(
                            title = stringResource(R.string.home_time_section_continue),
                            modifier = Modifier.padding(top = 12.dp, bottom = 10.dp),
                        )
                    }
                    items(
                        items = matches.continueItems,
                        key = { "time_continue_${it.media.malId}" },
                        contentType = { "time_continue_card" },
                    ) { libItem ->
                        TimeToSpareContinueCard(
                            item = libItem,
                            selectedMinutes = selectedMinutes,
                            titleLanguage = uiState.titleLanguage,
                            onClick = { onOpenDetail(libItem.media.malId, libItem.media.mediaType) },
                            modifier = Modifier.padding(
                                horizontal = AniArcSpacing.ScreenHorizontal,
                                vertical = 5.dp,
                            ),
                        )
                    }
                }

                if (matches.planningAnime.isNotEmpty()) {
                    item(key = "time_section_planning") {
                        TimePosterRail(
                            keyPrefix = "time_plan",
                            title = stringResource(R.string.home_time_section_planning),
                            items = matches.planningAnime.map { it.media },
                            selectedMinutes = selectedMinutes,
                            titleLanguage = uiState.titleLanguage,
                            enrichmentLookup = enrichmentLookup,
                            onOpenDetail = onOpenDetail,
                            modifier = Modifier.padding(top = 24.dp),
                        )
                    }
                }

                if (matches.movies.isNotEmpty()) {
                    item(key = "time_section_movies") {
                        TimePosterRail(
                            keyPrefix = "time_movie",
                            title = stringResource(R.string.home_time_section_movies),
                            items = matches.movies,
                            selectedMinutes = selectedMinutes,
                            titleLanguage = uiState.titleLanguage,
                            enrichmentLookup = enrichmentLookup,
                            onOpenDetail = onOpenDetail,
                            modifier = Modifier.padding(top = 24.dp),
                        )
                    }
                }

                if (matches.seriesAndShorts.isNotEmpty()) {
                    item(key = "time_section_series") {
                        TimePosterRail(
                            keyPrefix = "time_series",
                            title = stringResource(R.string.home_time_section_series),
                            items = matches.seriesAndShorts,
                            selectedMinutes = selectedMinutes,
                            titleLanguage = uiState.titleLanguage,
                            enrichmentLookup = enrichmentLookup,
                            onOpenDetail = onOpenDetail,
                            modifier = Modifier.padding(top = 24.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimeToSpareContinueCard(
    item: LibraryItem,
    selectedMinutes: Int,
    titleLanguage: TitleLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val epDuration = estimateDurationMin(item.media)
    val durationLabel = formatDurationBadge(epDuration, isEstimatedDuration(item.media))
    val epsFit = selectedMinutes / epDuration.coerceAtLeast(1)
    val totalUnits = item.media.totalUnits
    val progressFraction = if (totalUnits != null && totalUnits > 0) {
        (item.entry.progress.toFloat() / totalUnits.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val statusTone = statusColor(item.entry.status)
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .expressiveSquish(interactionSource, 0.98f)
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
        ) {
            MediaArtwork(
                malId = item.media.malId,
                imageUrl = item.enrichment?.hdCoverUrl ?: item.media.posterUrl,
                coverAccentHex = item.enrichment?.coverAccentHex,
                contentDescription = item.media.displayTitle(titleLanguage),
                modifier = Modifier
                    .width(60.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(13.dp)),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = item.media.displayTitle(titleLanguage),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatProgressText(item.entry.progress, totalUnits, item.media.mediaType),
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "·  $durationLabel",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    if (epsFit >= 2) {
                        Surface(
                            shape = AniArcShapeTokens.Pill,
                            color = scheme.secondaryContainer,
                            contentColor = scheme.onSecondaryContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.home_time_fits_eps, epsFit),
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                LinearProgressIndicator(
                    progress = { progressFraction },
                    color = statusTone,
                    trackColor = statusTone.copy(alpha = 0.18f),
                    strokeCap = StrokeCap.Butt,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                )
            }
        }
    }
}

@Composable
private fun TimePosterRail(
    keyPrefix: String,
    title: String,
    items: List<MediaItem>,
    selectedMinutes: Int,
    titleLanguage: TitleLanguage,
    enrichmentLookup: EnrichmentLookup,
    onOpenDetail: (Int, MediaType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        SectionHeader(title = title)
        LazyRow(
            contentPadding = PaddingValues(horizontal = AniArcSpacing.ScreenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(
                items = items,
                key = { "${keyPrefix}_${it.malId}" },
                contentType = { "time_poster_card" },
            ) { media ->
                val enrichment = enrichmentLookup[media.malId, media.mediaType]
                val durationMin = estimateDurationMin(media)
                val durationLabel = formatDurationBadge(durationMin, isEstimatedDuration(media))
                val epsFit = selectedMinutes / durationMin.coerceAtLeast(1)
                val isMovie = media.format.equals(MOVIE_FORMAT, ignoreCase = true)
                val interactionSource = remember { MutableInteractionSource() }

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .width(TIME_POSTER_CARD_WIDTH)
                        .expressiveSquish(interactionSource, 0.96f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Button,
                            onClick = { onOpenDetail(media.malId, media.mediaType) },
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(2f / 3f)
                            .clip(AniArcShapeTokens.PosterCard),
                    ) {
                        MediaArtwork(
                            malId = media.malId,
                            imageUrl = enrichment?.hdCoverUrl ?: media.posterUrl,
                            coverAccentHex = enrichment?.coverAccentHex,
                            contentDescription = media.displayTitle(titleLanguage),
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .clip(AniArcShapeTokens.Pill)
                                .background(HeroScrimEnd.copy(alpha = 0.78f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = durationLabel,
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                fontWeight = FontWeight.Bold,
                                color = OnScrimColor,
                                maxLines = 1,
                            )
                        }
                        if (!isMovie && epsFit >= 2) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                                    .clip(AniArcShapeTokens.Pill)
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.home_time_fits_eps, epsFit),
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    Text(
                        text = media.displayTitle(titleLanguage),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        minLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HelperOverlayHeader(
    title: String,
    subtitle: String?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = AniArcSpacing.ScreenHorizontal,
                end = AniArcSpacing.ScreenHorizontal,
                top = 12.dp,
                bottom = 8.dp,
            ),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = scheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        FilledTonalIconButton(
            onClick = onClose,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = scheme.surfaceContainerHighest.copy(alpha = 0.85f),
                contentColor = scheme.onSurface,
            ),
            modifier = Modifier.size(44.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.home_cd_close_helper),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
