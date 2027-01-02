package com.quantavil.aniarc.feature.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.DateFormatters
import com.quantavil.aniarc.core.designsystem.components.pressScale
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.ScoreFormat
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.UserEntry
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeParseException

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
    scoreFormat: ScoreFormat = ScoreFormat.POINT_10,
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
            scoreFormat = scoreFormat,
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
    scoreFormat: ScoreFormat = ScoreFormat.POINT_10,
) {
    val haptics = LocalHapticFeedback.current
    val today = remember { LocalDate.now().format(DateFormatters.STRICT_ISO_DATE) }
    val effectiveScoreFormat = if (entry.provider == TrackerProvider.ANILIST) scoreFormat else ScoreFormat.POINT_10
    val initialScoreRaw = if (entry.provider == TrackerProvider.ANILIST) {
        (entry.scoreRaw ?: (entry.score * 10f)).coerceIn(0f, 100f)
    } else {
        (entry.score * 10f).coerceIn(0f, 100f)
    }

    val stateKey = arrayOf<Any>(entry.mediaKey, entry.mediaType.name, entry.provider.id)
    var status by rememberSaveable(*stateKey) { mutableStateOf(entry.status) }
    var progress by rememberSaveable(*stateKey) { mutableIntStateOf(entry.progress) }
    var progressText by rememberSaveable(*stateKey) { mutableStateOf(entry.progress.toString()) }
    var volumesProgress by rememberSaveable(*stateKey) { mutableIntStateOf(entry.volumesProgress) }
    var volumesText by rememberSaveable(*stateKey) { mutableStateOf(entry.volumesProgress.toString()) }
    var scoreRaw by rememberSaveable(*stateKey) { mutableFloatStateOf(initialScoreRaw) }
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

        Column(
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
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

            EditorScoreSection(
                scoreFormat = effectiveScoreFormat,
                scoreRaw = scoreRaw,
                onScoreRawChange = { next -> scoreRaw = next.coerceIn(0f, 100f) },
            )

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
                        val finalScoreRaw = scoreRaw.coerceIn(0f, 100f).takeIf { it > 0f }
                        val finalScore = ScoreFormat.toMalInt10(finalScoreRaw)
                        onSave(
                            entry.copy(
                                status = status,
                                progress = finalProgress,
                                volumesProgress = finalVolumes,
                                score = finalScore,
                                scoreRaw = if (entry.provider == TrackerProvider.ANILIST) finalScoreRaw else entry.scoreRaw,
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
