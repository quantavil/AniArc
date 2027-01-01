package com.quantavil.aniarc.feature.detail.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.AiringCountdownPill
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.MeltingArtwork
import com.quantavil.aniarc.core.designsystem.components.formatScore
import com.quantavil.aniarc.core.designsystem.components.onArtwork
import com.quantavil.aniarc.core.designsystem.components.pressScale
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.DubStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.StudioRef
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DetailHeroHeader(
    media: MediaItem,
    enrichment: AiringEnrichment?,
    displayTitle: String,
    effectiveTitleLanguage: TitleLanguage,
    dubStatus: DubStatus,
    showDubBadge: Boolean,
    heroHeight: Dp,
    wide: Boolean,
    parallaxOffsetProvider: () -> Float,
    onCycleTitleLanguage: () -> Unit,
    onOpenTitleLanguagePicker: () -> Unit,
    modifier: Modifier = Modifier,
    studios: List<StudioRef> = emptyList(),
    onStudioClick: (StudioRef) -> Unit = {},
) {
    val heroImage = enrichment?.hdCoverUrl ?: media.posterUrl ?: enrichment?.bannerUrl
    val epSuffix = stringResource(R.string.detail_facts_ep_suffix)
    val chSuffix = stringResource(R.string.detail_facts_ch_suffix)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heroHeight),
    ) {
        MeltingArtwork(
            modifier = Modifier.fillMaxSize(),
            meltFrom = if (wide) 0.36f else 0.44f,
        ) {
            MediaArtwork(
                malId = media.malId,
                imageUrl = heroImage,
                contentDescription = null,
                coverAccentHex = enrichment?.coverAccentHex,
                isHero = true,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = parallaxOffsetProvider()
                    },
            )
        }

        Column(
            horizontalAlignment = if (wide) Alignment.Start else Alignment.CenterHorizontally,
            modifier = Modifier
                .align(if (wide) Alignment.BottomStart else Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
        ) {
            Text(
                text = displayTitle,
                style = if (wide) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Black,
                color = onArtwork,
                textAlign = if (wide) TextAlign.Start else TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onCycleTitleLanguage,
                ),
            )

            val baseFacts = remember(media, epSuffix, chSuffix) {
                buildList {
                    media.meanScore?.takeIf { it > 0f }?.let { add("★ ${formatScore(it)}") }
                    media.releaseYear?.let { add(it.toString()) }
                    media.format.takeIf { it.isNotBlank() }?.let { add(it.uppercase(Locale.US)) }
                    val unitSuffix = if (media.mediaType == MediaType.ANIME) epSuffix else chSuffix
                    media.totalUnits?.let { add("$it $unitSuffix") }
                }
            }
            val heroStudio = remember(media.mediaType, media.studiosOrAuthors, studios) {
                if (media.mediaType == MediaType.ANIME) {
                    studios.firstOrNull()
                        ?: media.studiosOrAuthors.firstOrNull()?.let { StudioRef(malId = 0, name = it) }
                } else {
                    null
                }
            }
            if (baseFacts.isNotEmpty() || heroStudio != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(
                        space = 6.dp,
                        alignment = if (wide) Alignment.Start else Alignment.CenterHorizontally,
                    ),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 10.dp),
                ) {
                    if (baseFacts.isNotEmpty()) {
                        Text(
                            text = baseFacts.joinToString("  ·  "),
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            fontWeight = FontWeight.SemiBold,
                            color = onArtwork.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (heroStudio != null) {
                        if (baseFacts.isNotEmpty()) {
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = onArtwork.copy(alpha = 0.65f),
                            )
                        }
                        val canClickStudio = heroStudio.malId > 0
                        Text(
                            text = heroStudio.name,
                            style = MaterialTheme.typography.labelLarge.copy(
                                textDecoration = if (canClickStudio) TextDecoration.Underline else TextDecoration.None,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = if (canClickStudio) onArtwork else onArtwork.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(AniArcShapeTokens.Chip)
                                .then(
                                    if (canClickStudio) {
                                        Modifier.clickable { onStudioClick(heroStudio) }
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(horizontal = 2.dp, vertical = 1.dp),
                        )
                    }
                }
            }

            val showDub = showDubBadge &&
                media.mediaType == MediaType.ANIME &&
                dubStatus != DubStatus.UNKNOWN
            val showAiring = enrichment?.nextEpisodeNumber != null &&
                enrichment.nextAiringAtEpochSec != null

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(
                    space = 8.dp,
                    alignment = if (wide) Alignment.Start else Alignment.CenterHorizontally,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 10.dp),
            ) {
                if (showDub) {
                    DubStatusPill(
                        dubStatus = dubStatus,
                        onScrim = true,
                    )
                }
                TitleLanguagePill(
                    language = effectiveTitleLanguage,
                    onClick = onOpenTitleLanguagePicker,
                )
                if (showAiring) {
                    AiringCountdownPill(
                        nextEpisodeNumber = enrichment.nextEpisodeNumber,
                        nextAiringAtEpochSec = enrichment.nextAiringAtEpochSec,
                        onScrim = true,
                    )
                }
            }
        }
    }
}

