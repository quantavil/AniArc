package com.quantavil.aniarc.core.network.mal

import com.quantavil.aniarc.core.common.clockMsToTimeSource
import com.quantavil.aniarc.core.common.isSafeHttpUrl
import com.quantavil.aniarc.core.di.BaseHttpClient
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.NewsArticle
import com.quantavil.aniarc.core.domain.model.NewsArticleDetail
import com.quantavil.aniarc.core.domain.model.NewsBodyBlock
import com.quantavil.aniarc.core.domain.model.NewsInlineLink
import com.quantavil.aniarc.core.domain.model.NewsRelatedMedia
import io.github.reactivecircus.cache4k.Cache
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node as JsoupNode
import org.jsoup.nodes.TextNode
import org.jsoup.parser.Parser
import org.w3c.dom.Element as XmlElement
import org.w3c.dom.Node as XmlNode
import org.xml.sax.InputSource
import java.io.StringReader
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.time.Duration.Companion.milliseconds

/**
 * Fetches and parses the MyAnimeList news RSS feed (`https://myanimelist.net/rss/news.xml`)
 * and article pages using Jsoup DOM parsing with bounded `cache4k` 15-minute TTL caches.
 */
@Singleton
class MalNewsClient internal constructor(
    private val httpClient: HttpClient,
    private val feedUrl: String,
    private val clockMs: () -> Long,
) {
    @Inject
    constructor(
        @BaseHttpClient httpClient: HttpClient,
    ) : this(
        httpClient = httpClient,
        feedUrl = DEFAULT_FEED_URL,
        clockMs = { System.currentTimeMillis() },
    )

    private val timeSource = clockMsToTimeSource(clockMs)

    private val feedCache = Cache.Builder<String, List<NewsArticle>>()
        .timeSource(timeSource)
        .expireAfterWrite(CACHE_TTL_MS.milliseconds)
        .maximumCacheSize(1L)
        .build()

    private val articleCache = Cache.Builder<String, NewsArticleDetail>()
        .timeSource(timeSource)
        .expireAfterWrite(CACHE_TTL_MS.milliseconds)
        .maximumCacheSize(MAX_ARTICLE_CACHE_ENTRIES)
        .build()

    suspend fun fetchNews(limit: Int = 15): Result<List<NewsArticle>> {
        val safeLimit = limit.coerceAtLeast(0)
        if (safeLimit == 0) return Result.success(emptyList())

        feedCache.get(FEED_CACHE_KEY)?.let { cached ->
            return Result.success(cached.take(safeLimit))
        }

        return try {
            val xml = withContext(Dispatchers.IO) {
                withTimeout(REQUEST_TIMEOUT_MS) {
                    val response = httpClient.get(feedUrl)
                    if (!response.status.isSuccess()) {
                        throw MalNewsException(
                            statusCode = response.status.value,
                            message = "MAL news RSS request failed (${response.status.value})",
                        )
                    }
                    response.bodyAsText()
                }
            }

            val parsed = parseRss(xml = xml, nowMs = clockMs())
            if (parsed.isNotEmpty()) {
                feedCache.put(FEED_CACHE_KEY, parsed)
            }
            Result.success(parsed.take(safeLimit))
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun fetchArticleDetail(url: String): Result<NewsArticleDetail> {
        val normalizedUrl = normalizeArticleUrl(url)
        if (!isPinnedMalNewsUrl(normalizedUrl)) {
            return Result.failure(IllegalArgumentException("Invalid article URL"))
        }

        articleCache.get(normalizedUrl)?.let { cached ->
            return Result.success(cached)
        }

        return try {
            val html = withContext(Dispatchers.IO) {
                withTimeout(REQUEST_TIMEOUT_MS) {
                    val response = httpClient.get(normalizedUrl)
                    if (!response.status.isSuccess()) {
                        throw MalNewsException(
                            statusCode = response.status.value,
                            message = "MAL news article request failed (${response.status.value})",
                        )
                    }
                    response.bodyAsText()
                }
            }

            val parsed = parseArticleHtml(url = normalizedUrl, html = html)
            articleCache.put(normalizedUrl, parsed)
            Result.success(parsed)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    internal fun parseArticleHtml(url: String, html: String): NewsArticleDetail {
        if (html.isBlank()) return NewsArticleDetail(url = url)

        val document = Jsoup.parse(html, MAL_BASE_URL)
        document.select("script, style").remove()

        val container = document.selectFirst("div.news-container") ?: document.body()
        val title = container.selectFirst("h1.title")
            ?.text()
            ?.let(::normalizeWhitespace)
            ?.takeIf { it.isNotEmpty() }

        var author: String? = null
        var publishedLabel: String? = null
        var commentsCount: Int? = null

        val infoEl = container.selectFirst("div.information")
        if (infoEl != null) {
            author = infoEl.selectFirst("a[href*=/profile/]")
                ?.text()
                ?.let(::normalizeWhitespace)
                ?.takeIf { it.isNotEmpty() }
                ?: AUTHOR_FALLBACK_REGEX.find(infoEl.html())
                    ?.groupValues?.getOrNull(1)
                    ?.let(::cleanText)
                    ?.takeIf { it.isNotEmpty() }

            publishedLabel = extractInfoDate(infoEl)

            commentsCount = COMMENTS_COUNT_REGEX.find(infoEl.text())
                ?.groupValues?.getOrNull(1)
                ?.replace(",", "")
                ?.toIntOrNull()
        }

        val contentEl = container.selectFirst("div.content.clearfix")
        val blocks = mutableListOf<NewsBodyBlock>()
        val relatedMap = LinkedHashMap<Pair<MediaType, Int>, NewsRelatedMedia>()
        var heroImageUrl: String? = null
        var lastImageUrl: String? = null

        if (contentEl != null) {
            val out = StringBuilder()
            val links = mutableListOf<NewsInlineLink>()
            var pendingSpace = false
            var pendingNewline = false

            fun flushPendingWhitespace() {
                if (pendingNewline) {
                    out.append('\n')
                    pendingNewline = false
                    pendingSpace = false
                } else if (pendingSpace) {
                    out.append(' ')
                    pendingSpace = false
                }
            }

            fun flushParagraph() {
                val text = out.toString().trimEnd()
                val validLinks = links.filter { it.start >= 0 && it.end > it.start && it.end <= text.length }
                out.setLength(0)
                links.clear()
                pendingSpace = false
                pendingNewline = false
                if (text.isNotBlank()) {
                    blocks.add(NewsBodyBlock.Paragraph(text = text, links = validLinks))
                }
            }

            fun appendPlainText(raw: String) {
                if (raw.isEmpty()) return
                for (ch in raw) {
                    if (ch == '\r') continue
                    if (ch == '\n') {
                        if (out.isNotEmpty()) {
                            pendingNewline = true
                            pendingSpace = false
                        }
                    } else if (ch.isWhitespace() || ch == '\u00A0') {
                        if (out.isNotEmpty() && !pendingNewline) {
                            pendingSpace = true
                        }
                    } else {
                        flushPendingWhitespace()
                        out.append(ch)
                    }
                }
            }

            fun appendAnchor(anchor: Element) {
                val label = normalizeWhitespace(anchor.text())
                if (label.isEmpty()) return
                val href = resolveUrl(anchor.attr("href").trim())
                flushPendingWhitespace()
                val start = out.length
                out.append(label)
                val end = out.length
                if (href.isNotEmpty() && isSafeHttpUrl(href)) {
                    val malMatch = MAL_MEDIA_URL_REGEX.find(href)
                    val mediaType = when (malMatch?.groupValues?.getOrNull(1)?.lowercase(Locale.ROOT)) {
                        "anime" -> MediaType.ANIME
                        "manga" -> MediaType.MANGA
                        else -> null
                    }
                    val malId = malMatch?.groupValues?.getOrNull(2)?.toIntOrNull()
                    links.add(
                        NewsInlineLink(
                            label = label,
                            url = href,
                            start = start,
                            end = end,
                            malId = malId,
                            mediaType = mediaType,
                        ),
                    )
                    if (malId != null && mediaType != null) {
                        relatedMap.putIfAbsent(
                            mediaType to malId,
                            NewsRelatedMedia(malId = malId, mediaType = mediaType, title = label),
                        )
                    }
                }
            }

            fun handleImage(img: Element) {
                val rawSrc = img.attr("data-src").ifBlank { img.attr("src") }
                val imageUrl = resolveUrl(rawSrc).takeIf {
                    it.startsWith("http://", ignoreCase = true) ||
                        it.startsWith("https://", ignoreCase = true)
                } ?: return
                if (shouldSkipImage(img, imageUrl)) return

                flushParagraph()
                if (heroImageUrl == null) {
                    heroImageUrl = imageUrl
                }
                if (imageUrl != lastImageUrl) {
                    val caption = img.attr("alt").ifBlank { img.attr("title") }
                        .let(::normalizeWhitespace)
                        .takeIf { it.isNotEmpty() && !it.equals("image", ignoreCase = true) }
                    blocks.add(NewsBodyBlock.Image(url = imageUrl, caption = caption))
                    lastImageUrl = imageUrl
                }
            }

            fun handleIframe(iframe: Element) {
                flushParagraph()
                val src = iframe.attr("src").ifBlank { iframe.attr("data-src") }
                val youtubeId = extractYoutubeId(src) ?: return
                blocks.add(
                    NewsBodyBlock.Video(
                        youtubeId = youtubeId,
                        watchUrl = "https://www.youtube.com/watch?v=$youtubeId",
                    ),
                )
            }

            fun walkChildren(parent: Element) {
                val nodes = parent.childNodes()
                var idx = 0
                while (idx < nodes.size) {
                    val node: JsoupNode = nodes[idx]
                    when (node) {
                        is TextNode -> appendPlainText(node.text())
                        is Element -> {
                            when (val tag = node.tagName().lowercase(Locale.ROOT)) {
                                "br" -> {
                                    // Collapse consecutive `<br>` tags (ignoring whitespace text nodes between them) as a paragraph break.
                                    var lookAhead = idx + 1
                                    while (lookAhead < nodes.size && nodes[lookAhead] is TextNode &&
                                        (nodes[lookAhead] as TextNode).isBlank
                                    ) {
                                        lookAhead += 1
                                    }
                                    val next = nodes.getOrNull(lookAhead)
                                    if (next is Element && next.tagName().equals("br", ignoreCase = true)) {
                                        flushParagraph()
                                        idx = lookAhead
                                    } else if (out.isNotEmpty()) {
                                        pendingNewline = true
                                        pendingSpace = false
                                    }
                                }

                                "img" -> handleImage(node)
                                "iframe" -> handleIframe(node)
                                "a" -> appendAnchor(node)
                                "p", "div", "blockquote" -> {
                                    flushParagraph()
                                    walkChildren(node)
                                    flushParagraph()
                                }

                                else -> {
                                    if (tag != "script" && tag != "style") {
                                        walkChildren(node)
                                    }
                                }
                            }
                        }
                    }
                    idx += 1
                }
            }

            walkChildren(contentEl)
            flushParagraph()
        }

        return NewsArticleDetail(
            url = url,
            title = title,
            author = author,
            publishedLabel = publishedLabel,
            commentsCount = commentsCount,
            heroImageUrl = heroImageUrl,
            blocks = blocks,
            relatedMedia = relatedMap.values.toList(),
        )
    }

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
        return normalizeWhitespace(sb.toString())
            .substringBefore('|')
            .trim(' ', '|', '-', '\u00B7')
            .takeIf { it.isNotEmpty() }
    }

    private fun shouldSkipImage(img: Element, url: String): Boolean {
        val lowerUrl = url.lowercase(Locale.ROOT)
        if (lowerUrl.contains("/spacer") ||
            lowerUrl.contains("/emoji") ||
            lowerUrl.contains("/smiley") ||
            lowerUrl.contains("/images/icon") ||
            lowerUrl.contains("icon_banned") ||
            lowerUrl.startsWith("data:")
        ) {
            return true
        }
        val width = img.attr("width").filter(Char::isDigit).toIntOrNull()
        val height = img.attr("height").filter(Char::isDigit).toIntOrNull()
        return (width != null && width < 80) || (height != null && height < 80)
    }

    private fun resolveUrl(raw: String): String = when {
        raw.isBlank() -> ""
        raw.startsWith("//") -> "https:$raw"
        raw.startsWith("/") -> "$MAL_BASE_URL$raw"
        else -> raw
    }

    private fun extractYoutubeId(src: String): String? {
        val normalized = resolveUrl(src.trim())
        return YOUTUBE_EMBED_REGEX.find(normalized)?.groupValues?.getOrNull(1)
    }

    internal fun parseRss(xml: String, nowMs: Long = clockMs()): List<NewsArticle> {
        val cleanedXml = xml.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        if (cleanedXml.isEmpty()) return emptyList()

        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            isExpandEntityReferences = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
        }

        val document = factory.newDocumentBuilder().parse(InputSource(StringReader(cleanedXml)))
        val items = document.getElementsByTagName("item")
        val results = ArrayList<NewsArticle>(items.length)

        for (index in 0 until items.length) {
            val element = items.item(index) as? XmlElement ?: continue
            val rawTitle = element.firstChildText("title") ?: continue
            val title = cleanText(rawTitle)
            if (title.isEmpty()) continue

            val link = element.firstChildText("link")?.trim()?.takeIf { it.isNotEmpty() }
            val guid = element.firstChildText("guid")?.trim()?.takeIf { it.isNotEmpty() }
            val url = link ?: guid?.takeIf { it.startsWith("http", ignoreCase = true) } ?: continue
            val id = guid ?: link ?: "mal-news-$index"

            val summary = cleanText(element.firstChildText("description").orEmpty())
            val imageUrl = element.findThumbnailUrl()
            val publishedAt = formatRelativeTime(element.firstChildText("pubDate"), nowMs)
            val category = inferCategory(title)

            results.add(
                NewsArticle(
                    id = id,
                    title = title,
                    summary = summary,
                    imageUrl = imageUrl,
                    url = url,
                    publishedAt = publishedAt,
                    category = category,
                    source = "MyAnimeList",
                ),
            )
        }

        return results
    }

    private fun XmlElement.firstChildText(tagName: String): String? {
        val children = childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType == XmlNode.ELEMENT_NODE && node.nodeName.equals(tagName, ignoreCase = true)) {
                return node.textContent
            }
        }
        return null
    }

    private fun XmlElement.findThumbnailUrl(): String? {
        val children = childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType != XmlNode.ELEMENT_NODE) continue
            val name = node.nodeName
            if (name.equals("media:thumbnail", ignoreCase = true) ||
                name.endsWith(":thumbnail", ignoreCase = true) ||
                name.equals("thumbnail", ignoreCase = true)
            ) {
                val elem = node as? XmlElement ?: continue
                val attrUrl = elem.getAttribute("url").trim()
                if (attrUrl.isNotEmpty()) return attrUrl
                val textUrl = elem.textContent?.trim().orEmpty()
                if (textUrl.isNotEmpty()) return textUrl
            }
        }
        return null
    }

    companion object {
        const val DEFAULT_FEED_URL = "https://myanimelist.net/rss/news.xml"
        private const val MAL_BASE_URL = "https://myanimelist.net"
        private const val FEED_CACHE_KEY = "rss_feed"
        const val REQUEST_TIMEOUT_MS = 10_000L
        const val CACHE_TTL_MS = 15L * 60L * 1_000L
        private const val MAX_ARTICLE_CACHE_ENTRIES = 30L

        private val AUTHOR_FALLBACK_REGEX = Regex(
            """\bby\s+<a\b[^>]*>(.*?)</a>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
        private val COMMENTS_COUNT_REGEX = Regex(
            """([\d,]+)\s+comments?\b""",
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
        private val LINE_BREAK_TAG_REGEX = Regex("""<\s*(?:br\s*/?|/\s*p)\s*>""", RegexOption.IGNORE_CASE)
        private val WHITESPACE_REGEX = Regex("""\s+""")
        private val PV_WORD_REGEX = Regex("""\bpv\b""", RegexOption.IGNORE_CASE)
        private val SHORT_DATE_FORMATTER = DateTimeFormatter.ofPattern("MMM d", Locale.US)

        internal fun isPinnedMalNewsUrl(rawUrl: String): Boolean {
            val parsed = runCatching { Url(rawUrl.trim()) }.getOrNull() ?: return false
            val host = parsed.host.lowercase(Locale.ROOT)
            return parsed.protocol == URLProtocol.HTTPS &&
                (host == "myanimelist.net" || host == "www.myanimelist.net")
        }

        internal fun normalizeArticleUrl(rawUrl: String): String {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return ""
            val hashIndex = trimmed.indexOf('#')
            val withoutHash = if (hashIndex >= 0) trimmed.substring(0, hashIndex) else trimmed
            val queryIndex = withoutHash.indexOf('?')
            if (queryIndex < 0) return withoutHash
            val base = withoutHash.substring(0, queryIndex)
            val query = withoutHash.substring(queryIndex + 1)
            val keptParams = query.split('&').filter { param ->
                param.isNotBlank() && !param.substringBefore('=').equals("_location", ignoreCase = true)
            }
            return if (keptParams.isEmpty()) base else "$base?${keptParams.joinToString("&")}"
        }

        private fun normalizeWhitespace(raw: String): String =
            WHITESPACE_REGEX.replace(raw.replace('\u00A0', ' '), " ").trim()

        internal fun cleanText(raw: String): String {
            if (raw.isBlank()) return ""
            val firstDecoded = Parser.unescapeEntities(raw, false)
            val withSpaces = LINE_BREAK_TAG_REGEX.replace(firstDecoded, " ")
            val stripped = Jsoup.parseBodyFragment(withSpaces).text()
            return normalizeWhitespace(stripped)
        }

        internal fun inferCategory(title: String): String {
            val lower = title.lowercase(Locale.ROOT)
            return when {
                lower.contains("trailer") ||
                    lower.contains("promo") ||
                    lower.contains("teaser") ||
                    PV_WORD_REGEX.containsMatchIn(lower) -> "Trailer"

                lower.contains("movie") || lower.contains("film") -> "Movie"

                lower.contains("season 2") ||
                    lower.contains("season 3") ||
                    lower.contains("season 4") ||
                    lower.contains("2nd season") ||
                    lower.contains("3rd season") ||
                    lower.contains("new season") ||
                    lower.contains("sequel") -> "Sequel"

                lower.contains("manga") ||
                    lower.contains("light novel") ||
                    lower.contains("novel") ||
                    lower.contains("one-shot") ||
                    lower.contains("spin-off") ||
                    lower.contains("spinoff") -> "Manga"

                lower.contains("anime adaptation") ||
                    lower.contains("tv anime") ||
                    lower.contains("anime") ||
                    lower.contains("ova") ||
                    lower.contains("ona") -> "Anime"

                else -> "News"
            }
        }

        internal fun formatRelativeTime(pubDate: String?, nowMs: Long): String? {
            val trimmed = pubDate?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val publishedInstant = runCatching {
                ZonedDateTime.parse(trimmed, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()
            }.getOrNull() ?: return null

            val nowInstant = Instant.ofEpochMilli(nowMs)
            val diffMinutes = Duration.between(publishedInstant, nowInstant).toMinutes()
            return when {
                diffMinutes < 1L -> "Just now"
                diffMinutes < 60L -> "${diffMinutes}m ago"
                diffMinutes < 24L * 60L -> "${diffMinutes / 60L}h ago"
                diffMinutes < 7L * 24L * 60L -> "${diffMinutes / (24L * 60L)}d ago"
                else -> publishedInstant.atZone(ZoneOffset.UTC).format(SHORT_DATE_FORMATTER)
            }
        }
    }
}

class MalNewsException(
    val statusCode: Int,
    override val message: String,
) : Exception(message)
