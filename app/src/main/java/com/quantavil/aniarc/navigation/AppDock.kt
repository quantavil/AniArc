package com.quantavil.aniarc.navigation

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion

internal data class DockTabItem(
    val route: AppRoute,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

@Stable
internal class DockState(
    private val foldAfterPx: Float,
    private val unfoldAfterPx: Float,
    initialCanFold: Boolean,
) {
    var canFold by mutableStateOf(initialCanFold)
    var folded by mutableStateOf(false)
        private set

    private var travel by mutableFloatStateOf(0f)

    fun updateCanFold(allowed: Boolean) {
        canFold = allowed
        if (!allowed) unfold()
    }

    fun unfold() {
        folded = false
        travel = 0f
    }

    val connection = object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            if (!canFold || consumed.y == 0f) {
                if (available.y > 0f) unfold()
                return Offset.Zero
            }
            if ((consumed.y > 0f) != (travel > 0f)) travel = 0f
            travel += consumed.y
            if (travel < -foldAfterPx) folded = true
            if (travel > unfoldAfterPx) folded = false
            return Offset.Zero
        }
    }
}

@Composable
internal fun rememberDockState(): DockState {
    val density = LocalDensity.current
    val context = LocalContext.current
    val reader = remember(context) {
        context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
    }
    val dockState = remember(density, reader) {
        with(density) {
            DockState(
                foldAfterPx = 56.dp.toPx(),
                unfoldAfterPx = 28.dp.toPx(),
                initialCanFold = reader?.isTouchExplorationEnabled != true,
            )
        }
    }
    DisposableEffect(reader, dockState) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { enabled ->
            dockState.updateCanFold(!enabled)
        }
        reader?.addTouchExplorationStateChangeListener(listener)
        dockState.updateCanFold(reader?.isTouchExplorationEnabled != true)
        onDispose {
            reader?.removeTouchExplorationStateChangeListener(listener)
        }
    }
    return dockState
}

private val DOCK_PADDING = 6.dp
private val CLOSED_TAB = 54.dp
private val MIN_CLOSED_TAB = 48.dp
private val FOLDED_TAB = 50.dp
private val MAX_OPEN_TAB = 240.dp
private val DOCK_SCREEN_MARGIN = 16.dp
private val DockShape = RoundedCornerShape(32.dp)

