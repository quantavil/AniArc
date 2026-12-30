package com.quantavil.aniarc.feature.detail

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.DateFormatters
import com.quantavil.aniarc.core.designsystem.components.ProgressStepper
import com.quantavil.aniarc.core.designsystem.components.formatStatusLabel
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.UserEntry
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private fun isValidCalendarDate(raw: String): Boolean {
    val candidate = raw.trim()
    if (candidate.isEmpty()) return true
    return runCatching { LocalDate.parse(candidate, DateFormatters.STRICT_ISO_DATE) }.isSuccess
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalLayoutApi::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun EntryEditorSheet(
    media: MediaItem,
    entry: UserEntry,
    displayTitle: String,
    onSave: (UserEntry) -> Unit,
    onRequestDelete: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val haptics = LocalHapticFeedback.current
    val today = remember { LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE) }

    var status by remember(entry.malId, entry.mediaType) { mutableStateOf(entry.status) }
    var progress by remember(entry.malId, entry.mediaType) { mutableIntStateOf(entry.progress) }
    var progressText by remember(entry.malId, entry.mediaType) { mutableStateOf(entry.progress.toString()) }
    var volumesProgress by remember(entry.malId, entry.mediaType) { mutableIntStateOf(entry.volumesProgress) }
    var volumesText by remember(entry.malId, entry.mediaType) { mutableStateOf(entry.volumesProgress.toString()) }
    var score by remember(entry.malId, entry.mediaType) { mutableIntStateOf(entry.score) }
    var startDate by remember(entry.malId, entry.mediaType) { mutableStateOf(entry.startDate.orEmpty()) }
    var finishDate by remember(entry.malId, entry.mediaType) { mutableStateOf(entry.finishDate.orEmpty()) }
    var repeatCount by remember(entry.malId, entry.mediaType) { mutableIntStateOf(entry.repeatCount) }
    var notes by remember(entry.malId, entry.mediaType) { mutableStateOf(entry.notes.orEmpty()) }

    val startDateError = startDate.isNotBlank() && !isValidCalendarDate(startDate)
    val finishDateError = finishDate.isNotBlank() && !isValidCalendarDate(finishDate)
    val canSave = !startDateError && !finishDateError

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            // Sheet header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.editor_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FilledTonalIconButton(
                    onClick = onDismiss,
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            // Scrollable form body
            Column(
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AniArcSpacing.ScreenHorizontal, vertical = 16.dp),
            ) {
                // Status selector
                EditorSection(title = stringResource(R.string.editor_status_label)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ListStatus.entries.forEach { option ->
                            val selected = status == option
                            val accent = statusColor(option)
                            FilterChip(
                                selected = selected,
                                onClick = {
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
                                label = {
                                    Text(
                                        text = formatStatusLabel(option, media.mediaType),
                                        maxLines = 1,
                                    )
                                },
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                } else {
                                    null
                                },
                                shape = AniArcShapeTokens.Chip,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accent.copy(alpha = 0.22f),
                                    selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                                    selectedLeadingIconColor = accent,
                                ),
                            )
                        }
                    }
                }

                // Episode / Chapter progress stepper + direct numeric field
                val unitLabel = stringResource(
                    if (media.mediaType == MediaType.ANIME) {
                        R.string.editor_episodes_label
                    } else {
                        R.string.editor_chapters_label
                    },
                )
                EditorProgressRow(
                    title = unitLabel,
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

                // Volumes progress (Manga only)
                if (media.mediaType == MediaType.MANGA) {
                    EditorProgressRow(
                        title = stringResource(R.string.editor_volumes_label),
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

                // Interactive 0..10 score selector strip
                EditorSection(title = stringResource(R.string.editor_score_label)) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 8.dp),
                    ) {
                        items((0..10).toList(), key = { it }) { rating ->
                            val selected = score == rating
                            val containerColor by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                label = "scorePillContainer",
                            )
                            val contentColor by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                                label = "scorePillContent",
                            )

                            Surface(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    score = rating
                                },
                                shape = AniArcShapeTokens.Pill,
                                color = containerColor,
                                contentColor = contentColor,
                                modifier = Modifier.heightIn(min = 44.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = if (rating == 0) 14.dp else 13.dp),
                                ) {
                                    if (rating > 0) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = rating.toString(),
                                            style = MaterialTheme.typography.labelLarge.tabular(),
                                            fontWeight = FontWeight.Bold,
                                        )
                                    } else {
                                        Text(
                                            text = stringResource(R.string.editor_score_unrated),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Start & Finish Dates
                EditorSection(title = stringResource(R.string.editor_dates_label)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        EditorDateRow(
                            label = stringResource(R.string.editor_start_date_label),
                            value = startDate,
                            today = today,
                            isError = startDateError,
                            onValueChange = { startDate = it },
                            onTodayClick = { startDate = today },
                            onClearClick = { startDate = "" },
                        )
                        EditorDateRow(
                            label = stringResource(R.string.editor_finish_date_label),
                            value = finishDate,
                            today = today,
                            isError = finishDateError,
                            onValueChange = { finishDate = it },
                            onTodayClick = { finishDate = today },
                            onClearClick = { finishDate = "" },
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
                    ProgressStepper(
                        value = repeatCount,
                        maxValue = 999,
                        onDecrement = { repeatCount = (repeatCount - 1).coerceAtLeast(0) },
                        onIncrement = { repeatCount += 1 },
                        compact = true,
                    )
                }

                // Notes
                EditorSection(title = stringResource(R.string.editor_notes_label)) {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        placeholder = {
                            Text(stringResource(R.string.editor_notes_placeholder))
                        },
                        minLines = 3,
                        maxLines = 6,
                        shape = AniArcShapeTokens.PosterCard,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Destructive delete button
                TextButton(
                    onClick = onRequestDelete,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    shape = AniArcShapeTokens.Pill,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .heightIn(min = 48.dp)
                        .testTag("editor_delete_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.editor_delete_button),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Sticky Save bar
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AniArcSpacing.ScreenHorizontal, vertical = 12.dp),
                ) {
                    Button(
                        onClick = {
                            val finalProgress = progressText.toIntOrNull() ?: progress
                            val finalVolumes = volumesText.toIntOrNull() ?: volumesProgress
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
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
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
    }
}

@Composable
private fun EditorSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        content()
    }
}

@Composable
private fun EditorProgressRow(
    title: String,
    value: Int,
    textValue: String,
    maxValue: Int?,
    onValueChange: (Int) -> Unit,
    onTextChange: (String) -> Unit,
) {
    EditorSection(title = title) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            ProgressStepper(
                value = value,
                maxValue = maxValue,
                onDecrement = { onValueChange((value - 1).coerceAtLeast(0)) },
                onIncrement = {
                    val next = value + 1
                    onValueChange(if (maxValue != null) next.coerceAtMost(maxValue) else next)
                },
                compact = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = textValue,
                onValueChange = onTextChange,
                label = { Text(stringResource(R.string.editor_direct_input_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = AniArcShapeTokens.Chip,
                textStyle = MaterialTheme.typography.bodyMedium.tabular(),
                modifier = Modifier.width(96.dp),
            )
        }
    }
}

@Composable
private fun EditorDateRow(
    label: String,
    value: String,
    today: String,
    isError: Boolean,
    onValueChange: (String) -> Unit,
    onTodayClick: () -> Unit,
    onClearClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            placeholder = { Text(stringResource(R.string.editor_date_placeholder)) },
            isError = isError,
            supportingText = if (isError) {
                { Text(stringResource(R.string.editor_date_invalid)) }
            } else {
                null
            },
            singleLine = true,
            trailingIcon = if (value.isNotEmpty()) {
                {
                    IconButton(onClick = onClearClick) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.editor_clear_date),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            } else {
                null
            },
            shape = AniArcShapeTokens.Chip,
            textStyle = MaterialTheme.typography.bodyMedium.tabular(),
            modifier = Modifier.weight(1f),
        )
        FilterChip(
            selected = value.trim() == today,
            onClick = onTodayClick,
            label = { Text(stringResource(R.string.editor_today)) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.CalendarToday,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
            },
            shape = AniArcShapeTokens.Chip,
        )
    }
}
