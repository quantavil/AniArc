package com.quantavil.aniarc.feature.stats

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.tabular
import java.util.Locale

private const val SCORE_MIN = 1
private const val SCORE_MAX = 10
private const val SCORE_COUNT = SCORE_MAX - SCORE_MIN + 1

@Composable
fun ScoreHistogramCanvas(
    scoreDistribution: Map<Int, Int>,
    selectedScore: Int?,
    onSelectScore: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalRated = (SCORE_MIN..SCORE_MAX).sumOf { scoreDistribution[it] ?: 0 }
    val maxCount = (SCORE_MIN..SCORE_MAX).maxOf { scoreDistribution[it] ?: 0 }.coerceAtLeast(1)

    val animatedFractions = (SCORE_MIN..SCORE_MAX).map { score ->
        val count = scoreDistribution[score] ?: 0
        val target = if (totalRated == 0) 0f else count.toFloat() / maxCount.toFloat()
        animateFloatAsState(
            targetValue = target,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "score_bar_$score",
        ).value
    }

    val barSelectedColor = MaterialTheme.colorScheme.primary
    val barDefaultColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
    val barDimmedColor = MaterialTheme.colorScheme.secondaryContainer
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val histogramDescription = stringResource(R.string.stats_histogram_cd)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("stats_score_histogram"),
    ) {
        AnimatedContent(
            targetState = selectedScore,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "score_readout",
        ) { activeScore ->
            val readoutText = when {
                totalRated == 0 -> stringResource(R.string.stats_score_empty)
                activeScore != null -> {
                    val count = scoreDistribution[activeScore] ?: 0
                    val pct = String.format(Locale.US, "%.1f%%", count * 100f / totalRated)
                    if (count == 1) {
                        stringResource(R.string.stats_score_readout_singular, activeScore, pct)
                    } else {
                        stringResource(R.string.stats_score_readout, activeScore, count, pct)
                    }
                }
                else -> stringResource(R.string.stats_score_tap_hint)
            }

            Box(
                modifier = Modifier
                    .clip(AniArcShapeTokens.Pill)
                    .background(
                        if (activeScore != null && totalRated > 0) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = readoutText,
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    fontWeight = if (activeScore != null) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (activeScore != null && totalRated > 0) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
                .semantics { contentDescription = histogramDescription }
                .pointerInput(onSelectScore) {
                    detectTapGestures { offset ->
                        if (size.width <= 0) return@detectTapGestures
                        val slotWidth = size.width.toFloat() / SCORE_COUNT
                        val index = (offset.x / slotWidth).toInt().coerceIn(0, SCORE_COUNT - 1)
                        onSelectScore(SCORE_MIN + index)
                    }
                },
        ) {
            val slotWidth = size.width / SCORE_COUNT
            val gap = 6.dp.toPx().coerceAtMost(slotWidth * 0.25f)
            val barWidth = (slotWidth - gap).coerceAtLeast(4f)
            val corner = CornerRadius(8.dp.toPx(), 8.dp.toPx())
            val maxBarHeight = size.height
            val minVisibleHeight = 6.dp.toPx()

            for (index in 0 until SCORE_COUNT) {
                val score = SCORE_MIN + index
                val x = index * slotWidth + (slotWidth - barWidth) / 2f

                // Subtle background track for tap target clarity.
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, maxBarHeight),
                    cornerRadius = corner,
                )

                val fraction = animatedFractions[index]
                val count = scoreDistribution[score] ?: 0
                if (count > 0 || fraction > 0.005f) {
                    val barHeight = (fraction * maxBarHeight)
                        .coerceAtLeast(if (count > 0) minVisibleHeight else 0f)
                        .coerceAtMost(maxBarHeight)
                    val color = when {
                        selectedScore == score -> barSelectedColor
                        selectedScore != null -> barDimmedColor
                        else -> barDefaultColor
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, maxBarHeight - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = corner,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            for (score in SCORE_MIN..SCORE_MAX) {
                val isSelected = selectedScore == score
                Text(
                    text = score.toString(),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