@Composable
internal fun AppFloatingDock(
    tabs: List<DockTabItem>,
    selectedRoute: AppRoute?,
    state: DockState,
    onSelect: (AppRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val compact = state.folded
    val measuredSizing = measureDockTabSizing(tabs)
    val openTab = if (compact) FOLDED_TAB else measuredSizing.openTab
    val closedTab = if (compact) FOLDED_TAB else measuredSizing.closedTab
    val openWeight = openTab / closedTab

    val latestSelected by rememberUpdatedState(selectedRoute)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestTabs by rememberUpdatedState(tabs)
    val latestOpenWeight by rememberUpdatedState(openWeight)
    val latestRtl by rememberUpdatedState(rtl)
    var scrubRoute by remember { mutableStateOf<AppRoute?>(null) }
    LaunchedEffect(selectedRoute) {
        scrubRoute = null
    }
    val shownRoute = scrubRoute ?: selectedRoute
    val latestShownRoute by rememberUpdatedState(shownRoute)
    val index = tabs.indexOfFirst { it.route == shownRoute }
    val totalWeight = (tabs.size - 1) + openWeight
    val latestTotalWeight by rememberUpdatedState(totalWeight)

    var previousIndex by remember { mutableIntStateOf(index.coerceAtLeast(0)) }
    val forward = index >= previousIndex
    if (index >= 0 && index != previousIndex) previousIndex = index

    val still = ExpressiveMotion.reducedMotion()
    val quick = if (still) snap() else spring<Float>(dampingRatio = 0.82f, stiffness = 850f)
    val slow = if (still) snap() else spring<Float>(dampingRatio = 0.82f, stiffness = 420f)
    val leftState = animateFloatAsState(
        targetValue = index.coerceAtLeast(0) / totalWeight,
        animationSpec = if (forward) slow else quick,
        label = "dockHighlightLeft",
    )
    val rightState = animateFloatAsState(
        targetValue = (index.coerceAtLeast(0) + openWeight) / totalWeight,
        animationSpec = if (forward) quick else slow,
        label = "dockHighlightRight",
    )

    val tabsWidthState = animateDpAsState(
        targetValue = closedTab * (tabs.size - 1) + openTab,
        animationSpec = ExpressiveMotion.spatialSpec(),
        label = "dockTabsWidth",
    )
    val baseLabelStyle = MaterialTheme.typography.labelLarge
    val labelLineHeightDp = remember(density, baseLabelStyle) {
        with(density) {
            val lh = baseLabelStyle.lineHeight
            if (lh.isSpecified) lh.toDp() else 20.dp
        }
    }
    val barHeightState = animateDpAsState(
        targetValue = if (compact) 46.dp else maxOf(54.dp, labelLineHeightDp + 18.dp),
        animationSpec = ExpressiveMotion.spatialSpec(),
        label = "dockBarHeight",
    )
    val highlight = MaterialTheme.colorScheme.primary
    val activeContent = MaterialTheme.colorScheme.onPrimary
    val inactiveContent = MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = DockShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.96f),
        shadowElevation = 10.dp,
        modifier = modifier,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(DOCK_PADDING)
                .layout { measurable, constraints ->
                    val widthPx = tabsWidthState.value.roundToPx().coerceIn(0, constraints.maxWidth)
                    val heightPx = barHeightState.value.roundToPx()
                        .coerceAtLeast(42.dp.roundToPx())
                        .coerceAtMost(constraints.maxHeight)
                    val placeable = measurable.measure(
                        constraints.copy(
                            minWidth = widthPx,
                            maxWidth = widthPx,
                            minHeight = heightPx,
                            maxHeight = heightPx,
                        ),
                    )
                    layout(placeable.width, placeable.height) {
                        placeable.placeRelative(0, 0)
                    }
                }
                .drawBehind {
                    if (index < 0) return@drawBehind
                    val left = leftState.value
                    val right = rightState.value
                    val from = minOf(left, right) * size.width
                    val to = maxOf(left, right) * size.width
                    drawRoundRect(
                        color = highlight,
                        topLeft = Offset(if (rtl) size.width - to else from, 0f),
                        size = Size((to - from).coerceAtLeast(0f), size.height),
                        cornerRadius = CornerRadius(size.height / 2f),
                    )
                }
                .pointerInput(Unit) {
                    fun routeAt(x: Float): AppRoute {
                        val currentTabs = latestTabs
                        val currentOpenWeight = latestOpenWeight
                        val currentTotalWeight = latestTotalWeight
                        val currentShownRoute = latestShownRoute
                        val currentRtl = latestRtl
                        val pos = (if (currentRtl) size.width - x else x).coerceIn(0f, size.width.toFloat())
                        var cursor = 0f
                        val activeIdx = currentTabs.indexOfFirst { it.route == currentShownRoute }
                        for (i in currentTabs.indices) {
                            val w = (if (i == activeIdx) currentOpenWeight else 1f) / currentTotalWeight * size.width
                            cursor += w
                            if (pos <= cursor || i == currentTabs.lastIndex) {
                                return currentTabs[i].route
                            }
                        }
                        return currentTabs.last().route
                    }
                    try {
                        detectHorizontalDragGestures(
                            onDragStart = { scrubRoute = latestSelected },
                            onDragEnd = {
                                val target = scrubRoute
                                scrubRoute = null
                                if (target != null && target != latestSelected) {
                                    latestOnSelect(target)
                                }
                            },
                            onDragCancel = { scrubRoute = null },
                        ) { change, _ ->
                            change.consume()
                            val target = routeAt(change.position.x)
                            if (target != scrubRoute) {
                                scrubRoute = target
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    } finally {
                        scrubRoute = null
                    }
                },
        ) {
            tabs.forEach { tab ->
                val isSelected = tab.route == shownRoute
                val label = stringResource(tab.labelRes)
                val interaction = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(if (isSelected) openWeight else 1f)
                        .fillMaxHeight()
                        .selectable(
                            selected = isSelected,
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Tab,
                            onClick = {
                                scrubRoute = null
                                if (tab.route != selectedRoute) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(tab.route)
                                }
                            },
                        ),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    ) {
                        Icon(
                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = if (isSelected && !compact) null else label,
                            tint = if (isSelected) activeContent else inactiveContent,
                            modifier = Modifier.size(22.dp),
                        )
                        AnimatedVisibility(
                            visible = isSelected && !compact,
                            enter = expandHorizontally(
                                animationSpec = if (still) snap() else tween(durationMillis = 160),
                                expandFrom = Alignment.Start,
                            ) + fadeIn(if (still) snap() else tween(durationMillis = 120)),
                            exit = shrinkHorizontally(
                                animationSpec = if (still) snap() else tween(durationMillis = 110),
                                shrinkTowards = Alignment.Start,
                            ) + fadeOut(if (still) snap() else tween(durationMillis = 60)),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = activeContent,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class DockTabSizing(
    val openTab: Dp,
    val closedTab: Dp,
)

@Composable
private fun measureDockTabSizing(tabs: List<DockTabItem>): DockTabSizing {
    val measurer = rememberTextMeasurer()
    val baseLabelStyle = MaterialTheme.typography.labelLarge
    val style = remember(baseLabelStyle) {
        baseLabelStyle.copy(fontWeight = FontWeight.Bold)
    }
    val names = tabs.map { stringResource(it.labelRes) }
    val density = LocalDensity.current
    val containerWidthPx = LocalWindowInfo.current.containerSize.width
    return remember(tabs, names, density, style, containerWidthPx, measurer) {
        val longest = with(density) {
            names.maxOf { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width }.toDp()
        }
        val containerWidthDp = with(density) { containerWidthPx.toDp() }
        val desiredOpen = (longest + 22.dp + 6.dp + 30.dp).coerceAtLeast(104.dp)
        val inactiveCount = (tabs.size - 1).coerceAtLeast(1)
        val availableForTabs = (containerWidthDp - DOCK_SCREEN_MARGIN - DOCK_PADDING * 2).coerceAtLeast(0.dp)
        val maxOpenDefault = (availableForTabs - CLOSED_TAB * inactiveCount).coerceAtLeast(104.dp)
        if (desiredOpen <= minOf(MAX_OPEN_TAB, maxOpenDefault)) {
            DockTabSizing(openTab = desiredOpen, closedTab = CLOSED_TAB)
        } else {
            // Gently tighten inactive tabs down to 48dp (still meeting touch target) at large font scales.
            val maxOpenCompact = (availableForTabs - MIN_CLOSED_TAB * inactiveCount).coerceAtLeast(104.dp)
            DockTabSizing(
                openTab = desiredOpen.coerceIn(104.dp, minOf(MAX_OPEN_TAB, maxOpenCompact)),
                closedTab = MIN_CLOSED_TAB,
            )
        }
    }
}
