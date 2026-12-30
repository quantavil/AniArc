package com.quantavil.aniarc.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.StatusCompletedColor
import com.quantavil.aniarc.core.designsystem.theme.StatusCompletedLightColor
import com.quantavil.aniarc.core.designsystem.theme.StatusCurrentColor
import com.quantavil.aniarc.core.designsystem.theme.StatusCurrentLightColor
import com.quantavil.aniarc.core.designsystem.theme.StatusDroppedColor
import com.quantavil.aniarc.core.designsystem.theme.StatusDroppedLightColor
import com.quantavil.aniarc.core.designsystem.theme.StatusOnVibrantColor
import com.quantavil.aniarc.core.designsystem.theme.StatusPausedColor
import com.quantavil.aniarc.core.designsystem.theme.StatusPausedLightColor
import com.quantavil.aniarc.core.designsystem.theme.StatusPlanningColor
import com.quantavil.aniarc.core.designsystem.theme.StatusPlanningLightColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import java.util.Locale

@Composable
fun statusColor(status: ListStatus): Color {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (isDark) {
        when (status) {
            ListStatus.CURRENT -> StatusCurrentColor
            ListStatus.PLANNING -> StatusPlanningColor
            ListStatus.COMPLETED -> StatusCompletedColor
            ListStatus.PAUSED -> StatusPausedColor
            ListStatus.DROPPED -> StatusDroppedColor
        }
    } else {
        when (status) {
            ListStatus.CURRENT -> StatusCurrentLightColor
            ListStatus.PLANNING -> StatusPlanningLightColor
            ListStatus.COMPLETED -> StatusCompletedLightColor
            ListStatus.PAUSED -> StatusPausedLightColor
            ListStatus.DROPPED -> StatusDroppedLightColor
        }
    }
}

@Composable
fun onStatusColor(status: ListStatus): Color = if (statusColor(status).luminance() > 0.22f) StatusOnVibrantColor else OnScrimColor

@Composable
fun ratingBandColor(score: Int): Color {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (isDark) {
        when {
            score >= 9 -> StatusCurrentColor
            score >= 7 -> StatusPlanningColor
            score >= 5 -> StatusPausedColor
            else -> StatusDroppedColor
        }
    } else {
        when {
            score >= 9 -> StatusCurrentLightColor
            score >= 7 -> StatusPlanningLightColor
            score >= 5 -> StatusPausedLightColor
            else -> StatusDroppedLightColor
        }
    }
}

@Composable
fun onRatingBandColor(score: Int): Color = if (ratingBandColor(score).luminance() > 0.22f) StatusOnVibrantColor else OnScrimColor

fun formatStatusLabel(status: ListStatus, type: MediaType): String = when (status) {
    ListStatus.CURRENT -> if (type == MediaType.ANIME) "Watching" else "Reading"
    ListStatus.PLANNING -> if (type == MediaType.ANIME) "Plan to Watch" else "Plan to Read"
    ListStatus.COMPLETED -> "Completed"
    ListStatus.PAUSED -> "On Hold"
    ListStatus.DROPPED -> "Dropped"
}

fun formatScore(score: Float): String = String.format(Locale.US, "%.2f", score)

fun formatSignedDelta(value: Float, decimals: Int = 2): String {
    val sign = if (value >= 0f) "+" else ""
    return String.format(Locale.US, "%s%.${decimals}f", sign, value)
}

/**
 * Formats raw format tokens (e.g., "MOVIE", "LIGHT_NOVEL", "TV") into readable labels.
 */
fun formatMediaFormatLabel(raw: String): String {
    val normalized = raw.trim()
    if (normalized.isEmpty()) return normalized
    return when (normalized.uppercase(Locale.US)) {
        "TV", "OVA", "ONA", "PV", "CM" -> normalized.uppercase(Locale.US)

        else ->
            normalized
                .replace('_', ' ')
                .lowercase(Locale.US)
                .split(' ')
                .filter { it.isNotEmpty() }
                .joinToString(" ") { word ->
                    word.replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
                    }
                }
    }
}

fun formatProgressText(
    progress: Int,
    totalUnits: Int?,
    mediaType: MediaType,
    includePrefix: Boolean = true,
    spacedSlash: Boolean = false,
): String {
    val totalLabel = totalUnits?.toString() ?: "?"
    val separator = if (spacedSlash) " / " else "/"
    val counts = "$progress$separator$totalLabel"
    if (!includePrefix) return counts
    val prefix = if (mediaType == MediaType.ANIME) "Ep" else "Ch"
    return "$prefix $counts"
}

fun formatAiringCountdown(
    nextEp: Int?,
    nextAiringSec: Long?,
    nowSec: Long = System.currentTimeMillis() / 1000L,
): String? {
    if (nextAiringSec == null) return null
    val remaining = nextAiringSec - nowSec
    if (remaining <= 0L) return null

    val days = remaining / 86_400L
    val hours = (remaining % 86_400L) / 3_600L
    val minutes = (remaining % 3_600L) / 60L

    val timePart = when {
        days > 0L -> "${days}d ${hours}h"
        hours > 0L -> "${hours}h ${minutes}m"
        minutes > 0L -> "${minutes}m"
        else -> "<1m"
    }
    return if (nextEp != null) "Ep $nextEp • $timePart" else timePart
}

