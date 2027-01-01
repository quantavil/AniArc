package com.quantavil.aniarc.feature.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.CompactSegmentedToggle
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.formatScore
import com.quantavil.aniarc.core.designsystem.components.formatSignedDelta
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimStart
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.OpenDetailCallback
import com.quantavil.aniarc.core.domain.model.RatingDeltaItem
import com.quantavil.aniarc.core.domain.model.StatsSnapshot
import com.quantavil.aniarc.core.domain.model.TitleLanguage

@Composable
internal fun TasteInsightsSection(
    stats: StatsSnapshot,
    mode: TasteInsightMode,
    titleLanguage: TitleLanguage,
    onModeChange: (TasteInsightMode) -> Unit,
    onOpenDetail: OpenDetailCallback,
    providerLabel: String = "MAL",
) {
    val activeMode = when {
        mode == TasteInsightMode.LIKED_MORE && stats.likedMoreThanMal.isEmpty() -> TasteInsightMode.RATED_LOWER
        mode == TasteInsightMode.RATED_LOWER && stats.likedLessThanMal.isEmpty() -> TasteInsightMode.LIKED_MORE
        else -> mode
    }
    val items = if (activeMode == TasteInsightMode.LIKED_MORE) {
        stats.likedMoreThanMal
    } else {
        stats.likedLessThanMal
    }
    if (items.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_section_taste, providerLabel),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            if (stats.likedMoreThanMal.isNotEmpty() && stats.likedLessThanMal.isNotEmpty()) {
                CompactSegmentedToggle(
                    leftLabel = stringResource(R.string.stats_taste_liked_more),
                    rightLabel = stringResource(R.string.stats_taste_rated_lower),
                    isLeftSelected = activeMode == TasteInsightMode.LIKED_MORE,
                    onSelectLeft = { onModeChange(TasteInsightMode.LIKED_MORE) },
                    onSelectRight = { onModeChange(TasteInsightMode.RATED_LOWER) },
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(
                items = items,
                key = { "${it.item.media.mediaType}_${it.item.media.mediaKey}" },
            ) { entry ->
                TasteDeltaCard(
                    deltaItem = entry,
                    titleLanguage = titleLanguage,
                    providerLabel = providerLabel,
                    onClick = {
                        onOpenDetail(
                            entry.item.media.malId,
                            entry.item.media.mediaType,
                            entry.item.media.mediaKey,
                            entry.item.media.anilistId,
                        )
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TasteDeltaCard(
    deltaItem: RatingDeltaItem,
    titleLanguage: TitleLanguage,
    providerLabel: String,
    onClick: () -> Unit,
) {
    val item = deltaItem.item
    val title = item.media.displayTitle(titleLanguage)
    val isPositive = deltaItem.delta >= 0f
    val deltaText = formatSignedDelta(deltaItem.delta, decimals = 1)
    val fontScale = LocalDensity.current.fontScale
    val cardWidth = if (fontScale >= 1.3f) 144.dp else 132.dp

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        modifier = Modifier.width(cardWidth),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.72f)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
            ) {
                MediaArtwork(
                    malId = item.media.malId,
                    imageUrl = item.enrichment?.hdCoverUrl ?: item.media.posterUrl,
                    contentDescription = null,
                    coverAccentHex = item.enrichment?.coverAccentHex,
                    crossfadeMs = 0,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.44f)
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(HeroScrimStart, HeroScrimEnd.copy(alpha = 0.86f)))),
                )
                Surface(
                    shape = CircleShape,
                    color = if (isPositive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    contentColor = if (isPositive) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                ) {
                    Text(
                        text = deltaText,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 7.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = stringResource(R.string.stats_taste_your_score, deltaItem.userScore),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        fontWeight = FontWeight.SemiBold,
                        color = OnScrimColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.stats_taste_mal_score, providerLabel, formatScore(deltaItem.communityScore)),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        fontWeight = FontWeight.Medium,
                        color = OnScrimColor.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            )
        }
    }
}
