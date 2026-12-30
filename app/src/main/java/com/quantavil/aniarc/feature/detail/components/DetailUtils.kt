package com.quantavil.aniarc.feature.detail.components

import android.content.Context
import com.quantavil.aniarc.core.common.buildYouTubeWatchUrl as commonBuildYouTubeWatchUrl
import com.quantavil.aniarc.core.common.copyToClipboard as commonCopyToClipboard
import com.quantavil.aniarc.core.common.formatCompactCount as commonFormatCompactCount
import com.quantavil.aniarc.core.common.formatCompactNumber as commonFormatCompactNumber
import com.quantavil.aniarc.core.common.isYoutubeUrl as commonIsYoutubeUrl
import com.quantavil.aniarc.core.common.openUrlSafely as commonOpenUrlSafely
import com.quantavil.aniarc.core.common.openYoutubeUrl as commonOpenYoutubeUrl
import com.quantavil.aniarc.core.common.openYoutubeVideo as commonOpenYoutubeVideo
import com.quantavil.aniarc.core.common.sanitizeYoutubeId as commonSanitizeYoutubeId
import com.quantavil.aniarc.core.common.shareMedia as commonShareMedia
import com.quantavil.aniarc.core.common.shareText as commonShareText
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

internal fun openUrlSafely(context: Context, url: String) =
    commonOpenUrlSafely(context, url)

internal fun isYoutubeUrl(url: String): Boolean =
    commonIsYoutubeUrl(url)

internal fun openYoutubeUrl(context: Context, url: String) =
    commonOpenYoutubeUrl(context, url)

internal fun openYoutubeVideo(
    context: Context,
    youtubeId: String?,
    watchUrl: String?,
) = commonOpenYoutubeVideo(context, youtubeId, watchUrl)

internal fun shareText(context: Context, title: String, text: String) =
    commonShareText(context, title, text)

internal fun shareMedia(context: Context, title: String, url: String) =
    commonShareMedia(context, title, url)

internal fun copyToClipboard(context: Context, label: String, text: String): Boolean =
    commonCopyToClipboard(context, label, text)

internal fun formatCompactCount(value: Int): String = commonFormatCompactCount(value)

internal fun formatCompactNumber(value: Long): String = commonFormatCompactNumber(value)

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
    commonBuildYouTubeWatchUrl(youtubeId)

internal fun sanitizeYoutubeId(youtubeId: String?): String? =
    commonSanitizeYoutubeId(youtubeId)