@Composable
internal fun DetailTopOverlayBar(
    title: String,
    showBackground: Boolean,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onOpenInMal: () -> Unit,
    modifier: Modifier = Modifier,
    openInAniList: Boolean = false,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val barBg by animateColorAsState(
        targetValue = if (showBackground) {
            MaterialTheme.colorScheme.background
        } else {
            Color.Transparent
        },
        animationSpec = ExpressiveMotion.fastEffectsSpec(),
        label = "detailTopBarBg",
    )
    val buttonContainer by animateColorAsState(
        targetValue = if (showBackground) {
            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f)
        } else {
            HeroScrimEnd.copy(alpha = 0.52f)
        },
        animationSpec = ExpressiveMotion.fastEffectsSpec(),
        label = "detailTopBarBtnBg",
    )
    val buttonContent by animateColorAsState(
        targetValue = if (showBackground) MaterialTheme.colorScheme.onBackground else OnScrimColor,
        animationSpec = ExpressiveMotion.fastEffectsSpec(),
        label = "detailTopBarBtnFg",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .background(barBg)
            .windowInsetsPadding(
                WindowInsets.statusBars
                    .union(WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)),
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        IconButton(
            onClick = onBack,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = buttonContainer,
                contentColor = buttonContent,
            ),
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
            )
        }

        AnimatedVisibility(
            visible = showBackground && title.isNotBlank(),
            enter = fadeIn(ExpressiveMotion.finiteEffectsSpec()),
            exit = fadeOut(ExpressiveMotion.finiteEffectsSpec()),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!showBackground || title.isBlank()) {
            Spacer(modifier = Modifier.weight(1f))
        }

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = buttonContainer,
                    contentColor = buttonContent,
                ),
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.detail_more_options),
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.detail_share)) },
                    leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onShare()
                    },
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                if (openInAniList) R.string.detail_open_in_anilist else R.string.detail_open_in_mal,
                            ),
                        )
                    },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onOpenInMal()
                    },
                )
            }
        }
    }
}

