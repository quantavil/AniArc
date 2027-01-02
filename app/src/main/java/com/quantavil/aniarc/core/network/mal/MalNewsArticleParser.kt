package com.quantavil.aniarc.core.network.mal

import com.quantavil.aniarc.core.common.isSafeHttpUrl
import com.quantavil.aniarc.core.domain.model.MalEntityKind
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.NewsArticleDetail
import com.quantavil.aniarc.core.domain.model.NewsBodyBlock
import com.quantavil.aniarc.core.domain.model.NewsInlineLink
import com.quantavil.aniarc.core.domain.model.NewsLinkTarget
import com.quantavil.aniarc.core.domain.model.NewsRelatedMedia
import com.quantavil.aniarc.core.domain.model.NewsTextSpan
import com.quantavil.aniarc.core.domain.model.NewsTextStyle
import io.ktor.http.Url
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import java.util.EnumMap
import java.util.Locale
import org.jsoup.nodes.Node as JsoupNode

private const val MAX_DEPTH = 64
private const val MAL_BASE_URL = "https://myanimelist.net"
private const val BOILERPLATE_SELECTOR =
    "noscript, div.tags, div.sns-unit, div.social-share, div.share-buttons, button, script, style"
private val IGNORED_TAGS = setOf("script", "style", "noscript", "button")
private val INLINE_TAG_STYLES = mapOf(
    "b" to NewsTextStyle.BOLD,
    "strong" to NewsTextStyle.BOLD,
    "i" to NewsTextStyle.ITALIC,
    "em" to NewsTextStyle.ITALIC,
    "u" to NewsTextStyle.UNDERLINE,
    "s" to NewsTextStyle.STRIKETHROUGH,
    "del" to NewsTextStyle.STRIKETHROUGH,
    "strike" to NewsTextStyle.STRIKETHROUGH,
)

private val AUTHOR_FALLBACK_REGEX = Regex(
    """\bby\s+<a\b[^>]*>(.*?)</a>""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
)
private val COMMENTS_COUNT_REGEX = Regex(
    """([\d,]+)\s+comments?\b""",
    RegexOption.IGNORE_CASE,
)
private val MAL_PRODUCER_URL_REGEX = Regex(
    """^https?://(?:www\.)?myanimelist\.net/anime/producer/(\d+)(?:/|$|\?)""",
    RegexOption.IGNORE_CASE,
)
private val MAL_MAGAZINE_URL_REGEX = Regex(
    """^https?://(?:www\.)?myanimelist\.net/manga/magazine/(\d+)(?:/|$|\?)""",
    RegexOption.IGNORE_CASE,
)
private val MAL_PERSON_URL_REGEX = Regex(
    """^https?://(?:www\.)?myanimelist\.net/people/(\d+)(?:/|$|\?)""",
    RegexOption.IGNORE_CASE,
)
private val MAL_CHARACTER_URL_REGEX = Regex(
    """^https?://(?:www\.)?myanimelist\.net/character/(\d+)(?:/|$|\?)""",
    RegexOption.IGNORE_CASE,
)
private val MAL_NEWS_URL_REGEX = Regex(
    """^https?://(?:www\.)?myanimelist\.net/news/(\d+)(?:/|$|\?)""",
    RegexOption.IGNORE_CASE,
)
private val MAL_MEDIA_URL_REGEX = Regex(
    """^https?://(?:www\.)?myanimelist\.net/(anime|manga)/(\d+)(?:/|$|\?)""",
    RegexOption.IGNORE_CASE,
)
private val YOUTUBE_EMBED_REGEX = Regex(
    """youtube(?:-nocookie)?\.com/embed/([A-Za-z0-9_-]{6,20})""",
    RegexOption.IGNORE_CASE,
)
private val WHITESPACE_REGEX = Regex("""\s+""")