@Composable
fun ScoreBadge(
    score: Float,
    modifier: Modifier = Modifier,
    compact: Boolean = true,
    onScrim: Boolean = true,
) {
    val container = if (onScrim) {
        HeroScrimEnd.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val content = if (onScrim) OnScrimColor else MaterialTheme.colorScheme.onSurface
    val starTint = if (onScrim) StatusPausedColor else MaterialTheme.colorScheme.primary

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier
            .clip(AniArcShapeTokens.Pill)
            .background(container)
            .padding(
                horizontal = if (compact) 7.dp else 9.dp,
                vertical = if (compact) 3.dp else 4.dp,
            ),
    ) {
        Icon(
            imageVector = Icons.Rounded.Star,
            contentDescription = null,
            tint = starTint,
            modifier = Modifier.size(if (compact) 11.dp else 13.dp),
        )
        Text(
            text = formatScore(score),
            style = (if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium).tabular(),
            fontWeight = FontWeight.SemiBold,
            color = content,
            maxLines = 1,
        )
    }
}

@Composable
fun UserScoreBadge(
    score: Int,
    modifier: Modifier = Modifier,
    compact: Boolean = true,
    colorCoded: Boolean = true,
) {
    if (score <= 0) return
    val container = if (colorCoded) {
        ratingBandColor(score).copy(alpha = 0.96f)
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f)
    }
    val content = if (colorCoded) {
        onRatingBandColor(score)
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .clip(AniArcShapeTokens.Pill)
            .background(container)
            .padding(
                horizontal = if (compact) 7.dp else 9.dp,
                vertical = if (compact) 3.dp else 4.dp,
            ),
    ) {
        Icon(
            imageVector = Icons.Rounded.Star,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(if (compact) 11.dp else 13.dp),
        )
        Text(
            text = score.toString(),
            style = (if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium).tabular(),
            fontWeight = FontWeight.Bold,
            color = content,
            maxLines = 1,
        )
    }
}

@Composable
fun StatusBadge(
    status: ListStatus,
    mediaType: MediaType,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onScrim: Boolean = false,
) {
    val accent = statusColor(status)
    val container = if (onScrim) {
        HeroScrimEnd.copy(alpha = 0.80f)
    } else {
        accent.copy(alpha = 0.16f)
    }
    val textColor = if (onScrim) OnScrimColor else MaterialTheme.colorScheme.onSurface

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
            .clip(AniArcShapeTokens.Pill)
            .background(container)
            .padding(
                horizontal = if (compact) 7.dp else 10.dp,
                vertical = if (compact) 3.dp else 4.dp,
            ),
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 6.dp else 7.dp)
                .clip(CircleShape)
                .background(accent),
        )
        Text(
            text = formatStatusLabel(status, mediaType),
            style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun AiringCountdownPill(
    nextEpisodeNumber: Int?,
    nextAiringAtEpochSec: Long?,
    modifier: Modifier = Modifier,
    nowEpochSec: Long = System.currentTimeMillis() / 1000L,
    onScrim: Boolean = false,
    compact: Boolean = false,
) {
    val label = formatAiringCountdown(nextEpisodeNumber, nextAiringAtEpochSec, nowEpochSec) ?: return
    val container = if (onScrim) {
        HeroScrimEnd.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val content = if (onScrim) OnScrimColor else MaterialTheme.colorScheme.onTertiaryContainer

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(AniArcShapeTokens.Pill)
            .background(container)
            .padding(
                horizontal = if (compact) 7.dp else 10.dp,
                vertical = if (compact) 3.dp else 5.dp,
            ),
    ) {
        Icon(
            imageVector = Icons.Rounded.Schedule,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(if (compact) 11.dp else 13.dp),
        )
        Text(
            text = label,
            style = (if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium).tabular(),
            fontWeight = FontWeight.SemiBold,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun FormatChipPill(
    label: String,
    modifier: Modifier = Modifier,
    onScrim: Boolean = false,
) {
    if (label.isBlank()) return
    val container = if (onScrim) {
        OnScrimColor.copy(alpha = 0.18f)
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val content = if (onScrim) OnScrimColor else MaterialTheme.colorScheme.onSecondaryContainer

    Text(
        text = label.uppercase(Locale.US),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = content,
        maxLines = 1,
        modifier = modifier
            .clip(AniArcShapeTokens.Chip)
            .background(container)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

@Composable
fun PendingSyncDot(
    modifier: Modifier = Modifier,
    size: Dp = 8.dp,
    borderColor: Color = MaterialTheme.colorScheme.surface,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.tertiary)
            .border(width = 1.dp, color = borderColor, shape = CircleShape)
            .semantics { contentDescription = "Pending sync" },
    )
}

@Composable
fun OfflineBannerPill(
    modifier: Modifier = Modifier,
    message: String = "Offline — showing saved data",
) {
    Surface(
        shape = AniArcShapeTokens.Pill,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
