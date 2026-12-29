package com.quantavil.aniarc.core.network.github

import com.quantavil.aniarc.BuildConfig
import com.quantavil.aniarc.core.di.BaseHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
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
        return try {
            val response = httpClient.get(url) {
                header(HttpHeaders.Accept, GITHUB_ACCEPT_HEADER)
                header(HttpHeaders.UserAgent, USER_AGENT)
            }
            if (!response.status.isSuccess()) {
                return Result.failure(
                    IOException("GitHub release check failed (HTTP ${response.status.value})"),
                )
            }
            val dto = json.decodeFromString<GitHubReleaseDto>(response.bodyAsText())
            val apkAsset = dto.assets.firstOrNull { asset ->
                asset.contentType == APK_CONTENT_TYPE ||
                    asset.name.endsWith(".apk", ignoreCase = true)
            }
            Result.success(
                ReleaseInfo(
                    tagName = dto.tagName,
                    name = dto.name?.takeIf { it.isNotBlank() } ?: dto.tagName,
                    body = dto.body.orEmpty(),
                    htmlUrl = dto.htmlUrl,
                    apkDownloadUrl = apkAsset?.browserDownloadUrl?.takeIf { it.isNotBlank() },
                    apkSizeBytes = apkAsset?.size?.takeIf { it > 0L },
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        private const val GITHUB_ACCEPT_HEADER = "application/vnd.github+json"
        private const val USER_AGENT = "AniArc"
        private const val APK_CONTENT_TYPE = "application/vnd.android.package-archive"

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
