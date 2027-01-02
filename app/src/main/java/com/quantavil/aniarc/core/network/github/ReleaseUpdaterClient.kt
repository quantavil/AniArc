package com.quantavil.aniarc.core.network.github

import com.quantavil.aniarc.BuildConfig
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.di.BaseHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.URI
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class ReleaseInfo(
    val tagName: String,
    val name: String,
    val body: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long?,
    val apkSha256: String? = null,
) {
    val isDirectlyInstallable: Boolean
        get() = apkDownloadUrl != null && apkSha256 != null
}

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name")
    val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    @SerialName("html_url")
    val htmlUrl: String = "",
    val assets: List<GitHubAssetDto> = emptyList(),
)

@Serializable
private data class GitHubAssetDto(
    val name: String = "",
    @SerialName("content_type")
    val contentType: String? = null,
    val size: Long? = null,
    @SerialName("browser_download_url")
    val browserDownloadUrl: String? = null,
    val digest: String? = null,
)

@Singleton
class ReleaseUpdaterClient internal constructor(private val httpClient: HttpClient, private val json: Json, private val repo: String) {
    @Inject
    constructor(
        @BaseHttpClient httpClient: HttpClient,
        json: Json,
    ) : this(
        httpClient = httpClient,
        json = json,
        repo = BuildConfig.GITHUB_REPO,
    )

    suspend fun fetchLatestRelease(): Result<ReleaseInfo> {
        val url = "https://api.github.com/repos/$repo/releases/latest"
        return runCatchingNonCancel {
            val response = httpClient.get(url) {
                header(HttpHeaders.Accept, GITHUB_ACCEPT_HEADER)
                header(HttpHeaders.UserAgent, USER_AGENT)
            }
            if (!response.status.isSuccess()) {
                throw IOException("GitHub release check failed (HTTP ${response.status.value})")
            }
            val dto = json.decodeFromString<GitHubReleaseDto>(response.bodyAsText())
            val apkAsset = dto.assets.firstOrNull { asset ->
                asset.contentType == APK_CONTENT_TYPE ||
                    asset.name.endsWith(".apk", ignoreCase = true)
            }
            val apkSha256 = apkAsset?.digest
                ?.removePrefix("sha256:")
                ?.takeIf { SHA256_HEX_REGEX.matches(it) }
            ReleaseInfo(
                tagName = dto.tagName,
                name = dto.name?.takeIf { it.isNotBlank() } ?: dto.tagName,
                body = dto.body.orEmpty(),
                htmlUrl = dto.htmlUrl.takeIf { isAllowedReleasePageUrl(it, repo) }.orEmpty(),
                apkDownloadUrl = apkAsset?.browserDownloadUrl
                    ?.takeIf { apkSha256 != null && isAllowedReleaseAssetUrl(it, repo) },
                apkSizeBytes = apkAsset?.size?.takeIf { it > 0L },
                apkSha256 = apkSha256,
            )
        }
    }

