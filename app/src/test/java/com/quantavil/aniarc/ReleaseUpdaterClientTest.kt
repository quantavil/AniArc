package com.quantavil.aniarc

import com.quantavil.aniarc.core.network.github.ReleaseUpdaterClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseUpdaterClientTest {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private fun client(engine: MockEngine): ReleaseUpdaterClient = ReleaseUpdaterClient(
        httpClient = HttpClient(engine),
        json = json,
        repo = "quantavil/AniArc",
    )

    @Test
    fun releaseUrlValidation_onlyAllowsExpectedHttpsGithubPaths() {
        assertTrue(ReleaseUpdaterClient.isAllowedReleasePageUrl("https://github.com/quantavil/AniArc/releases/tag/v1.2.3"))
        assertTrue(ReleaseUpdaterClient.isAllowedReleasePageUrl("https://GITHUB.com/quantavil/AniArc/releases/latest"))
        assertFalse(ReleaseUpdaterClient.isAllowedReleasePageUrl("http://github.com/quantavil/AniArc/releases/latest"))
        assertFalse(ReleaseUpdaterClient.isAllowedReleasePageUrl("https://github.com/quantavil/AniArc/releases-evil/asset"))
        assertFalse(ReleaseUpdaterClient.isAllowedReleasePageUrl("https://github.com.evil.example/quantavil/AniArc/releases/latest"))
        assertFalse(ReleaseUpdaterClient.isAllowedReleasePageUrl("https://user@github.com/quantavil/AniArc/releases/latest"))
        assertFalse(ReleaseUpdaterClient.isAllowedReleasePageUrl("https://github.com:8443/quantavil/AniArc/releases/latest"))
        assertFalse(ReleaseUpdaterClient.isAllowedReleasePageUrl("https://github.com/other/AniArc/releases/latest"))

        assertTrue(
            ReleaseUpdaterClient.isAllowedReleaseAssetUrl(
                "https://github.com/quantavil/AniArc/releases/download/v1.2.3/AniArc.apk",
            ),
        )
        assertFalse(
            ReleaseUpdaterClient.isAllowedReleaseAssetUrl(
                "https://github.com/quantavil/AniArc/releases/tag/v1.2.3",
            ),
        )
        assertFalse(ReleaseUpdaterClient.isAllowedReleaseAssetUrl("javascript:alert(1)"))
    }

    @Test
    fun formatReleaseBody_stripsMarkdownFormattingAndImages() {
        val raw = """
            ## Highlights

            - **Faster** sync with `WorkManager`
            - Fixed _crash_ on rotation

            ![screenshot](https://example.com/shot.png)
            See [the changelog](https://example.com/changelog) for details.


            Extra line
        """.trimIndent()

        val formatted = ReleaseUpdaterClient.formatReleaseBody(raw)
        assertFalse(formatted.contains("##"))
        assertFalse(formatted.contains("**"))
        assertFalse(formatted.contains("`"))
        assertFalse(formatted.contains("!["))
        assertFalse(formatted.contains("https://example.com/changelog"))
        assertTrue(formatted.contains("Highlights"))
        assertTrue(formatted.contains("• Faster sync with WorkManager"))
        assertTrue(formatted.contains("• Fixed crash on rotation"))
        assertTrue(formatted.contains("See the changelog for details"))
        assertTrue(formatted.contains("\n\nExtra line"))
        assertEquals("", ReleaseUpdaterClient.formatReleaseBody("   "))
    }

    @Test
    fun isNewerVersion_handlesPrefixesAndSuffixes() {
        assertTrue(ReleaseUpdaterClient.isNewerVersion("1.2.0", "1.2.1"))
        assertTrue(ReleaseUpdaterClient.isNewerVersion("v1.2.9", "v1.3.0-debug"))
        assertTrue(ReleaseUpdaterClient.isNewerVersion("1.2", "1.2.1"))
        assertFalse(ReleaseUpdaterClient.isNewerVersion("1.2.1", "1.2.1"))
        assertFalse(ReleaseUpdaterClient.isNewerVersion("1.3.0", "1.2.9"))
        assertFalse(ReleaseUpdaterClient.isNewerVersion("dev", "1.0.0"))
        assertFalse(ReleaseUpdaterClient.isNewerVersion("1.0.0", "not-a-version"))
    }

    @Test
    fun fetchLatestRelease_parsesValidatedAssetDigestAndUrls() = runTest {
        val digest = "a".repeat(64)
        val engine = MockEngine { request ->
            assertEquals("api.github.com", request.url.host)
            assertEquals("AniArc", request.headers[HttpHeaders.UserAgent])
            assertTrue(request.headers[HttpHeaders.Accept].orEmpty().contains("application/vnd.github+json"))
            respond(
                content = """
                    {
                      "tag_name": "v2.0.0",
                      "name": "AniArc 2.0",
                      "body": "## Notes",
                      "html_url": "https://github.com/quantavil/AniArc/releases/tag/v2.0.0",
                      "assets": [
                        {
                          "name": "AniArc-2.0.0.apk",
                          "content_type": "application/vnd.android.package-archive",
                          "size": 12345678,
                          "browser_download_url": "https://github.com/quantavil/AniArc/releases/download/v2.0.0/AniArc-2.0.0.apk",
                          "digest": "sha256:$digest"
                        }
                      ]
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        val release = client(engine).fetchLatestRelease().getOrThrow()
        assertEquals("v2.0.0", release.tagName)
        assertEquals("AniArc 2.0", release.name)
        assertEquals("## Notes", release.body)
        assertEquals("https://github.com/quantavil/AniArc/releases/tag/v2.0.0", release.htmlUrl)
        assertEquals(
            "https://github.com/quantavil/AniArc/releases/download/v2.0.0/AniArc-2.0.0.apk",
            release.apkDownloadUrl,
        )
        assertEquals(12_345_678L, release.apkSizeBytes)
        assertEquals(digest, release.apkSha256)
    }

    @Test
    fun fetchLatestRelease_rejectsUntrustedUrlsAndMalformedDigest() = runTest {
        val engine = MockEngine {
            respond(
                content = """
                    {
                      "tag_name": "v2.0.1",
                      "body": "",
                      "html_url": "https://evil.example/releases/tag/v2.0.1",
                      "assets": [
                        {
                          "name": "AniArc.apk",
                          "size": 0,
                          "browser_download_url": "https://evil.example/AniArc.apk",
                          "digest": "sha256:not-a-real-digest"
                        }
                      ]
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        val release = client(engine).fetchLatestRelease().getOrThrow()
        assertEquals("v2.0.1", release.name)
        assertEquals("", release.htmlUrl)
        assertNull(release.apkDownloadUrl)
        assertNull(release.apkSizeBytes)
        assertNull(release.apkSha256)
    }

    @Test
    fun fetchLatestRelease_returnsFailureOnHttpError() = runTest {
        val engine = MockEngine {
            respond(content = "rate limited", status = HttpStatusCode.Forbidden)
        }
        assertTrue(client(engine).fetchLatestRelease().isFailure)
    }
}
