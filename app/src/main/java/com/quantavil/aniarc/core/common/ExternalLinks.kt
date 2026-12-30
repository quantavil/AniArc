package com.quantavil.aniarc.core.common

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import timber.log.Timber
import java.util.Locale

private const val YOUTUBE_PACKAGE = "com.google.android.youtube"
private val validYoutubeIdRegex = Regex("^[A-Za-z0-9_-]{6,20}$")

fun openUrlSafely(context: Context, url: String) {
    if (url.isBlank()) return
    val intent = Intent(Intent.ACTION_VIEW, url.toUri())
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Timber.w(e, "No activity available to open URL")
    }
}

fun openUrlInCustomTabOrBrowser(context: Context, url: String) {
    if (url.isBlank()) return
    val uri = url.toUri()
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
    val host = url.toUri().host?.lowercase(Locale.US) ?: return false
    return host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com")
}

fun openYoutubeUrl(context: Context, url: String) {
    if (url.isBlank()) return
    val uri = url.toUri()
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

fun buildYouTubeWatchUrl(id: String): String =
    "https://www.youtube.com/watch?v=$id"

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