internal fun parseMalArticleHtml(url: String, html: String): NewsArticleDetail {
    if (html.isBlank()) return NewsArticleDetail(url = url)

    val document = Jsoup.parse(html, MAL_BASE_URL)
    document.select("script, style").remove()

    val container = document.selectFirst("div.news-container") ?: document.body()
    val title = container.selectFirst("h1.title")
        ?.text()
        ?.let(::normalizeArticleWhitespace)
        ?.takeIf { it.isNotEmpty() }

    val infoEl = container.selectFirst("div.information")
    val author = infoEl?.let(::extractAuthor)
    val publishedLabel = infoEl?.let(::extractInfoDate)
    val commentsCount = infoEl?.let { el ->
        COMMENTS_COUNT_REGEX.find(el.text())
            ?.groupValues?.getOrNull(1)
            ?.replace(",", "")
            ?.toIntOrNull()
    }

    val contentEl = container.selectFirst("div.content.clearfix")
    val builder = ArticleBodyBuilder()
    if (contentEl != null) {
        contentEl.select(BOILERPLATE_SELECTOR).remove()
        builder.walkChildren(contentEl)
        builder.flushBlock()
    }

    return NewsArticleDetail(
        url = url,
        title = title,
        author = author,
        publishedLabel = publishedLabel,
        commentsCount = commentsCount,
        heroImageUrl = builder.heroImageUrl,
        blocks = builder.blocks,
        relatedMedia = builder.relatedMap.values.toList(),
    )
}

fun parseMalLinkTarget(href: String, label: String): NewsLinkTarget {
    val producerId = MAL_PRODUCER_URL_REGEX.find(href)?.groupValues?.getOrNull(1)?.toIntOrNull()
    val magazineId = MAL_MAGAZINE_URL_REGEX.find(href)?.groupValues?.getOrNull(1)?.toIntOrNull()
    val personId = MAL_PERSON_URL_REGEX.find(href)?.groupValues?.getOrNull(1)?.toIntOrNull()
    val characterId = MAL_CHARACTER_URL_REGEX.find(href)?.groupValues?.getOrNull(1)?.toIntOrNull()
    val newsId = MAL_NEWS_URL_REGEX.find(href)?.groupValues?.getOrNull(1)
    val mediaMatch = MAL_MEDIA_URL_REGEX.find(href)

    return when {
        producerId != null -> NewsLinkTarget.Entity(MalEntityKind.PRODUCER, producerId, label)
        magazineId != null -> NewsLinkTarget.Entity(MalEntityKind.MAGAZINE, magazineId, label)
        personId != null -> NewsLinkTarget.Entity(MalEntityKind.PERSON, personId, label)
        characterId != null -> NewsLinkTarget.Entity(MalEntityKind.CHARACTER, characterId, label)
        newsId != null -> NewsLinkTarget.News(newsId = newsId, url = href)
        mediaMatch != null -> mediaTarget(mediaMatch, href)
        else -> NewsLinkTarget.External(href)
    }
}

private fun mediaTarget(match: MatchResult, href: String): NewsLinkTarget {
    val type = match.groupValues.getOrNull(1)?.lowercase(Locale.ROOT)
    val id = match.groupValues.getOrNull(2)?.toIntOrNull()
    return when {
        id == null -> NewsLinkTarget.External(href)
        type == "anime" -> NewsLinkTarget.Anime(id)
        type == "manga" -> NewsLinkTarget.Manga(id)
        else -> NewsLinkTarget.External(href)
    }
}

private class ArticleBodyBuilder {
    private data class OpenAnchor(val href: String, var start: Int)
    private data class ListContext(val ordered: Boolean, var nextIndex: Int)
    private sealed interface PendingBlockMode {
        data object Paragraph : PendingBlockMode
        data class Heading(val level: Int) : PendingBlockMode
        data class ListItem(val ordered: Boolean, val index: Int) : PendingBlockMode
    }

    val blocks = mutableListOf<NewsBodyBlock>()
    val relatedMap = LinkedHashMap<Pair<MediaType, Int>, NewsRelatedMedia>()
    var heroImageUrl: String? = null
        private set

    private var lastImageUrl: String? = null
    private val out = StringBuilder()
    private val links = mutableListOf<NewsInlineLink>()
    private val spans = mutableListOf<NewsTextSpan>()
    private val activeStyleCounts = EnumMap<NewsTextStyle, Int>(NewsTextStyle::class.java)
    private val activeStyleStarts = EnumMap<NewsTextStyle, Int>(NewsTextStyle::class.java)
    private val openAnchors = ArrayDeque<OpenAnchor>()
    private val listStack = ArrayDeque<ListContext>()
    private var blockMode: PendingBlockMode = PendingBlockMode.Paragraph
    private var quoteDepth = 0
    private var currentDepth = 0
    private var pendingSpace = false
    private var pendingNewline = false

