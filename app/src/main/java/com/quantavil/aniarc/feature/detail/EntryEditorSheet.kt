package com.quantavil.aniarc.feature.detail

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.DateFormatters
import com.quantavil.aniarc.core.designsystem.components.ExpressiveChoicePills
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.formatStatusLabel
import com.quantavil.aniarc.core.designsystem.components.onStatusColor
import com.quantavil.aniarc.core.designsystem.components.pressScale
import com.quantavil.aniarc.core.designsystem.components.rememberSyncedTextFieldState
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.UserEntry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeParseException
import kotlin.math.roundToInt

private fun isValidCalendarDate(raw: String): Boolean {
    val candidate = raw.trim()
    if (candidate.isEmpty()) return true
    return try {
        LocalDate.parse(candidate, DateFormatters.STRICT_ISO_DATE)
        true
    } catch (_: DateTimeParseException) {
        false
    }
}

private fun parseIsoToUtcMillis(raw: String): Long? = try {
    LocalDate.parse(raw.trim(), DateFormatters.STRICT_ISO_DATE)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()
} catch (_: DateTimeParseException) {
    null
}

private fun formatUtcMillisToIso(epochMillis: Long): String = Instant
    .ofEpochMilli(epochMillis)
    .atZone(ZoneOffset.UTC)
    .toLocalDate()
    .format(DateFormatters.STRICT_ISO_DATE)

private fun scoreDescriptorRes(score: Int): Int = when (score.coerceIn(0, 10)) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryEditorSheet(
    media: MediaItem,
    entry: UserEntry,
    displayTitle: String,
    onSave: (UserEntry) -> Unit,
    onRequestDelete: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    bannerUrl: String? = null,
    posterUrl: String? = null,
    coverAccentHex: Int? = null,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        EntryEditorSheetContent(
            media = media,
            entry = entry,
            displayTitle = displayTitle,
            bannerUrl = bannerUrl,
            posterUrl = posterUrl,
            coverAccentHex = coverAccentHex,
            onSave = onSave,
            onRequestDelete = onRequestDelete,
            onDismiss = onDismiss,
        )
    }
}

