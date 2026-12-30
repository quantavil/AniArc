package com.quantavil.aniarc.feature.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Upcoming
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.ExpressivePageHeader
import com.quantavil.aniarc.core.designsystem.components.groupedPageBackground
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.HomeSection
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private const val SECTION_KEY_PREFIX = "section_"

@Composable
fun HomeFeedSettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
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
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val haptics = LocalHapticFeedback.current
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val lazyListState = rememberLazyListState()

    val persistedOrder = remember(preferences.homeSectionOrder) {
        preferences.resolvedHomeSectionOrder()
    }
    var localOrder by remember { mutableStateOf(persistedOrder) }
    var isAnyDragging by remember { mutableStateOf(false) }

    LaunchedEffect(persistedOrder, isAnyDragging) {
        if (!isAnyDragging && localOrder != persistedOrder) {
            localOrder = persistedOrder
        }
    }

    val latestOrder by rememberUpdatedState(localOrder)
    val latestOnReorder by rememberUpdatedState(onReorder)

    val reorderableState = rememberReorderableLazyListState(lazyListState) { from, to ->
        val fromKey = from.key as? String ?: return@rememberReorderableLazyListState
        val toKey = to.key as? String ?: return@rememberReorderableLazyListState
        if (!fromKey.startsWith(SECTION_KEY_PREFIX) || !toKey.startsWith(SECTION_KEY_PREFIX)) {
            return@rememberReorderableLazyListState
        }
        val fromName = fromKey.removePrefix(SECTION_KEY_PREFIX)
        val toName = toKey.removePrefix(SECTION_KEY_PREFIX)
        val fromIndex = localOrder.indexOfFirst { it.name == fromName }
        val toIndex = localOrder.indexOfFirst { it.name == toName }
        if (fromIndex == -1 || toIndex == -1 || fromIndex == toIndex) {
            return@rememberReorderableLazyListState
        }
        localOrder = localOrder.toMutableList().apply {
            add(toIndex, removeAt(fromIndex))
        }
    }

    val enabledCount = remember(localOrder, preferences.disabledHomeSections) {
        localOrder.count { preferences.isHomeSectionEnabled(it) }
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

            item(key = "summary") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.settings_home_summary_count,
                                enabledCount,
                                localOrder.size,
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = stringResource(R.string.settings_home_reorder_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                        )
                    }
                }
            }

            itemsIndexed(
                items = localOrder,
                key = { _, section -> "$SECTION_KEY_PREFIX${section.name}" },
            ) { index, section ->
                val enabled = preferences.isHomeSectionEnabled(section)
                val meta = homeSectionMeta(section)
                val title = stringResource(meta.titleRes)
                val moveUpLabel = stringResource(R.string.settings_home_move_up_cd, title)
                val moveDownLabel = stringResource(R.string.settings_home_move_down_cd, title)

                ReorderableItem(
                    state = reorderableState,
                    key = "$SECTION_KEY_PREFIX${section.name}",
                ) { isDragging ->
                    val interactionSource = remember { MutableInteractionSource() }
                    val dragElevation by animateDpAsState(
                        targetValue = if (isDragging) 8.dp else 0.dp,
                        animationSpec = ExpressiveMotion.effectsSpec(),
                        label = "homeSectionDragElevation",
                    )
                    val dragScale by animateFloatAsState(
                        targetValue = if (isDragging) 1.02f else 1f,
                        animationSpec = ExpressiveMotion.spatialSpec(),
                        label = "homeSectionDragScale",
                    )
                    val onDragStarted: (Offset) -> Unit = {
                        isAnyDragging = true
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    val onDragStopped: () -> Unit = {
                        isAnyDragging = false
                        latestOnReorder(latestOrder.toList())
                    }

                    val moveSection: (Int) -> Boolean = { delta ->
                        val currentIndex = latestOrder.indexOf(section)
                        val targetIndex = (currentIndex + delta).coerceIn(0, latestOrder.lastIndex)
                        if (currentIndex != -1 && targetIndex != currentIndex) {
                            val updated = latestOrder.toMutableList().apply {
                                add(targetIndex, removeAt(currentIndex))
                            }
                            localOrder = updated
                            latestOnReorder(updated.toList())
                            true
                        } else {
                            false
                        }
                    }

                    HomeSectionOrderRow(
                        index = index,
                        count = localOrder.size,
                        icon = meta.icon,
                        title = title,
                        subtitle = stringResource(meta.subtitleRes),
                        enabled = enabled,
                        isDragging = isDragging,
                        interactionSource = interactionSource,
                        dragHandleModifier = Modifier.draggableHandle(
                            onDragStarted = onDragStarted,
                            onDragStopped = onDragStopped,
                        ),
                        onToggle = { checked -> onToggleSection(section, checked) },
                        modifier = Modifier
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer {
                                scaleX = dragScale
                                scaleY = dragScale
                            }
                            .longPressDraggableHandle(
                                interactionSource = interactionSource,
                                onDragStarted = onDragStarted,
                                onDragStopped = onDragStopped,
                            )
                            .semantics {
                                customActions = buildList {
                                    if (index > 0) {
                                        add(
                                            CustomAccessibilityAction(moveUpLabel) {
                                                moveSection(-1)
                                            },
                                        )
                                    }
                                    if (index < localOrder.lastIndex) {
                                        add(
                                            CustomAccessibilityAction(moveDownLabel) {
                                                moveSection(+1)
                                            },
                                        )
                                    }
                                }
                            },
                        shadowElevation = dragElevation,
                    )
                }
            }
        }
    }
}