    companion object {
        private const val GITHUB_ACCEPT_HEADER = "application/vnd.github+json"
        private const val USER_AGENT = "AniArc"
        private const val APK_CONTENT_TYPE = "application/vnd.android.package-archive"
        private const val GITHUB_HOST = "github.com"
        private val SHA256_HEX_REGEX = Regex("^[a-fA-F0-9]{64}$")

        internal fun isAllowedReleasePageUrl(url: String, repo: String = BuildConfig.GITHUB_REPO): Boolean =
            isAllowedReleaseUrl(url, "/$repo/releases/")

        internal fun isAllowedReleaseAssetUrl(url: String, repo: String = BuildConfig.GITHUB_REPO): Boolean =
            isAllowedReleaseUrl(url, "/$repo/releases/download/")

        private fun isAllowedReleaseUrl(url: String, requiredPathPrefix: String): Boolean {
            val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
            val scheme = uri.scheme?.lowercase(Locale.US) ?: return false
            val host = uri.host?.lowercase(Locale.US) ?: return false
            val port = uri.port
            return uri.isAbsolute &&
                scheme == "https" &&
                host == GITHUB_HOST &&
                uri.userInfo.isNullOrBlank() &&
                (port == -1 || port == 443) &&
                uri.rawPath.orEmpty().startsWith(requiredPathPrefix, ignoreCase = true)
        }

        fun formatReleaseBody(raw: String): String {
            if (raw.isBlank()) return ""
            val withoutImages = IMAGE_MARKDOWN_REGEX.replace(raw, "")
            val withoutLinks = LINK_MARKDOWN_REGEX.replace(withoutImages) { match -> match.groupValues[1] }
            val lines = withoutLinks.lineSequence().map { line ->
                line.trim()
                    .replace(HEADING_PREFIX_REGEX, "")
                    .replace(BOLD_ITALIC_REGEX, "")
                    .replace(INLINE_CODE_REGEX) { match -> match.groupValues[1] }
                    .replace(LIST_BULLET_REGEX, "• ")
            }.toList()
            return lines.joinToString("\n")
                .replace(MULTIPLE_BLANK_LINES_REGEX, "\n\n")
                .trim()
        }

        private val IMAGE_MARKDOWN_REGEX = Regex("""!\[([^\]]*)]\([^)]*\)""")
        private val LINK_MARKDOWN_REGEX = Regex("""\[([^\]]+)]\([^)]*\)""")
        private val HEADING_PREFIX_REGEX = Regex("^#{1,6}\\s+")
        private val BOLD_ITALIC_REGEX = Regex("""(\*\*|__|\*|_|~~)""")
        private val INLINE_CODE_REGEX = Regex("`([^`]*)`")
        private val LIST_BULLET_REGEX = Regex("^\\s*[-*+]\\s+")
        private val MULTIPLE_BLANK_LINES_REGEX = Regex("\n{3,}")

        /**
         * Compares two semver strings after stripping leading `v`/`V` prefixes and build metadata
         * (`+...`), respecting pre-release precedence (e.g. `1.2.0 < 1.2.1-alpha < 1.2.1`).
         */
        fun isNewerVersion(current: String, latest: String): Boolean {
            val currentParsed = parseSemver(current) ?: return false
            val latestParsed = parseSemver(latest) ?: return false
            val maxLen = maxOf(currentParsed.core.size, latestParsed.core.size)
            for (index in 0 until maxLen) {
                val c = currentParsed.core.getOrElse(index) { 0 }
                val l = latestParsed.core.getOrElse(index) { 0 }
                if (l != c) return l > c
            }
            return comparePreRelease(currentParsed.preRelease, latestParsed.preRelease) < 0
        }

        private data class ParsedSemver(val core: List<Int>, val preRelease: List<String>?)

        private fun parseSemver(raw: String): ParsedSemver? {
            val withoutMeta = raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('+')
                .trim()
            if (withoutMeta.isEmpty()) return null
            val corePart = withoutMeta.substringBefore('-').trim()
            if (corePart.isEmpty()) return null
            val core = corePart.split('.').map { it.toIntOrNull() ?: return null }
            if (core.isEmpty()) return null
            val preRelease = if ('-' in withoutMeta) {
                withoutMeta.substringAfter('-')
                    .split('.')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .takeIf { it.isNotEmpty() }
            } else {
                null
            }
            return ParsedSemver(core = core, preRelease = preRelease)
        }

        private fun comparePreRelease(left: List<String>?, right: List<String>?): Int {
            if (left == null && right == null) return 0
            if (left == null) return 1
            if (right == null) return -1
            val minLen = minOf(left.size, right.size)
            for (index in 0 until minLen) {
                val l = left[index]
                val r = right[index]
                if (l == r) continue
                val lNum = l.toIntOrNull()
                val rNum = r.toIntOrNull()
                return when {
                    lNum != null && rNum != null -> lNum.compareTo(rNum)
                    lNum != null -> -1
                    rNum != null -> 1
                    else -> l.compareTo(r)
                }
            }
            return left.size.compareTo(right.size)
        }
    }
}
