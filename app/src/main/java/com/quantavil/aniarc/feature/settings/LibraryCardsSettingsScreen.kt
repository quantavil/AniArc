package com.quantavil.aniarc.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ConnectedChoiceGroup
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.ExpressivePageHeader
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.PosterBadgeOverlay
import com.quantavil.aniarc.core.designsystem.components.groupedPageBackground
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimStart
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.shortName
import com.quantavil.aniarc.core.domain.model.BadgeCorner
import com.quantavil.aniarc.core.domain.model.CardBadgeConfig
import com.quantavil.aniarc.core.domain.model.DubStatus
import com.quantavil.aniarc.core.domain.model.ListStatus

private val ALL_CORNERS = listOf(
    BadgeCorner.TOP_START,
    BadgeCorner.TOP_END,
    BadgeCorner.BOTTOM_START,
    BadgeCorner.BOTTOM_END,
)

@Composable
fun LibraryCardsSettingsScreen(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: SettingsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = androidx.compose.runtime.remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearStatusMessage()
    }

    LibraryCardsSettingsContent(
        preferences = uiState.preferences,
        onBack = onBack,
        onReset = viewModel::resetLibraryCardSettings,
        onSelectColumns = viewModel::setLibraryGridColumns,
        onToggleMalScore = viewModel::setShowMalScoreBadge,
        onSelectMalScoreCorner = viewModel::setMalScoreBadgeCorner,
        onToggleUserScore = viewModel::setShowUserScoreBadge,
        onSelectUserScoreCorner = viewModel::setUserScoreBadgeCorner,
        onToggleDubBadge = viewModel::setShowDubBadge,
        onSelectDubBadgeCorner = viewModel::setDubBadgeCorner,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LibraryCardsSettingsContent(
    preferences: AppPreferences,
    onBack: () -> Unit,
    onReset: () -> Unit,
    onSelectColumns: (Int) -> Unit,
    onToggleMalScore: (Boolean) -> Unit,
    onSelectMalScoreCorner: (BadgeCorner) -> Unit,
    onToggleUserScore: (Boolean) -> Unit,
    onSelectUserScoreCorner: (BadgeCorner) -> Unit,
    onToggleDubBadge: (Boolean) -> Unit,
    onSelectDubBadgeCorner: (BadgeCorner) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = androidx.compose.runtime.remember { SnackbarHostState() },
) {
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val badgeConfig = CardBadgeConfig(
        showMalScore = preferences.showMalScoreBadge,
        malScoreCorner = preferences.malScoreBadgeCorner,
        showUserScore = preferences.showUserScoreBadge,
        userScoreCorner = preferences.userScoreBadgeCorner,
        showDubBadge = preferences.showDubBadge,
        dubBadgeCorner = preferences.dubBadgeCorner,
    )

    val enabledCorners = buildList {
        if (preferences.showMalScoreBadge) add(preferences.malScoreBadgeCorner)
        if (preferences.showUserScoreBadge) add(preferences.userScoreBadgeCorner)
        if (preferences.showDubBadge) add(preferences.dubBadgeCorner)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = groupedPageBackground(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = navBottomInset + 16.dp),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                bottom = navBottomInset + 36.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            item(key = "header") {
                ExpressivePageHeader(
                    title = stringResource(R.string.settings_library_cards_title),
                    onBackClick = onBack,
                    backContentDescription = stringResource(R.string.action_back),
                    trailing = {
                        FilledTonalButton(
                            onClick = onReset,
                            modifier = Modifier.heightIn(min = 42.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.settings_library_cards_reset),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    },
                    modifier = Modifier.padding(horizontal = 0.dp),
                )
            }

            item(key = "preview") {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(vertical = 20.dp, horizontal = 16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_library_cards_preview),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LiveCardPreview(
                            columns = preferences.libraryGridColumns,
                            badgeConfig = badgeConfig,
                        )
                    }
                }
            }

            item(key = "layout_group") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GroupTitle(stringResource(R.string.settings_library_cards_section_layout))
                    Surface(
                        shape = ListItemDefaults.segmentedShapes(index = 0, count = 1).shape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(16.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GridView,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .padding(9.dp)
                                            .size(20.dp),
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.settings_library_cards_grid_columns),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            ConnectedChoiceGroup(
                                options = listOf(3, 2),
                                selected = preferences.libraryGridColumns,
                                label = { cols -> stringResource(R.string.settings_library_cards_cols_option, cols) },
                                onSelect = onSelectColumns,
                            )
                        }
                    }
                }
            }

            item(key = "badges_group") {
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    GroupTitle(
                        text = stringResource(R.string.settings_library_cards_section_badges),
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    BadgeConfigRow(
                        index = 0,
                        count = 3,
                        icon = Icons.Rounded.Star,
                        title = stringResource(
                            R.string.settings_library_cards_badge_mal,
                            preferences.activeTracker.shortName,
                        ),
                        subtitle = cornerRowSubtitle(
                            enabled = preferences.showMalScoreBadge,
                            corner = preferences.malScoreBadgeCorner,
                            enabledCorners = enabledCorners,
                        ),
                        checked = preferences.showMalScoreBadge,
                        corner = preferences.malScoreBadgeCorner,
                        onCheckedChange = onToggleMalScore,
                        onSelectCorner = onSelectMalScoreCorner,
                    )
                    BadgeConfigRow(
                        index = 1,
                        count = 3,
                        icon = Icons.Rounded.StarOutline,
                        title = stringResource(R.string.settings_library_cards_badge_user),
                        subtitle = cornerRowSubtitle(
                            enabled = preferences.showUserScoreBadge,
                            corner = preferences.userScoreBadgeCorner,
                            enabledCorners = enabledCorners,
                        ),
                        checked = preferences.showUserScoreBadge,
                        corner = preferences.userScoreBadgeCorner,
                        onCheckedChange = onToggleUserScore,
                        onSelectCorner = onSelectUserScoreCorner,
                    )
                    BadgeConfigRow(
                        index = 2,
                        count = 3,
                        icon = Icons.Rounded.Subtitles,
                        title = stringResource(R.string.settings_library_cards_badge_dub),
                        subtitle = cornerRowSubtitle(
                            enabled = preferences.showDubBadge,
                            corner = preferences.dubBadgeCorner,
                            enabledCorners = enabledCorners,
                            isDub = true,
                        ),
                        checked = preferences.showDubBadge,
                        corner = preferences.dubBadgeCorner,
                        onCheckedChange = onToggleDubBadge,
                        onSelectCorner = onSelectDubBadgeCorner,
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .padding(horizontal = 16.dp)
            .semantics { heading() },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BadgeConfigRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    corner: BadgeCorner,
    onCheckedChange: (Boolean) -> Unit,
    onSelectCorner: (BadgeCorner) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = ListItemDefaults.segmentedShapes(index = index, count = count).shape,
        color = scheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = checked,
                        role = Role.Switch,
                        onValueChange = onCheckedChange,
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(if (checked) 13.dp else 20.dp),
                    color = if (checked) scheme.primary else scheme.secondaryContainer,
                    contentColor = if (checked) scheme.onPrimary else scheme.onSecondaryContainer,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(9.dp)
                            .size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = checked,
                    onCheckedChange = null,
                )
            }

            AnimatedVisibility(
                visible = checked,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                BadgeCornerStrip(
                    selectedCorner = corner,
                    onSelectCorner = onSelectCorner,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                )
            }
        }
    }
}

