package com.quantavil.aniarc.core.network.mal

import com.quantavil.aniarc.core.common.clockMsToTimeSource
import com.quantavil.aniarc.core.common.isSafeHttpUrl
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.di.BaseHttpClient
import com.quantavil.aniarc.core.domain.model.MalEntityKind
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.NewsArticle
import com.quantavil.aniarc.core.domain.model.NewsArticleDetail
import com.quantavil.aniarc.core.domain.model.NewsBodyBlock
import com.quantavil.aniarc.core.domain.model.NewsInlineLink
import com.quantavil.aniarc.core.domain.model.NewsLinkTarget
import com.quantavil.aniarc.core.domain.model.NewsRelatedMedia
import com.quantavil.aniarc.core.domain.model.NewsTextSpan
import com.quantavil.aniarc.core.domain.model.NewsTextStyle
import io.github.reactivecircus.cache4k.Cache
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import org.jsoup.parser.Parser
import org.xml.sax.InputSource
import java.io.StringReader
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.EnumMap
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.time.Duration.Companion.milliseconds
import com.quantavil.aniarc.core.network.mal.parseMalLinkTarget as parseLinkTarget
import org.jsoup.nodes.Node as JsoupNode
import org.w3c.dom.Element as XmlElement
import org.w3c.dom.Node as XmlNode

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

        return runCatchingNonCancel {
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
            parsed.take(safeLimit)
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

        return runCatchingNonCancel {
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
            parsed
        }
    }

    internal fun parseArticleHtml(url: String, html: String): NewsArticleDetail = parseMalArticleHtml(url, html)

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

            val summary = cleanSummaryText(element.firstChildText("description").orEmpty())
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
        private const val PARA_TOKEN = "ANIARCPARABREAK"
        private const val LINE_TOKEN = "ANIARCLINEBREAK"

        private val DOUBLE_BR_REGEX = Regex("""(?:<\s*br\s*/?\s*>\s*){2,}""", RegexOption.IGNORE_CASE)
        private val CLOSE_P_REGEX = Regex("""<\s*/\s*p\s*>""", RegexOption.IGNORE_CASE)
        private val SINGLE_BR_REGEX = Regex("""<\s*br\s*/?\s*>""", RegexOption.IGNORE_CASE)
        private val LINE_BREAK_TAG_REGEX = Regex("""<\s*(?:br\s*/?|/\s*p)\s*>""", RegexOption.IGNORE_CASE)
        private val HORIZONTAL_WS_REGEX = Regex("""[ \t\u00A0]+""")
        private val EXCESS_NEWLINES_REGEX = Regex("""\n{3,}""")
        private val PV_WORD_REGEX = Regex("""\bpv\b""", RegexOption.IGNORE_CASE)
        private val SHORT_DATE_FORMATTER = DateTimeFormatter.ofPattern("MMM d", Locale.US)

        internal fun parseMalLinkTarget(href: String, label: String): NewsLinkTarget = parseLinkTarget(href, label)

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

        private fun normalizeWhitespace(raw: String): String = normalizeArticleWhitespace(raw)

        internal fun cleanText(raw: String): String {
            if (raw.isBlank()) return ""
            val firstDecoded = Parser.unescapeEntities(raw, false)
            val withSpaces = LINE_BREAK_TAG_REGEX.replace(firstDecoded, " ")
            val stripped = Jsoup.parseBodyFragment(withSpaces).text()
            return normalizeWhitespace(stripped)
        }

        internal fun cleanSummaryText(raw: String): String {
            if (raw.isBlank()) return ""
            val decoded = Parser.unescapeEntities(raw, false)
            val withParaTokens = CLOSE_P_REGEX.replace(
                DOUBLE_BR_REGEX.replace(decoded, " $PARA_TOKEN "),
                " $PARA_TOKEN ",
            )
            val withLineTokens = SINGLE_BR_REGEX.replace(withParaTokens, " $LINE_TOKEN ")
            val stripped = Jsoup.parseBodyFragment(withLineTokens).text()
            val restored = stripped
                .replace(PARA_TOKEN, "\n\n")
                .replace(LINE_TOKEN, "\n")
                .lines()
                .joinToString("\n") { line ->
                    HORIZONTAL_WS_REGEX.replace(line, " ").trim()
                }
            return EXCESS_NEWLINES_REGEX.replace(restored, "\n\n").trim()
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
