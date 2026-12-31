package com.quantavil.aniarc.core.designsystem.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimStart
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import java.util.Locale

/**
 * Clean, unobstructed poster card matching OpenStream's visual restraint:
 * crisp 18.dp corners that soften to 26.dp with a spring squish on press,
 * a subtle hairline border, optional community/user score pills,
 * and the title cleanly beneath.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MediaPosterCard(
    malId: Int,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    posterUrl: String? = null,
    coverAccentHex: Int? = null,
    mediaType: MediaType = MediaType.ANIME,
    meanScore: Float? = null,
    crossfadeMs: Int = 0,
    showTitle: Boolean = true,
    showScoreBadge: Boolean = true,
    metaLine: String? = null,
    libraryStatusDot: ListStatus? = null,
    cornerRadius: Dp = 18.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.955f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "posterScale",
    )
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.16f),
                    shape = shape,
                ),
        ) {
            MediaArtwork(
                malId = malId,
                imageUrl = posterUrl,
                contentDescription = title.takeIf { !showTitle },
                coverAccentHex = coverAccentHex,
                crossfadeMs = crossfadeMs,
                modifier = Modifier.fillMaxSize(),
            )

            if (showScoreBadge && meanScore != null && meanScore > 0f) {
                ScoreBadge(
                    score = meanScore,
                    compact = true,
                    onScrim = true,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                )
            }

            if (libraryStatusDot != null) {
                val statusLabel = formatStatusLabel(libraryStatusDot, mediaType)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(statusColor(libraryStatusDot))
                        .border(width = 1.dp, color = HeroScrimEnd.copy(alpha = 0.8f), shape = CircleShape)
                        .semantics { contentDescription = statusLabel },
                )
            }
        }

        if (showTitle) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                minLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp),
            )
        }
        if (!metaLine.isNullOrBlank()) {
            Text(
                text = metaLine,
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(
                    top = if (showTitle) 2.dp else 6.dp,
                    start = 4.dp,
                    end = 4.dp,
                ),
            )
        }
    }
}

/**
 * Clean read-only discovery poster card: artwork with optional score pill top-left and
 * quiet library status dot top-right, title + compact format/year metadata beneath.
 */
@Composable
fun DiscoveryPosterCard(
    media: MediaItem,
    title: String,
    posterUrl: String?,
    coverAccentHex: Int?,
    libraryStatus: ListStatus?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val metaLine = remember(media.format, media.releaseYear) {
        buildList {
            media.format.takeIf { it.isNotBlank() }?.let { add(it.uppercase(Locale.US)) }
            media.releaseYear?.let { add(it.toString()) }
        }.joinToString("  ·  ").ifBlank { null }
    }

    MediaPosterCard(
        malId = media.malId,
        title = title,
        posterUrl = posterUrl,
        coverAccentHex = coverAccentHex,
        mediaType = media.mediaType,
        meanScore = media.meanScore,
        showTitle = true,
        showScoreBadge = true,
        metaLine = metaLine,
        libraryStatusDot = libraryStatus,
        cornerRadius = 16.dp,
        onClick = onClick,
        modifier = modifier,
    )
}

/**
 * Wide 16:9 landscape card used for Airing This Week — mirrors OpenStream's
 * "New episodes this week" rail with bold bottom-left title and compact top-right countdown pill.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LandscapeBannerCard(
    malId: Int,
    title: String,
    imageUrl: String?,
    coverAccentHex: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    meanScore: Float? = null,
    nextEpisodeNumber: Int? = null,
    nextAiringAtEpochSec: Long? = null,
    subtitle: String? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "landscapeScale",
    )
    val corner by animateDpAsState(
        targetValue = if (pressed) 32.dp else 24.dp,
        animationSpec = ExpressiveMotion.spatialSpec(),
        label = "landscapeCorner",
    )
    val shape = remember(corner) { RoundedCornerShape(corner.coerceAtLeast(0.dp)) }

    Box(
        modifier = modifier
            .aspectRatio(16f / 9f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
    ) {
        MediaArtwork(
            malId = malId,
            imageUrl = imageUrl,
            contentDescription = title,
            coverAccentHex = coverAccentHex,
            isHero = true,
            crossfadeMs = 0,
            modifier = Modifier.fillMaxSize(),
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.60f)
                .align(Alignment.BottomCenter)
                .drawWithCache {
                    val scrimBrush = Brush.verticalGradient(
                        colors = listOf(HeroScrimStart, HeroScrimEnd.copy(alpha = 0.85f)),
                        startY = 0f,
                        endY = size.height,
                    )
                    onDrawBehind { drawRect(brush = scrimBrush) }
                },
        )

        if (meanScore != null && meanScore > 0f) {
            ScoreBadge(
                score = meanScore,
                compact = true,
                onScrim = true,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
            )
        }

        val countdown = remember(nextEpisodeNumber, nextAiringAtEpochSec) {
            formatAiringCountdown(nextEpisodeNumber, nextAiringAtEpochSec)
        }
        if (countdown != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
            ) {
                AiringCountdownPill(
                    nextEpisodeNumber = nextEpisodeNumber,
                    nextAiringAtEpochSec = nextAiringAtEpochSec,
                    onScrim = true,
                    compact = true,
                )
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = OnScrimColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = OnScrimColor.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
