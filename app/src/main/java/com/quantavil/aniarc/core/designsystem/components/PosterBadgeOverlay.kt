package com.quantavil.aniarc.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.domain.model.BadgeCorner
import com.quantavil.aniarc.core.domain.model.CardBadgeConfig
import com.quantavil.aniarc.core.domain.model.DubStatus

/**
 * Shared overlay for placing MAL score, color-coded user score, dub pill, and optional
 * sync indicator on poster cards. Badges assigned to the same corner automatically stack
 * vertically in deterministic priority order so they never overlap.
 */
@Composable
fun BoxScope.PosterBadgeOverlay(
    config: CardBadgeConfig,
    communityScore: Float?,
    userScore: Int?,
    dubStatus: DubStatus,
    isAnime: Boolean,
    hasBottomProgressBar: Boolean,
    modifier: Modifier = Modifier,
    syncBadge: (@Composable () -> Unit)? = null,
) {
    val showMal = config.showMalScore && communityScore != null && communityScore > 0f
    val showUser = config.showUserScore && userScore != null && userScore > 0
    val showDub = config.showDubBadge && isAnime && (dubStatus == DubStatus.DUBBED || dubStatus == DubStatus.PARTIAL_DUB)

    val cornerOrder = listOf(
        BadgeCorner.TOP_START,
        BadgeCorner.TOP_END,
        BadgeCorner.BOTTOM_START,
        BadgeCorner.BOTTOM_END,
    )

    Box(modifier = modifier.fillMaxSize()) {
        cornerOrder.forEach { corner ->
            val malHere = showMal && config.malScoreCorner == corner
            val userHere = showUser && config.userScoreCorner == corner
            val dubHere = showDub && config.dubBadgeCorner == corner
            val syncHere = syncBadge != null && corner == BadgeCorner.BOTTOM_START
            val hasAnyBadge = (malHere || userHere) || (dubHere || syncHere)

            if (hasAnyBadge) {
                val isEnd = corner == BadgeCorner.TOP_END || corner == BadgeCorner.BOTTOM_END
                val isBottom = corner == BadgeCorner.BOTTOM_START || corner == BadgeCorner.BOTTOM_END
                val alignment = when (corner) {
                    BadgeCorner.TOP_START -> Alignment.TopStart
                    BadgeCorner.TOP_END -> Alignment.TopEnd
                    BadgeCorner.BOTTOM_START -> Alignment.BottomStart
                    BadgeCorner.BOTTOM_END -> Alignment.BottomEnd
                }
                val bottomPadding = if (isBottom && hasBottomProgressBar) 8.dp else 6.dp
                Column(
                    horizontalAlignment = if (isEnd) Alignment.End else Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .align(alignment)
                        .padding(
                            start = 6.dp,
                            end = 6.dp,
                            top = if (isBottom) 0.dp else 6.dp,
                            bottom = if (isBottom) bottomPadding else 0.dp,
                        ),
                ) {
                    if (malHere) {
                        ScoreBadge(
                            score = communityScore,
                            compact = true,
                            onScrim = true,
                        )
                    }
                    if (userHere) {
                        UserScoreBadge(
                            score = userScore,
                            compact = true,
                            colorCoded = true,
                        )
                    }
                    if (syncHere) {
                        syncBadge()
                    }
                    if (dubHere) {
                        DubBadgePill(dubStatus = dubStatus)
                    }
                }
            }
        }
    }
}

@Composable
fun DubBadgePill(
    dubStatus: DubStatus,
    modifier: Modifier = Modifier,
) {
    val isFullDub = dubStatus == DubStatus.DUBBED
    val contentDescription = stringResource(
        if (isFullDub) R.string.dub_badge else R.string.dub_badge_partial,
    )
    Surface(
        shape = CircleShape,
        color = HeroScrimEnd.copy(alpha = 0.78f),
        contentColor = OnScrimColor,
        modifier = modifier.clearAndSetSemantics { this.contentDescription = contentDescription },
    ) {
        Text(
            text = stringResource(
                if (isFullDub) R.string.dub_badge else R.string.dub_badge_partial_compact,
            ),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = OnScrimColor,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