@Composable
private fun BadgeCornerStrip(selectedCorner: BadgeCorner, onSelectCorner: (BadgeCorner) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        ALL_CORNERS.forEach { corner ->
            val isSelected = corner == selectedCorner
            val fullCd = cornerFullLabel(corner)
            Surface(
                onClick = { onSelectCorner(corner) },
                shape = AniArcShapeTokens.Pill,
                color = if (isSelected) scheme.secondaryContainer else scheme.surfaceContainerHighest,
                contentColor = if (isSelected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                border = if (isSelected) null else BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.25f)),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .semantics {
                        role = Role.RadioButton
                        selected = isSelected
                        contentDescription = fullCd
                    },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    CornerPosterGlyph(
                        corner = corner,
                        strokeColor = if (isSelected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                        dotColor = if (isSelected) scheme.primary else scheme.onSurfaceVariant,
                    )
                    Text(
                        text = cornerShortLabel(corner),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun CornerPosterGlyph(
    corner: BadgeCorner,
    strokeColor: androidx.compose.ui.graphics.Color,
    dotColor: androidx.compose.ui.graphics.Color,
) {
    Canvas(modifier = Modifier.size(width = 13.dp, height = 16.dp)) {
        val strokeWidth = 1.4.dp.toPx()
        val inset = strokeWidth / 2f
        drawRoundRect(
            color = strokeColor.copy(alpha = 0.7f),
            topLeft = Offset(inset, inset),
            size = Size(size.width - strokeWidth, size.height - strokeWidth),
            cornerRadius = CornerRadius(2.5.dp.toPx()),
            style = Stroke(width = strokeWidth),
        )
        val dotRadius = 2.6.dp.toPx()
        val cx = when (corner) {
            BadgeCorner.TOP_START, BadgeCorner.BOTTOM_START -> dotRadius + 2.dp.toPx()
            BadgeCorner.TOP_END, BadgeCorner.BOTTOM_END -> size.width - dotRadius - 2.dp.toPx()
        }
        val cy = when (corner) {
            BadgeCorner.TOP_START, BadgeCorner.TOP_END -> dotRadius + 2.dp.toPx()
            BadgeCorner.BOTTOM_START, BadgeCorner.BOTTOM_END -> size.height - dotRadius - 2.dp.toPx()
        }
        drawCircle(
            color = dotColor,
            radius = dotRadius,
            center = Offset(cx, cy),
        )
    }
}

@Composable
private fun LiveCardPreview(columns: Int, badgeConfig: CardBadgeConfig) {
    val cardWidth by animateDpAsState(
        targetValue = if (columns == 2) 172.dp else 130.dp,
        animationSpec = ExpressiveMotion.spatialSpec(),
        label = "previewCardWidth",
    )
    val statusTone = statusColor(ListStatus.CURRENT)
    val scheme = MaterialTheme.colorScheme
    val cardShape = RoundedCornerShape(20.dp)
    val posterShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)

    Surface(
        shape = cardShape,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.25f)),
        modifier = Modifier.width(cardWidth),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.68f)
                    .clip(posterShape)
                    .background(scheme.surfaceContainerHighest),
            ) {
                MediaArtwork(
                    malId = 52991,
                    imageUrl = null,
                    contentDescription = null,
                    coverAccentHex = null,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.32f)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(HeroScrimStart, HeroScrimEnd.copy(alpha = 0.72f)),
                            ),
                        ),
                )
                PosterBadgeOverlay(
                    config = badgeConfig,
                    communityScore = 9.32f,
                    userScore = 9,
                    dubStatus = DubStatus.DUBBED,
                    isAnime = true,
                    hasBottomProgressBar = true,
                )
                LinearProgressIndicator(
                    progress = { 12f / 28f },
                    color = statusTone,
                    trackColor = OnScrimColor.copy(alpha = 0.24f),
                    strokeCap = StrokeCap.Butt,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.BottomCenter),
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_library_cards_preview_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(AniArcShapeTokens.Pill)
                        .background(scheme.surfaceContainerHigh),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(12f / 28f)
                            .background(statusTone.copy(alpha = 0.22f)),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.width(28.dp).fillMaxHeight()) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        VerticalDivider(
                            color = scheme.outlineVariant.copy(alpha = 0.34f),
                            modifier = Modifier.fillMaxHeight(),
                        )
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f)) {
                            Text(
                                text = "12/28",
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                fontWeight = FontWeight.Bold,
                                color = scheme.onSurface,
                                maxLines = 1,
                            )
                        }
                        VerticalDivider(
                            color = scheme.outlineVariant.copy(alpha = 0.34f),
                            modifier = Modifier.fillMaxHeight(),
                        )
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.width(28.dp).fillMaxHeight()) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = scheme.onSurface,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun cornerRowSubtitle(enabled: Boolean, corner: BadgeCorner, enabledCorners: List<BadgeCorner>, isDub: Boolean = false): String {
    if (!enabled) return stringResource(R.string.settings_library_cards_hidden)
    val cornerText = cornerFullLabel(corner)
    val isStacked = enabledCorners.count { it == corner } > 1
    val positioned = if (isStacked) {
        stringResource(R.string.settings_library_cards_stacked, cornerText)
    } else {
        cornerText
    }
    return if (isDub) {
        stringResource(R.string.settings_library_cards_dub_note, positioned)
    } else {
        positioned
    }
}

@Composable
private fun cornerFullLabel(corner: BadgeCorner): String = when (corner) {
    BadgeCorner.TOP_START -> stringResource(R.string.settings_corner_top_start)
    BadgeCorner.TOP_END -> stringResource(R.string.settings_corner_top_end)
    BadgeCorner.BOTTOM_START -> stringResource(R.string.settings_corner_bottom_start)
    BadgeCorner.BOTTOM_END -> stringResource(R.string.settings_corner_bottom_end)
}

@Composable
private fun cornerShortLabel(corner: BadgeCorner): String = when (corner) {
    BadgeCorner.TOP_START -> stringResource(R.string.settings_corner_short_top_start)
    BadgeCorner.TOP_END -> stringResource(R.string.settings_corner_short_top_end)
    BadgeCorner.BOTTOM_START -> stringResource(R.string.settings_corner_short_bottom_start)
    BadgeCorner.BOTTOM_END -> stringResource(R.string.settings_corner_short_bottom_end)
}
