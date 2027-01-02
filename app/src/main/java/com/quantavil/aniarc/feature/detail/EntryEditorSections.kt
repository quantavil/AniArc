package com.quantavil.aniarc.feature.detail

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ExpressiveChoicePills
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.formatStatusLabel
import com.quantavil.aniarc.core.designsystem.components.onStatusColor
import com.quantavil.aniarc.core.designsystem.components.rememberSyncedTextFieldState
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.ScoreFormat
import kotlin.math.roundToInt

private const val POINT_3_NEGATIVE = 25f
private const val POINT_3_NEUTRAL = 55f
private const val POINT_3_POSITIVE = 85f

internal fun scoreDescriptorRes(score: Int): Int = when (score.coerceIn(0, 10)) {
    1 -> R.string.editor_score_word_1
    2 -> R.string.editor_score_word_2
    3 -> R.string.editor_score_word_3
    4 -> R.string.editor_score_word_4
    5 -> R.string.editor_score_word_5
    6 -> R.string.editor_score_word_6
    7 -> R.string.editor_score_word_7
    8 -> R.string.editor_score_word_8
    9 -> R.string.editor_score_word_9
    10 -> R.string.editor_score_word_10
    else -> R.string.editor_score_unrated
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun EditorScoreSection(
    scoreFormat: ScoreFormat,
    scoreRaw: Float,
    onScoreRawChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val normalizedRaw = scoreRaw.coerceIn(0f, 100f)
    val malInt10 = ScoreFormat.toMalInt10(normalizedRaw.takeIf { it > 0f })
    val scoreWord = stringResource(scoreDescriptorRes(malInt10))
    val formattedValue = scoreFormat.formatScore100(normalizedRaw.takeIf { it > 0f })
    val scoreSummary = if (normalizedRaw <= 0f || formattedValue.isEmpty()) {
        scoreWord
    } else {
        stringResource(R.string.editor_score_summary_formatted, formattedValue, scoreWord)
    }

    EditorSection(
        title = stringResource(R.string.editor_score_label),
        hint = scoreSummary,
        hintHighlight = true,
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                if (scoreFormat == ScoreFormat.POINT_3) {
                    Point3ScoreRow(
                        scoreRaw = normalizedRaw,
                        scoreWord = scoreWord,
                        onSelect = { next ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onScoreRawChange(next)
                        },
                    )
                } else {
                    val maxSliderValue = when (scoreFormat) {
                        ScoreFormat.POINT_100 -> 100f

                        ScoreFormat.POINT_5 -> 5f

                        ScoreFormat.POINT_10_DECIMAL,
                        ScoreFormat.POINT_10,
                        ScoreFormat.POINT_3,
                        -> 10f
                    }
                    val sliderSteps = when (scoreFormat) {
                        ScoreFormat.POINT_100 -> 0

                        ScoreFormat.POINT_10_DECIMAL -> 0

                        ScoreFormat.POINT_5 -> 4

                        ScoreFormat.POINT_10,
                        ScoreFormat.POINT_3,
                        -> 9
                    }
                    val outOfLabel = stringResource(
                        when (scoreFormat) {
                            ScoreFormat.POINT_100 -> R.string.editor_score_out_of_100

                            ScoreFormat.POINT_5 -> R.string.editor_score_out_of_5

                            ScoreFormat.POINT_10_DECIMAL,
                            ScoreFormat.POINT_10,
                            ScoreFormat.POINT_3,
                            -> R.string.editor_score_out_of
                        },
                    )
                    val displayNumber = if (normalizedRaw <= 0f || formattedValue.isEmpty()) "—" else formattedValue
                    val mappedSliderValue = when (scoreFormat) {
                        ScoreFormat.POINT_100 -> normalizedRaw.roundToInt().toFloat()

                        ScoreFormat.POINT_10_DECIMAL -> (normalizedRaw / 10f)

                        ScoreFormat.POINT_5 -> (normalizedRaw / 20f).roundToInt().toFloat()

                        ScoreFormat.POINT_10,
                        ScoreFormat.POINT_3,
                        -> (normalizedRaw / 10f).roundToInt().toFloat()
                    }.coerceIn(0f, maxSliderValue)

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = displayNumber,
                                style = MaterialTheme.typography.headlineMedium.tabular(),
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = outOfLabel,
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                        Text(
                            text = scoreWord,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }

                    val sliderState = remember(scoreFormat) {
                        SliderState(
                            mappedSliderValue,
                            sliderSteps,
                            0f..maxSliderValue,
                        )
                    }
                    LaunchedEffect(mappedSliderValue) {
                        if (kotlin.math.abs(sliderState.value - mappedSliderValue) > 0.01f) {
                            sliderState.value = mappedSliderValue
                        }
                    }
                    Slider(
                        state = sliderState,
                        onValueChange = { raw ->
                            sliderState.value = raw
                            val nextRaw = when (scoreFormat) {
                                ScoreFormat.POINT_100 -> raw.roundToInt().coerceIn(0, 100).toFloat()

                                ScoreFormat.POINT_10_DECIMAL -> (raw * 10f).roundToInt().coerceIn(0, 100).toFloat()

                                ScoreFormat.POINT_5 -> (raw.roundToInt().coerceIn(0, 5) * 20).toFloat()

                                ScoreFormat.POINT_10,
                                ScoreFormat.POINT_3,
                                -> (raw.roundToInt().coerceIn(0, 10) * 10).toFloat()
                            }
                            if (nextRaw != normalizedRaw) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onScoreRawChange(nextRaw)
                            }
                        },
                        thumb = {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .border(
                                        width = 2.5.dp,
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        shape = CircleShape,
                                    ),
                            )
                        },
                        track = { state ->
                            val fraction = (state.value / maxSliderValue).coerceIn(0f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(AniArcShapeTokens.Pill)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            ) {
                                if (fraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(fraction)
                                            .clip(AniArcShapeTokens.Pill)
                                            .background(MaterialTheme.colorScheme.primary),
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun Point3ScoreRow(scoreRaw: Float, scoreWord: String, onSelect: (Float) -> Unit) {
    val active = when {
        scoreRaw <= 0f -> null
        scoreRaw >= 75f -> POINT_3_POSITIVE
        scoreRaw >= 35f -> POINT_3_NEUTRAL
        else -> POINT_3_NEGATIVE
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            listOf(
                POINT_3_NEGATIVE to ":(",
                POINT_3_NEUTRAL to ":|",
                POINT_3_POSITIVE to ":)",
            ).forEach { (value, label) ->
                val selected = active == value
                Surface(
                    shape = AniArcShapeTokens.Pill,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    contentColor = if (selected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(AniArcShapeTokens.Pill)
                        .clickable {
                            onSelect(if (selected) 0f else value)
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }
        }
        Text(
            text = scoreWord,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun EditorBannerHeader(
    malId: Int,
    title: String,
    bannerUrl: String?,
    posterUrl: String?,
    coverAccentHex: Int?,
    status: ListStatus,
    mediaType: MediaType,
    progress: Int,
    totalUnits: Int?,
    onDismiss: () -> Unit,
) {
    val sheetBg = MaterialTheme.colorScheme.surfaceContainerLow
    val isDark = sheetBg.luminance() < 0.5f
    val statusTextColor = if (isDark) statusColor(status) else MaterialTheme.colorScheme.onSurfaceVariant
    val statusLabel = formatStatusLabel(status, mediaType)
    val unknownTotal = stringResource(R.string.detail_unknown_total)
    val subtitle = if (totalUnits != null && totalUnits > 0) {
        val pct = ((progress.toFloat() / totalUnits.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        stringResource(R.string.editor_header_subtitle, statusLabel, progress, totalUnits.toString(), pct)
    } else {
        stringResource(R.string.editor_header_subtitle_no_total, statusLabel, progress, unknownTotal)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(136.dp)
            .clipToBounds(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val topScrim = Brush.verticalGradient(
                        0f to HeroScrimEnd.copy(alpha = 0.28f),
                        0.32f to Color.Transparent,
                        startY = 0f,
                        endY = size.height,
                    )
                    val bottomMelt = Brush.verticalGradient(
                        0.08f to Color.Transparent,
                        0.52f to sheetBg.copy(alpha = 0.42f),
                        0.96f to sheetBg,
                        startY = 0f,
                        endY = size.height,
                    )
                    onDrawWithContent {
                        drawContent()
                        drawRect(brush = bottomMelt)
                        drawRect(brush = topScrim)
                    }
                },
        ) {
            if (!bannerUrl.isNullOrBlank()) {
                AsyncImage(
                    model = bannerUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                MediaArtwork(
                    malId = malId,
                    imageUrl = posterUrl,
                    contentDescription = null,
                    coverAccentHex = coverAccentHex,
                    isHero = true,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Overlay drag handle
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp)
                .size(width = 38.dp, height = 4.dp)
                .clip(AniArcShapeTokens.Pill)
                .background(OnScrimColor.copy(alpha = 0.72f)),
        )

        // Overlay close button (48dp touch target around 34dp visual badge)
        val closeCd = stringResource(R.string.action_close)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 5.dp, end = 7.dp)
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onDismiss)
                .semantics { contentDescription = closeCd },
        ) {
            Surface(
                shape = CircleShape,
                color = HeroScrimEnd.copy(alpha = 0.50f),
                contentColor = OnScrimColor,
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Title + semantic progress subtitle resting on the melted surface
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, bottom = 8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium.tabular(),
                fontWeight = FontWeight.Bold,
                color = statusTextColor,
                maxLines = 1,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
internal fun EditorStatusPillRow(selectedStatus: ListStatus, mediaType: MediaType, onSelect: (ListStatus) -> Unit) {
    ExpressiveChoicePills(
        options = ListStatus.entries,
        selected = selectedStatus,
        label = { formatStatusLabel(it, mediaType) },
        onSelect = onSelect,
        contentPadding = PaddingValues(0.dp),
        accentFor = { statusColor(it) },
        accentContentFor = { onStatusColor(it) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun FillMeterProgressPill(
    value: Int,
    textValue: String,
    maxValue: Int?,
    onValueChange: (Int) -> Unit,
    onTextChange: (String) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var isEditing by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val unknownTotal = stringResource(R.string.detail_unknown_total)
    val maxLabel = maxValue?.toString() ?: unknownTotal
    val targetFraction = if (maxValue != null && maxValue > 0) {
        (value.toFloat() / maxValue.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val fillFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = ExpressiveMotion.spatialSpec(),
        label = "fillMeterFraction",
    )
    val canDecrement = value > 0
    val canIncrement = maxValue == null || value < maxValue
    val fillColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f)
    val minusCd = stringResource(R.string.detail_action_minus_one_cd)
    val plusCd = stringResource(R.string.detail_action_plus_one)

    LaunchedEffect(isEditing) {
        if (isEditing) {
            focusRequester.requestFocus()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(AniArcShapeTokens.Pill)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
                shape = AniArcShapeTokens.Pill,
            ),
    ) {
        if (fillFraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fillFraction)
                    .background(fillColor),
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(54.dp)
                    .fillMaxHeight()
                    .clickable(enabled = canDecrement) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isEditing = false
                        onValueChange((value - 1).coerceAtLeast(0))
                    }
                    .semantics { contentDescription = minusCd },
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (canDecrement) 1f else 0.35f),
                    modifier = Modifier.size(20.dp),
                )
            }

            VerticalDivider(
                color = dividerColor,
                modifier = Modifier.fillMaxHeight(),
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(enabled = !isEditing) { isEditing = true },
            ) {
                if (isEditing) {
                    var hadFocus by remember { mutableStateOf(false) }
                    val progressFieldState = rememberSyncedTextFieldState(
                        value = textValue,
                        onValueChange = onTextChange,
                    )
                    BasicTextField(
                        state = progressFieldState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        inputTransformation = InputTransformation {
                            if (!asCharSequence().all { it.isDigit() }) {
                                revertAllChanges()
                            }
                        },
                        textStyle = MaterialTheme.typography.titleMedium.tabular().copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        onKeyboardAction = { isEditing = false },
                        modifier = Modifier
                            .width(72.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                            .focusRequester(focusRequester)
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    hadFocus = true
                                } else if (hadFocus) {
                                    isEditing = false
                                }
                            },
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = value.toString(),
                            style = MaterialTheme.typography.titleMedium.tabular(),
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "/ $maxLabel",
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            VerticalDivider(
                color = dividerColor,
                modifier = Modifier.fillMaxHeight(),
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(54.dp)
                    .fillMaxHeight()
                    .clickable(enabled = canIncrement) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isEditing = false
                        val next = value + 1
                        onValueChange(if (maxValue != null) next.coerceAtMost(maxValue) else next)
                    }
                    .semantics { contentDescription = plusCd },
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = if (canIncrement) 1f else 0.35f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
internal fun InlineDateCard(
    label: String,
    value: String,
    today: String,
    isError: Boolean,
    onValueChange: (String) -> Unit,
    onTodayClick: () -> Unit,
    onClearClick: () -> Unit,
    onPickDateClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isToday = value.trim() == today
    val borderColor = when {
        isError -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(0.dp),
            modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isError) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onTodayClick),
                    ) {
                        Text(
                            text = stringResource(R.string.editor_today),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isToday) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (isToday) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        Color.Transparent
                                    },
                                )
                                .padding(horizontal = 5.dp, vertical = 2.dp),
                        )
                    }
                    if (value.isNotEmpty()) {
                        val clearCd = stringResource(R.string.editor_clear_date)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onClearClick)
                                .semantics { contentDescription = clearCd },
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    val dateFieldState = rememberSyncedTextFieldState(
                        value = value,
                        onValueChange = onValueChange,
                    )
                    BasicTextField(
                        state = dateFieldState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = MaterialTheme.typography.bodySmall.tabular().copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Done,
                        ),
                        decorator = { innerTextField ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (dateFieldState.text.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.editor_date_placeholder),
                                        style = MaterialTheme.typography.bodySmall.tabular(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        maxLines = 1,
                                    )
                                }
                                innerTextField()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                val pickCd = stringResource(R.string.editor_pick_date_cd)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onPickDateClick)
                        .semantics { contentDescription = pickCd },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            if (isError) {
                Text(
                    text = stringResource(R.string.editor_date_invalid),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
        }
    }
}

@Composable
internal fun CompactCountStepper(value: Int, onDecrement: () -> Unit, onIncrement: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val canDecrement = value > 0
    val canIncrement = value < 999
    val minusCd = stringResource(R.string.detail_action_minus_one_cd)
    val plusCd = stringResource(R.string.detail_action_plus_one)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(enabled = canDecrement) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDecrement()
                }
                .semantics { contentDescription = minusCd },
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (canDecrement) 1f else 0.35f),
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleSmall.tabular(),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(enabled = canIncrement) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onIncrement()
                }
                .semantics { contentDescription = plusCd },
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (canIncrement) 1f else 0.35f),
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun EditorSection(
    title: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    hintHighlight: Boolean = false,
    content: @Composable () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!hint.isNullOrBlank()) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (hintHighlight) FontWeight.Bold else FontWeight.Medium,
                    color = if (hintHighlight) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
        content()
    }
}