    fun walkChildren(parent: Element) {
        if (currentDepth >= MAX_DEPTH) return
        currentDepth += 1
        try {
            val nodes = parent.childNodes()
            var idx = 0
            while (idx < nodes.size) {
                val node: JsoupNode = nodes[idx]
                when (node) {
                    is TextNode -> appendPlainText(node.text())
                    is Element -> idx = handleElement(node, nodes, idx)
                }
                idx += 1
            }
        } finally {
            currentDepth -= 1
        }
    }

    private fun handleElement(node: Element, nodes: List<JsoupNode>, idx: Int): Int {
        val tag = node.tagName().lowercase(Locale.ROOT)
        if (tag == "br") return handleBreak(nodes, idx)
        val inlineStyle = INLINE_TAG_STYLES[tag]
        when {
            inlineStyle != null -> withStyle(inlineStyle, node)
            tag in IGNORED_TAGS -> Unit
            tag.length == 2 && tag[0] == 'h' && tag[1] in '1'..'6' -> handleHeading(tag, node)
            else -> handleStructuralElement(tag, node)
        }
        return idx
    }

    private fun handleStructuralElement(tag: String, node: Element) {
        when (tag) {
            "img" -> handleImage(node)

            "iframe" -> handleIframe(node)

            "a" -> appendAnchor(node)

            "ul", "ol" -> handleList(tag, node)

            "li" -> handleListItem(node)

            "blockquote" -> handleBlockquote(node)

            "hr" -> {
                flushBlock()
                blocks.add(NewsBodyBlock.Divider)
            }

            "figure" -> handleFigure(node)

            "figcaption" -> {
                flushBlock()
                withStyle(NewsTextStyle.ITALIC, node)
                flushBlock()
            }

            "table" -> handleTable(node)

            "p", "div" -> {
                flushBlock()
                walkChildren(node)
                flushBlock()
            }

            else -> walkChildren(node)
        }
    }

    private fun handleBreak(nodes: List<JsoupNode>, idx: Int): Int {
        var lookAhead = idx + 1
        var foundAnotherBr = false
        var lastBrIndex = idx
        while (lookAhead < nodes.size) {
            val candidate = nodes[lookAhead]
            when {
                candidate is TextNode && candidate.isBlank -> lookAhead += 1

                candidate is Element && candidate.tagName().equals("br", ignoreCase = true) -> {
                    foundAnotherBr = true
                    lastBrIndex = lookAhead
                    lookAhead += 1
                }

                else -> break
            }
        }
        if (foundAnotherBr) {
            flushBlock()
            return lastBrIndex
        }
        if (out.isNotEmpty()) {
            pendingNewline = true
            pendingSpace = false
        }
        return idx
    }

    private fun withStyle(style: NewsTextStyle, node: Element) {
        enterStyle(style)
        walkChildren(node)
        exitStyle(style)
    }

    private fun handleHeading(tag: String, node: Element) {
        flushBlock()
        val previousMode = blockMode
        blockMode = PendingBlockMode.Heading(tag[1].digitToIntOrNull() ?: 2)
        walkChildren(node)
        flushBlock()
        blockMode = previousMode
    }

    private fun handleList(tag: String, node: Element) {
        flushBlock()
        listStack.addLast(ListContext(ordered = tag == "ol", nextIndex = 1))
        walkChildren(node)
        flushBlock()
        listStack.removeLast()
    }

    private fun handleListItem(node: Element) {
        flushBlock()
        val previousMode = blockMode
        val listCtx = listStack.lastOrNull()
        val itemIndex = listCtx?.nextIndex ?: 1
        if (listCtx != null) {
            listCtx.nextIndex = itemIndex + 1
        }
        blockMode = PendingBlockMode.ListItem(
            ordered = listCtx?.ordered ?: false,
            index = itemIndex,
        )
        walkChildren(node)
        flushBlock()
        blockMode = previousMode
    }

    private fun handleBlockquote(node: Element) {
        flushBlock()
        quoteDepth += 1
        walkChildren(node)
        flushBlock()
        quoteDepth -= 1
    }