@Composable
internal fun DubStatusPill(
    dubStatus: DubStatus,
    onScrim: Boolean,
    modifier: Modifier = Modifier,
) {
    val (labelRes, icon) = when (dubStatus) {
        DubStatus.DUBBED -> R.string.detail_dub_sub_and_dub to Icons.Rounded.RecordVoiceOver
        DubStatus.PARTIAL_DUB -> R.string.dub_badge_partial to Icons.Rounded.Headphones
        DubStatus.SUB_ONLY -> R.string.detail_dub_sub_only to Icons.Rounded.Subtitles
        DubStatus.UNKNOWN -> return
    }
    val container = if (onScrim) {
        when (dubStatus) {
            DubStatus.DUBBED -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
            DubStatus.PARTIAL_DUB -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f)
            else -> HeroScrimEnd.copy(alpha = 0.56f)
        }
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val content = if (onScrim) {
        when (dubStatus) {
            DubStatus.DUBBED -> MaterialTheme.colorScheme.onPrimaryContainer
            DubStatus.PARTIAL_DUB -> MaterialTheme.colorScheme.onSecondaryContainer
            else -> OnScrimColor
        }
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        shape = AniArcShapeTokens.Pill,
        color = container,
        contentColor = content,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun TitleLanguagePill(
    language: TitleLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(
        when (language) {
            TitleLanguage.ENGLISH -> R.string.detail_lang_short_en
            TitleLanguage.ROMAJI -> R.string.detail_lang_short_romaji
            TitleLanguage.NATIVE -> R.string.detail_lang_short_jp
        },
    )
    val cd = stringResource(R.string.detail_lang_switch_cd)
    Surface(
        shape = AniArcShapeTokens.Pill,
        color = HeroScrimEnd.copy(alpha = 0.56f),
        contentColor = OnScrimColor,
        border = BorderStroke(1.dp, OnScrimColor.copy(alpha = 0.24f)),
        modifier = modifier
            .clip(AniArcShapeTokens.Pill)
            .clickable(onClick = onClick)
            .semantics { contentDescription = cd },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Translate,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DetailActionStack(
    media: MediaItem,
    entry: UserEntry?,
    onAddCurrent: () -> Unit,
    onAddPlanning: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val actionHeight = 52.dp
    val canIncrement = entry != null && (media.totalUnits == null || entry.progress < media.totalUnits)
    val unknownTotal = stringResource(R.string.detail_unknown_total)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        if (entry == null) {
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onAddCurrent()
                },
                shapes = ButtonDefaults.shapesFor(actionHeight),
                modifier = Modifier
                    .weight(1f)
                    .height(actionHeight),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        if (media.mediaType == MediaType.ANIME) {
                            R.string.detail_action_start_watching
                        } else {
                            R.string.detail_action_start_reading
                        },
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            val planLabel = stringResource(R.string.detail_action_plan)
            val planInteraction = remember { MutableInteractionSource() }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .size(actionHeight)
                    .pressScale(planInteraction, targetScale = 0.92f)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = planInteraction,
                        indication = null,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onAddPlanning()
                        },
                    )
                    .semantics { contentDescription = planLabel },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdd,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        } else {
            val totalLabel = media.totalUnits?.toString() ?: unknownTotal
            val primaryText = if (canIncrement) {
                stringResource(
                    if (media.mediaType == MediaType.ANIME) {
                        R.string.detail_action_split_ep
                    } else {
                        R.string.detail_action_split_ch
                    },
                    entry.progress + 1,
                    entry.progress,
                    totalLabel,
                )
            } else {
                stringResource(R.string.detail_action_completed_short)
            }
            val minusEnabled = entry.progress > 0
            val minusCd = stringResource(R.string.detail_action_minus_one_cd)
            val editLabel = stringResource(R.string.detail_action_edit)

            Surface(
                shape = AniArcShapeTokens.Pill,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .weight(1f)
                    .height(actionHeight),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .width(52.dp)
                            .fillMaxHeight()
                            .clickable(enabled = minusEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDecrement()
                            }
                            .semantics { contentDescription = minusCd },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary.copy(
                                alpha = if (minusEnabled) 1f else 0.38f,
                            ),
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    VerticalDivider(
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxHeight(),
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable {
                                if (canIncrement) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onIncrement()
                                } else {
                                    onEditClick()
                                }
                            }
                            .padding(horizontal = 12.dp)
                            .testTag("detail_fab_plus_one"),
                    ) {
                        if (!canIncrement) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = primaryText,
                            style = MaterialTheme.typography.titleSmall.tabular(),
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            val editInteraction = remember { MutableInteractionSource() }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .size(actionHeight)
                    .pressScale(editInteraction, targetScale = 0.92f)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = editInteraction,
                        indication = null,
                        onClick = onEditClick,
                    )
                    .semantics { contentDescription = editLabel }
                    .testTag("detail_fab_edit"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun FloatingQuickTrackPill(
    visible: Boolean,
    media: MediaItem,
    entry: UserEntry?,
    onAddCurrent: () -> Unit,
    onIncrement: () -> Unit,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val canIncrement = entry != null && (media.totalUnits == null || entry.progress < media.totalUnits)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(ExpressiveMotion.finiteEffectsSpec()) +
            scaleIn(initialScale = 0.88f, animationSpec = ExpressiveMotion.finiteEffectsSpec()) +
            slideInVertically(initialOffsetY = { it / 2 }, animationSpec = ExpressiveMotion.finiteSpatialSpec()),
        exit = fadeOut(ExpressiveMotion.finiteEffectsSpec()) +
            scaleOut(targetScale = 0.92f, animationSpec = ExpressiveMotion.finiteEffectsSpec()) +
            slideOutVertically(targetOffsetY = { it / 2 }, animationSpec = ExpressiveMotion.finiteSpatialSpec()),
        modifier = modifier,
    ) {
        Surface(
            shape = AniArcShapeTokens.Pill,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(50.dp),
            ) {
                if (entry == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(AniArcShapeTokens.Pill)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAddCurrent()
                            }
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.detail_action_start_short),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else {
                    if (canIncrement) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(AniArcShapeTokens.Pill)
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onIncrement()
                                }
                                .padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.detail_action_plus_one),
                                style = MaterialTheme.typography.labelLarge.tabular(),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        VerticalDivider(
                            modifier = Modifier.height(22.dp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(AniArcShapeTokens.Pill)
                            .clickable(onClick = onEditClick)
                            .padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.detail_action_edit),
                            modifier = Modifier.size(17.dp),
                        )
                        Text(
                            text = stringResource(R.string.detail_action_edit),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
