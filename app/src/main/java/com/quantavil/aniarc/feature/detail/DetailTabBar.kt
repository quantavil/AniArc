package com.quantavil.aniarc.feature.detail

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens

@Composable
internal fun DetailTabBar(
    selectedTab: DetailTab,
    onSelectTab: (DetailTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val overviewLabel = stringResource(R.string.detail_tab_overview)
    val reviewsLabel = stringResource(R.string.detail_tab_reviews)
    val charactersLabel = stringResource(R.string.detail_tab_characters)
    val statsMediaLabel = stringResource(R.string.detail_tab_stats_media)
    val fontScale = LocalDensity.current.fontScale

    fun labelFor(tab: DetailTab): String = when (tab) {
        DetailTab.OVERVIEW -> overviewLabel
        DetailTab.REVIEWS -> reviewsLabel
        DetailTab.CHARACTERS -> charactersLabel
        DetailTab.MEDIA_STATS -> statsMediaLabel
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val useStretchedRow = fontScale <= 1.05f && maxWidth >= 360.dp
        if (useStretchedRow) {
            val labelStyle = if (maxWidth < 380.dp) {
                MaterialTheme.typography.labelMedium
            } else {
                MaterialTheme.typography.labelLarge
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                DetailTab.entries.forEach { tab ->
                    val weight = when (tab) {
                        DetailTab.OVERVIEW -> 1.0f
                        DetailTab.REVIEWS -> 0.95f
                        DetailTab.CHARACTERS -> 1.22f
                        DetailTab.MEDIA_STATS -> 0.80f
                    }
                    DetailTabPill(
                        label = labelFor(tab),
                        selected = tab == selectedTab,
                        textStyle = labelStyle,
                        horizontalPadding = 6.dp,
                        onClick = { onSelectTab(tab) },
                        modifier = Modifier.weight(weight),
                    )
                }
            }
        } else {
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
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords -> viewportWidthPx = coords.size.width }
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 16.dp),
            ) {
                DetailTab.entries.forEach { tab ->
                    DetailTabPill(
                        label = labelFor(tab),
                        selected = tab == selectedTab,
                        textStyle = MaterialTheme.typography.labelLarge,
                        horizontalPadding = 16.dp,
                        onClick = { onSelectTab(tab) },
                        modifier = Modifier.onGloballyPositioned { coords ->
                            tabBounds[tab] = coords.positionInParent().x.toInt() to coords.size.width
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailTabPill(
    label: String,
    selected: Boolean,
    textStyle: TextStyle,
    horizontalPadding: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
        onClick = onClick,
        modifier = modifier.heightIn(min = 44.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 10.dp),
        ) {
            Text(
                text = label,
                style = textStyle,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
