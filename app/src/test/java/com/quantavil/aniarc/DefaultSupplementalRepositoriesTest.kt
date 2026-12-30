package com.quantavil.aniarc

import com.quantavil.aniarc.core.data.DefaultDetailExtrasRepository
import com.quantavil.aniarc.core.data.DefaultDubRepository
import com.quantavil.aniarc.core.data.DefaultNewsRepository
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.network.anilist.TokenBucketRateLimiter
import com.quantavil.aniarc.core.network.dub.DubInfoClient
import com.quantavil.aniarc.core.network.jikan.JikanApiClient
import com.quantavil.aniarc.core.network.mal.MalNewsClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultSupplementalRepositoriesTest {
    private val testJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    private fun mockHttpClient(engine: MockEngine): HttpClient = HttpClient(engine) {
        install(ContentNegotiation) {
            json(testJson)
        }
    }

    private fun noOpLimiter(): TokenBucketRateLimiter = TokenBucketRateLimiter(
        capacity = 100,
        refillWindowMs = 1_000L,
        clockMs = { 0L },
        delayFn = { },
    )

    @Test
    fun demoMode_routesToFixturesWithoutNetwork() = runTest {
        val failingEngine = MockEngine { error("Network must not be called in Demo Mode") }
        val httpClient = mockHttpClient(failingEngine)
        val prefs = FakePreferencesRepository(AppPreferences(useDemoMode = true))

        val jikan = JikanApiClient(
            httpClient = httpClient,
            rateLimiter = noOpLimiter(),
            baseUrl = "https://api.tenrai.org/v1",
            fallbackBaseUrl = "https://api.jikan.moe/v4",
            clockMs = { 1_000L },
            delayFn = { },
            fallbackRateLimiter = noOpLimiter(),
        )
        val news = MalNewsClient(httpClient)
        val dub = DubInfoClient(httpClient, testJson)

        val detailRepo = DefaultDetailExtrasRepository(jikan, prefs)
        val newsRepo = DefaultNewsRepository(news, prefs)
        val dubRepo = DefaultDubRepository(dub, prefs)

        assertTrue(detailRepo.fetchReviews(52991, MediaType.ANIME).getOrThrow().isNotEmpty())
        assertTrue(detailRepo.fetchCharacters(52991, MediaType.ANIME).getOrThrow().isNotEmpty())
        assertTrue(newsRepo.fetchNews(5).getOrThrow().isNotEmpty())
        assertTrue(dubRepo.observeDubIndex().first().loaded)
    }
}
