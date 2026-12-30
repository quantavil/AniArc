package com.quantavil.aniarc.feature.news

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.isYoutubeUrl
import com.quantavil.aniarc.core.common.openUrlInCustomTabOrBrowser
import com.quantavil.aniarc.core.common.openYoutubeUrl
import com.quantavil.aniarc.core.common.shareMedia
import com.quantavil.aniarc.core.designsystem.components.ExpressiveBackButton
import com.quantavil.aniarc.core.designsystem.components.SkeletonBox
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.MalEntityKind
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.NewsBodyBlock
import com.quantavil.aniarc.core.domain.model.NewsInlineLink
import com.quantavil.aniarc.core.domain.model.NewsLinkTarget
import com.quantavil.aniarc.core.domain.model.NewsRelatedMedia
import com.quantavil.aniarc.core.domain.model.NewsTextSpan
import com.quantavil.aniarc.core.domain.model.NewsTextStyle
import com.quantavil.aniarc.core.network.mal.MalNewsClient
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun NewsArticleScreen(
    url: String,
    title: String,
    summary: String,
    imageUrl: String?,
    publishedAt: String?,
    category: String,
    source: String,
    onBack: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    modifier: Modifier = Modifier,
    onOpenNews: (url: String, title: String) -> Unit = { _, _ -> },
    onOpenEntity: (kind: MalEntityKind, malId: Int, name: String, url: String) -> Unit = { _, _, _, _ -> },
    viewModel: NewsArticleViewModel = hiltViewModel(),
) {
    LaunchedEffect(url) {
        viewModel.load(
            url = url,
            fallbackTitle = title,
            fallbackSummary = summary,
            fallbackImageUrl = imageUrl,
            fallbackPublishedAt = publishedAt,
            category = category,
            source = source,
        )
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val effectiveUrl = state.url.ifBlank { MalNewsClient.normalizeArticleUrl(url) }
    val effectiveTitle = state.title.ifBlank { title }
    val effectiveSummary = state.summary.ifBlank { summary }
    val effectiveImageUrl = state.imageUrl ?: imageUrl
    val effectiveCategory = state.category.ifBlank { category }
    val effectiveSource = state.source.ifBlank { source }
    val effectivePublishedAt = state.publishedAt ?: publishedAt

    val normalizedHeroUrl = remember(effectiveImageUrl) {
        effectiveImageUrl?.let(MalNewsClient::normalizeArticleUrl)
    }
    val bodyBlocks = remember(state.blocks, normalizedHeroUrl) {
        if (normalizedHeroUrl == null) {
            state.blocks
        } else {
            state.blocks.filterNot { block ->
                block is NewsBodyBlock.Image &&
                    MalNewsClient.normalizeArticleUrl(block.url) == normalizedHeroUrl
            }
        }
    }

    val showTopBarOpenOriginal = effectiveUrl.isNotBlank() && (state.isLoading || bodyBlocks.isNotEmpty())

    val handleLinkClick: (NewsInlineLink) -> Unit = { link ->
        when (val target = link.target) {
            is NewsLinkTarget.Anime -> onOpenDetail(target.malId, MediaType.ANIME)

            is NewsLinkTarget.Manga -> onOpenDetail(target.malId, MediaType.MANGA)

            is NewsLinkTarget.News -> onOpenNews(target.url, link.label)

            is NewsLinkTarget.Entity -> onOpenEntity(target.kind, target.malId, target.name, link.url)

            is NewsLinkTarget.External -> if (isYoutubeUrl(target.url)) {
                openYoutubeUrl(context, target.url)
            } else {
                openUrlInCustomTabOrBrowser(context, target.url)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = navBottomInset + 40.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
            ) {
                item(key = "hero_or_topbar") {
                    if (!effectiveImageUrl.isNullOrBlank()) {
                        ArticleHeroHeader(
                            imageUrl = effectiveImageUrl,
                            showOpenOriginal = showTopBarOpenOriginal,
                            onBack = onBack,
                            onShare = { shareMedia(context, effectiveTitle, effectiveUrl) },
                            onOpenOriginal = { openUrlInCustomTabOrBrowser(context, effectiveUrl) },
                        )
                    } else {
                        ArticleTopBar(
                            showOpenOriginal = showTopBarOpenOriginal,
                            onBack = onBack,
                            onShare = { shareMedia(context, effectiveTitle, effectiveUrl) },
                            onOpenOriginal = { openUrlInCustomTabOrBrowser(context, effectiveUrl) },
                        )
                    }
                }

                item(key = "article_header") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 18.dp, bottom = 16.dp),
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (effectiveCategory.isNotBlank()) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ) {
                                    Text(
                                        text = effectiveCategory,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    )
                                }
                            }

                            val metaLabel = buildList {
                                effectiveSource.takeIf { it.isNotBlank() }?.let(::add)
                                effectivePublishedAt?.takeIf { it.isNotBlank() }?.let(::add)
                            }.joinToString(" · ")

                            if (metaLabel.isNotBlank()) {
                                Text(
                                    text = metaLabel,
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            state.commentsCount?.let { count ->
                                val formatted = remember(count) {
                                    NumberFormat.getIntegerInstance(Locale.getDefault()).format(count)
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ChatBubbleOutline,
                                            contentDescription = null,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Text(
                                            text = pluralStringResource(
                                                R.plurals.news_comments_count,
                                                count,
                                                formatted,
                                            ),
                                            style = MaterialTheme.typography.labelSmall.tabular(),
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = effectiveTitle,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                lineHeight = 34.sp,
                                letterSpacing = (-0.4).sp,
                            ),
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() },
                        )

                        state.author?.takeIf { it.isNotBlank() }?.let { author ->
                            Text(
                                text = stringResource(R.string.news_byline, author),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }

                when {
                    state.isLoading -> {
                        if (effectiveSummary.isNotBlank()) {
                            item(key = "loading_summary") {
                                Text(
                                    text = effectiveSummary,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        lineHeight = 27.sp,
                                        letterSpacing = 0.1.sp,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 7.dp),
                                )
                            }
                        }
                        item(key = "loading_skeleton") {
                            ArticleBodySkeleton(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                            )
                        }
                    }

                    bodyBlocks.isNotEmpty() -> {
                        itemsIndexed(
                            items = bodyBlocks,
                            key = { index, block -> "${block::class.simpleName}_$index" },
                        ) { _, block ->
                            when (block) {
                                is NewsBodyBlock.Paragraph -> {
                                    ArticleParagraph(
                                        text = block.text,
                                        spans = block.spans,
                                        links = block.links,
                                        onLinkClick = handleLinkClick,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 7.dp),
                                    )
                                }

                                is NewsBodyBlock.Heading -> {
                                    ArticleHeading(
                                        block = block,
                                        onLinkClick = handleLinkClick,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp)
                                            .padding(top = 18.dp, bottom = 4.dp),
                                    )
                                }

                                is NewsBodyBlock.ListItem -> {
                                    ArticleListItem(
                                        block = block,
                                        onLinkClick = handleLinkClick,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 4.dp),
                                    )
                                }

                                is NewsBodyBlock.Quote -> {
                                    ArticleQuote(
                                        block = block,
                                        onLinkClick = handleLinkClick,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 10.dp),
                                    )
                                }

                                NewsBodyBlock.Divider -> {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 14.dp),
                                    )
                                }

                                is NewsBodyBlock.Image -> {
                                    ArticleInlineImage(
                                        block = block,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 12.dp),
                                    )
                                }

                                is NewsBodyBlock.Video -> {
                                    ArticleVideoCard(
                                        block = block,
                                        onClick = { openYoutubeUrl(context, block.watchUrl) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 12.dp),
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        item(key = "fallback_summary") {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                            ) {
                                if (effectiveSummary.isNotBlank()) {
                                    Text(
                                        text = effectiveSummary,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            lineHeight = 27.sp,
                                            letterSpacing = 0.1.sp,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.padding(14.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Info,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Text(
                                            text = stringResource(R.string.news_fallback_notice),
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (effectiveUrl.isNotBlank()) {
                                        FilledTonalButton(
                                            onClick = { openUrlInCustomTabOrBrowser(context, effectiveUrl) },
                                            shapes = ButtonDefaults.shapes(),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = stringResource(R.string.news_action_read_full),
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                    TextButton(onClick = viewModel::retry) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.action_retry))
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.relatedMedia.isNotEmpty()) {
                    item(key = "mentioned_titles") {
                        MentionedTitlesSection(
                            mediaList = state.relatedMedia,
                            onOpenDetail = onOpenDetail,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .padding(top = 24.dp, bottom = 8.dp),
                        )
                    }
                }
            }

            if (navBottomInset > 0.dp) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(navBottomInset + 20.dp)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.55f to MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                                1f to MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                            ),
                        )
                        .align(Alignment.BottomCenter),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ArticleHeroHeader(
    imageUrl: String,
    showOpenOriginal: Boolean,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onOpenOriginal: () -> Unit,
) {
    val backgroundColor = MaterialTheme.colorScheme.background
    val scrimColor = MaterialTheme.colorScheme.scrim
    val actionBg = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.86f)
    val actionFg = MaterialTheme.colorScheme.onSurface
    var isImageLoaded by remember(imageUrl) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 210.dp, max = 320.dp)
            .aspectRatio(16f / 10f)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        if (!isImageLoaded) {
            SkeletonBox(
                shape = RoundedCornerShape(0.dp),
                modifier = Modifier.fillMaxSize(),
            )
        }
        AsyncImage(
            model = imageUrl,
            contentDescription = stringResource(R.string.news_hero_image_cd),
            contentScale = ContentScale.Crop,
            onSuccess = { isImageLoaded = true },
            onError = { isImageLoaded = true },
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(scrimColor.copy(alpha = 0.45f), Color.Transparent),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, backgroundColor),
                    ),
                ),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            ExpressiveBackButton(
                onClick = onBack,
                contentDescription = stringResource(R.string.action_back),
                containerColor = actionBg,
                contentColor = actionFg,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(
                    onClick = onShare,
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = actionBg,
                        contentColor = actionFg,
                    ),
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.news_action_share),
                    )
                }
                if (showOpenOriginal) {
                    FilledTonalIconButton(
                        onClick = onOpenOriginal,
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = actionBg,
                            contentColor = actionFg,
                        ),
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = stringResource(R.string.news_action_open_original),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ArticleTopBar(
    showOpenOriginal: Boolean,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onOpenOriginal: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        ExpressiveBackButton(
            onClick = onBack,
            contentDescription = stringResource(R.string.action_back),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalIconButton(
                onClick = onShare,
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = stringResource(R.string.news_action_share),
                )
            }
            if (showOpenOriginal) {
                FilledTonalIconButton(
                    onClick = onOpenOriginal,
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = stringResource(R.string.news_action_open_original),
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberRichArticleText(
    text: String,
    spans: List<NewsTextSpan>,
    links: List<NewsInlineLink>,
    onLinkClick: (NewsInlineLink) -> Unit,
    baseBold: Boolean = false,
): AnnotatedString {
    val latestOnLinkClick by rememberUpdatedState(onLinkClick)
    val internalLinkColor = MaterialTheme.colorScheme.primary
    val externalLinkColor = MaterialTheme.colorScheme.tertiary

    return remember(text, spans, links, internalLinkColor, externalLinkColor, baseBold) {
        buildAnnotatedString {
            append(text)
            spans.forEach { span ->
                val start = span.start.coerceIn(0, text.length)
                val end = span.end.coerceIn(start, text.length)
                if (end > start) {
                    val spanStyle = when (span.style) {
                        NewsTextStyle.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
                        NewsTextStyle.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
                        NewsTextStyle.UNDERLINE -> SpanStyle(textDecoration = TextDecoration.Underline)
                        NewsTextStyle.STRIKETHROUGH -> SpanStyle(textDecoration = TextDecoration.LineThrough)
                    }
                    addStyle(spanStyle, start, end)
                }
            }
            links.forEachIndexed { index, link ->
                val start = link.start.coerceIn(0, text.length)
                val end = link.end.coerceIn(start, text.length)
                if (end > start) {
                    val isInternal = link.target !is NewsLinkTarget.External
                    val linkColor = if (isInternal) internalLinkColor else externalLinkColor
                    val weight = when {
                        baseBold -> FontWeight.Bold
                        isInternal -> FontWeight.Medium
                        else -> FontWeight.Normal
                    }
                    addLink(
                        clickable = LinkAnnotation.Clickable(
                            tag = "news_link_$index",
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    color = linkColor,
                                    fontWeight = weight,
                                    textDecoration = TextDecoration.Underline,
                                ),
                            ),
                            linkInteractionListener = { latestOnLinkClick(link) },
                        ),
                        start = start,
                        end = end,
                    )
                }
            }
        }
    }
}

@Composable
private fun ArticleParagraph(
    text: String,
    spans: List<NewsTextSpan>,
    links: List<NewsInlineLink>,
    onLinkClick: (NewsInlineLink) -> Unit,
    modifier: Modifier = Modifier,
) {
    val annotated = rememberRichArticleText(
        text = text,
        spans = spans,
        links = links,
        onLinkClick = onLinkClick,
    )

    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyLarge.copy(
            lineHeight = 27.sp,
            letterSpacing = 0.1.sp,
        ),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
        modifier = modifier,
    )
}

@Composable
private fun ArticleHeading(
    block: NewsBodyBlock.Heading,
    onLinkClick: (NewsInlineLink) -> Unit,
    modifier: Modifier = Modifier,
) {
    val annotated = rememberRichArticleText(
        text = block.text,
        spans = block.spans,
        links = block.links,
        onLinkClick = onLinkClick,
        baseBold = true,
    )
    val textStyle = when {
        block.level <= 2 -> MaterialTheme.typography.titleLarge.copy(lineHeight = 28.sp)
        block.level == 3 -> MaterialTheme.typography.titleMedium.copy(lineHeight = 24.sp)
        else -> MaterialTheme.typography.titleSmall.copy(lineHeight = 22.sp)
    }

    Text(
        text = annotated,
        style = textStyle,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
private fun ArticleListItem(
    block: NewsBodyBlock.ListItem,
    onLinkClick: (NewsInlineLink) -> Unit,
    modifier: Modifier = Modifier,
) {
    val annotated = rememberRichArticleText(
        text = block.text,
        spans = block.spans,
        links = block.links,
        onLinkClick = onLinkClick,
    )
    val marker = if (block.ordered) "${block.index}." else "•"

    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier,
    ) {
        Text(
            text = marker,
            style = MaterialTheme.typography.bodyLarge.tabular().copy(lineHeight = 27.sp),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.widthIn(min = 18.dp),
        )
        Text(
            text = annotated,
            style = MaterialTheme.typography.bodyLarge.copy(
                lineHeight = 27.sp,
                letterSpacing = 0.1.sp,
            ),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ArticleQuote(
    block: NewsBodyBlock.Quote,
    onLinkClick: (NewsInlineLink) -> Unit,
    modifier: Modifier = Modifier,
) {
    val annotated = rememberRichArticleText(
        text = block.text,
        spans = block.spans,
        links = block.links,
        onLinkClick = onLinkClick,
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary),
            )
            Text(
                text = annotated,
                style = MaterialTheme.typography.bodyLarge.copy(
                    lineHeight = 26.sp,
                    fontStyle = FontStyle.Italic,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun ArticleInlineImage(
    block: NewsBodyBlock.Image,
    modifier: Modifier = Modifier,
) {
    var isLoaded by remember(block.url) { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 460.dp),
            ) {
                if (!isLoaded) {
                    SkeletonBox(
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                    )
                }
                AsyncImage(
                    model = block.url,
                    contentDescription = block.caption ?: stringResource(R.string.news_article_image_cd),
                    contentScale = ContentScale.Fit,
                    onSuccess = { isLoaded = true },
                    onError = { isLoaded = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .clip(RoundedCornerShape(20.dp)),
                )
            }
        }
        block.caption?.takeIf { it.isNotBlank() }?.let { caption ->
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun ArticleVideoCard(
    block: NewsBodyBlock.Video,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val thumbnailUrl = remember(block.youtubeId) {
        "https://img.youtube.com/vi/${block.youtubeId}/mqdefault.jpg"
    }
    var isLoaded by remember(thumbnailUrl) { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (!isLoaded) {
                SkeletonBox(
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = stringResource(R.string.news_video_thumbnail_cd),
                contentScale = ContentScale.Crop,
                onSuccess = { isLoaded = true },
                onError = { isLoaded = true },
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f)),
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(60.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.news_action_watch_youtube),
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.news_action_watch_youtube),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MentionedTitlesSection(
    mediaList: List<NewsRelatedMedia>,
    onOpenDetail: (Int, MediaType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.news_mentioned_titles),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() },
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            mediaList.forEach { media ->
                val isAnime = media.mediaType == MediaType.ANIME
                Surface(
                    shape = AniArcShapeTokens.Pill,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = { onOpenDetail(media.malId, media.mediaType) },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        Icon(
                            imageVector = if (isAnime) Icons.Rounded.LiveTv else Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = stringResource(
                                if (isAnime) R.string.news_media_anime else R.string.news_media_manga,
                            ),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = media.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArticleBodySkeleton(
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier,
    ) {
        repeat(4) { idx ->
            SkeletonBox(
                shape = AniArcShapeTokens.Chip,
                modifier = Modifier
                    .fillMaxWidth(if (idx == 3) 0.68f else 1f)
                    .height(14.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        repeat(3) { idx ->
            SkeletonBox(
                shape = AniArcShapeTokens.Chip,
                modifier = Modifier
                    .fillMaxWidth(if (idx == 2) 0.54f else 0.96f)
                    .height(14.dp),
            )
        }
    }
}
