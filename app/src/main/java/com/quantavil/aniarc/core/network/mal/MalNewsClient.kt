package com.quantavil.aniarc.core.network.mal

import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.clockMsToTimeSource
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.di.BaseHttpClient
import com.quantavil.aniarc.core.domain.model.NewsArticle
import com.quantavil.aniarc.core.domain.model.NewsArticleDetail
import com.quantavil.aniarc.core.domain.model.NewsLinkTarget
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.reactivecircus.cache4k.Cache
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.net.URI
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds
import com.quantavil.aniarc.core.common.normalizeArticleUrl as normalizeCommonArticleUrl
import com.quantavil.aniarc.core.network.mal.parseMalLinkTarget as parseLinkTarget
import org.jsoup.nodes.Element as JsoupElement

/**
 * Fetches and parses the MyAnimeList news RSS feed (`https://myanimelist.net/rss/news.xml`)
 * and article pages using Jsoup DOM parsing with bounded `cache4k` 15-minute TTL caches.
 */
@Singleton
class MalNewsClient internal constructor(
    private val httpClient: HttpClient,
    private val feedUrl: String,
    private val clockMs: () -> Long,
    private val relativeTimeFormatter: (publishedAtMs: Long, nowMs: Long) -> String? = { publishedAtMs, nowMs ->
        formatRelativeTimeMillis(publishedAtMs, nowMs)
    },
) {
    @Inject
    constructor(
        @BaseHttpClient httpClient: HttpClient,
        @ApplicationContext context: Context,
    ) : this(
        httpClient = httpClient,
        feedUrl = DEFAULT_FEED_URL,
        clockMs = { System.currentTimeMillis() },
        relativeTimeFormatter = { publishedAtMs, nowMs ->
            formatLocalizedRelativeTime(context, publishedAtMs, nowMs)
        },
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

            val parsed = withContext(Dispatchers.Default) {
                parseRss(xml = xml, nowMs = clockMs())
            }
            if (parsed.isNotEmpty()) {
                feedCache.put(FEED_CACHE_KEY, parsed)
            }
            parsed.take(safeLimit)
        }
    }

    suspend fun fetchArticleDetail(
        url: String,
        forceRefresh: Boolean = false,
    ): Result<NewsArticleDetail> {
        val normalizedUrl = normalizeArticleUrl(url)
        if (!isPinnedMalNewsUrl(normalizedUrl)) {
            return Result.failure(IllegalArgumentException("Invalid article URL"))
        }

        if (!forceRefresh) {
            articleCache.get(normalizedUrl)?.let { cached ->
                return Result.success(cached)
            }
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

            val parsed = withContext(Dispatchers.Default) {
                parseArticleHtml(url = normalizedUrl, html = html)
            }
            if (parsed.blocks.isNotEmpty()) {
                articleCache.put(normalizedUrl, parsed)
            }
            parsed
        }
    }

    internal fun parseArticleHtml(url: String, html: String): NewsArticleDetail = parseMalArticleHtml(url, html)

    internal fun parseRss(xml: String, nowMs: Long = clockMs()): List<NewsArticle> {
        val cleanedXml = xml.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        if (cleanedXml.isEmpty()) return emptyList()

        val document = Jsoup.parse(cleanedXml, "", Parser.xmlParser())
        val items = document.getElementsByTag("item")
        val results = ArrayList<NewsArticle>(items.size)

        items.forEachIndexed { index, element ->
            val rawTitle = element.firstChildText("title") ?: return@forEachIndexed
            val title = cleanText(rawTitle)
            if (title.isEmpty()) return@forEachIndexed

            val link = element.firstChildText("link")?.trim()?.takeIf { it.isNotEmpty() }
            val guid = element.firstChildText("guid")?.trim()?.takeIf { it.isNotEmpty() }
            val rawUrl = link ?: guid?.takeIf { it.startsWith("http", ignoreCase = true) }
            val url = rawUrl?.let(::normalizeArticleUrl)?.takeIf(::isPinnedMalNewsUrl)
                ?: return@forEachIndexed
            val id = guid ?: link ?: "mal-news-$index"

            val summary = cleanSummaryText(element.firstChildText("description").orEmpty())
            val imageUrl = element.findThumbnailUrl()?.takeIf(::isPinnedMalNewsAssetUrl)
            val publishedAt = parsePubDate(element.firstChildText("pubDate"))
                ?.let { relativeTimeFormatter(it.toEpochMilli(), nowMs) }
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

    private fun JsoupElement.firstChildText(tagName: String): String? = children()
        .firstOrNull { it.tagName().equals(tagName, ignoreCase = true) }
        ?.text()

    private fun JsoupElement.findThumbnailUrl(): String? = children()
        .firstOrNull { child ->
            val name = child.tagName()
            name.equals("media:thumbnail", ignoreCase = true) ||
                name.endsWith(":thumbnail", ignoreCase = true) ||
                name.equals("thumbnail", ignoreCase = true)
        }
        ?.let { elem ->
            elem.attr("url").trim().takeIf { it.isNotEmpty() }
                ?: elem.text().trim().takeIf { it.isNotEmpty() }
        }

    companion object {
        const val DEFAULT_FEED_URL = "https://myanimelist.net/rss/news.xml"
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
            val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
            val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
            val host = uri.host?.lowercase(Locale.ROOT) ?: return false
            val port = uri.port
            val path = uri.rawPath.orEmpty()
            return uri.isAbsolute &&
                scheme == "https" &&
                (host == "myanimelist.net" || host == "www.myanimelist.net") &&
                uri.userInfo.isNullOrBlank() &&
                (port == -1 || port == 443) &&
                (path.startsWith("/news/") || path.startsWith("/rss/"))
        }

        internal fun isPinnedMalNewsAssetUrl(rawUrl: String): Boolean {
            val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
            val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
            val host = uri.host?.lowercase(Locale.ROOT) ?: return false
            val port = uri.port
            return uri.isAbsolute &&
                scheme == "https" &&
                (host == "myanimelist.net" || host.endsWith(".myanimelist.net")) &&
                uri.userInfo.isNullOrBlank() &&
                (port == -1 || port == 443)
        }

        internal fun normalizeArticleUrl(rawUrl: String): String = normalizeCommonArticleUrl(rawUrl)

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

        internal fun parsePubDate(pubDate: String?): Instant? {
            val trimmed = pubDate?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            return runCatching {
                ZonedDateTime.parse(trimmed, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()
            }.getOrNull()
        }

        internal fun formatRelativeTime(pubDate: String?, nowMs: Long): String? = parsePubDate(pubDate)?.let {
            formatRelativeTimeMillis(it.toEpochMilli(), nowMs)
        }

        internal fun formatRelativeTimeMillis(publishedAtMs: Long, nowMs: Long): String? {
            val diffMinutes = Duration.ofMillis(nowMs - publishedAtMs).toMinutes()
            return when {
                diffMinutes < 1L -> "Just now"
                diffMinutes < 60L -> "${diffMinutes}m ago"
                diffMinutes < 24L * 60L -> "${diffMinutes / 60L}h ago"
                diffMinutes < 7L * 24L * 60L -> "${diffMinutes / (24L * 60L)}d ago"
                else -> Instant.ofEpochMilli(publishedAtMs).atZone(ZoneOffset.UTC).format(SHORT_DATE_FORMATTER)
            }
        }

        private fun formatLocalizedRelativeTime(context: Context, publishedAtMs: Long, nowMs: Long): String? {
            val diffMs = nowMs - publishedAtMs
            return when {
                diffMs < DateUtils.MINUTE_IN_MILLIS -> context.getString(R.string.time_just_now)

                diffMs < 7L * DateUtils.DAY_IN_MILLIS -> DateUtils.getRelativeTimeSpanString(
                    publishedAtMs,
                    nowMs,
                    DateUtils.MINUTE_IN_MILLIS,
                    DateUtils.FORMAT_ABBREV_RELATIVE,
                ).toString()

                else -> DateFormat.getMediumDateFormat(context).format(Date(publishedAtMs))
            }
        }
    }
}

class MalNewsException(
    val statusCode: Int,
    override val message: String,
) : Exception(message)
