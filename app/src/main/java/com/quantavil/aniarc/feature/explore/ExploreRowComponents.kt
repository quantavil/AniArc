package com.quantavil.aniarc.feature.explore

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.StatusBadge
import com.quantavil.aniarc.core.designsystem.components.formatMediaFormatLabel
import com.quantavil.aniarc.core.designsystem.components.formatScore
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry

internal fun formatMediaMeta(item: MediaItem): String = buildList {
    if (item.format.isNotBlank()) add(formatMediaFormatLabel(item.format))
    item.releaseYear?.let { add(it.toString()) }
    item.totalUnits?.let { units ->
        add(if (item.mediaType == MediaType.ANIME) "$units ep" else "$units ch")
    }
}.joinToString(" • ")

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun QuickAddOrStatusAction(
    item: MediaItem,
    entry: UserEntry?,
    testTagPrefix: String,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
    onScrim: Boolean = false,
) {
    if (entry != null) {
        StatusBadge(
            status = entry.status,
            mediaType = item.mediaType,
            compact = onScrim,
            onScrim = onScrim,
            modifier = modifier,
        )
    } else if (onScrim) {
        Button(
            onClick = onQuickAdd,
            shapes = ButtonDefaults.shapes(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            modifier = modifier
                .heightIn(min = 34.dp)
                .testTag("${testTagPrefix}_${item.malId}"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.explore_add_btn),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    } else {
        FilledTonalButton(
            onClick = onQuickAdd,
            shapes = ButtonDefaults.shapes(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = modifier
                .heightIn(min = 38.dp)
                .testTag("${testTagPrefix}_${item.malId}"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.explore_add_btn),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExploreResultRow(
    item: MediaItem,
    index: Int,
    count: Int,
    enrichment: AiringEnrichment?,
    entry: UserEntry?,
    titleLanguage: TitleLanguage,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "explore_add",
) {
    val displayTitle = item.displayTitle(titleLanguage)
    val posterUrl = enrichment?.hdCoverUrl ?: item.posterUrl
    val shape = ListItemDefaults.segmentedShapes(index = index, count = count).shape

    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(82.dp)
                    .clip(RoundedCornerShape(14.dp)),
            ) {
                MediaArtwork(
                    malId = item.malId,
                    imageUrl = posterUrl,
                    contentDescription = displayTitle,
                    coverAccentHex = enrichment?.coverAccentHex,
                    crossfadeMs = 0,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = formatMediaMeta(item)
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item.meanScore?.takeIf { it > 0f }?.let { score ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = formatScore(score),
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            QuickAddOrStatusAction(
                item = item,
                entry = entry,
                testTagPrefix = testTagPrefix,
                onQuickAdd = onQuickAdd,
            )
        }
    }
}
