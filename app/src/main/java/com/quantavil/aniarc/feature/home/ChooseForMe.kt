package com.quantavil.aniarc.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterAltOff
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ArtworkTheme
import com.quantavil.aniarc.core.designsystem.components.ConnectedChoiceGroup
import com.quantavil.aniarc.core.designsystem.components.ExpressiveEmptyState
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.SectionHeader
import com.quantavil.aniarc.core.designsystem.components.expressiveSquish
import com.quantavil.aniarc.core.designsystem.components.formatProgressText
import com.quantavil.aniarc.core.designsystem.components.formatStatusLabel
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.OpenDetailCallback
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

private val CARD_BIG_RADIUS = 36.dp
private val CARD_SMALL_RADIUS = 10.dp
private val CARD_GAP = 4.dp
private val DECK_CARD_SHAPE = RoundedCornerShape(32.dp)
private val TIME_POSTER_SHAPE = RoundedCornerShape(28.dp)
private val BEGUN_CARD_SHAPE = RoundedCornerShape(32.dp)
private const val WIDE_BREAKPOINT_DP = 600
private const val EXPANDED_BREAKPOINT_DP = 840
private const val MAX_TIME_SECTION_ITEMS = 16
private const val MOVIE_FORMAT = "MOVIE"

/** Cards visible in the dealing pile at once. */
private const val PILE = 3

/** Cards dealt aside before landing on the winner. */
private const val DEALS = 10

/** Distinct candidate posters pre-warmed for the dealing run. */
private const val FACES = 7
private const val LOAD_LIMIT_MS = 2_500L

internal enum class PickFilter {
    ANYTHING,
    SERIES,
    MOVIES,
    MANGA,
}

private enum class TimeFilter {
    ANYTHING,
    SERIES,
    MOVIES,
}

/** A card in the pile. [id] separates repeated titles and picks which side each card leans. */
@Immutable
private data class DeckCard(val id: Int, val item: MediaItem)

@Immutable
private data class PickerPool(val distinctItems: ImmutableList<MediaItem>, val weightedItems: ImmutableList<MediaItem>)

