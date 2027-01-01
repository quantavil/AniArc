package com.quantavil.aniarc

import com.quantavil.aniarc.core.data.DefaultNewsRepository
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.network.mal.MalNewsClient
import com.quantavil.aniarc.feature.home.computeEnabledSections
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeProviderIsolationTest {
    private fun createNewsClient(engine: MockEngine): MalNewsClient = MalNewsClient(
        httpClient = HttpClient(engine),
        feedUrl = "https://myanimelist.net/rss/news.xml",
        clockMs = { 1_700_000_000_000L },
    )

    @Test
    fun `fetchNews skips MalNewsClient completely when activeTracker is AniList`() = runTest {
        var rssRequests = 0
        val engine = MockEngine {
            rssRequests += 1
            error("Unexpected MAL RSS request on AniList")
        }
        val prefs = FakePreferencesRepository(AppPreferences(activeTracker = TrackerProvider.ANILIST))
        val newsRepo = DefaultNewsRepository(
            malNewsClient = createNewsClient(engine),
            preferencesRepository = prefs,
        )

        val result = newsRepo.fetchNews(limit = 15)

        assertTrue(result.isSuccess)
        assertTrue(result.getOrThrow().isEmpty())
        assertEquals(0, rssRequests)
        assertFalse(HomeSection.NEWS in computeEnabledSections(prefs.currentPreferences))
    }

    @Test
    fun `fetchNews invokes MalNewsClient when activeTracker is MAL`() = runTest {
        var rssRequests = 0
        val engine = MockEngine {
            rssRequests += 1
            respond(
                content = """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <rss version="2.0">
                      <channel>
                        <title>MAL News</title>
                        <item>
                          <title>Sample News</title>
                          <link>https://myanimelist.net/news/12345</link>
                          <guid>https://myanimelist.net/news/12345</guid>
                          <description>Summary</description>
                          <pubDate>Thu, 01 Jan 2026 00:00:00 +0000</pubDate>
                        </item>
                      </channel>
                    </rss>
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Xml.toString()),
            )
        }
        val prefs = FakePreferencesRepository(AppPreferences(activeTracker = TrackerProvider.MAL))
        val newsRepo = DefaultNewsRepository(
            malNewsClient = createNewsClient(engine),
            preferencesRepository = prefs,
        )

        val result = newsRepo.fetchNews(limit = 15)

        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrThrow().size)
        assertEquals(1, rssRequests)
        assertTrue(HomeSection.NEWS in computeEnabledSections(prefs.currentPreferences))
    }
}
