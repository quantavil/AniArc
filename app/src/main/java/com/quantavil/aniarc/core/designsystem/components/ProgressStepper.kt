package com.quantavil.aniarc.core.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.tabular

/**
 * Reusable expressive `[-] 8 / 12 [+]` pill stepper with tabular numerals, spring press feedback,
 * haptic ticks, optional direct edit tap, and >= 48.dp touch targets.
 */
@Composable
fun ProgressStepper(
    value: Int,
    maxValue: Int?,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
    minValue: Int = 0,
    labelPrefix: String? = null,
    onDirectEditClick: (() -> Unit)? = null,
    compact: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    val minusInteraction = remember { MutableInteractionSource() }
    val plusInteraction = remember { MutableInteractionSource() }
    val canDecrement = value > minValue
    val canIncrement = maxValue == null || value < maxValue

    val totalLabel = maxValue?.toString() ?: "?"
    val displayText = if (!labelPrefix.isNullOrBlank()) {
        "$labelPrefix $value / $totalLabel"
    } else {
        "$value / $totalLabel"
    }

    Surface(
        shape = AniArcShapeTokens.Pill,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp),
            modifier = Modifier.padding(horizontal = if (compact) 2.dp else 4.dp),
        ) {
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDecrement()
                },
                enabled = canDecrement,
                interactionSource = minusInteraction,
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .pressScale(minusInteraction, targetScale = 0.88f)
                    .semantics { contentDescription = "Decrease progress" },
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = null,
                    modifier = Modifier.size(if (compact) 18.dp else 20.dp),
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(AniArcShapeTokens.Pill)
                    .then(
                        if (onDirectEditClick != null) {
                            Modifier.clickable(onClick = onDirectEditClick)
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = if (compact) 8.dp else 14.dp),
            ) {
                Text(
                    text = displayText,
                    style = (if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall).tabular(),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }

            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onIncrement()
                },
                enabled = canIncrement,
                interactionSource = plusInteraction,
                modifier = Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .pressScale(plusInteraction, targetScale = 0.88f)
                    .semantics { contentDescription = "Increase progress" },
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(if (compact) 18.dp else 20.dp),
                )
            }
        }
    }
}
