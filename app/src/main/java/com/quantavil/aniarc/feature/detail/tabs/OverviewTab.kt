package com.quantavil.aniarc.feature.detail.tabs

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.formatCompactCount
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.MediaPosterCard
import com.quantavil.aniarc.core.designsystem.components.ScoreBadge
import com.quantavil.aniarc.core.designsystem.components.SectionHeader
import com.quantavil.aniarc.core.designsystem.components.formatScore
import com.quantavil.aniarc.core.designsystem.components.pressScale
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimMid
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimStart
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OverviewTabContent(
    media: MediaItem,
    sourceMaterial: String?,
    broadcastInfo: String?,
    serialization: String?,
    membersCount: Int?,
    relations: List<MediaRelation>,
    recommendations: List<MediaItem>,
    enrichmentsMap: Map<Pair<Int, MediaType>, AiringEnrichment>,
    effectiveTitleLanguage: TitleLanguage,
    isSynopsisExpanded: Boolean,
    onToggleSynopsis: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    modifier: Modifier = Modifier,
    showMetadata: Boolean = true,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (!media.synopsis.isNullOrBlank()) {
            DetailSynopsisSection(
                synopsis = media.synopsis.orEmpty(),
                expanded = isSynopsisExpanded,
                onToggle = onToggleSynopsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 18.dp),
            )
        }

        if (media.genres.isNotEmpty() || media.studiosOrAuthors.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
            ) {
                media.genres.forEach { genre ->
                    Surface(
                        shape = AniArcShapeTokens.Pill,
                        color = Color.Transparent,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.48f),
                        ),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        Text(
                            text = genre,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
                media.studiosOrAuthors.take(2).forEach { creator ->
                    Surface(
                        shape = AniArcShapeTokens.Pill,
                        color = Color.Transparent,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.48f),
                        ),
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ) {
                        Text(
                            text = stringResource(R.string.detail_by_creator, creator),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }

        if (showMetadata) {
            DetailMetadataSection(
                media = media,
                sourceMaterial = sourceMaterial,
                broadcastInfo = broadcastInfo,
                serialization = serialization,
                membersCount = membersCount,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = AniArcSpacing.SectionVertical),
            )
        }

        if (relations.isNotEmpty()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(bottom = AniArcSpacing.SectionVertical),
            ) {
                SectionHeader(title = stringResource(R.string.detail_relations))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter),
                ) {
                    items(
                        items = relations,
                        key = { "${it.targetType}_${it.targetMalId}_${it.relationType}" },
                    ) { relation ->
                        val relEnrich = enrichmentsMap[relation.targetMalId to relation.targetType]
                        RelationCard(
                            relation = relation,
                            posterUrlOverride = relEnrich?.hdCoverUrl ?: relation.targetPosterUrl,
                            coverAccentHex = relEnrich?.coverAccentHex,
                            onClick = { onOpenDetail(relation.targetMalId, relation.targetType) },
                        )
                    }
                }
            }
        }

        if (recommendations.isNotEmpty()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(bottom = AniArcSpacing.SectionVertical),
            ) {
                SectionHeader(title = stringResource(R.string.detail_recommendations))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter),
                ) {
                    items(
                        items = recommendations,
                        key = { "${it.mediaType}_${it.malId}" },
                    ) { rec ->
                        val recEnrich = enrichmentsMap[rec.malId to rec.mediaType]
                        MediaPosterCard(
                            malId = rec.malId,
                            title = rec.displayTitle(effectiveTitleLanguage),
                            posterUrl = recEnrich?.hdCoverUrl ?: rec.posterUrl,
                            coverAccentHex = recEnrich?.coverAccentHex,
                            mediaType = rec.mediaType,
                            meanScore = rec.meanScore,
                            showTrackingOverlay = false,
                            onClick = { onOpenDetail(rec.malId, rec.mediaType) },
                            modifier = Modifier.width(128.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DetailSynopsisSection(
    synopsis: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var hasOverflow by remember(synopsis) { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .animateContentSize(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()),
    ) {
        Text(
            text = stringResource(R.string.detail_synopsis),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = synopsis,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { result ->
                if (!expanded) {
                    hasOverflow = result.hasVisualOverflow
                }
            },
            modifier = Modifier
                .clip(AniArcShapeTokens.Chip)
                .clickable(enabled = hasOverflow || expanded, onClick = onToggle),
        )
        if (hasOverflow || expanded) {
            TextButton(
                onClick = onToggle,
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp),
            ) {
                Text(
                    text = stringResource(if (expanded) R.string.detail_show_less else R.string.detail_read_more),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
internal fun DetailMetadataSection(
    media: MediaItem,
    sourceMaterial: String?,
    broadcastInfo: String?,
    serialization: String?,
    membersCount: Int?,
    modifier: Modifier = Modifier,
) {
    val seasonYearValue = remember(media.season, media.releaseYear) {
        buildString {
            if (!media.season.isNullOrBlank()) {
                append(media.season.replaceFirstChar { it.uppercase(Locale.US) })
            }
            if (media.releaseYear != null) {
                if (isNotEmpty()) append(' ')
                append(media.releaseYear)
            }
        }.ifBlank { null }
    }
    val airingStatusFormatted = remember(media.airingStatus) {
        media.airingStatus
            .takeIf { it.isNotBlank() }
            ?.replace('_', ' ')
            ?.split(' ')
            ?.joinToString(" ") { word -> word.replaceFirstChar { it.uppercase(Locale.US) } }
    }

    val rows = buildList {
        airingStatusFormatted?.let { add(stringResource(R.string.detail_meta_status) to it) }
        seasonYearValue?.let {
            add(
                stringResource(
                    if (media.season.isNullOrBlank()) R.string.detail_meta_year else R.string.detail_meta_season,
                ) to it,
            )
        }
        if (media.mediaType == MediaType.ANIME && media.averageDurationMin != null && media.averageDurationMin > 0) {
            add(
                stringResource(R.string.detail_meta_duration) to
                    stringResource(R.string.detail_meta_duration_value, media.averageDurationMin),
            )
        }
        if (media.mediaType == MediaType.MANGA && media.totalVolumes != null && media.totalVolumes > 0) {
            add(stringResource(R.string.detail_meta_volumes) to media.totalVolumes.toString())
        }
        sourceMaterial?.takeIf { it.isNotBlank() }?.let {
            add(
                stringResource(R.string.detail_meta_source) to
                    it.replace('_', ' ').replaceFirstChar { c -> c.uppercase(Locale.US) },
            )
        }
        broadcastInfo?.takeIf { it.isNotBlank() }?.let {
            add(stringResource(R.string.detail_meta_broadcast) to it)
        }
        serialization?.takeIf { it.isNotBlank() }?.let {
            add(stringResource(R.string.detail_meta_serialization) to it)
        }
        media.meanScore?.takeIf { it > 0f }?.let {
            add(stringResource(R.string.detail_meta_score) to formatScore(it))
        }
        media.rank?.takeIf { it > 0 }?.let {
            add(stringResource(R.string.detail_meta_rank) to "#$it")
        }
        media.popularity?.takeIf { it > 0 }?.let {
            add(stringResource(R.string.detail_meta_popularity) to "#$it")
        }
        membersCount?.takeIf { it > 0 }?.let {
            add(stringResource(R.string.detail_meta_members) to formatCompactCount(it))
        }
    }

    if (rows.isEmpty()) return

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.detail_info),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Surface(
            shape = AniArcShapeTokens.PosterCard,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                rows.forEachIndexed { index, (label, value) ->
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                        )
                    }
                    if (index < rows.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RelationCard(
    relation: MediaRelation,
    posterUrlOverride: String?,
    coverAccentHex: Int?,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val relationLabel = remember(relation.relationType) {
        relation.relationType.replace('_', ' ').uppercase(Locale.US)
    }

    Box(
        modifier = Modifier
            .width(136.dp)
            .aspectRatio(2f / 3f)
            .pressScale(interactionSource)
            .clip(AniArcShapeTokens.PosterCard)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        MediaArtwork(
            malId = relation.targetMalId,
            imageUrl = posterUrlOverride,
            contentDescription = relation.targetTitle,
            coverAccentHex = coverAccentHex,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(HeroScrimStart, HeroScrimMid, HeroScrimEnd),
                    ),
                ),
        )
        val relScore = relation.meanScore
        if (relScore != null && relScore > 0f) {
            ScoreBadge(
                score = relScore,
                compact = true,
                onScrim = true,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp),
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .padding(10.dp),
        ) {
            Text(
                text = relationLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = OnScrimColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(AniArcShapeTokens.Chip)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.90f))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            )
            Text(
                text = stringResource(
                    if (relation.targetType == MediaType.ANIME) R.string.media_anime else R.string.media_manga,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = OnScrimColor.copy(alpha = 0.78f),
            )
            Text(
                text = relation.targetTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = OnScrimColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