    private fun handleFigure(node: Element) {
        val imgs = node.select("img")
        val hasIframe = node.selectFirst("iframe") != null
        if (imgs.size == 1 && !hasIframe) {
            val caption = node.selectFirst("figcaption")
                ?.text()
                ?.let(::normalizeArticleWhitespace)
                ?.takeIf { it.isNotEmpty() }
            handleImage(imgs[0], overrideCaption = caption)
        } else {
            flushBlock()
            walkChildren(node)
            flushBlock()
        }
    }

    private fun handleTable(table: Element) {
        flushBlock()
        directTableRows(table).forEach { row ->
            flushBlock()
            val cells = row.children().filter { cell ->
                val cellTag = cell.tagName().lowercase(Locale.ROOT)
                cellTag == "th" || cellTag == "td"
            }
            var wroteCell = false
            cells.forEach { cell ->
                if (cell.text().isBlank() && cell.selectFirst("img, iframe") == null) {
                    return@forEach
                }
                if (wroteCell && out.isNotEmpty()) {
                    flushPendingWhitespace()
                    out.append(" | ")
                    pendingSpace = false
                }
                val isHeader = cell.tagName().equals("th", ignoreCase = true)
                if (isHeader) withStyle(NewsTextStyle.BOLD, cell) else walkChildren(cell)
                wroteCell = true
            }
            flushBlock()
        }
    }

    private fun appendAnchor(anchor: Element) {
        val href = resolveMalUrl(anchor.attr("href").trim())
        val shouldTrack = href.isNotEmpty() && isSafeHttpUrl(href)
        if (shouldTrack) {
            flushPendingWhitespace()
            openAnchors.addLast(OpenAnchor(href = href, start = out.length))
        }
        walkChildren(anchor)
        if (shouldTrack && openAnchors.isNotEmpty()) {
            val closed = openAnchors.removeLast()
            emitLink(closed.href, closed.start, out.length)
        }
    }

    private fun handleImage(img: Element, overrideCaption: String? = null) {
        val rawSrc = img.attr("data-src").ifBlank { img.attr("src") }
        val imageUrl = resolveMalUrl(rawSrc)
            .takeIf { MalNewsClient.isPinnedMalNewsAssetUrl(it) }
            ?: return
        if (shouldSkipImage(img, imageUrl)) return

        flushBlock()
        if (heroImageUrl == null) {
            heroImageUrl = imageUrl
        }
        if (imageUrl != lastImageUrl) {
            val caption = overrideCaption?.takeIf { it.isNotBlank() }
                ?: img.attr("alt").ifBlank { img.attr("title") }
                    .let(::normalizeArticleWhitespace)
                    .takeIf { it.isNotEmpty() && !it.equals("image", ignoreCase = true) }
            blocks.add(NewsBodyBlock.Image(url = imageUrl, caption = caption))
            lastImageUrl = imageUrl
        }
    }

    private fun handleIframe(iframe: Element) {
        flushBlock()
        val rawSrc = iframe.attr("src").ifBlank { iframe.attr("data-src") }
        val youtubeId = extractYoutubeId(rawSrc)
        if (youtubeId != null) {
            blocks.add(
                NewsBodyBlock.Video(
                    youtubeId = youtubeId,
                    watchUrl = "https://www.youtube.com/watch?v=$youtubeId",
                ),
            )
            return
        }

        val resolved = resolveMalUrl(rawSrc.trim())
        if (resolved.isNotEmpty() && isSafeHttpUrl(resolved)) {
            val label = describeEmbedLabel(resolved)
            blocks.add(
                NewsBodyBlock.Paragraph(
                    text = label,
                    links = listOf(
                        NewsInlineLink(
                            label = label,
                            url = resolved,
                            start = 0,
                            end = label.length,
                            target = parseMalLinkTarget(resolved, label),
                        ),
                    ),
                ),
            )
        }
    }

    fun flushBlock() {
        closeOpenFormattingAtBlockEnd()

        val raw = out.toString()
        val trimStart = raw.indexOfFirst { !it.isWhitespace() }.let { if (it < 0) raw.length else it }
        val text = raw.trim()
        val validLinks = shiftLinks(trimStart, text.length)
        val validSpans = shiftSpans(trimStart, text.length)

        resetBlockBuffer()

        if (text.isNotBlank()) {
            blocks.add(buildBlock(text, validLinks, validSpans))
        }
    }

