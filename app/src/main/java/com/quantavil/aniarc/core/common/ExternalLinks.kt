package com.quantavil.aniarc.core.common

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import timber.log.Timber
import java.net.URI
import java.util.Locale

private const val YOUTUBE_PACKAGE = "com.google.android.youtube"
private val validYoutubeIdRegex = Regex("^[A-Za-z0-9_-]{6,20}$")

fun isSafeHttpUrl(url: String): Boolean {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return false
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase(Locale.US)
    val host = uri.host
    val hasUserInfo = !uri.userInfo.isNullOrBlank()
    val port = uri.port
    return scheme == "https" &&
        !host.isNullOrBlank() &&
        !hasUserInfo &&
        (port == -1 || port == 443)
}

fun isSafeGithubReleaseUrl(url: String): Boolean {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return false
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase(Locale.US)
    val host = uri.host?.lowercase(Locale.US) ?: return false
    val port = uri.port
    val path = uri.rawPath.orEmpty()
    return scheme == "https" &&
        host == "github.com" &&
        uri.userInfo.isNullOrBlank() &&
        (port == -1 || port == 443) &&
        path.startsWith(GITHUB_REPO_RELEASES_PATH, ignoreCase = true)
}

private const val GITHUB_REPO_RELEASES_PATH = "/quantavil/AniArc/releases/"

private fun parseSafeHttpUri(url: String): android.net.Uri? {
    val trimmed = url.trim()
    if (!isSafeHttpUrl(trimmed)) return null
    val uri = runCatching { trimmed.toUri() }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase(Locale.US)
    return if (scheme == "https" && !uri.host.isNullOrBlank()) uri else null
}

fun openUrlSafely(context: Context, url: String) {
    val uri = parseSafeHttpUri(url) ?: run {
        if (url.isNotBlank()) Timber.w("Blocked unsafe URL scheme or host")
        return
    }
    val intent = Intent(Intent.ACTION_VIEW, uri)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Timber.w(e, "No activity available to open URL")
    }
}

fun openUrlInCustomTabOrBrowser(context: Context, url: String) {
    val uri = parseSafeHttpUri(url) ?: run {
        if (url.isNotBlank()) Timber.w("Blocked unsafe URL scheme or host for Custom Tab")
        return
    }
    try {
        CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()
            .launchUrl(context, uri)
    } catch (e: ActivityNotFoundException) {
        Timber.w(e, "Custom Tabs unavailable; falling back to browser intent")
        openUrlSafely(context, url)
    }
}

fun isYoutubeUrl(url: String): Boolean {
    val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase(Locale.US) ?: return false
    if (scheme != "https") return false
    val host = uri.host?.lowercase(Locale.US) ?: return false
    return host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com")
}

fun openYoutubeUrl(context: Context, url: String) {
    val uri = parseSafeHttpUri(url) ?: return
    val youtubeAppIntent = Intent(Intent.ACTION_VIEW, uri).apply {
        setPackage(YOUTUBE_PACKAGE)
    }
    try {
        context.startActivity(youtubeAppIntent)
        return
    } catch (e: ActivityNotFoundException) {
        Timber.w(e, "YouTube app not installed; falling back to Custom Tab")
    }
    openUrlInCustomTabOrBrowser(context, url)
}

fun openYoutubeVideo(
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

fun sanitizeYoutubeId(raw: String?): String? {
    val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return trimmed.takeIf { validYoutubeIdRegex.matches(it) }
}

fun buildYouTubeWatchUrl(id: String): String = "https://www.youtube.com/watch?v=$id"

fun shareText(context: Context, title: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    try {
        context.startActivity(Intent.createChooser(intent, title.ifBlank { text }))
    } catch (e: ActivityNotFoundException) {
        Timber.w(e, "No share target available on device")
    }
}

fun shareMedia(context: Context, title: String, url: String) {
    val body = if (title.isNotBlank()) "$title\n$url" else url
    shareText(context = context, title = title.ifBlank { url }, text = body)
}

fun copyToClipboard(context: Context, label: String, text: String): Boolean {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
    manager.setPrimaryClip(ClipData.newPlainText(label, text))
    return true
}

fun normalizeArticleUrl(rawUrl: String): String {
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
