package com.quantavil.aniarc.feature.detail.components

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import com.quantavil.aniarc.core.domain.model.ExternalMediaLink
import com.quantavil.aniarc.core.domain.model.MediaType
import java.net.URLEncoder
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal enum class ExternalLinkCategory {
    STREAMING,
    OFFICIAL,
    COMMUNITY,
}

internal fun openUrlSafely(context: Context, url: String) {
    if (url.isBlank()) return
    val intent = Intent(Intent.ACTION_VIEW, url.toUri())
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // No handler installed on device.
    }
}

private const val YOUTUBE_PACKAGE = "com.google.android.youtube"

internal fun isYoutubeUrl(url: String): Boolean {
    val host = url.toUri().host?.lowercase(Locale.US) ?: return false
    return host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com")
}

internal fun openYoutubeUrl(context: Context, url: String) {
    if (url.isBlank()) return
    val uri = url.toUri()
    val youtubeAppIntent = Intent(Intent.ACTION_VIEW, uri).apply {
        setPackage(YOUTUBE_PACKAGE)
    }
    try {
        context.startActivity(youtubeAppIntent)
        return
    } catch (_: ActivityNotFoundException) {
        // YouTube app not installed; fall back to Custom Tab / browser below.
    }
    try {
        CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()
            .launchUrl(context, uri)
    } catch (_: ActivityNotFoundException) {
        openUrlSafely(context, url)
    }
}

internal fun openYoutubeVideo(
    context: Context,
    youtubeId: String?,
    watchUrl: String?,
) {
    val safeId = sanitizeYoutubeId(youtubeId)
    val resolvedUrl = when {
        safeId != null -> watchUrl?.takeIf { it.isNotBlank() && isYoutubeUrl(it) } ?: buildYouTubeWatchUrl(safeId)
        !watchUrl.isNullOrBlank() -> watchUrl
        else -> return
    }
    if (isYoutubeUrl(resolvedUrl)) {
        openYoutubeUrl(context, resolvedUrl)
    } else {
        openUrlSafely(context, resolvedUrl)
    }
}

internal fun shareText(context: Context, title: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    try {
        context.startActivity(Intent.createChooser(intent, title.ifBlank { text }))
    } catch (_: ActivityNotFoundException) {
        // No share target installed on device.
    }
}

internal fun shareMedia(context: Context, title: String, url: String) {
    val body = if (title.isNotBlank()) "$title\n$url" else url
    shareText(context = context, title = title.ifBlank { url }, text = body)
}

internal fun copyToClipboard(context: Context, label: String, text: String): Boolean {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
    manager.setPrimaryClip(ClipData.newPlainText(label, text))
    return true
}

internal fun formatCompactCount(value: Int): String = formatCompactNumber(value.toLong())

internal fun formatCompactNumber(value: Long): String = when {
    value >= 1_000_000_000L -> String.format(Locale.US, "%.1fB", value / 1_000_000_000.0)
    value >= 1_000_000L -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
    value >= 1_000L -> String.format(Locale.US, "%.1fk", value / 1_000.0)
    else -> value.toString()
}

private val isoDurationRegex = Regex("""PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?""", RegexOption.IGNORE_CASE)

internal fun formatIsoDuration(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    val match = isoDurationRegex.matchEntire(iso.trim()) ?: return null
    val hours = match.groupValues[1].toIntOrNull() ?: 0
    val minutes = match.groupValues[2].toIntOrNull() ?: 0
    val seconds = match.groupValues[3].toIntOrNull() ?: 0
    if (hours == 0 && minutes == 0 && seconds == 0) return null
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

private val shortDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

internal fun formatShortDate(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    return try {
        OffsetDateTime.parse(raw).format(shortDateFormatter)
    } catch (_: Exception) {
        raw.take(10).takeIf { it.length == 10 }
    }
}

private val streamingKeywords = listOf(
    "crunchyroll",
    "netflix",
    "hidive",
    "hulu",
    "disney",
    "prime video",
    "amazon",
    "funimation",
    "bilibili",
    "muse asia",
    "ani-one",
    "apple tv",
    "tubi",
    "plex",
    "viu",
    "iqiyi",
    "wetv",
    "kodansha",
    "viz",
    "manga plus",
    "mangaplus",
    "k manga",
    "bookwalker",
    "comixology",
    "azuki",
    "webtoon",
)

private val officialKeywords = listOf(
    "official",
    "twitter",
    "x.com",
    "youtube",
    "instagram",
    "tiktok",
    "facebook",
    "website",
)

internal fun categorizeExternalLink(link: ExternalMediaLink): ExternalLinkCategory {
    val combined = "${link.name} ${link.url}".lowercase(Locale.US)
    return when {
        streamingKeywords.any { it in combined } -> ExternalLinkCategory.STREAMING
        officialKeywords.any { it in combined } -> ExternalLinkCategory.OFFICIAL
        else -> ExternalLinkCategory.COMMUNITY
    }
}

internal fun buildMalMediaUrl(mediaType: MediaType, malId: Int): String {
    val segment = if (mediaType == MediaType.ANIME) "anime" else "manga"
    return "https://myanimelist.net/$segment/$malId"
}

internal fun buildMalCastUrl(mediaType: MediaType, malId: Int): String {
    val segment = if (mediaType == MediaType.ANIME) "anime" else "manga"
    return "https://myanimelist.net/$segment/$malId/characters"
}

internal fun buildMalCharacterUrl(malId: Int): String =
    "https://myanimelist.net/character/$malId"

internal fun buildMalPersonUrl(malId: Int): String =
    "https://myanimelist.net/people/$malId"

internal fun buildYouTubeSearchUrl(query: String): String {
    val encoded = URLEncoder.encode(query, Charsets.UTF_8.name())
    return "https://www.youtube.com/results?search_query=$encoded"
}

internal fun buildYouTubeWatchUrl(youtubeId: String): String =
    "https://www.youtube.com/watch?v=$youtubeId"

private val validYoutubeIdRegex = Regex("^[A-Za-z0-9_-]{6,20}$")

internal fun sanitizeYoutubeId(youtubeId: String?): String? {
    val trimmed = youtubeId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return trimmed.takeIf { validYoutubeIdRegex.matches(it) }
}
