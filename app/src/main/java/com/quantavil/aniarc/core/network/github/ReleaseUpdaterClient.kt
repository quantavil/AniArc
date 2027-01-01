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
)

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
class ReleaseUpdaterClient internal constructor(
    private val httpClient: HttpClient,
    private val json: Json,
    private val repo: String,
) {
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
            ReleaseInfo(
                tagName = dto.tagName,
                name = dto.name?.takeIf { it.isNotBlank() } ?: dto.tagName,
                body = dto.body.orEmpty(),
                htmlUrl = dto.htmlUrl.takeIf(::isAllowedReleasePageUrl).orEmpty(),
                apkDownloadUrl = apkAsset?.browserDownloadUrl?.takeIf(::isAllowedReleaseAssetUrl),
                apkSizeBytes = apkAsset?.size?.takeIf { it > 0L },
                apkSha256 = apkAsset?.digest
                    ?.removePrefix("sha256:")
                    ?.takeIf { SHA256_HEX_REGEX.matches(it) },
            )
        }
    }

    companion object {
        private const val GITHUB_ACCEPT_HEADER = "application/vnd.github+json"
        private const val USER_AGENT = "AniArc"
        private const val APK_CONTENT_TYPE = "application/vnd.android.package-archive"
        private const val RELEASE_PAGE_PATH = "/quantavil/AniArc/releases/"
        private const val RELEASE_ASSET_PATH = "/quantavil/AniArc/releases/download/"
        private const val GITHUB_HOST = "github.com"
        private val SHA256_HEX_REGEX = Regex("^[a-fA-F0-9]{64}$")

        internal fun isAllowedReleasePageUrl(url: String): Boolean = isAllowedReleaseUrl(url, RELEASE_PAGE_PATH)

        internal fun isAllowedReleaseAssetUrl(url: String): Boolean = isAllowedReleaseUrl(url, RELEASE_ASSET_PATH)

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
         * Compares two semver strings after stripping leading `v`/`V` prefixes and any
         * pre-release or build metadata suffixes (such as `-debug` or `+build1`).
         */
        fun isNewerVersion(current: String, latest: String): Boolean {
            val currentParts = parseVersionParts(current) ?: return false
            val latestParts = parseVersionParts(latest) ?: return false
            val maxLen = maxOf(currentParts.size, latestParts.size)
            for (index in 0 until maxLen) {
                val c = currentParts.getOrElse(index) { 0 }
                val l = latestParts.getOrElse(index) { 0 }
                if (l != c) return l > c
            }
            return false
        }

        private fun parseVersionParts(raw: String): List<Int>? {
            val cleaned = raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
                .trim()
            if (cleaned.isEmpty()) return null
            val segments = cleaned.split('.')
            val parsed = segments.map { it.toIntOrNull() ?: return null }
            return if (parsed.isEmpty()) null else parsed
        }
    }
}