    private fun closeOpenFormattingAtBlockEnd() {
        activeStyleCounts.forEach { (style, count) ->
            if (count > 0) emitSpan(style, activeStyleStarts[style] ?: 0, out.length)
        }
        openAnchors.forEach { anchor -> emitLink(anchor.href, anchor.start, out.length) }
    }

    private fun shiftLinks(trimStart: Int, maxLen: Int): List<NewsInlineLink> = links.mapNotNull { link ->
        val s = link.start - trimStart
        val e = link.end - trimStart
        if (s >= 0 && e > s && e <= maxLen) link.copy(start = s, end = e) else null
    }

    private fun shiftSpans(trimStart: Int, maxLen: Int): List<NewsTextSpan> = spans.mapNotNull { span ->
        val s = span.start - trimStart
        val e = span.end - trimStart
        if (s >= 0 && e > s && e <= maxLen) span.copy(start = s, end = e) else null
    }

    private fun resetBlockBuffer() {
        out.setLength(0)
        links.clear()
        spans.clear()
        pendingSpace = false
        pendingNewline = false
        activeStyleCounts.forEach { (style, count) ->
            if (count > 0) activeStyleStarts[style] = 0
        }
        openAnchors.forEach { it.start = 0 }
    }

    private fun buildBlock(text: String, validLinks: List<NewsInlineLink>, validSpans: List<NewsTextSpan>): NewsBodyBlock =
        when (val mode = blockMode) {
            is PendingBlockMode.Heading -> NewsBodyBlock.Heading(
                text = text,
                level = mode.level.coerceIn(1, 6),
                spans = validSpans,
                links = validLinks,
            )

            is PendingBlockMode.ListItem -> NewsBodyBlock.ListItem(
                text = text,
                ordered = mode.ordered,
                index = mode.index,
                spans = validSpans,
                links = validLinks,
            )

            PendingBlockMode.Paragraph -> if (quoteDepth > 0) {
                NewsBodyBlock.Quote(text = text, spans = validSpans, links = validLinks)
            } else {
                NewsBodyBlock.Paragraph(text = text, links = validLinks, spans = validSpans)
            }
        }

    private fun flushPendingWhitespace() {
        if (out.isEmpty()) {
            pendingSpace = false
            pendingNewline = false
            return
        }
        if (pendingNewline) {
            out.append('\n')
            pendingNewline = false
            pendingSpace = false
        } else if (pendingSpace) {
            out.append(' ')
            pendingSpace = false
        }
    }

    private fun trimRange(rawStart: Int, rawEnd: Int): Pair<Int, Int>? {
        var s = rawStart.coerceIn(0, out.length)
        var e = rawEnd.coerceIn(s, out.length)
        while (s < e && out[s].isWhitespace()) s += 1
        while (e > s && out[e - 1].isWhitespace()) e -= 1
        return if (e > s) s to e else null
    }

    private fun emitSpan(style: NewsTextStyle, rawStart: Int, rawEnd: Int) {
        val (s, e) = trimRange(rawStart, rawEnd) ?: return
        spans.add(NewsTextSpan(style = style, start = s, end = e))
    }

    private fun emitLink(href: String, rawStart: Int, rawEnd: Int) {
        if (href.isEmpty() || !isSafeHttpUrl(href)) return
        val (s, e) = trimRange(rawStart, rawEnd) ?: return
        val label = out.substring(s, e)
        val target = parseMalLinkTarget(href, label)
        val malPair = target.toMediaPair()
        links.add(
            NewsInlineLink(
                label = label,
                url = href,
                start = s,
                end = e,
                malId = malPair?.second,
                mediaType = malPair?.first,
                target = target,
            ),
        )
        if (malPair != null) {
            relatedMap.putIfAbsent(
                malPair,
                NewsRelatedMedia(malId = malPair.second, mediaType = malPair.first, title = label),
            )
        }
    }

    private fun NewsLinkTarget.toMediaPair(): Pair<MediaType, Int>? = when (this) {
        is NewsLinkTarget.Anime -> MediaType.ANIME to malId
        is NewsLinkTarget.Manga -> MediaType.MANGA to malId
        else -> null
    }

    private fun appendPlainText(raw: String) {
        for (ch in raw) {
            if (ch.isWhitespace() || ch == '\u00A0') {
                if (out.isNotEmpty() && !pendingNewline) {
                    pendingSpace = true
                }
            } else {
                flushPendingWhitespace()
                out.append(ch)
            }
        }
    }