@Immutable
private data class TimeMatches(
    val filter: TimeFilter,
    val time: Int,
    val continueItems: ImmutableList<LibraryItem>,
    val planningAnime: ImmutableList<LibraryItem>,
    val movies: ImmutableList<MediaItem>,
    val seriesAndShorts: ImmutableList<MediaItem>,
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

internal fun mediaItemKey(media: MediaItem): String = "${media.mediaType.name}_${media.mediaKey}"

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

private fun matchesPickFilter(media: MediaItem, filter: PickFilter): Boolean = when (filter) {
    PickFilter.ANYTHING -> true
    PickFilter.SERIES -> media.mediaType == MediaType.ANIME && !media.format.equals(MOVIE_FORMAT, ignoreCase = true)
    PickFilter.MOVIES -> media.mediaType == MediaType.ANIME && media.format.equals(MOVIE_FORMAT, ignoreCase = true)
    PickFilter.MANGA -> media.mediaType == MediaType.MANGA
}

private fun matchesTimeFilter(media: MediaItem, filter: TimeFilter): Boolean {
    if (media.mediaType != MediaType.ANIME) return false
    val isMovie = media.format.equals(MOVIE_FORMAT, ignoreCase = true)
    return when (filter) {
        TimeFilter.ANYTHING -> true
        TimeFilter.SERIES -> !isMovie
        TimeFilter.MOVIES -> isMovie
    }
}

private fun collectNonPlanningKeys(uiState: HomeUiState): Set<String> = buildSet {
    uiState.entriesByAnimeKey.forEach { (key, entry) ->
        if (entry.status != ListStatus.PLANNING) add("${MediaType.ANIME.name}_$key")
    }
    uiState.entriesByMangaKey.forEach { (key, entry) ->
        if (entry.status != ListStatus.PLANNING) add("${MediaType.MANGA.name}_$key")
    }
}

private fun buildPickerPool(uiState: HomeUiState, filter: PickFilter): PickerPool {
    val planningKeys = HashSet<String>(uiState.planningItems.size)
    val suggestedKeys = HashSet<String>(uiState.suggestedAnimeItems.size)
    val trackedNonPlanningKeys = collectNonPlanningKeys(uiState)
    val distinctByKey = LinkedHashMap<String, MediaItem>()

    fun addSource(items: Iterable<MediaItem>, targetKeys: MutableSet<String>? = null, excludeTracked: Boolean = false) {
        for (media in items) {
            val key = mediaItemKey(media)
            if (excludeTracked && key in trackedNonPlanningKeys) continue
            targetKeys?.add(key)
            if (matchesPickFilter(media, filter)) {
                distinctByKey.putIfAbsent(key, media)
            }
        }
    }

    addSource(uiState.planningItems.map { it.media }, planningKeys)
    addSource(uiState.suggestedAnimeItems, suggestedKeys, excludeTracked = true)
    addSource(uiState.topSeasonalItems, excludeTracked = true)
    addSource(uiState.airingCatalogItems, excludeTracked = true)
    addSource(uiState.upcomingAnimeItems, excludeTracked = true)
    addSource(uiState.topAnimeItems, excludeTracked = true)
    addSource(uiState.popularAnimeItems, excludeTracked = true)
    addSource(uiState.topMangaItems, excludeTracked = true)
    addSource(uiState.popularMangaItems, excludeTracked = true)
    uiState.extraRankingItems.values.forEach { addSource(it, excludeTracked = true) }

    val distinct = distinctByKey.values.toImmutableList()
    val weighted = buildList(distinct.size + planningKeys.size + suggestedKeys.size) {
        distinct.forEach { media ->
            val key = mediaItemKey(media)
            add(media)
            if (key in planningKeys || key in suggestedKeys) {
                add(media)
            }
        }
    }.toImmutableList()
    return PickerPool(
        distinctItems = distinct,
        weightedItems = weighted,
    )
}

private fun buildTimeMatches(uiState: HomeUiState, selectedMinutes: Int, filter: TimeFilter): TimeMatches {
    val shownKeys = HashSet<String>()

    val continueItems = uiState.currentAnimeItems
        .filter {
            matchesTimeFilter(it.media, filter) &&
                estimateDurationMin(it.media) <= selectedMinutes
        }
        .onEach { shownKeys.add(mediaItemKey(it.media)) }
        .take(MAX_TIME_SECTION_ITEMS)

    val planningAnime = uiState.planningItems
        .filter {
            matchesTimeFilter(it.media, filter) &&
                estimateDurationMin(it.media) <= selectedMinutes &&
                shownKeys.add(mediaItemKey(it.media))
        }
        .take(MAX_TIME_SECTION_ITEMS)

    val catalogAnime = LinkedHashMap<String, MediaItem>()
    fun addCatalog(items: Iterable<MediaItem>) {
        for (media in items) {
            val key = mediaItemKey(media)
            if (matchesTimeFilter(media, filter) && key !in shownKeys) {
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
        filter = filter,
        time = selectedMinutes,
        continueItems = continueItems.toImmutableList(),
        planningAnime = planningAnime.toImmutableList(),
        movies = movies.toImmutableList(),
        seriesAndShorts = seriesAndShorts.toImmutableList(),
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ChooseForMeCards(onPickClick: () -> Unit, onTimeClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AniArcSpacing.ScreenHorizontal),
    ) {
        val wide = maxWidth.value >= WIDE_BREAKPOINT_DP
        val pick: @Composable (Modifier, Shape) -> Unit = { space, shape ->
            HelpCard(
                icon = Icons.Rounded.Casino,
                badge = MaterialShapes.Cookie7Sided.toShape(),
                title = stringResource(R.string.home_choose_pick_title),
                body = stringResource(R.string.home_choose_pick_body),
                shape = shape,
                container = colors.tertiaryContainer,
                accent = colors.tertiary,
                onClick = onPickClick,
                modifier = space,
            )
        }
        val time: @Composable (Modifier, Shape) -> Unit = { space, shape ->
            HelpCard(
                icon = Icons.Rounded.Timer,
                badge = MaterialShapes.Cookie4Sided.toShape(),
                title = stringResource(R.string.home_choose_time_title),
                body = stringResource(R.string.home_choose_time_body),
                shape = shape,
                container = colors.secondaryContainer,
                accent = colors.secondary,
                onClick = onTimeClick,
                modifier = space,
            )
        }

        if (wide) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(CARD_GAP),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
            ) {
                pick(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    RoundedCornerShape(
                        topStart = CARD_BIG_RADIUS,
                        bottomStart = CARD_BIG_RADIUS,
                        topEnd = CARD_SMALL_RADIUS,
                        bottomEnd = CARD_SMALL_RADIUS,
                    ),
                )
                time(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    RoundedCornerShape(
                        topStart = CARD_SMALL_RADIUS,
                        bottomStart = CARD_SMALL_RADIUS,
                        topEnd = CARD_BIG_RADIUS,
                        bottomEnd = CARD_BIG_RADIUS,
                    ),
                )
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(CARD_GAP),
                modifier = Modifier.fillMaxWidth(),
            ) {
                pick(
                    Modifier.fillMaxWidth(),
                    RoundedCornerShape(
                        topStart = CARD_BIG_RADIUS,
                        topEnd = CARD_BIG_RADIUS,
                        bottomStart = CARD_SMALL_RADIUS,
                        bottomEnd = CARD_SMALL_RADIUS,
                    ),
                )
                time(
                    Modifier.fillMaxWidth(),
                    RoundedCornerShape(
                        topStart = CARD_SMALL_RADIUS,
                        topEnd = CARD_SMALL_RADIUS,
                        bottomStart = CARD_BIG_RADIUS,
                        bottomEnd = CARD_BIG_RADIUS,
                    ),
                )
            }
        }
    }
}

@Composable
private fun HelpCard(
    icon: ImageVector,
    badge: Shape,
    title: String,
    body: String,
    shape: Shape,
    container: Color,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = shape,
        color = container,
        contentColor = contentColorFor(container),
        modifier = modifier
            .fillMaxWidth()
            .expressiveSquish(interaction, 0.97f),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = badge,
                color = accent,
                contentColor = contentColorFor(accent),
                modifier = Modifier.size(60.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 16.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CloseButton(onClose: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalIconButton(
        onClick = onClose,
        shapes = IconButtonDefaults.shapes(),
        modifier = modifier.size(48.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.home_cd_close_helper),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PickForMeOverlay(
    uiState: HomeUiState,
    enrichmentLookup: EnrichmentLookup,
    navBottomInset: Dp,
    onClose: () -> Unit,
    onOpenDetail: OpenDetailCallback,
    onQuickAdd: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
) {
    BackHandler(enabled = isActive, onBack = onClose)

    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val still = ExpressiveMotion.reducedMotion()
    var kind by rememberSaveable { mutableStateOf(PickFilter.ANYTHING) }
    var round by rememberSaveable { mutableIntStateOf(0) }
    // Held by key so rotation never swaps the title that was just picked.
    var pickedKey by rememberSaveable { mutableStateOf<String?>(null) }
    // Keeps the last pick's accent while the next card is being dealt.
    var moodAccentHex by rememberSaveable { mutableStateOf<Int?>(null) }
    val seen = remember { mutableSetOf<String>() }
    var nextCardId by remember { mutableIntStateOf(0) }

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
        kind,
    ) {
        buildPickerPool(uiState, kind)
    }

    val latestPool by rememberUpdatedState(pool)
    val latestLookup by rememberUpdatedState(enrichmentLookup)
    var pile by remember { mutableStateOf<List<DeckCard>>(emptyList()) }
    var picked by remember { mutableStateOf<MediaItem?>(null) }
    val deal = remember { Animatable(0f) }
    val pop = remember { Animatable(1f) }
    val poolEmpty = pool.distinctItems.isEmpty()

    LaunchedEffect(round, kind, poolEmpty) {
        val currentPool = latestPool
        if (currentPool.distinctItems.isEmpty()) {
            picked = null
            pile = emptyList()
            return@LaunchedEffect
        }
        val before = pickedKey?.let { savedKey ->
            currentPool.distinctItems.firstOrNull { mediaItemKey(it) == savedKey }
        }
        picked = null
        deal.snapTo(0f)
        val fresh = currentPool.weightedItems
            .filter { mediaItemKey(it) !in seen }
            .ifEmpty {
                seen.clear()
                currentPool.weightedItems
            }
        val choice = before ?: fresh.random()
        val choiceKey = mediaItemKey(choice)
        val others = currentPool.distinctItems
            .filter { mediaItemKey(it) != choiceKey }
            .shuffled()
            .take(FACES)

        fun under(count: Int) = List(count) { others.getOrNull(it) }.filterNotNull()

        if (still || before != null) {
            pile = (listOf(choice) + under(2)).map { DeckCard(++nextCardId, it) }
        } else {
            val loader = SingletonImageLoader.get(context)
            val ready = coroutineScope {
                (others + choice).map { item ->
                    async {
                        val url = latestLookup[item.mediaKey, item.mediaType]?.hdCoverUrl ?: item.posterUrl
                        if (url.isNullOrBlank()) {
                            null
                        } else {
                            val request = ImageRequest.Builder(context).data(url).build()
                            item.takeIf {
                                withTimeoutOrNull(LOAD_LIMIT_MS) { loader.execute(request) } is SuccessResult
                            }
                        }
                    }
                }.awaitAll().filterNotNull().filter { mediaItemKey(it) != choiceKey }
            }
            val run = if (ready.size < 2) emptyList() else List(DEALS) { ready[it % ready.size] }
            val tail = if (ready.size < 2) under(2) else List(2) { ready[(DEALS + it) % ready.size] }
            val order = run + choice + tail
            val cards = order.map { DeckCard(++nextCardId, it) }
            pile = cards.take(PILE)
            // Quick at first, then slower and slower as the deck settles on the pick.
            repeat(run.size) { step ->
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                deal.animateTo(1f, tween(110 + step * step * 5, easing = FastOutSlowInEasing))
                pile = cards.drop(step + 1).take(PILE)
                deal.snapTo(0f)
            }
        }
        picked = choice
        pickedKey = choiceKey
        latestLookup[choice.mediaKey, choice.mediaType]?.coverAccentHex?.let { moodAccentHex = it }
        seen += choiceKey
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        if (!still && before == null) {
            pop.snapTo(0.9f)
            pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 380f))
        }
    }

    fun again() {
        pickedKey = null
        round++
    }

    val selectKind: (PickFilter) -> Unit = { next ->
        if (next != kind) {
            pickedKey = null
            kind = next
        }
    }

    ArtworkTheme(moodAccentHex) {
        val top = MaterialTheme.colorScheme.primaryContainer
        val foot = MaterialTheme.colorScheme.background
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .semantics { isTraversalGroup = true }
                .drawWithCache {
                    val brush = Brush.verticalGradient(0f to lerp(foot, top, 0.7f), 0.75f to foot)
                    onDrawBehind {
                        drawRect(foot)
                        drawRect(brush)
                    }
                }
                .pointerInput(Unit) { detectTapGestures { } }
                .statusBarsPadding()
                .padding(bottom = navBottomInset + AniArcSpacing.DockClearance),
        ) {
            val wide = maxWidth.value >= WIDE_BREAKPOINT_DP
            val pickedEntry = picked?.let { item ->
                if (item.mediaType == MediaType.ANIME) {
                    uiState.entriesByAnimeKey[item.mediaKey]
                } else {
                    uiState.entriesByMangaKey[item.mediaKey]
                }
            }
            Column(Modifier.fillMaxSize()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_pick_title),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() },
                    )
                    CloseButton(onClose)
                }

                val choose: @Composable (Modifier) -> Unit = { choiceModifier ->
                    KindChoice(
                        kind = kind,
                        onSelect = selectKind,
                        modifier = choiceModifier,
                    )
                }

                if (poolEmpty) {
                    choose(
                        Modifier
                            .padding(horizontal = 16.dp)
                            .widthIn(max = 480.dp),
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        PickEmptyState(
                            isFiltered = kind != PickFilter.ANYTHING,
                            onResetFilter = { selectKind(PickFilter.ANYTHING) },
                            modifier = Modifier.padding(32.dp),
                        )
                    }
                } else if (wide) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                    ) {
                        FannedPosterDeck(
                            pile = pile,
                            settled = picked != null,
                            enrichmentLookup = enrichmentLookup,
                            titleLanguage = uiState.titleLanguage,
                            dealt = { deal.value },
                            pop = { pop.value },
                            onOpenDetail = {
                                picked?.let { onOpenDetail(it.malId, it.mediaType, it.mediaKey, it.anilistId) }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(24.dp),
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                                .padding(start = 12.dp, end = 12.dp, bottom = 16.dp)
                                .widthIn(max = 460.dp),
                        ) {
                            choose(Modifier.padding(bottom = 28.dp))
                            PickWords(
                                picked = picked,
                                titleLanguage = uiState.titleLanguage,
                                centered = false,
                            )
                            PickButtons(
                                picked = picked,
                                entry = pickedEntry,
                                onOpenDetail = { item ->
                                    onOpenDetail(item.malId, item.mediaType, item.mediaKey, item.anilistId)
                                },
                                onAgain = ::again,
                                onQuickAdd = onQuickAdd,
                                modifier = Modifier.padding(top = 24.dp),
                            )
                        }
                    }
                } else {
                    choose(Modifier.padding(horizontal = 16.dp))
                    FannedPosterDeck(
                        pile = pile,
                        settled = picked != null,
                        enrichmentLookup = enrichmentLookup,
                        titleLanguage = uiState.titleLanguage,
                        dealt = { deal.value },
                        pop = { pop.value },
                        onOpenDetail = {
                            picked?.let { onOpenDetail(it.malId, it.mediaType, it.mediaKey, it.anilistId) }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 36.dp, vertical = 18.dp),
                    )
                    PickWords(
                        picked = picked,
                        titleLanguage = uiState.titleLanguage,
                        centered = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                    )
                    PickButtons(
                        picked = picked,
                        entry = pickedEntry,
                        onOpenDetail = { item ->
                            onOpenDetail(item.malId, item.mediaType, item.mediaKey, item.anilistId)
                        },
                        onAgain = ::again,
                        onQuickAdd = onQuickAdd,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun KindChoice(kind: PickFilter, onSelect: (PickFilter) -> Unit, modifier: Modifier = Modifier) {
    val labelAnything = stringResource(R.string.home_pick_filter_anything)
    val labelSeries = stringResource(R.string.home_pick_filter_series)
    val labelMovies = stringResource(R.string.home_pick_filter_movies)
    val labelManga = stringResource(R.string.home_pick_filter_manga)
    ConnectedChoiceGroup(
        options = PickFilter.entries,
        selected = kind,
        label = { option ->
            when (option) {
                PickFilter.ANYTHING -> labelAnything
                PickFilter.SERIES -> labelSeries
                PickFilter.MOVIES -> labelMovies
                PickFilter.MANGA -> labelManga
            }
        },
        onSelect = onSelect,
        colors = ToggleButtonDefaults.colors(
            containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = modifier,
    )
}

/**
 * Dealing pile sized to fit its available space. [dealt] runs from 0 to 1 as the top card
 * is thrown off to one side and the cards beneath advance up the stack.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FannedPosterDeck(
    pile: List<DeckCard>,
    settled: Boolean,
    enrichmentLookup: EnrichmentLookup,
    titleLanguage: TitleLanguage,
    dealt: () -> Float,
    pop: () -> Float,
    onOpenDetail: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fan by animateFloatAsState(
        targetValue = if (settled) 1f else 0f,
        animationSpec = ExpressiveMotion.spatialSpec(),
        label = "Fan",
    )
    val interaction = remember { MutableInteractionSource() }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val width = minOf(maxWidth * 0.82f, maxHeight * 0.68f, 360.dp)
        val cardSize = Modifier.size(width, width / 0.68f)
        if (pile.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = cardSize
                    .clip(DECK_CARD_SHAPE)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                LoadingIndicator(Modifier.size(64.dp))
            }
        }
        pile.asReversed().forEach { entry ->
            key(entry.id) {
                val place = pile.indexOf(entry)
                val side = if (entry.id % 2 == 0) 1f else -1f
                val enrichment = enrichmentLookup[entry.item.mediaKey, entry.item.mediaType]
                val isTopSettled = place == 0 && settled
                Box(
                    modifier = cardSize
                        .graphicsLayer {
                            val out = dealt()
                            if (place == 0) {
                                translationX = side * out * size.width * 1.3f
                                rotationZ = side * out * 16f
                                alpha = 1f - out * out * out
                                scaleX = pop()
                                scaleY = pop()
                            } else {
                                // Moves one slot forward as the top card leaves.
                                val depth = place - out
                                val scale = 1f - 0.05f * depth
                                scaleX = scale
                                scaleY = scale
                                rotationZ = side * depth.coerceAtMost(1f) * (4f + 4f * fan)
                                alpha = (PILE - depth).coerceIn(0f, 1f)
                            }
                        }
                        .then(if (isTopSettled) Modifier.expressiveSquish(interaction, 0.96f) else Modifier)
                        .clip(DECK_CARD_SHAPE)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .then(
                            if (isTopSettled) {
                                Modifier.clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = onOpenDetail,
                                )
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    MediaArtwork(
                        malId = entry.item.malId,
                        imageUrl = enrichment?.hdCoverUrl ?: entry.item.posterUrl,
                        coverAccentHex = enrichment?.coverAccentHex,
                        contentDescription = if (isTopSettled) entry.item.displayTitle(titleLanguage) else null,
                        crossfadeMs = 0,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

/** Title and synopsis reserving fixed space while shuffling so buttons never jump. */
@Composable
private fun PickWords(picked: MediaItem?, titleLanguage: TitleLanguage, centered: Boolean, modifier: Modifier = Modifier) {
    val align = if (centered) TextAlign.Center else TextAlign.Start
    AnimatedContent(
        targetState = picked,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(90)) },
        contentKey = { it?.let(::mediaItemKey) },
        label = "Pick",
        modifier = modifier,
    ) { item ->
        Column {
            Text(
                text = item?.displayTitle(titleLanguage) ?: stringResource(R.string.home_pick_shuffling),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black,
                textAlign = align,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { if (item != null) liveRegion = LiveRegionMode.Polite },
            )
            Text(
                text = item?.synopsis?.trim().orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = align,
                minLines = 3,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PickButtons(
    picked: MediaItem?,
    entry: UserEntry?,
    onOpenDetail: (MediaItem) -> Unit,
    onAgain: () -> Unit,
    onQuickAdd: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ready = picked != null
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { picked?.let(onOpenDetail) },
            enabled = ready,
            shapes = ButtonDefaults.shapesFor(64.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(26.dp),
            )
            Text(
                text = stringResource(R.string.home_pick_open_details),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = onAgain,
                enabled = ready,
                shapes = ButtonDefaults.shapesFor(56.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = Modifier
                    .weight(1.4f)
                    .heightIn(min = 56.dp),
            ) {
                Icon(Icons.Rounded.Casino, contentDescription = null)
                Text(
                    text = stringResource(R.string.home_pick_spin_again),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            if (entry != null && picked != null) {
                val statusLabel = if (entry.status == ListStatus.PLANNING) {
                    stringResource(R.string.home_pick_status_planned)
                } else {
                    formatStatusLabel(entry.status, picked.mediaType)
                }
                FilledTonalButton(
                    onClick = { onOpenDetail(picked) },
                    enabled = ready,
                    shapes = ButtonDefaults.shapesFor(56.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor(entry.status)),
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            } else {
                FilledTonalButton(
                    onClick = { picked?.let(onQuickAdd) },
                    enabled = ready,
                    shapes = ButtonDefaults.shapesFor(56.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text(
                        text = stringResource(R.string.home_pick_add_plan),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PickEmptyState(isFiltered: Boolean, onResetFilter: () -> Unit, modifier: Modifier = Modifier) {
    ExpressiveEmptyState(
        icon = Icons.Rounded.FilterAltOff,
        title = stringResource(R.string.home_pick_empty_title),
        body = stringResource(R.string.home_pick_empty_body),
        modifier = modifier,
        action = {
            if (isFiltered) {
                FilledTonalButton(
                    onClick = onResetFilter,
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(
                        text = stringResource(R.string.home_pick_show_anything),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TimeToSpareOverlay(
    uiState: HomeUiState,
    enrichmentLookup: EnrichmentLookup,
    navBottomInset: Dp,
    onClose: () -> Unit,
    onOpenDetail: OpenDetailCallback,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
) {
    BackHandler(enabled = isActive, onBack = onClose)

    var time by rememberSaveable { mutableIntStateOf(START_MINUTES) }
    var filter by rememberSaveable { mutableStateOf(TimeFilter.ANYTHING) }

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
        time,
        filter,
    ) {
        buildTimeMatches(uiState = uiState, selectedMinutes = time, filter = filter)
    }

    // Hold the last non-null lead accent while sliding or switching filters.
    var moodAccentHex by rememberSaveable { mutableStateOf<Int?>(null) }
    val leadAccent = matches.leadMedia?.let { enrichmentLookup[it.mediaKey, it.mediaType]?.coverAccentHex }
    LaunchedEffect(leadAccent) {
        if (leadAccent != null) moodAccentHex = leadAccent
    }

    val bottomClearance = navBottomInset + AniArcSpacing.DockClearance

    ArtworkTheme(moodAccentHex) {
        val top = MaterialTheme.colorScheme.secondaryContainer
        val foot = MaterialTheme.colorScheme.background
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .semantics { isTraversalGroup = true }
                .drawWithCache {
                    val brush = Brush.verticalGradient(0f to lerp(foot, top, 0.8f), 0.7f to foot)
                    onDrawBehind {
                        drawRect(foot)
                        drawRect(brush)
                    }
                }
                .pointerInput(Unit) { detectTapGestures { } }
                .statusBarsPadding(),
        ) {
            val containerWidth = maxWidth
            val sideBySide = maxWidth.value >= WIDE_BREAKPOINT_DP && maxWidth > maxHeight
            val dialWidth = (maxWidth * 0.4f).coerceIn(280.dp, 440.dp)
            val availableDialHeight = (maxHeight - bottomClearance - 168.dp).coerceAtLeast(132.dp)
            val compactDialBadge = if (maxWidth.value >= WIDE_BREAKPOINT_DP) 288.dp else 232.dp

            Column(Modifier.fillMaxSize()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_time_question),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() },
                    )
                    CloseButton(onClose)
                }

                if (sideBySide) {
                    Row(Modifier.weight(1f)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .width(dialWidth)
                                .fillMaxHeight()
                                .padding(bottom = bottomClearance),
                        ) {
                            TimeDial(
                                time = time,
                                onChange = { time = it },
                                badge = availableDialHeight.coerceIn(132.dp, dialWidth - 48.dp),
                            )
                        }
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = bottomClearance + 28.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            item(key = "filter") {
                                TimeFilterChoice(
                                    filter = filter,
                                    onSelect = { filter = it },
                                )
                            }
                            item(key = "shelves") {
                                TimeShelvesInTurn(
                                    matches = matches,
                                    containerWidth = containerWidth - dialWidth,
                                    titleLanguage = uiState.titleLanguage,
                                    enrichmentLookup = enrichmentLookup,
                                    onOpenDetail = onOpenDetail,
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = bottomClearance + 28.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        item(key = "dial") {
                            TimeDial(
                                time = time,
                                onChange = { time = it },
                                badge = compactDialBadge,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                            )
                        }
                        item(key = "filter") {
                            TimeFilterChoice(
                                filter = filter,
                                onSelect = { filter = it },
                                modifier = Modifier.padding(top = 16.dp),
                            )
                        }
                        item(key = "shelves") {
                            TimeShelvesInTurn(
                                matches = matches,
                                containerWidth = containerWidth,
                                titleLanguage = uiState.titleLanguage,
                                enrichmentLookup = enrichmentLookup,
                                onOpenDetail = onOpenDetail,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TimeFilterChoice(filter: TimeFilter, onSelect: (TimeFilter) -> Unit, modifier: Modifier = Modifier) {
    val labelAnything = stringResource(R.string.home_time_filter_anything)
    val labelSeries = stringResource(R.string.home_time_filter_series)
    val labelMovies = stringResource(R.string.home_time_filter_movies)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        ConnectedChoiceGroup(
            options = TimeFilter.entries,
            selected = filter,
            label = { option ->
                when (option) {
                    TimeFilter.ANYTHING -> labelAnything
                    TimeFilter.SERIES -> labelSeries
                    TimeFilter.MOVIES -> labelMovies
                }
            },
            onSelect = onSelect,
            colors = ToggleButtonDefaults.colors(
                containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier.widthIn(max = 480.dp),
        )
    }
}

@Composable
private fun TimeShelvesInTurn(
    matches: TimeMatches,
    containerWidth: Dp,
    titleLanguage: TitleLanguage,
    enrichmentLookup: EnrichmentLookup,
    onOpenDetail: OpenDetailCallback,
) {
    AnimatedContent(
        targetState = matches,
        contentKey = { it.filter },
        transitionSpec = {
            fadeIn(tween(300, delayMillis = 120)) togetherWith fadeOut(tween(120)) using SizeTransform(clip = false)
        },
        label = "TimeShelves",
        modifier = Modifier.fillMaxWidth(),
    ) { state ->
        val cardWidth = if (containerWidth.value >= WIDE_BREAKPOINT_DP) 340.dp else 304.dp
        val moviePosterWidth = when {
            containerWidth.value >= EXPANDED_BREAKPOINT_DP -> 220.dp
            containerWidth.value >= WIDE_BREAKPOINT_DP -> 204.dp
            else -> 184.dp
        }
        val seriesPosterWidth = when {
            containerWidth.value >= EXPANDED_BREAKPOINT_DP -> 164.dp
            containerWidth.value >= WIDE_BREAKPOINT_DP -> 152.dp
            else -> 136.dp
        }
        val planIsMoviesOnly = state.filter == TimeFilter.MOVIES
        Column(Modifier.fillMaxWidth()) {
            Shelf(state.continueItems) { begun ->
                Column {
                    SectionHeader(
                        title = stringResource(R.string.home_time_section_continue),
                        modifier = Modifier.padding(top = 20.dp, bottom = 10.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = AniArcSpacing.ScreenHorizontal),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(
                            items = begun,
                            key = { "time_continue_${it.media.mediaKey}_${it.media.mediaType}" },
                            contentType = { "time_begun_card" },
                        ) { item ->
                            BegunCard(
                                item = item,
                                selectedMinutes = state.time,
                                titleLanguage = titleLanguage,
                                cardWidth = cardWidth,
                                onClick = {
                                    onOpenDetail(
                                        item.media.malId,
                                        item.media.mediaType,
                                        item.media.mediaKey,
                                        item.media.anilistId,
                                    )
                                },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }

            Shelf(state.planningAnime) { planned ->
                TimePosterShelf(
                    keyPrefix = "${state.filter.name}_plan",
                    title = stringResource(R.string.home_time_section_planning),
                    items = planned.map { it.media },
                    cardWidth = if (planIsMoviesOnly) moviePosterWidth else seriesPosterWidth,
                    large = planIsMoviesOnly,
                    titleLanguage = titleLanguage,
                    enrichmentLookup = enrichmentLookup,
                    onOpenDetail = onOpenDetail,
                )
            }

            Shelf(state.movies) { films ->
                TimePosterShelf(
                    keyPrefix = "${state.filter.name}_movies",
                    title = stringResource(R.string.home_time_section_movies),
                    items = films,
                    cardWidth = moviePosterWidth,
                    large = true,
                    titleLanguage = titleLanguage,
                    enrichmentLookup = enrichmentLookup,
                    onOpenDetail = onOpenDetail,
                )
            }

            Shelf(state.seriesAndShorts) { series ->
                TimePosterShelf(
                    keyPrefix = "${state.filter.name}_series",
                    title = stringResource(R.string.home_time_section_series),
                    items = series,
                    cardWidth = seriesPosterWidth,
                    large = false,
                    titleLanguage = titleLanguage,
                    enrichmentLookup = enrichmentLookup,
                    onOpenDetail = onOpenDetail,
                )
            }

            AnimatedVisibility(
                visible = state.isEmpty,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                ExpressiveEmptyState(
                    icon = Icons.Rounded.Timer,
                    title = stringResource(R.string.home_time_empty_title, formatTimeWords(state.time)),
                    body = stringResource(R.string.home_time_empty_body),
                )
            }
        }
    }
}

/** Expands and collapses with its last non-empty list still rendered during exit. */
@Composable
private fun <T> Shelf(items: List<T>, content: @Composable (List<T>) -> Unit) {
    val last = remember { mutableListOf(items) }
    if (items.isNotEmpty()) last[0] = items
    AnimatedVisibility(
        visible = items.isNotEmpty(),
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        content(last[0])
    }
}

@Composable
private fun TimePosterShelf(
    keyPrefix: String,
    title: String,
    items: List<MediaItem>,
    cardWidth: Dp,
    large: Boolean,
    titleLanguage: TitleLanguage,
    enrichmentLookup: EnrichmentLookup,
    onOpenDetail: OpenDetailCallback,
) {
    Column {
        SectionHeader(
            title = title,
            modifier = Modifier.padding(top = 24.dp, bottom = 10.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = AniArcSpacing.ScreenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(
                items = items,
                key = { "${keyPrefix}_${it.mediaKey}_${it.mediaType}" },
                contentType = { "time_poster_card" },
            ) { media ->
                val enrichment = enrichmentLookup[media.mediaKey, media.mediaType]
                val durationMin = estimateDurationMin(media)
                val formatted = formatTimeWords(durationMin)
                val pillLabel = if (isEstimatedDuration(media)) {
                    stringResource(R.string.home_time_duration_approx, formatted)
                } else {
                    formatted
                }
                val interaction = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onOpenDetail(media.malId, media.mediaType, media.mediaKey, media.anilistId) },
                    interactionSource = interaction,
                    shape = TIME_POSTER_SHAPE,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .width(cardWidth)
                        .aspectRatio(0.68f)
                        .expressiveSquish(interaction, 0.96f)
                        .animateItem(),
                ) {
                    Box(Modifier.fillMaxSize()) {
                        MediaArtwork(
                            malId = media.malId,
                            imageUrl = enrichment?.hdCoverUrl ?: media.posterUrl,
                            coverAccentHex = enrichment?.coverAccentHex,
                            contentDescription = media.displayTitle(titleLanguage),
                            modifier = Modifier.fillMaxSize(),
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp),
                        ) {
                            val pillStyle = if (large) {
                                MaterialTheme.typography.titleSmall
                            } else {
                                MaterialTheme.typography.labelMedium
                            }
                            Text(
                                text = pillLabel,
                                style = pillStyle.tabular(),
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** In-progress anime fitting within [selectedMinutes], styled as a 16:9 landscape card. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BegunCard(
    item: LibraryItem,
    selectedMinutes: Int,
    titleLanguage: TitleLanguage,
    cardWidth: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val epDuration = estimateDurationMin(item.media)
    val epsFit = selectedMinutes / epDuration.coerceAtLeast(1)
    val totalUnits = item.media.totalUnits
    val progressFraction = if (totalUnits != null && totalUnits > 0) {
        (item.entry.progress.toFloat() / totalUnits.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = BEGUN_CARD_SHAPE,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = OnScrimColor,
        modifier = modifier
            .width(cardWidth)
            .aspectRatio(16f / 9f)
            .expressiveSquish(interaction, 0.975f),
    ) {
        Box {
            MediaArtwork(
                malId = item.media.malId,
                imageUrl = item.enrichment?.bannerUrl ?: item.enrichment?.hdCoverUrl ?: item.media.posterUrl,
                coverAccentHex = item.enrichment?.coverAccentHex,
                contentDescription = null,
                isHero = true,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(0.25f to Color.Transparent, 1f to HeroScrimEnd)),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 12.dp, bottom = 14.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                ) {
                    Text(
                        text = item.media.displayTitle(titleLanguage),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = OnScrimColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (epsFit >= 2) {
                            stringResource(R.string.home_time_fits_eps, epsFit)
                        } else {
                            formatProgressText(item.entry.progress, totalUnits, item.media.mediaType)
                        },
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = OnScrimColor.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (progressFraction > 0f) {
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            color = MaterialTheme.colorScheme.primaryContainer,
                            trackColor = OnScrimColor.copy(alpha = 0.3f),
                            strokeCap = StrokeCap.Butt,
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                        )
                    }
                }
                Surface(
                    shape = MaterialShapes.Cookie9Sided.toShape(),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(56.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
            }
        }
    }
}
