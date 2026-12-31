package com.quantavil.aniarc.feature.explore

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.formatCompactCount
import com.quantavil.aniarc.core.designsystem.components.ConnectedChoiceGroup
import com.quantavil.aniarc.core.designsystem.components.ExpressiveChoicePills
import com.quantavil.aniarc.core.designsystem.components.ExpressiveEmptyState
import com.quantavil.aniarc.core.designsystem.components.ExpressivePageHeader
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.RankNumeral
import com.quantavil.aniarc.core.designsystem.components.SkeletonBox
import com.quantavil.aniarc.core.designsystem.components.formatMediaFormatLabel
import com.quantavil.aniarc.core.designsystem.components.formatScore
import com.quantavil.aniarc.core.designsystem.components.formatStatusLabel
import com.quantavil.aniarc.core.designsystem.components.rememberRankNumeral
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry

private val RANK_CARD_SHAPE = RoundedCornerShape(22.dp)
private val SPOTLIGHT_SHAPE = RoundedCornerShape(26.dp)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RankingsScreen(
    mediaType: MediaType,
    initialRanking: String,
    onBack: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RankingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(mediaType, initialRanking) {
        viewModel.initialize(mediaType, initialRanking)
    }

    QuickAddSnackbarEffect(
        events = viewModel.events,
        snackbarHostState = snackbarHostState,
        onOpenDetail = onOpenDetail,
    )

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val activeRankingLabel = rankingCategoryLabel(uiState.selectedRanking, uiState.mediaType)
    val subtitleText = if (uiState.isLoading && uiState.items.isEmpty()) {
        stringResource(R.string.rankings_subtitle_loading)
    } else {
        pluralStringResource(
            R.plurals.rankings_subtitle_count,
            uiState.items.size,
            activeRankingLabel,
            uiState.items.size,
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = navBottomInset + 16.dp),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(bottom = navBottomInset + 32.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            item(key = "header", contentType = "header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ExpressivePageHeader(
                        title = stringResource(
                            if (uiState.mediaType == MediaType.ANIME) {
                                R.string.explore_rankings_anime_title
                            } else {
                                R.string.explore_rankings_manga_title
                            },
                        ),
                        subtitle = subtitleText,
                        onBackClick = onBack,
                        backContentDescription = stringResource(R.string.rankings_back_cd),
                    )

                    ConnectedChoiceGroup(
                        options = listOf(MediaType.ANIME, MediaType.MANGA),
                        selected = uiState.mediaType,
                        label = { type ->
                            stringResource(
                                if (type == MediaType.ANIME) {
                                    R.string.explore_scope_anime
                                } else {
                                    R.string.explore_scope_manga
                                },
                            )
                        },
                        onSelect = viewModel::onMediaTypeChange,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )

                    Spacer(Modifier.height(12.dp))

                    ExpressiveChoicePills(
                        options = RankingCategories.rankingIdsFor(uiState.mediaType),
                        selected = uiState.selectedRanking,
                        label = { id -> rankingCategoryLabel(id, uiState.mediaType) },
                        onSelect = viewModel::selectRanking,
                    )

                    Spacer(Modifier.height(14.dp))
                }
            }

            when {
                uiState.isLoading && uiState.items.isEmpty() -> {
                    item(key = "spotlight_skel", contentType = "skeleton_spotlight") {
                        SkeletonBox(
                            shape = SPOTLIGHT_SHAPE,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .height(176.dp),
                        )
                    }
                    itemsIndexed(
                        items = List(6) { it },
                        key = { _, idx -> "rank_skel_$idx" },
                        contentType = { _, _ -> "skeleton_row" },
                    ) { _, _ ->
                        RankedSkeletonRow(
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(top = 9.dp),
                        )
                    }
                }

                uiState.hasError && uiState.items.isEmpty() -> {
                    item(key = "error", contentType = "error") {
                        ExpressiveEmptyState(
                            icon = Icons.Rounded.ErrorOutline,
                            title = stringResource(R.string.rankings_error_title),
                            body = uiState.errorMessage ?: stringResource(R.string.explore_rankings_error),
                            action = {
                                Button(
                                    onClick = viewModel::retry,
                                    shapes = ButtonDefaults.shapes(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.explore_retry),
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            },
                        )
                    }
                }

                uiState.items.isEmpty() -> {
                    item(key = "empty", contentType = "empty") {
                        ExpressiveEmptyState(
                            icon = Icons.Rounded.Leaderboard,
                            title = stringResource(R.string.rankings_empty_title),
                            body = stringResource(R.string.rankings_empty_body),
                        )
                    }
                }

                else -> {
                    if (uiState.hasError) {
                        item(key = "inline_error", contentType = "inline_error") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = uiState.errorMessage ?: stringResource(R.string.explore_rankings_error),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f),
                                )
                                FilledTonalButton(onClick = viewModel::retry) {
                                    Text(stringResource(R.string.explore_retry))
                                }
                            }
                        }
                    }

                    val spotlightItem = uiState.items.first()
                    item(
                        key = "spotlight_${spotlightItem.mediaType}_${spotlightItem.malId}",
                        contentType = "spotlight",
                    ) {
                        RankSpotlightHeroCard(
                            item = spotlightItem,
                            categoryLabel = activeRankingLabel,
                            enrichment = uiState.enrichmentFor(spotlightItem),
                            entry = uiState.libraryEntriesMap[spotlightItem.malId],
                            titleLanguage = uiState.titleLanguage,
                            onClick = { onOpenDetail(spotlightItem.malId, spotlightItem.mediaType) },
                            onQuickAdd = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.quickAdd(spotlightItem)
                            },
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 12.dp),
                        )
                    }

                    val remaining = uiState.items.drop(1).distinctBy { it.mediaType to it.malId }
                    itemsIndexed(
                        items = remaining,
                        key = { _, item -> "ranked_${item.mediaType}_${item.malId}" },
                        contentType = { _, _ -> "ranked_row" },
                    ) { index, item ->
                        RankedBannerFadeRow(
                            rank = index + 2,
                            item = item,
                            enrichment = uiState.enrichmentFor(item),
                            entry = uiState.libraryEntriesMap[item.malId],
                            titleLanguage = uiState.titleLanguage,
                            onClick = { onOpenDetail(item.malId, item.mediaType) },
                            onQuickAdd = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.quickAdd(item)
                            },
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(top = if (index == 0) 0.dp else 9.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RankSpotlightHeroCard(
    item: MediaItem,
    categoryLabel: String,
    enrichment: AiringEnrichment?,
    entry: UserEntry?,
    titleLanguage: TitleLanguage,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayTitle = item.displayTitle(titleLanguage)
    val bannerUrl = enrichment?.bannerUrl ?: enrichment?.hdCoverUrl ?: item.posterUrl
    val oneNumeral = rememberRankNumeral(number = 1, height = 104.dp)
    val scrimColor = MaterialTheme.colorScheme.scrim

    Surface(
        onClick = onClick,
        shape = SPOTLIGHT_SHAPE,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .height(176.dp),
    ) {
        Box(Modifier.fillMaxSize()) {
            MediaArtwork(
                malId = item.malId,
                imageUrl = bannerUrl,
                contentDescription = displayTitle,
                coverAccentHex = enrichment?.coverAccentHex,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val brush = Brush.horizontalGradient(
                            0f to scrimColor.copy(alpha = 0.88f),
                            0.58f to scrimColor.copy(alpha = 0.45f),
                            1f to scrimColor.copy(alpha = 0.2f),
                        )
                        onDrawBehind { drawRect(brush) }
                    },
            )

            RankNumeral(
                numeral = oneNumeral,
                coverAccentHex = enrichment?.coverAccentHex,
                strokeWidth = 0.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp)
                    .offset(y = 10.dp),
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(0.72f)
                    .padding(16.dp),
            ) {
                val tagText = buildString {
                    append(stringResource(R.string.rankings_spotlight_tag, categoryLabel.uppercase()))
                    item.meanScore?.takeIf { it > 0f }?.let {
                        append("  ·  ★ ${formatScore(it)}")
                    }
                }
                Text(
                    text = tagText,
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    fontWeight = FontWeight.ExtraBold,
                    color = OnScrimColor.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = OnScrimColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = formatMediaMeta(item)
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = OnScrimColor.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(2.dp))
                QuickAddOrStatusAction(
                    item = item,
                    entry = entry,
                    testTagPrefix = "rankings_add",
                    onQuickAdd = onQuickAdd,
                    onScrim = true,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RankedBannerFadeRow(
    rank: Int,
    item: MediaItem,
    enrichment: AiringEnrichment?,
    entry: UserEntry?,
    titleLanguage: TitleLanguage,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayTitle = item.displayTitle(titleLanguage)
    val posterUrl = enrichment?.hdCoverUrl ?: item.posterUrl
    val fadeUrl = enrichment?.bannerUrl ?: posterUrl
    val cardColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val numeral = rememberRankNumeral(number = rank, height = 38.dp)
    val context = LocalContext.current

    Surface(
        onClick = onClick,
        shape = RANK_CARD_SHAPE,
        color = cardColor,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 102.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (!fadeUrl.isNullOrBlank()) {
                val request = remember(context, fadeUrl) {
                    ImageRequest.Builder(context)
                        .data(fadeUrl)
                        .crossfade(false)
                        .build()
                }
                Box(modifier = Modifier.matchParentSize()) {
                    AsyncImage(
                        model = request,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.36f,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxWidth(0.72f)
                            .fillMaxHeight()
                            .drawWithCache {
                                val fade = Brush.horizontalGradient(
                                    0f to cardColor,
                                    0.55f to cardColor.copy(alpha = 0.55f),
                                    1f to Color.Transparent,
                                )
                                onDrawWithContent {
                                    drawContent()
                                    drawRect(fade)
                                }
                            },
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 11.dp),
            ) {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier.width(if (rank >= 10) 92.dp else 80.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(54.dp)
                            .height(78.dp)
                            .clip(RoundedCornerShape(13.dp)),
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
                    RankNumeral(
                        numeral = numeral,
                        coverAccentHex = enrichment?.coverAccentHex,
                        cutoutColor = cardColor,
                        strokeWidth = 8.dp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .zIndex(2f)
                            .offset(y = 2.dp),
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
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
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val validScore = item.meanScore?.takeIf { it > 0f }
                    val validMembers = item.memberCount?.takeIf { it > 0 }
                    if (validScore != null || validMembers != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 2.dp),
                        ) {
                            if (validScore != null) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.88f),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(12.dp),
                                        )
                                        Text(
                                            text = formatScore(validScore),
                                            style = MaterialTheme.typography.labelSmall.tabular(),
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                            if (validMembers != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.People,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = formatCompactCount(validMembers),
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.width(8.dp))

                QuickAddOrStatusAction(
                    item = item,
                    entry = entry,
                    testTagPrefix = "rankings_add",
                    onQuickAdd = onQuickAdd,
                )
            }
        }
    }
}

@Composable
private fun RankedSkeletonRow(
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RANK_CARD_SHAPE,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            SkeletonBox(
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .width(34.dp)
                    .height(34.dp),
            )
            SkeletonBox(
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier
                    .width(54.dp)
                    .height(78.dp),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                SkeletonBox(
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .height(14.dp),
                )
                SkeletonBox(
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth(0.48f)
                        .height(11.dp),
                )
                SkeletonBox(
                    shape = CircleShape,
                    modifier = Modifier
                        .width(52.dp)
                        .height(16.dp),
                )
            }
        }
    }
}

@Composable
private fun rankingCategoryLabel(id: String, type: MediaType): String = when (id) {
    RankingCategories.RANKING_AIRING -> stringResource(R.string.explore_ranking_airing_anime)

    RankingCategories.RANKING_UPCOMING -> stringResource(R.string.explore_ranking_upcoming_anime)

    RankingCategories.RANKING_ALL -> stringResource(
        if (type == MediaType.ANIME) {
            R.string.explore_ranking_all_anime
        } else {
            R.string.explore_ranking_all_manga
        },
    )

    RankingCategories.RANKING_TV -> stringResource(R.string.explore_ranking_tv)

    RankingCategories.RANKING_MOVIE -> stringResource(R.string.explore_ranking_movie)

    RankingCategories.RANKING_OVA -> stringResource(R.string.explore_ranking_ova)

    RankingCategories.RANKING_ONA -> stringResource(R.string.explore_ranking_ona)

    RankingCategories.RANKING_SPECIAL -> stringResource(R.string.explore_ranking_special)

    RankingCategories.RANKING_MANGA -> stringResource(R.string.explore_ranking_top_manga)

    RankingCategories.RANKING_ONESHOTS -> stringResource(R.string.explore_ranking_oneshots)

    RankingCategories.RANKING_DOUJIN -> stringResource(R.string.explore_ranking_doujin)

    RankingCategories.RANKING_LIGHTNOVELS -> stringResource(R.string.explore_ranking_lightnovels)

    RankingCategories.RANKING_NOVELS -> stringResource(R.string.explore_ranking_novels)

    RankingCategories.RANKING_MANHWA -> stringResource(R.string.explore_ranking_manhwa)

    RankingCategories.RANKING_MANHUA -> stringResource(R.string.explore_ranking_manhua)

    RankingCategories.RANKING_FAVORITE -> stringResource(
        if (type == MediaType.ANIME) {
            R.string.explore_ranking_favorite_anime
        } else {
            R.string.explore_ranking_favorite_manga
        },
    )

    else -> stringResource(
        if (type == MediaType.ANIME) {
            R.string.explore_ranking_popular_anime
        } else {
            R.string.explore_ranking_popular_manga
        },
    )
}
