package com.quantavil.aniarc.core.network.mal

import com.quantavil.aniarc.core.di.BaseHttpClient
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.NewsArticle
import com.quantavil.aniarc.core.domain.model.NewsArticleDetail
import com.quantavil.aniarc.core.domain.model.NewsBodyBlock
import com.quantavil.aniarc.core.domain.model.NewsInlineLink
import com.quantavil.aniarc.core.domain.model.NewsRelatedMedia
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.w3c.dom.Element
import org.w3c.dom.Node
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

/**
 * Fetches and parses the MyAnimeList news RSS feed (`https://myanimelist.net/rss/news.xml`)
 * into [NewsArticle] items with an in-memory 15-minute cache.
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

    private data class CacheEntry(
        val articles: List<NewsArticle>,
        val expiresAtMs: Long,
    )

    private data class ArticleCacheEntry(
        val detail: NewsArticleDetail,
        val expiresAtMs: Long,
    )

    private val cacheMutex = Mutex()
    private var cache: CacheEntry? = null
    private val articleCacheMutex = Mutex()
    private val articleCache = LinkedHashMap<String, ArticleCacheEntry>(MAX_ARTICLE_CACHE_ENTRIES, 0.75f, true)

    suspend fun fetchNews(limit: Int = 15): Result<List<NewsArticle>> {
        val safeLimit = limit.coerceAtLeast(0)
        if (safeLimit == 0) return Result.success(emptyList())

        val now = clockMs()
        cacheMutex.withLock {
            val cached = cache
            if (cached != null && now < cached.expiresAtMs) {
                return Result.success(cached.articles.take(safeLimit))
            }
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
            cacheMutex.withLock {
                cache = CacheEntry(
                    articles = parsed,
                    expiresAtMs = clockMs() + CACHE_TTL_MS,
                )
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
        if (!normalizedUrl.startsWith("http://", ignoreCase = true) &&
            !normalizedUrl.startsWith("https://", ignoreCase = true)
        ) {
            return Result.failure(IllegalArgumentException("Invalid article URL"))
        }

        val now = clockMs()
        articleCacheMutex.withLock {
            val cached = articleCache[normalizedUrl]
            if (cached != null && now < cached.expiresAtMs) {
                return Result.success(cached.detail)
            }
            if (cached != null) {
                articleCache.remove(normalizedUrl)
            }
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
            articleCacheMutex.withLock {
                val expiry = clockMs() + CACHE_TTL_MS
                articleCache[normalizedUrl] = ArticleCacheEntry(detail = parsed, expiresAtMs = expiry)
                while (articleCache.size > MAX_ARTICLE_CACHE_ENTRIES) {
                    val eldestKey = articleCache.entries.firstOrNull()?.key ?: break
                    articleCache.remove(eldestKey)
                }
            }
            Result.success(parsed)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    internal fun parseArticleHtml(url: String, html: String): NewsArticleDetail {
        if (html.isBlank()) return NewsArticleDetail(url = url)

        val cleanedHtml = SCRIPT_OR_STYLE_REGEX.replace(html, "")
        val containerMatch = NEWS_CONTAINER_OPEN_REGEX.find(cleanedHtml)
        val scopedHtml = if (containerMatch != null) {
            cleanedHtml.substring(containerMatch.range.first)
        } else {
            cleanedHtml
        }

        val title = ARTICLE_TITLE_REGEX.find(scopedHtml)
            ?.groupValues?.getOrNull(1)
            ?.let(::cleanText)
            ?.takeIf { it.isNotEmpty() }

        var author: String? = null
        var publishedLabel: String? = null
        var commentsCount: Int? = null

        val infoMatch = INFO_DIV_REGEX.find(scopedHtml)
        if (infoMatch != null) {
            val infoHtml = infoMatch.groupValues[1]
            author = AUTHOR_LINK_REGEX.find(infoHtml)
                ?.groupValues?.getOrNull(1)
                ?.let(::cleanText)
                ?.takeIf { it.isNotEmpty() }

            val afterBreak = INFO_DATE_REGEX.find(infoHtml)?.groupValues?.getOrNull(1)
            publishedLabel = afterBreak
                ?.let(::cleanText)
                ?.trim(' ', '|', '-', '\u00B7')
                ?.takeIf { it.isNotEmpty() }

            commentsCount = COMMENTS_COUNT_REGEX.find(infoHtml)
                ?.groupValues?.getOrNull(1)
                ?.replace(",", "")
                ?.toIntOrNull()
        }

        val contentOpen = CONTENT_DIV_OPEN_REGEX.find(scopedHtml)
        val contentHtml = if (contentOpen != null) {
            extractBalancedDivContent(scopedHtml, contentOpen.range.last + 1)
        } else {
            ""
        }

        val blocks = mutableListOf<NewsBodyBlock>()
        val relatedMap = LinkedHashMap<Pair<MediaType, Int>, NewsRelatedMedia>()
        var heroImageUrl: String? = null
        var lastImageUrl: String? = null

        if (contentHtml.isNotBlank()) {
            val paragraphBuffer = StringBuilder()

            fun flushParagraph() {
                if (paragraphBuffer.isEmpty()) return
                val paragraph = parseParagraphChunk(paragraphBuffer.toString(), relatedMap)
                paragraphBuffer.setLength(0)
                if (paragraph != null) {
                    blocks.add(paragraph)
                }
            }

            var cursor = 0
            for (match in CONTENT_TOKEN_REGEX.findAll(contentHtml)) {
                if (match.range.first > cursor) {
                    paragraphBuffer.append(contentHtml, cursor, match.range.first)
                }
                val token = match.value
                val lower = token.lowercase(Locale.ROOT)
                when {
                    lower.startsWith("<iframe") -> {
                        flushParagraph()
                        val src = extractHtmlAttr(token, "src")
                            ?: extractHtmlAttr(token, "data-src")
                        val youtubeId = src?.let(::extractYoutubeId)
                        if (youtubeId != null) {
                            blocks.add(
                                NewsBodyBlock.Video(
                                    youtubeId = youtubeId,
                                    watchUrl = "https://www.youtube.com/watch?v=$youtubeId",
                                ),
                            )
                        }
                    }

                    lower.startsWith("<img") -> {
                        val rawSrc = extractHtmlAttr(token, "data-src")
                            ?: extractHtmlAttr(token, "src")
                        val imageUrl = rawSrc?.let(::resolveUrl)?.takeIf {
                            it.startsWith("http://", ignoreCase = true) ||
                                it.startsWith("https://", ignoreCase = true)
                        }
                        if (imageUrl != null && !shouldSkipImage(token, imageUrl)) {
                            flushParagraph()
                            if (heroImageUrl == null) {
                                heroImageUrl = imageUrl
                            }
                            if (imageUrl != lastImageUrl) {
                                val caption = (extractHtmlAttr(token, "alt") ?: extractHtmlAttr(token, "title"))
                                    ?.let(::cleanText)
                                    ?.takeIf { it.isNotEmpty() && !it.equals("image", ignoreCase = true) }
                                blocks.add(NewsBodyBlock.Image(url = imageUrl, caption = caption))
                                lastImageUrl = imageUrl
                            }
                        }
                    }

                    else -> {
                        // Paragraph / container / double-br boundary.
                        flushParagraph()
                    }
                }
                cursor = match.range.last + 1
            }
            if (cursor < contentHtml.length) {
                paragraphBuffer.append(contentHtml, cursor, contentHtml.length)
            }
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

    private fun extractBalancedDivContent(html: String, startIndex: Int): String {
        var depth = 1
        var cursor = startIndex
        for (match in DIV_TAG_REGEX.findAll(html, startIndex)) {
            val tag = match.value.lowercase(Locale.ROOT)
            if (tag.startsWith("</div")) {
                depth -= 1
                if (depth == 0) {
                    return html.substring(startIndex, match.range.first)
                }
            } else if (!tag.endsWith("/>")) {
                depth += 1
            }
            cursor = match.range.last + 1
        }
        return if (cursor <= html.length) html.substring(startIndex) else ""
    }

    private fun parseParagraphChunk(
        rawChunk: String,
        relatedMap: LinkedHashMap<Pair<MediaType, Int>, NewsRelatedMedia>,
    ): NewsBodyBlock.Paragraph? {
        if (rawChunk.isBlank()) return null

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

        fun appendPlainText(raw: String) {
            if (raw.isEmpty()) return
            val decoded = decodeEntities(raw)
            for (ch in decoded) {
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

        fun appendAnchor(rawHref: String, innerHtml: String) {
            val label = cleanText(innerHtml)
            if (label.isEmpty()) return
            val href = resolveUrl(decodeEntities(rawHref).trim())
            flushPendingWhitespace()
            val start = out.length
            out.append(label)
            val end = out.length
            if (href.isNotEmpty()) {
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

        var cursor = 0
        for (match in INLINE_TOKEN_REGEX.findAll(rawChunk)) {
            if (match.range.first > cursor) {
                appendPlainText(rawChunk.substring(cursor, match.range.first))
            }
            val token = match.value
            val href = match.groups[1]?.value ?: match.groups[2]?.value ?: match.groups[3]?.value
            val innerHtml = match.groups[4]?.value
            when {
                href != null && innerHtml != null -> appendAnchor(href, innerHtml)
                SINGLE_BR_REGEX.matches(token) -> {
                    if (out.isNotEmpty()) {
                        pendingNewline = true
                        pendingSpace = false
                    }
                }
                // Other inline tags (<b>, <i>, <span>, etc.) are stripped while preserving content.
                else -> Unit
            }
            cursor = match.range.last + 1
        }
        if (cursor < rawChunk.length) {
            appendPlainText(rawChunk.substring(cursor))
        }

        val text = out.toString().trimEnd()
        if (text.isBlank()) return null

        val validLinks = links.filter { it.start >= 0 && it.end > it.start && it.end <= text.length }
        return NewsBodyBlock.Paragraph(text = text, links = validLinks)
    }

    private fun shouldSkipImage(imgTag: String, url: String): Boolean {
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
        val width = extractHtmlAttr(imgTag, "width")?.filter(Char::isDigit)?.toIntOrNull()
        val height = extractHtmlAttr(imgTag, "height")?.filter(Char::isDigit)?.toIntOrNull()
        if ((width != null && width < 80) || (height != null && height < 80)) {
            return true
        }
        return false
    }

    private fun extractHtmlAttr(tag: String, attrName: String): String? {
        val regex = Regex(
            """\b${Regex.escape(attrName)}\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""",
            RegexOption.IGNORE_CASE,
        )
        val match = regex.find(tag) ?: return null
        val raw = match.groups[1]?.value ?: match.groups[2]?.value ?: match.groups[3]?.value ?: return null
        return decodeEntities(raw).trim().takeIf { it.isNotEmpty() }
    }

    private fun resolveUrl(raw: String): String = when {
        raw.isBlank() -> ""
        raw.startsWith("//") -> "https:$raw"
        raw.startsWith("/") -> "https://myanimelist.net$raw"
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
            val element = items.item(index) as? Element ?: continue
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

    private fun Element.firstChildText(tagName: String): String? {
        val children = childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType == Node.ELEMENT_NODE && node.nodeName.equals(tagName, ignoreCase = true)) {
                return node.textContent
            }
        }
        return null
    }

    private fun Element.findThumbnailUrl(): String? {
        val children = childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType != Node.ELEMENT_NODE) continue
            val name = node.nodeName
            if (name.equals("media:thumbnail", ignoreCase = true) ||
                name.endsWith(":thumbnail", ignoreCase = true) ||
                name.equals("thumbnail", ignoreCase = true)
            ) {
                val elem = node as? Element ?: continue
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
        const val REQUEST_TIMEOUT_MS = 10_000L
        const val CACHE_TTL_MS = 15L * 60L * 1_000L
        private const val MAX_ARTICLE_CACHE_ENTRIES = 30

        private val SCRIPT_OR_STYLE_REGEX = Regex(
            """<(script|style)\b[^>]*>.*?</\1\s*>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
        private val NEWS_CONTAINER_OPEN_REGEX = Regex(
            """<div\b[^>]*\bclass\s*=\s*["'][^"']*\bnews-container\b[^"']*["'][^>]*>""",
            RegexOption.IGNORE_CASE,
        )
        private val ARTICLE_TITLE_REGEX = Regex(
            """<h1\b[^>]*\bclass\s*=\s*["'][^"']*\btitle\b[^"']*["'][^>]*>(.*?)</h1>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
        private val INFO_DIV_REGEX = Regex(
            """<div\b[^>]*\bclass\s*=\s*["'][^"']*\binformation\b[^"']*["'][^>]*>(.*?)</div>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
        private val AUTHOR_LINK_REGEX = Regex(
            """\bby\s+<a\b[^>]*>(.*?)</a>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
        private val INFO_DATE_REGEX = Regex(
            """<br\s*/?>\s*([^|<]+)""",
            RegexOption.IGNORE_CASE,
        )
        private val COMMENTS_COUNT_REGEX = Regex(
            """([\d,]+)\s+comments?\b""",
            RegexOption.IGNORE_CASE,
        )
        private val CONTENT_DIV_OPEN_REGEX = Regex(
            """<div\b[^>]*\bclass\s*=\s*["'][^"']*\bcontent\b[^"']*\bclearfix\b[^"']*["'][^>]*>""",
            RegexOption.IGNORE_CASE,
        )
        private val DIV_TAG_REGEX = Regex("""</?div\b[^>]*>""", RegexOption.IGNORE_CASE)
        private val CONTENT_TOKEN_REGEX = Regex(
            """<iframe\b[^>]*?(?:/>|>\s*</iframe>)|<img\b[^>]*?/?>|<br\s*/?>\s*<br\s*/?>|</?(?:p|div|blockquote)\b[^>]*>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
        private val INLINE_TOKEN_REGEX = Regex(
            """<a\b[^>]*?\bhref\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))[^>]*>(.*?)</a>|<br\s*/?>|</?[a-zA-Z][^>]*>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
        private val SINGLE_BR_REGEX = Regex("""^<br\s*/?>$""", RegexOption.IGNORE_CASE)
        private val MAL_MEDIA_URL_REGEX = Regex(
            """^https?://(?:www\.)?myanimelist\.net/(anime|manga)/(\d+)(?:/|$|\?)""",
            RegexOption.IGNORE_CASE,
        )
        private val YOUTUBE_EMBED_REGEX = Regex(
            """youtube(?:-nocookie)?\.com/embed/([A-Za-z0-9_-]{6,20})""",
            RegexOption.IGNORE_CASE,
        )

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

        private val LINE_BREAK_TAG_REGEX = Regex("""<\s*(?:br\s*/?|/\s*p)\s*>""", RegexOption.IGNORE_CASE)
        private val HTML_TAG_REGEX = Regex("""</?[a-zA-Z][^>]*>""")
        private val WHITESPACE_REGEX = Regex("""\s+""")
        private val NUMERIC_HEX_ENTITY_REGEX = Regex("""&#[xX]([0-9a-fA-F]+);""")
        private val NUMERIC_DEC_ENTITY_REGEX = Regex("""&#(\d+);""")
        private val NAMED_ENTITY_REGEX = Regex("""&[a-zA-Z][a-zA-Z0-9]*;""")
        private val PV_WORD_REGEX = Regex("""\bpv\b""", RegexOption.IGNORE_CASE)
        private val SHORT_DATE_FORMATTER = DateTimeFormatter.ofPattern("MMM d", Locale.US)

        private val NAMED_ENTITIES = mapOf(
            "&amp;" to "&",
            "&lt;" to "<",
            "&gt;" to ">",
            "&quot;" to "\"",
            "&apos;" to "'",
            "&nbsp;" to " ",
            "&ndash;" to "\u2013",
            "&mdash;" to "\u2014",
            "&hellip;" to "\u2026",
            "&lsquo;" to "\u2018",
            "&rsquo;" to "\u2019",
            "&ldquo;" to "\u201C",
            "&rdquo;" to "\u201D",
            "&copy;" to "\u00A9",
            "&reg;" to "\u00AE",
            "&trade;" to "\u2122",
            "&deg;" to "\u00B0",
            "&times;" to "\u00D7",
            "&middot;" to "\u00B7",
            "&bull;" to "\u2022",
            "&laquo;" to "\u00AB",
            "&raquo;" to "\u00BB",
            "&yen;" to "\u00A5",
            "&euro;" to "\u20AC",
            "&pound;" to "\u00A3",
            "&cent;" to "\u00A2",
            "&szlig;" to "\u00DF",
            "&Agrave;" to "\u00C0", "&agrave;" to "\u00E0",
            "&Aacute;" to "\u00C1", "&aacute;" to "\u00E1",
            "&Acirc;" to "\u00C2", "&acirc;" to "\u00E2",
            "&Atilde;" to "\u00C3", "&atilde;" to "\u00E3",
            "&Auml;" to "\u00C4", "&auml;" to "\u00E4",
            "&Aring;" to "\u00C5", "&aring;" to "\u00E5",
            "&AElig;" to "\u00C6", "&aelig;" to "\u00E6",
            "&Ccedil;" to "\u00C7", "&ccedil;" to "\u00E7",
            "&Egrave;" to "\u00C8", "&egrave;" to "\u00E8",
            "&Eacute;" to "\u00C9", "&eacute;" to "\u00E9",
            "&Ecirc;" to "\u00CA", "&ecirc;" to "\u00EA",
            "&Euml;" to "\u00CB", "&euml;" to "\u00EB",
            "&Igrave;" to "\u00CC", "&igrave;" to "\u00EC",
            "&Iacute;" to "\u00CD", "&iacute;" to "\u00ED",
            "&Icirc;" to "\u00CE", "&icirc;" to "\u00EE",
            "&Iuml;" to "\u00CF", "&iuml;" to "\u00EF",
            "&Ntilde;" to "\u00D1", "&ntilde;" to "\u00F1",
            "&Ograve;" to "\u00D2", "&ograve;" to "\u00F2",
            "&Oacute;" to "\u00D3", "&oacute;" to "\u00F3",
            "&Ocirc;" to "\u00D4", "&ocirc;" to "\u00F4",
            "&Otilde;" to "\u00D5", "&otilde;" to "\u00F5",
            "&Ouml;" to "\u00D6", "&ouml;" to "\u00F6",
            "&Ugrave;" to "\u00D9", "&ugrave;" to "\u00F9",
            "&Uacute;" to "\u00DA", "&uacute;" to "\u00FA",
            "&Ucirc;" to "\u00DB", "&ucirc;" to "\u00FB",
            "&Uuml;" to "\u00DC", "&uuml;" to "\u00FC",
            "&Yacute;" to "\u00DD", "&yacute;" to "\u00FD",
            "&yuml;" to "\u00FF",
        )

        internal fun cleanText(raw: String): String {
            if (raw.isBlank()) return ""
            val firstDecoded = decodeEntities(raw)
            val withoutBreaks = LINE_BREAK_TAG_REGEX.replace(firstDecoded, " ")
            val withoutTags = HTML_TAG_REGEX.replace(withoutBreaks, "")
            val secondDecoded = decodeEntities(withoutTags)
            return WHITESPACE_REGEX.replace(secondDecoded, " ").trim()
        }

        internal fun decodeEntities(input: String): String {
            if (!input.contains('&')) return input
            var result = NUMERIC_HEX_ENTITY_REGEX.replace(input) { match ->
                val codePoint = match.groupValues[1].toIntOrNull(16)
                codePointToString(codePoint) ?: match.value
            }
            result = NUMERIC_DEC_ENTITY_REGEX.replace(result) { match ->
                val codePoint = match.groupValues[1].toIntOrNull(10)
                codePointToString(codePoint) ?: match.value
            }
            result = NAMED_ENTITY_REGEX.replace(result) { match ->
                NAMED_ENTITIES[match.value]
                    ?: NAMED_ENTITIES[match.value.lowercase(Locale.ROOT)]
                    ?: match.value
            }
            return result
        }

        private fun codePointToString(codePoint: Int?): String? {
            if (codePoint == null || !Character.isValidCodePoint(codePoint)) return null
            return String(Character.toChars(codePoint))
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