    private fun enterStyle(style: NewsTextStyle) {
        val prev = activeStyleCounts[style] ?: 0
        activeStyleCounts[style] = prev + 1
        if (prev == 0) activeStyleStarts[style] = out.length
    }

    private fun exitStyle(style: NewsTextStyle) {
        val prev = activeStyleCounts[style] ?: 0
        if (prev <= 1) {
            activeStyleCounts.remove(style)
            val start = activeStyleStarts.remove(style) ?: 0
            emitSpan(style, start, out.length)
        } else {
            activeStyleCounts[style] = prev - 1
        }
    }
}

private fun extractAuthor(infoEl: Element): String? = infoEl.selectFirst("a[href*=/profile/]")
    ?.text()
    ?.let(::normalizeArticleWhitespace)
    ?.takeIf { it.isNotEmpty() }
    ?: AUTHOR_FALLBACK_REGEX.find(infoEl.html())
        ?.groupValues?.getOrNull(1)
        ?.let(MalNewsClient::cleanText)
        ?.takeIf { it.isNotEmpty() }

private fun extractInfoDate(infoEl: Element): String? {
    val br = infoEl.selectFirst("br") ?: return null
    val sb = StringBuilder()
    var current: JsoupNode? = br.nextSibling()
    while (current != null) {
        when (current) {
            is TextNode -> sb.append(current.text())

            is Element -> {
                if (current.tagName().equals("br", ignoreCase = true) ||
                    current.tagName().equals("a", ignoreCase = true)
                ) {
                    break
                }
                sb.append(current.text())
            }
        }
        current = current.nextSibling()
    }
    return normalizeArticleWhitespace(sb.toString())
        .substringBefore('|')
        .trim(' ', '|', '-', '\u00B7')
        .takeIf { it.isNotEmpty() }
}

private fun shouldSkipImage(img: Element, url: String): Boolean {
    val lowerUrl = url.lowercase(Locale.ROOT)
    val isIconOrData = lowerUrl.contains("/spacer") ||
        lowerUrl.contains("/emoji") ||
        lowerUrl.contains("/smiley") ||
        lowerUrl.contains("/images/icon") ||
        lowerUrl.contains("icon_banned") ||
        lowerUrl.startsWith("data:")
    if (isIconOrData) return true
    val width = img.attr("width").filter(Char::isDigit).toIntOrNull()
    val height = img.attr("height").filter(Char::isDigit).toIntOrNull()
    return (width != null && width < 80) || (height != null && height < 80)
}

private fun resolveMalUrl(raw: String): String = when {
    raw.isBlank() -> ""
    raw.startsWith("//") -> "https:$raw"
    raw.startsWith("/") -> "$MAL_BASE_URL$raw"
    else -> raw
}

private fun extractYoutubeId(src: String): String? = YOUTUBE_EMBED_REGEX.find(resolveMalUrl(src.trim()))?.groupValues?.getOrNull(1)

private fun directTableRows(table: Element): List<Element> {
    val rows = mutableListOf<Element>()
    table.children().forEach { child ->
        when (child.tagName().lowercase(Locale.ROOT)) {
            "tr" -> rows.add(child)

            "thead", "tbody", "tfoot" -> child.children().forEach { sectionChild ->
                if (sectionChild.tagName().equals("tr", ignoreCase = true)) rows.add(sectionChild)
            }
        }
    }
    return rows
}

private fun describeEmbedLabel(url: String): String {
    val host = runCatching { Url(url).host.lowercase(Locale.ROOT) }.getOrNull().orEmpty()
    return when {
        host.contains("twitter.com") || host == "x.com" || host.endsWith(".x.com") ->
            "View embedded post on X"

        host.contains("instagram.com") -> "View embedded post on Instagram"

        host.contains("vimeo.com") -> "Watch embedded video on Vimeo"

        host.contains("tiktok.com") -> "View embedded video on TikTok"

        host.contains("dailymotion.com") -> "Watch embedded video on Dailymotion"

        host.isNotBlank() -> "View embedded content ($host)"

        else -> "View embedded content"
    }
}

internal fun normalizeArticleWhitespace(raw: String): String = WHITESPACE_REGEX.replace(raw.replace('\u00A0', ' '), " ").trim()