private enum class ActiveDatePicker {
    START,
    FINISH,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun EntryEditorSheetContent(
    media: MediaItem,
    entry: UserEntry,
    displayTitle: String,
    bannerUrl: String?,
    posterUrl: String?,
    coverAccentHex: Int?,
    onSave: (UserEntry) -> Unit,
    onRequestDelete: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val today = remember { LocalDate.now().format(DateFormatters.STRICT_ISO_DATE) }

    val stateKey = arrayOf<Any>(entry.mediaKey, entry.mediaType.name, entry.provider.id)
    var status by rememberSaveable(*stateKey) { mutableStateOf(entry.status) }
    var progress by rememberSaveable(*stateKey) { mutableIntStateOf(entry.progress) }
    var progressText by rememberSaveable(*stateKey) { mutableStateOf(entry.progress.toString()) }
    var volumesProgress by rememberSaveable(*stateKey) { mutableIntStateOf(entry.volumesProgress) }
    var volumesText by rememberSaveable(*stateKey) { mutableStateOf(entry.volumesProgress.toString()) }
    var score by rememberSaveable(*stateKey) { mutableIntStateOf(entry.score) }
    var startDate by rememberSaveable(*stateKey) { mutableStateOf(entry.startDate.orEmpty()) }
    var finishDate by rememberSaveable(*stateKey) { mutableStateOf(entry.finishDate.orEmpty()) }
    var repeatCount by rememberSaveable(*stateKey) { mutableIntStateOf(entry.repeatCount) }
    var notes by rememberSaveable(*stateKey) { mutableStateOf(entry.notes.orEmpty()) }
    var activeDatePicker by remember { mutableStateOf<ActiveDatePicker?>(null) }

    val startDateError = startDate.isNotBlank() && !isValidCalendarDate(startDate)
    val finishDateError = finishDate.isNotBlank() && !isValidCalendarDate(finishDate)
    val canSave = !startDateError && !finishDateError

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        // Melted 16:9 Banner Header
        EditorBannerHeader(
            malId = media.malId,
            title = displayTitle,
            bannerUrl = bannerUrl,
            posterUrl = posterUrl,
            coverAccentHex = coverAccentHex,
            status = status,
            mediaType = media.mediaType,
            progress = progress,
            totalUnits = media.totalUnits,
            onDismiss = onDismiss,
        )

        // Scrollable editor form body
        Column(
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            // Soft Tinted Status Pills (single inline row, no dots)
            EditorSection(title = stringResource(R.string.editor_status_label)) {
                EditorStatusPillRow(
                    selectedStatus = status,
                    mediaType = media.mediaType,
                    onSelect = { option ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        status = option
                        if (option == ListStatus.COMPLETED) {
                            media.totalUnits?.takeIf { it > 0 }?.let { total ->
                                progress = total
                                progressText = total.toString()
                            }
                            if (media.mediaType == MediaType.MANGA) {
                                media.totalVolumes?.takeIf { it > 0 }?.let { totalVol ->
                                    volumesProgress = totalVol
                                    volumesText = totalVol.toString()
                                }
                            }
                        }
                    },
                )
            }

            // Fill-Meter Pill Progress (tap center # to type)
            val progressTitle = stringResource(
                if (media.mediaType == MediaType.ANIME) {
                    R.string.editor_progress_label
                } else {
                    R.string.editor_chapters_label
                },
            )
            EditorSection(
                title = progressTitle,
                hint = stringResource(R.string.editor_tap_to_type),
            ) {
                FillMeterProgressPill(
                    value = progress,
                    textValue = progressText,
                    maxValue = media.totalUnits?.takeIf { it > 0 },
                    onValueChange = { next ->
                        progress = next
                        progressText = next.toString()
                    },
                    onTextChange = { raw ->
                        val digits = raw.filter { it.isDigit() }
                        progressText = digits
                        digits.toIntOrNull()?.let { parsed ->
                            val max = media.totalUnits?.takeIf { it > 0 }
                            progress = parsed.coerceIn(0, max ?: Int.MAX_VALUE)
                        }
                    },
                )
            }

            // Volumes progress (Manga only)
            if (media.mediaType == MediaType.MANGA) {
                EditorSection(
                    title = stringResource(R.string.editor_volumes_label),
                    hint = stringResource(R.string.editor_tap_to_type),
                ) {
                    FillMeterProgressPill(
                        value = volumesProgress,
                        textValue = volumesText,
                        maxValue = media.totalVolumes?.takeIf { it > 0 },
                        onValueChange = { next ->
                            volumesProgress = next
                            volumesText = next.toString()
                        },
                        onTextChange = { raw ->
                            val digits = raw.filter { it.isDigit() }
                            volumesText = digits
                            digits.toIntOrNull()?.let { parsed ->
                                val max = media.totalVolumes?.takeIf { it > 0 }
                                volumesProgress = parsed.coerceIn(0, max ?: Int.MAX_VALUE)
                            }
                        },
                    )
                }
            }

            // Rating Slider + Word
            val scoreWord = stringResource(scoreDescriptorRes(score))
            val scoreSummary = if (score == 0) {
                scoreWord
            } else {
                stringResource(R.string.editor_score_summary, score, scoreWord)
            }
            EditorSection(
                title = stringResource(R.string.editor_score_label),
                hint = scoreSummary,
                hintHighlight = true,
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
                                    text = if (score == 0) "—" else score.toString(),
                                    style = MaterialTheme.typography.headlineMedium.tabular(),
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = stringResource(R.string.editor_score_out_of),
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
                        val sliderState = remember {
                            SliderState(
                                score.toFloat(),
                                9,
                                0f..10f,
                            )
                        }
                        LaunchedEffect(score) {
                            if (sliderState.value.roundToInt() != score) {
                                sliderState.value = score.toFloat()
                            }
                        }
                        Slider(
                            state = sliderState,
                            onValueChange = { raw ->
                                sliderState.value = raw
                                val next = raw.roundToInt().coerceIn(0, 10)
                                if (next != score) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    score = next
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
                                val fraction = (state.value / 10f).coerceIn(0f, 1f)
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

            // Inline 2-column Start & Finish Dates (always expanded)
            EditorSection(title = stringResource(R.string.editor_dates_label)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    InlineDateCard(
                        label = stringResource(R.string.editor_start_short),
                        value = startDate,
                        today = today,
                        isError = startDateError,
                        onValueChange = { startDate = it },
                        onTodayClick = { startDate = today },
                        onClearClick = { startDate = "" },
                        onPickDateClick = { activeDatePicker = ActiveDatePicker.START },
                        modifier = Modifier.weight(1f),
                    )
                    InlineDateCard(
                        label = stringResource(R.string.editor_finish_short),
                        value = finishDate,
                        today = today,
                        isError = finishDateError,
                        onValueChange = { finishDate = it },
                        onTodayClick = { finishDate = today },
                        onClearClick = { finishDate = "" },
                        onPickDateClick = { activeDatePicker = ActiveDatePicker.FINISH },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Rewatch / Reread count stepper
            val repeatLabel = stringResource(
                if (media.mediaType == MediaType.ANIME) {
                    R.string.editor_rewatch_label
                } else {
                    R.string.editor_reread_label
                },
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = repeatLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                CompactCountStepper(
                    value = repeatCount,
                    onDecrement = { repeatCount = (repeatCount - 1).coerceAtLeast(0) },
                    onIncrement = { repeatCount = (repeatCount + 1).coerceAtMost(999) },
                )
            }

            // Personal Notes (always expanded)
            EditorSection(title = stringResource(R.string.editor_notes_label)) {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = {
                        Text(stringResource(R.string.editor_notes_placeholder))
                    },
                    minLines = 1,
                    maxLines = 4,
                    shape = AniArcShapeTokens.PosterCard,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Sticky Footer: error-tinted Trash icon button beside Save pill
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                val deleteCd = stringResource(R.string.editor_delete_cd)
                val deleteInteraction = remember { MutableInteractionSource() }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    contentColor = MaterialTheme.colorScheme.error,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .size(48.dp)
                        .pressScale(deleteInteraction, targetScale = 0.92f)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = deleteInteraction,
                            indication = null,
                            onClick = onRequestDelete,
                        )
                        .semantics { contentDescription = deleteCd }
                        .testTag("editor_delete_btn"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Button(
                    onClick = {
                        val maxUnits = media.totalUnits?.takeIf { it > 0 }
                        val rawProgress = progressText.toIntOrNull() ?: progress
                        val finalProgress = rawProgress.coerceIn(0, maxUnits ?: Int.MAX_VALUE)
                        val maxVols = media.totalVolumes?.takeIf { it > 0 }
                        val rawVols = volumesText.toIntOrNull() ?: volumesProgress
                        val finalVolumes = rawVols.coerceIn(0, maxVols ?: Int.MAX_VALUE)
                        onSave(
                            entry.copy(
                                status = status,
                                progress = finalProgress,
                                volumesProgress = finalVolumes,
                                score = score,
                                repeatCount = repeatCount,
                                startDate = startDate.trim().ifBlank { null },
                                finishDate = finishDate.trim().ifBlank { null },
                                notes = notes.trim().ifBlank { null },
                            ),
                        )
                    },
                    enabled = canSave,
                    shape = AniArcShapeTokens.Pill,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("editor_save_btn"),
                ) {
                    Text(
                        text = stringResource(R.string.editor_save_button),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }

    activeDatePicker?.let { target ->
        val initialRaw = if (target == ActiveDatePicker.START) startDate else finishDate
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = parseIsoToUtcMillis(initialRaw),
        )
        DatePickerDialog(
            onDismissRequest = { activeDatePicker = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val formatted = formatUtcMillisToIso(millis)
                            if (target == ActiveDatePicker.START) {
                                startDate = formatted
                            } else {
                                finishDate = formatted
                            }
                        }
                        activeDatePicker = null
                    },
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { activeDatePicker = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun EditorBannerHeader(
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
private fun EditorStatusPillRow(selectedStatus: ListStatus, mediaType: MediaType, onSelect: (ListStatus) -> Unit) {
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
private fun FillMeterProgressPill(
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
        // Proportional flat cover-accent fill behind the split caps
        if (fillFraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fillFraction)
                    .background(fillColor),
            )
        }

        // Flat hairline-divided split caps: [ − | 12 / 28 | + ]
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
private fun InlineDateCard(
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
private fun CompactCountStepper(value: Int, onDecrement: () -> Unit, onIncrement: () -> Unit) {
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
private fun EditorSection(title: String, hint: String? = null, hintHighlight: Boolean = false, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
