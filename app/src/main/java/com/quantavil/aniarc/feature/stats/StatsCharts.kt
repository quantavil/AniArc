package com.quantavil.aniarc.feature.stats

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.StatusCompletedColor
import com.quantavil.aniarc.core.designsystem.theme.StatusCompletedLightColor
import com.quantavil.aniarc.core.designsystem.theme.StatusCurrentColor
import com.quantavil.aniarc.core.designsystem.theme.StatusCurrentLightColor
import com.quantavil.aniarc.core.designsystem.theme.StatusDroppedColor
import com.quantavil.aniarc.core.designsystem.theme.StatusDroppedLightColor
import com.quantavil.aniarc.core.designsystem.theme.StatusPausedColor
import com.quantavil.aniarc.core.designsystem.theme.StatusPausedLightColor
import com.quantavil.aniarc.core.designsystem.theme.StatusPlanningColor
import com.quantavil.aniarc.core.designsystem.theme.StatusPlanningLightColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Immutable
internal data class ChartDatum(
    val id: String,
    val label: String,
    val value: Float,
    val detailText: String,
    val secondaryScore: Float = 0f,
)

/**
 * Shared animated pill readout for interactive Compose Canvas charts.
 */
@Composable
internal fun ChartReadoutPill(
    text: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = text to highlighted,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "chartReadout",
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) { (label, active) ->
        Box(
            modifier = Modifier
                .clip(AniArcShapeTokens.Pill)
                .background(
                    if (active) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                )
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.tabular(),
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                color = if (active) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Theme-aware distinct palette for segmented ring / donut charts without hardcoded hexes in features.
 */
@Composable
private fun rememberDonutPalette(): List<Color> {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    return remember(scheme, isDark) {
        if (isDark) {
            listOf(
                scheme.primary,
                StatusCurrentColor,
                StatusPlanningColor,
                StatusPausedColor,
                StatusCompletedColor,
                StatusDroppedColor,
            )
        } else {
            listOf(
                scheme.primary,
                StatusCurrentLightColor,
                StatusPlanningLightColor,
                StatusPausedLightColor,
                StatusCompletedLightColor,
                StatusDroppedLightColor,
            )
        }
    }
}

/**
 * Interactive Radar / Spider chart for multi-axis genre profiles.
 * Falls back to [HorizontalMetricBar] list when fewer than 3 axes exist.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RadarMetricChart(
    items: List<ChartDatum>,
    maxValue: Float,
    accentColor: Color,
    tapHint: String,
    contentDescriptionText: String,
    modifier: Modifier = Modifier,
) {
    if (items.size < 3) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = modifier.fillMaxWidth(),
        ) {
            items.forEach { datum ->
                HorizontalMetricBar(
                    label = datum.label,
                    trailingText = datum.detailText,
                    ratio = (datum.value / maxValue.coerceAtLeast(1f)).coerceIn(0.06f, 1f),
                    barColor = accentColor,
                )
            }
        }
        return
    }

    var selectedIndex by remember(items) { mutableStateOf<Int?>(null) }
    val safeSelected = selectedIndex?.takeIf { it in items.indices }
    val currentItems by rememberUpdatedState(items)
    val safeMax = maxValue.coerceAtLeast(0.01f)

    val animatedRatios = items.mapIndexed { idx, datum ->
        animateFloatAsState(
            targetValue = (datum.value / safeMax).coerceIn(0.08f, 1f),
            animationSpec = ExpressiveMotion.spatialSpec(),
            label = "radarVertex_$idx",
        ).value
    }

    val ringColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val labelStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
    )
    val selectedLabelColor = accentColor
    val defaultLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val surfaceDotBorder = MaterialTheme.colorScheme.surfaceContainer
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val maxLabelWidthPx = remember(density) { with(density) { 80.dp.roundToPx() } }
    val measuredLabels = remember(
        items,
        safeSelected,
        labelStyle,
        selectedLabelColor,
        defaultLabelColor,
        textMeasurer,
        maxLabelWidthPx,
    ) {
        items.mapIndexed { i, datum ->
            val isSelected = safeSelected == i
            textMeasurer.measure(
                text = formatRadarAxisLabel(datum.label),
                style = labelStyle.copy(
                    color = if (isSelected) selectedLabelColor else defaultLabelColor,
                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                constraints = Constraints(maxWidth = maxLabelWidthPx),
            )
        }
    }

    val ringPath = remember { Path() }
    val dataPath = remember { Path() }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        val active = safeSelected?.let { items[it] }
        ChartReadoutPill(
            text = if (active != null) "${active.label} • ${active.detailText}" else tapHint,
            highlighted = active != null,
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .semantics { contentDescription = contentDescriptionText }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val count = currentItems.size
                        if (count < 3) return@detectTapGestures
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val dx = offset.x - center.x
                        val dy = offset.y - center.y
                        val dist = hypot(dx, dy)
                        if (dist < 14.dp.toPx()) {
                            selectedIndex = null
                            return@detectTapGestures
                        }
                        val angle = ((atan2(dy, dx) + PI / 2.0) + 2.0 * PI) % (2.0 * PI)
                        val sector = (2.0 * PI) / count
                        val nearest = ((angle + sector / 2.0) / sector).toInt() % count
                        selectedIndex = if (selectedIndex == nearest) null else nearest
                    }
                },
        ) {
            val count = items.size
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (size.minDimension / 2f) - 60.dp.toPx()
            if (radius <= 16f) return@Canvas
            val stepAngle = (2.0 * PI) / count

            fun pointAt(index: Int, r: Float): Offset {
                val angle = -PI / 2.0 + index * stepAngle
                return Offset(
                    x = center.x + (cos(angle) * r).toFloat(),
                    y = center.y + (sin(angle) * r).toFloat(),
                )
            }

            // Concentric polygon guide rings (25%, 50%, 75%, 100%).
            for (level in 1..4) {
                val ringR = radius * (level / 4f)
                ringPath.rewind()
                for (i in 0 until count) {
                    val pt = pointAt(i, ringR)
                    if (i == 0) ringPath.moveTo(pt.x, pt.y) else ringPath.lineTo(pt.x, pt.y)
                }
                ringPath.close()
                drawPath(
                    path = ringPath,
                    color = ringColor,
                    style = Stroke(width = if (level == 4) 1.5.dp.toPx() else 1.dp.toPx()),
                )
            }

            // Axis spokes.
            for (i in 0 until count) {
                drawLine(
                    color = ringColor,
                    start = center,
                    end = pointAt(i, radius),
                    strokeWidth = if (safeSelected == i) 2.dp.toPx() else 1.dp.toPx(),
                )
            }

            // Filled data polygon.
            dataPath.rewind()
            for (i in 0 until count) {
                val pt = pointAt(i, radius * animatedRatios[i])
                if (i == 0) dataPath.moveTo(pt.x, pt.y) else dataPath.lineTo(pt.x, pt.y)
            }
            dataPath.close()
            drawPath(
                path = dataPath,
                color = accentColor.copy(alpha = 0.24f),
            )
            drawPath(
                path = dataPath,
                color = accentColor,
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
            )

            // Data vertices + hoisted outer labels.
            for (i in 0 until count) {
                val isSelected = safeSelected == i
                val pt = pointAt(i, radius * animatedRatios[i])
                drawCircle(
                    color = surfaceDotBorder,
                    radius = if (isSelected) 7.dp.toPx() else 5.dp.toPx(),
                    center = pt,
                )
                drawCircle(
                    color = accentColor,
                    radius = if (isSelected) 5.dp.toPx() else 3.5.dp.toPx(),
                    center = pt,
                )

                val measured = measuredLabels[i]
                val angle = -PI / 2.0 + i * stepAngle
                val cosA = cos(angle).toFloat()
                val sinA = sin(angle).toFloat()
                val labelPos = pointAt(i, radius + 28.dp.toPx())
                val xAnchor = when {
                    cosA > 0.35f -> measured.size.width * 0.22f
                    cosA < -0.35f -> measured.size.width * 0.78f
                    else -> measured.size.width / 2f
                }
                val yAnchor = when {
                    sinA > 0.65f -> measured.size.height * 0.25f
                    sinA < -0.65f -> measured.size.height * 0.75f
                    else -> measured.size.height / 2f
                }
                val tx = (labelPos.x - xAnchor)
                    .coerceIn(0f, (size.width - measured.size.width).coerceAtLeast(0f))
                val ty = (labelPos.y - yAnchor)
                    .coerceIn(0f, (size.height - measured.size.height).coerceAtLeast(0f))
                drawText(measured, topLeft = Offset(tx, ty))
            }
        }

        // Accessible M3 FilterChips (48dp min touch target) for TalkBack & thumb inspection.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items.forEachIndexed { idx, datum ->
                val selected = safeSelected == idx
                FilterChip(
                    selected = selected,
                    onClick = { selectedIndex = if (selected) null else idx },
                    label = {
                        Text(
                            text = datum.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accentColor.copy(alpha = 0.18f),
                        selectedLabelColor = accentColor,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        selectedBorderColor = accentColor.copy(alpha = 0.45f),
                    ),
                )
            }
        }
    }
}

private fun formatRadarAxisLabel(raw: String): String = when (raw) {
    "Award Winning" -> "Awards"
    "Slice of Life" -> "Slice"
    "Boys Love" -> "BL"
    "Girls Love" -> "GL"
    "Avant Garde" -> "Avant-G."
    "Supernatural" -> "Supernat."
    "Psychological" -> "Psych."
    "Mahou Shoujo" -> "Magical"
    else -> raw
}

/**
 * Interactive Donut / Ring chart for format distribution, pairing a tap-to-inspect ring
 * with a clean vertical legend.
 */
@Composable
internal fun DonutBreakdownChart(
    items: List<ChartDatum>,
    totalLabel: String,
    otherLabel: String,
    contentDescriptionText: String,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val palette = rememberDonutPalette()
    val grouped = remember(items, otherLabel) {
        if (items.size <= 5) {
            items
        } else {
            val head = items.take(5)
            val tail = items.drop(5)
            val tailSum = tail.sumOf { it.value.toDouble() }.toFloat()
            head + ChartDatum(
                id = "__other__",
                label = otherLabel,
                value = tailSum,
                detailText = "${tailSum.roundToInt()}",
            )
        }
    }
    val total = remember(grouped) { grouped.sumOf { it.value.toDouble() }.toFloat().coerceAtLeast(1f) }
    var selectedIndex by remember(grouped) { mutableStateOf<Int?>(null) }
    val safeSelected = selectedIndex?.takeIf { it in grouped.indices }

    val sweepAngles = remember(grouped, total) {
        grouped.map { (it.value / total) * 360f }
    }
    val startAngles = remember(sweepAngles) {
        var acc = -90f
        sweepAngles.map { sweep ->
            val start = acc
            acc += sweep
            start
        }
    }
    val currentStartAngles by rememberUpdatedState(startAngles)
    val currentSweepAngles by rememberUpdatedState(sweepAngles)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(144.dp),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = contentDescriptionText }
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val dx = offset.x - center.x
                            val dy = offset.y - center.y
                            val dist = hypot(dx, dy)
                            val outerR = minOf(size.width, size.height).toFloat() / 2f
                            if (dist < outerR * 0.42f || dist > outerR * 1.05f) {
                                selectedIndex = null
                                return@detectTapGestures
                            }
                            val deg = (((atan2(dy, dx) * 180.0 / PI) + 90.0 + 360.0) % 360.0).toFloat()
                            val adjusted = deg - 90f
                            val hit = currentStartAngles.indices.firstOrNull { idx ->
                                val start = currentStartAngles[idx]
                                val sweep = currentSweepAngles[idx]
                                adjusted >= start && adjusted < start + sweep
                            }
                            selectedIndex = if (selectedIndex == hit) null else hit
                        }
                    },
            ) {
                val baseStroke = 20.dp.toPx()
                val activeStroke = 25.dp.toPx()
                val inset = activeStroke / 2f + 2.dp.toPx()
                val diameter = size.minDimension - inset * 2f
                val topLeft = Offset(inset, inset)
                val arcSize = Size(diameter, diameter)

                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = baseStroke),
                )

                val gap = if (grouped.size > 1) 3f else 0f
                grouped.forEachIndexed { idx, _ ->
                    val sweep = (sweepAngles[idx] - gap).coerceAtLeast(1.5f)
                    val isSelected = safeSelected == idx
                    val alpha = if (safeSelected == null || isSelected) 1f else 0.30f
                    drawArc(
                        color = palette[idx % palette.size].copy(alpha = alpha),
                        startAngle = startAngles[idx] + gap / 2f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(
                            width = if (isSelected) activeStroke else baseStroke,
                            cap = StrokeCap.Butt,
                        ),
                    )
                }
            }

            val active = safeSelected?.let { grouped[it] }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                Text(
                    text = if (active != null) {
                        "${((active.value * 100f) / total).roundToInt()}%"
                    } else {
                        total.roundToInt().toString()
                    },
                    style = MaterialTheme.typography.titleLarge.tabular(),
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = active?.label ?: totalLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.weight(1f),
        ) {
            grouped.forEachIndexed { idx, datum ->
                val isSelected = safeSelected == idx
                val pct = ((datum.value * 100f) / total).roundToInt()
                val rowAlpha = if (safeSelected == null || isSelected) 1f else 0.45f
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isSelected) {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            } else {
                                Color.Transparent
                            },
                        )
                        .selectable(
                            selected = isSelected,
                            role = Role.Button,
                            onClick = { selectedIndex = if (isSelected) null else idx },
                        )
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .semantics(mergeDescendants = true) {},
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(palette[idx % palette.size].copy(alpha = rowAlpha), CircleShape),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = datum.label,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = rowAlpha),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${datum.value.roundToInt()}",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = rowAlpha),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = rowAlpha),
                        textAlign = TextAlign.End,
                        modifier = Modifier.widthIn(min = 30.dp),
                    )
                }
            }
        }
    }
}