private data class HomeSectionMeta(
    val icon: ImageVector,
    val titleRes: Int,
    val subtitleRes: Int,
)

private fun homeSectionMeta(section: HomeSection): HomeSectionMeta = when (section) {
    HomeSection.HERO -> HomeSectionMeta(
        Icons.Rounded.ViewCarousel,
        R.string.settings_home_hero,
        R.string.settings_home_hero_subtitle,
    )
    HomeSection.NEWS -> HomeSectionMeta(
        Icons.Rounded.Newspaper,
        R.string.settings_home_news,
        R.string.settings_home_news_subtitle,
    )
    HomeSection.THIS_SEASON -> HomeSectionMeta(
        Icons.Rounded.CalendarMonth,
        R.string.settings_home_this_season,
        R.string.settings_home_this_season_subtitle,
    )
    HomeSection.AIRING_THIS_WEEK -> HomeSectionMeta(
        Icons.Rounded.Schedule,
        R.string.settings_home_airing_this_week,
        R.string.settings_home_airing_this_week_subtitle,
    )
    HomeSection.SUGGESTED_ANIME -> HomeSectionMeta(
        Icons.Rounded.AutoAwesome,
        R.string.settings_home_suggested_anime,
        R.string.settings_home_suggested_anime_subtitle,
    )
    HomeSection.UPCOMING_ANIME -> HomeSectionMeta(
        Icons.Rounded.Upcoming,
        R.string.settings_home_upcoming_anime,
        R.string.settings_home_upcoming_anime_subtitle,
    )
    HomeSection.TOP_ANIME -> HomeSectionMeta(
        Icons.Rounded.EmojiEvents,
        R.string.settings_home_top_anime,
        R.string.settings_home_top_anime_subtitle,
    )
    HomeSection.POPULAR_ANIME -> HomeSectionMeta(
        Icons.Rounded.LocalFireDepartment,
        R.string.settings_home_popular_anime,
        R.string.settings_home_popular_anime_subtitle,
    )
    HomeSection.TOP_MANGA -> HomeSectionMeta(
        Icons.Rounded.WorkspacePremium,
        R.string.settings_home_top_manga,
        R.string.settings_home_top_manga_subtitle,
    )
    HomeSection.POPULAR_MANGA -> HomeSectionMeta(
        Icons.AutoMirrored.Rounded.MenuBook,
        R.string.settings_home_popular_manga,
        R.string.settings_home_popular_manga_subtitle,
    )
}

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
    interactionSource: MutableInteractionSource,
    onToggle: (Boolean) -> Unit,
    shadowElevation: Dp,
    modifier: Modifier = Modifier,
    dragHandleModifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = if (isDragging) {
        RoundedCornerShape(20.dp)
    } else {
        ListItemDefaults.segmentedShapes(index = index, count = count).shape
    }
    val containerColor by animateColorAsState(
        targetValue = if (isDragging) scheme.surfaceContainerHighest else scheme.surfaceContainerHigh,
        animationSpec = ExpressiveMotion.effectsSpec(),
        label = "homeSectionContainerBg",
    )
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
        onClick = { onToggle(!enabled) },
        interactionSource = interactionSource,
        shape = shape,
        color = containerColor,
        contentColor = scheme.onSurface,
        shadowElevation = shadowElevation,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant.copy(alpha = contentAlpha),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .then(dragHandleModifier),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DragHandle,
                    contentDescription = null,
                    tint = if (isDragging) {
                        scheme.primary
                    } else {
                        scheme.onSurfaceVariant.copy(alpha = 0.7f)
                    },
                    modifier = Modifier.size(22.dp),
                )
            }

            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
            )
        }
    }
}
