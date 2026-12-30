package com.quantavil.aniarc.feature.detail

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
