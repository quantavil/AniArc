package com.quantavil.aniarc.feature.explore

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.StatusBadge
import com.quantavil.aniarc.core.designsystem.components.formatMediaFormatLabel
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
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
