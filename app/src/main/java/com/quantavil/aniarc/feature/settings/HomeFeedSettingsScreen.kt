package com.quantavil.aniarc.feature.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ShortText
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Upcoming
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.ExpressivePageHeader
import com.quantavil.aniarc.core.designsystem.components.groupedPageBackground
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.isSupportedOn
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private const val SECTION_KEY_PREFIX = "section_"
private const val HIDDEN_SECTION_KEY_PREFIX = "hidden_section_"

@Composable
fun HomeFeedSettingsScreen(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: SettingsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearStatusMessage()
    }

    HomeFeedSettingsContent(
        preferences = uiState.preferences,
        onBack = onBack,
        onReset = viewModel::resetHomeFeedSettings,
        onToggleSection = viewModel::setHomeSectionEnabled,
        onReorder = viewModel::setHomeSectionOrder,
        onReorderAndToggle = viewModel::setHomeSectionOrderAndEnabled,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun HomeFeedSettingsContent(
    preferences: AppPreferences,
    onBack: () -> Unit,
    onReset: () -> Unit,
    onToggleSection: (HomeSection, Boolean) -> Unit,
    onReorder: (List<HomeSection>) -> Unit,
    modifier: Modifier = Modifier,
    onReorderAndToggle: (List<HomeSection>, HomeSection, Boolean) -> Unit = { order, section, enabled ->
        onReorder(order)
        onToggleSection(section, enabled)
    },
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val lazyListState = rememberLazyListState()

    val persistedOrder = remember(preferences.homeSectionOrder) {
        preferences.resolvedHomeSectionOrder()
    }
    var localOrder by remember { mutableStateOf(persistedOrder) }
    var pendingOrder by remember { mutableStateOf<List<HomeSection>?>(null) }
    var isAnyDragging by remember { mutableStateOf(false) }

    LaunchedEffect(persistedOrder, isAnyDragging) {
        val pending = pendingOrder
        if (pending != null) {
            if (persistedOrder == pending) {
                pendingOrder = null
            }
            return@LaunchedEffect
        }
        if (!isAnyDragging && localOrder != persistedOrder) {
            localOrder = persistedOrder
        }
    }

    var localDisabled by remember { mutableStateOf(preferences.disabledHomeSections) }
    var pendingDisabled by remember { mutableStateOf<Set<String>?>(null) }

    LaunchedEffect(preferences.disabledHomeSections) {
        val pending = pendingDisabled
        if (pending != null) {
            if (preferences.disabledHomeSections == pending) {
                pendingDisabled = null
            }
            return@LaunchedEffect
        }
        if (localDisabled != preferences.disabledHomeSections) {
            localDisabled = preferences.disabledHomeSections
        }
    }

    val activeTracker = preferences.activeTracker
    val activeSections = remember(localOrder, localDisabled, activeTracker) {
        localOrder.filter { section ->
            section.name !in localDisabled && section.isSupportedOn(activeTracker)
        }
    }
    val hiddenSections = remember(localOrder, localDisabled, activeTracker) {
        localOrder.filter { section ->
            section.name in localDisabled && section.isSupportedOn(activeTracker)
        }
    }

    val latestOrder by rememberUpdatedState(localOrder)
    val latestActiveSections by rememberUpdatedState(activeSections)
    val latestOnReorder by rememberUpdatedState(onReorder)
    val latestHaptics by rememberUpdatedState(haptics)

    val onDragStarted = remember {
        { _: Offset ->
            isAnyDragging = true
            latestHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    val onDragStopped = remember {
        {
            isAnyDragging = false
            val committed = latestOrder.toList()
            pendingOrder = committed
            latestOnReorder(committed)
        }
    }

    val reorderableState = rememberReorderableLazyListState(lazyListState) { from, to ->
        val fromKey = from.key as? String ?: return@rememberReorderableLazyListState
        val toKey = to.key as? String ?: return@rememberReorderableLazyListState
        if (!fromKey.startsWith(SECTION_KEY_PREFIX) || !toKey.startsWith(SECTION_KEY_PREFIX)) {
            return@rememberReorderableLazyListState
        }
        val fromName = fromKey.removePrefix(SECTION_KEY_PREFIX)
        val toName = toKey.removePrefix(SECTION_KEY_PREFIX)
        val current = latestOrder
        val fromIndex = current.indexOfFirst { it.name == fromName }
        val toIndex = current.indexOfFirst { it.name == toName }
        if (fromIndex == -1 || toIndex == -1 || fromIndex == toIndex) {
            return@rememberReorderableLazyListState
        }
        localOrder = current.toMutableList().apply {
            add(toIndex, removeAt(fromIndex))
        }
    }

    val toggleSectionOptimistic: (HomeSection, Boolean) -> Unit = { section, checked ->
        val previousDisabled = localDisabled
        val updatedDisabled = if (checked) {
            previousDisabled - section.name
        } else {
            previousDisabled + section.name
        }
        localDisabled = updatedDisabled
        pendingDisabled = updatedDisabled

        var handledAtomically = false
        if (checked) {
            // Place newly enabled section at the end of visible Active Sections while keeping existing order intact.
            val currentOrder = localOrder
            val fromIndex = currentOrder.indexOf(section)
            if (fromIndex != -1) {
                val reordered = currentOrder.toMutableList().apply { removeAt(fromIndex) }
                val lastActiveAfterRemove = reordered.indexOfLast {
                    it.name !in previousDisabled && it.isSupportedOn(activeTracker)
                }
                val insertIndex = (lastActiveAfterRemove + 1).coerceIn(0, reordered.size)
                if (insertIndex != fromIndex) {
                    reordered.add(insertIndex, section)
                    localOrder = reordered
                    pendingOrder = reordered.toList()
                    onReorderAndToggle(reordered.toList(), section, true)
                    handledAtomically = true
                }
            }
        }
        if (!handledAtomically) {
            onToggleSection(section, checked)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = groupedPageBackground(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = navBottomInset + 16.dp),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            state = lazyListState,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                bottom = navBottomInset + 36.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            item(key = "header") {
                ExpressivePageHeader(
                    title = stringResource(R.string.settings_section_home_feed),
                    onBackClick = onBack,
                    backContentDescription = stringResource(R.string.action_back),
                    trailing = {
                        FilledTonalButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                pendingOrder = null
                                pendingDisabled = null
                                localOrder = HomeSection.entries
                                localDisabled = AppPreferences.DEFAULT_DISABLED_HOME_SECTIONS
                                onReset()
                            },
                            shape = CircleShape,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.settings_home_reset),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    },
                    modifier = Modifier.padding(horizontal = 0.dp),
                )
            }

            if (activeSections.isNotEmpty()) {
                item(key = "header_active") {
                    SectionGroupHeader(
                        title = stringResource(R.string.settings_home_active_sections),
                        count = activeSections.size,
                    )
                }

                itemsIndexed(
                    items = activeSections,
                    key = { _, section -> "$SECTION_KEY_PREFIX${section.name}" },
                ) { index, section ->
                    val meta = homeSectionMeta(section)
                    val title = stringResource(meta.titleRes)
                    val moveUpLabel = stringResource(R.string.settings_home_move_up_cd, title)
                    val moveDownLabel = stringResource(R.string.settings_home_move_down_cd, title)

                    ReorderableItem(
                        state = reorderableState,
                        key = "$SECTION_KEY_PREFIX${section.name}",
                    ) { isDragging ->
                        val dragInteractionSource = remember { MutableInteractionSource() }
                        val longPressInteractionSource = remember { MutableInteractionSource() }
                        val dragElevationPx = with(density) { (if (isDragging) 10.dp else 0.dp).toPx() }
                        val dragScale by animateFloatAsState(
                            targetValue = if (isDragging) 1.02f else 1f,
                            animationSpec = ExpressiveMotion.spatialSpec(),
                            label = "homeSectionDragScale",
                        )

                        val moveActiveSection: (Int) -> Boolean = { delta ->
                            val active = latestActiveSections
                            val currentActiveIndex = active.indexOf(section)
                            val targetActiveIndex = (currentActiveIndex + delta).coerceIn(0, active.lastIndex)
                            if (currentActiveIndex == -1 || targetActiveIndex == currentActiveIndex) {
                                false
                            } else {
                                val targetSection = active[targetActiveIndex]
                                val currentOrder = latestOrder
                                val fromOrderIndex = currentOrder.indexOf(section)
                                val toOrderIndex = currentOrder.indexOf(targetSection)
                                if (fromOrderIndex != -1 && toOrderIndex != -1) {
                                    val updated = currentOrder.toMutableList().apply {
                                        add(toOrderIndex, removeAt(fromOrderIndex))
                                    }
                                    localOrder = updated
                                    pendingOrder = updated.toList()
                                    latestOnReorder(updated.toList())
                                    true
                                } else {
                                    false
                                }
                            }
                        }

                        HomeSectionOrderRow(
                            index = index,
                            count = activeSections.size,
                            icon = meta.icon,
                            title = title,
                            subtitle = stringResource(meta.subtitleRes),
                            enabled = true,
                            isDragging = isDragging,
                            dragHandleModifier = Modifier.draggableHandle(
                                interactionSource = dragInteractionSource,
                                onDragStarted = onDragStarted,
                                onDragStopped = onDragStopped,
                            ),
                            longPressModifier = Modifier.longPressDraggableHandle(
                                interactionSource = longPressInteractionSource,
                                onDragStarted = onDragStarted,
                                onDragStopped = onDragStopped,
                            ),
                            onToggle = { checked -> toggleSectionOptimistic(section, checked) },
                            modifier = Modifier
                                .graphicsLayer {
                                    scaleX = dragScale
                                    scaleY = dragScale
                                    shadowElevation = dragElevationPx
                                }
                                .then(
                                    if (isDragging) {
                                        Modifier
                                    } else {
                                        Modifier.semantics {
                                            customActions = buildList {
                                                if (index > 0) {
                                                    add(
                                                        CustomAccessibilityAction(moveUpLabel) {
                                                            moveActiveSection(-1)
                                                        },
                                                    )
                                                }
                                                if (index < activeSections.lastIndex) {
                                                    add(
                                                        CustomAccessibilityAction(moveDownLabel) {
                                                            moveActiveSection(+1)
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    },
                                ),
                        )
                    }
                }
            }

            if (hiddenSections.isNotEmpty()) {
                item(key = "header_hidden") {
                    SectionGroupHeader(
                        title = stringResource(R.string.settings_home_hidden_sections),
                        count = hiddenSections.size,
                        modifier = Modifier.padding(top = if (activeSections.isNotEmpty()) 20.dp else 0.dp),
                    )
                }

                itemsIndexed(
                    items = hiddenSections,
                    key = { _, section -> "$HIDDEN_SECTION_KEY_PREFIX${section.name}" },
                ) { index, section ->
                    val meta = homeSectionMeta(section)
                    val title = stringResource(meta.titleRes)
                    HiddenSectionRow(
                        index = index,
                        count = hiddenSections.size,
                        icon = meta.icon,
                        title = title,
                        subtitle = stringResource(meta.subtitleRes),
                        enableLabel = stringResource(R.string.settings_home_add_cd, title),
                        onEnable = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            toggleSectionOptimistic(section, true)
                        },
                    )
                }
            }
        }
    }
}

private data class HomeSectionMeta(val icon: ImageVector, val titleRes: Int, val subtitleRes: Int)

private val HOME_SECTION_META: Map<HomeSection, HomeSectionMeta> = buildMap {
    fun add(s: HomeSection, icon: ImageVector, title: Int, sub: Int) {
        put(s, HomeSectionMeta(icon, title, sub))
    }
    add(HomeSection.HERO, Icons.Rounded.ViewCarousel, R.string.settings_home_hero, R.string.settings_home_hero_subtitle)
    add(HomeSection.NEWS, Icons.Rounded.Newspaper, R.string.settings_home_news, R.string.settings_home_news_subtitle)
    add(
        HomeSection.THIS_SEASON,
        Icons.Rounded.CalendarMonth,
        R.string.settings_home_this_season,
        R.string.settings_home_this_season_subtitle,
    )
    add(
        HomeSection.CHOOSE_FOR_ME,
        Icons.Rounded.Casino,
        R.string.settings_home_choose_for_me,
        R.string.settings_home_choose_for_me_subtitle,
    )
    add(
        HomeSection.AIRING_THIS_WEEK,
        Icons.Rounded.Schedule,
        R.string.settings_home_airing_this_week,
        R.string.settings_home_airing_this_week_subtitle,
    )
    add(
        HomeSection.SUGGESTED_ANIME,
        Icons.Rounded.AutoAwesome,
        R.string.settings_home_suggested_anime,
        R.string.settings_home_suggested_anime_subtitle,
    )
    add(
        HomeSection.UPCOMING_ANIME,
        Icons.Rounded.Upcoming,
        R.string.settings_home_upcoming_anime,
        R.string.settings_home_upcoming_anime_subtitle,
    )
    add(
        HomeSection.TOP_ANIME,
        Icons.Rounded.EmojiEvents,
        R.string.settings_home_top_anime,
        R.string.settings_home_top_anime_subtitle,
    )
    add(
        HomeSection.TOP_TV_SERIES,
        Icons.Rounded.LiveTv,
        R.string.settings_home_top_tv,
        R.string.settings_home_top_tv_subtitle,
    )
    add(
        HomeSection.TOP_MOVIES,
        Icons.Rounded.Movie,
        R.string.settings_home_top_movies,
        R.string.settings_home_top_movies_subtitle,
    )
    add(
        HomeSection.TOP_OVAS,
        Icons.Rounded.VideoLibrary,
        R.string.settings_home_top_ovas,
        R.string.settings_home_top_ovas_subtitle,
    )
    add(
        HomeSection.TOP_ONAS,
        Icons.Rounded.OndemandVideo,
        R.string.settings_home_top_onas,
        R.string.settings_home_top_onas_subtitle,
    )
    add(
        HomeSection.TOP_SPECIALS,
        Icons.Rounded.Star,
        R.string.settings_home_top_specials,
        R.string.settings_home_top_specials_subtitle,
    )
    add(
        HomeSection.POPULAR_ANIME,
        Icons.Rounded.LocalFireDepartment,
        R.string.settings_home_popular_anime,
        R.string.settings_home_popular_anime_subtitle,
    )
    add(
        HomeSection.MOST_FAVORITED_ANIME,
        Icons.Rounded.Favorite,
        R.string.settings_home_favorited_anime,
        R.string.settings_home_favorited_anime_subtitle,
    )
    add(
        HomeSection.TOP_MANGA,
        Icons.Rounded.WorkspacePremium,
        R.string.settings_home_top_manga,
        R.string.settings_home_top_manga_subtitle,
    )
    add(
        HomeSection.TOP_ONESHOTS,
        Icons.AutoMirrored.Rounded.ShortText,
        R.string.settings_home_top_oneshots,
        R.string.settings_home_top_oneshots_subtitle,
    )
    add(
        HomeSection.TOP_DOUJINSHI,
        Icons.Rounded.AutoStories,
        R.string.settings_home_top_doujinshi,
        R.string.settings_home_top_doujinshi_subtitle,
    )
    add(
        HomeSection.TOP_LIGHT_NOVELS,
        Icons.AutoMirrored.Rounded.MenuBook,
        R.string.settings_home_top_light_novels,
        R.string.settings_home_top_light_novels_subtitle,
    )
    add(
        HomeSection.TOP_NOVELS,
        Icons.AutoMirrored.Rounded.MenuBook,
        R.string.settings_home_top_novels,
        R.string.settings_home_top_novels_subtitle,
    )
    add(
        HomeSection.TOP_MANHWA,
        Icons.Rounded.Public,
        R.string.settings_home_top_manhwa,
        R.string.settings_home_top_manhwa_subtitle,
    )
    add(
        HomeSection.TOP_MANHUA,
        Icons.Rounded.Public,
        R.string.settings_home_top_manhua,
        R.string.settings_home_top_manhua_subtitle,
    )
    add(
        HomeSection.POPULAR_MANGA,
        Icons.AutoMirrored.Rounded.MenuBook,
        R.string.settings_home_popular_manga,
        R.string.settings_home_popular_manga_subtitle,
    )
    add(
        HomeSection.MOST_FAVORITED_MANGA,
        Icons.Rounded.Favorite,
        R.string.settings_home_favorited_manga,
        R.string.settings_home_favorited_manga_subtitle,
    )
}

private fun homeSectionMeta(section: HomeSection): HomeSectionMeta = HOME_SECTION_META.getValue(section)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HomeSectionOrderRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    isDragging: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    dragHandleModifier: Modifier = Modifier,
    longPressModifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val toggleInteractionSource = remember { MutableInteractionSource() }
    val shape = if (isDragging) {
        RoundedCornerShape(18.dp)
    } else {
        ListItemDefaults.segmentedShapes(index = index, count = count).shape
    }
    val containerColor = if (isDragging) {
        scheme.surfaceContainerHighest
    } else {
        scheme.surfaceContainerHigh
    }
    val border = if (isDragging) {
        BorderStroke(1.dp, scheme.primary.copy(alpha = 0.45f))
    } else {
        null
    }
    val iconBg by animateColorAsState(
        targetValue = if (enabled) scheme.primary else scheme.surfaceContainerHighest,
        animationSpec = ExpressiveMotion.effectsSpec(),
        label = "homeSectionIconBg",
    )
    val iconFg by animateColorAsState(
        targetValue = if (enabled) scheme.onPrimary else scheme.onSurfaceVariant,
        animationSpec = ExpressiveMotion.effectsSpec(),
        label = "homeSectionIconFg",
    )
    val iconCorner by animateDpAsState(
        targetValue = if (enabled) 13.dp else 20.dp,
        animationSpec = ExpressiveMotion.spatialSpec(),
        label = "homeSectionIconCorner",
    )
    val contentAlpha = if (enabled) 1f else 0.56f

    Surface(
        shape = shape,
        color = containerColor,
        contentColor = scheme.onSurface,
        border = border,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .then(dragHandleModifier),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DragIndicator,
                    contentDescription = null,
                    tint = if (isDragging) {
                        scheme.primary
                    } else {
                        scheme.onSurfaceVariant.copy(alpha = 0.55f)
                    },
                    modifier = Modifier.size(20.dp),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .then(longPressModifier)
                    .toggleable(
                        value = enabled,
                        role = Role.Switch,
                        interactionSource = toggleInteractionSource,
                        indication = null,
                        onValueChange = onToggle,
                    ),
            ) {
                Surface(
                    shape = RoundedCornerShape(iconCorner.coerceAtLeast(0.dp)),
                    color = iconBg,
                    contentColor = iconFg,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(9.dp)
                            .size(20.dp),
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface.copy(alpha = contentAlpha),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant.copy(alpha = contentAlpha),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.width(12.dp))

                Switch(
                    checked = enabled,
                    onCheckedChange = null,
                )
            }
        }
    }
}

@Composable
private fun SectionGroupHeader(title: String, count: Int, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 6.dp)
            .semantics { heading() },
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HiddenSectionRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    enableLabel: String,
    onEnable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = ListItemDefaults.segmentedShapes(index = index, count = count).shape,
        color = scheme.surfaceContainerHigh,
        contentColor = scheme.onSurface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    role = Role.Button,
                    onClickLabel = enableLabel,
                    onClick = onEnable,
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = scheme.surfaceContainerHighest,
                contentColor = scheme.onSurfaceVariant,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(9.dp)
                        .size(20.dp),
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface.copy(alpha = 0.72f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(12.dp))

            Surface(
                shape = CircleShape,
                color = scheme.secondaryContainer,
                contentColor = scheme.onSecondaryContainer,
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