/**
 * Chronological vertical column chart with subtle mean-score dot-line trend overlay,
 * ideal for Release Eras (oldest -> newest).
 */
@Composable
internal fun TimelineColumnChart(
    items: List<ChartDatum>,
    tapHint: String,
    trendNote: String,
    contentDescriptionText: String,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    var selectedIndex by remember(items) { mutableStateOf<Int?>(null) }
    val safeSelected = selectedIndex?.takeIf { it in items.indices }
    val currentItems by rememberUpdatedState(items)

    val maxCount = items.maxOf { it.value }.coerceAtLeast(1f)
    val animatedHeights = items.mapIndexed { idx, datum ->
        animateFloatAsState(
            targetValue = (datum.value / maxCount).coerceIn(0.06f, 1f),
            animationSpec = ExpressiveMotion.spatialSpec(),
            label = "eraCol_$idx",
        ).value
    }
    val hasScores = items.any { it.secondaryScore > 0f }

    val columnColor = MaterialTheme.colorScheme.secondary
    val columnSelectedColor = MaterialTheme.colorScheme.primary
    val columnDimmedColor = MaterialTheme.colorScheme.secondaryContainer
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val trendColor = MaterialTheme.colorScheme.tertiary
    val surfaceBorder = MaterialTheme.colorScheme.surfaceContainer
    val trendPath = remember { Path() }
    val trendPoints = remember { mutableListOf<Offset>() }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        val active = safeSelected?.let { items[it] }
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            ChartReadoutPill(
                text = if (active != null) "${active.label} • ${active.detailText}" else tapHint,
                highlighted = active != null,
            )
            if (hasScores && active == null) {
                Text(
                    text = trendNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = trendColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .semantics { contentDescription = contentDescriptionText }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val count = currentItems.size
                        if (count == 0 || size.width <= 0) return@detectTapGestures
                        val slot = size.width.toFloat() / count
                        val idx = (offset.x / slot).toInt().coerceIn(0, count - 1)
                        selectedIndex = if (selectedIndex == idx) null else idx
                    }
                },
        ) {
            val count = items.size
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.56f).coerceIn(14.dp.toPx(), 44.dp.toPx())
            val corner = CornerRadius(8.dp.toPx(), 8.dp.toPx())
            val chartHeight = size.height

            trendPoints.clear()
            items.forEachIndexed { idx, datum ->
                val centerX = idx * slotWidth + slotWidth / 2f
                val left = centerX - barWidth / 2f

                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, 0f),
                    size = Size(barWidth, chartHeight),
                    cornerRadius = corner,
                )

                val colH = (animatedHeights[idx] * chartHeight).coerceAtLeast(8.dp.toPx())
                val color = when {
                    safeSelected == idx -> columnSelectedColor
                    safeSelected != null -> columnDimmedColor
                    else -> columnColor.copy(alpha = 0.85f)
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left, chartHeight - colH),
                    size = Size(barWidth, colH),
                    cornerRadius = corner,
                )

                if (datum.secondaryScore > 0f) {
                    val normY = 1f - (datum.secondaryScore / 10f).coerceIn(0.08f, 0.96f)
                    trendPoints.add(Offset(centerX, normY * chartHeight))
                }
            }

            if (trendPoints.size >= 2) {
                trendPath.rewind()
                for (idx in trendPoints.indices) {
                    val pt = trendPoints[idx]
                    if (idx == 0) trendPath.moveTo(pt.x, pt.y) else trendPath.lineTo(pt.x, pt.y)
                }
                drawPath(
                    path = trendPath,
                    color = trendColor,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            for (idx in trendPoints.indices) {
                val pt = trendPoints[idx]
                drawCircle(color = surfaceBorder, radius = 5.dp.toPx(), center = pt)
                drawCircle(color = trendColor, radius = 3.5.dp.toPx(), center = pt)
            }
        }

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            items.forEachIndexed { idx, datum ->
                val isSelected = safeSelected == idx
                Text(
                    text = datum.label,
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 24.dp)
                        .clickable { selectedIndex = if (isSelected) null else idx },
                )
            }
        }
    }
}

/**
 * Spring-animated ranked horizontal metric bar with merged semantics.
 */
@Composable
internal fun HorizontalMetricBar(
    label: String,
    trailingText: String,
    ratio: Float,
    barColor: Color,
    modifier: Modifier = Modifier,
    rank: Int? = null,
) {
    val animatedRatio by animateFloatAsState(
        targetValue = ratio.coerceIn(0.06f, 1f),
        animationSpec = ExpressiveMotion.effectsSpec(),
        label = "metricBar_$label",
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier.semantics(mergeDescendants = true) {},
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (rank != null) {
                Text(
                    text = "#$rank",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    fontWeight = FontWeight.ExtraBold,
                    color = barColor,
                    modifier = Modifier.widthIn(min = 24.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedRatio)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(barColor),
            )
        }
    }
}
