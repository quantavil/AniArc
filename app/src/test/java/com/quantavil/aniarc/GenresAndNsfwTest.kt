package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.GenreCategory
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.network.anilist.TokenBucketRateLimiter
import com.quantavil.aniarc.core.network.jikan.JikanApiClient
import com.quantavil.aniarc.core.network.mal.MalApiClient
import com.quantavil.aniarc.feature.settings.BackupPreferencesDto
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GenresAndNsfwTest {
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

    private fun createJikanClient(engine: MockEngine): JikanApiClient = JikanApiClient(
        httpClient = mockHttpClient(engine),
        rateLimiter = noOpLimiter(),
        baseUrl = "https://api.tenrai.org/v1",
        fallbackBaseUrl = null,
        clockMs = { 1_000L },
        delayFn = { },
        fallbackRateLimiter = noOpLimiter(),
    )

    @Test
    fun appPreferences_allowNsfwDefaultsToTrue() {
        assertTrue(AppPreferences().allowNsfw)
    }

    @Test
    fun backupPreferencesDto_preservesAllowNsfwAndDefaultsMissingToTrue() {
        val original = AppPreferences(allowNsfw = false)
        val encoded = testJson.encodeToString(BackupPreferencesDto.fromDomain(original))
        val decoded = testJson.decodeFromString<BackupPreferencesDto>(encoded)
        assertFalse(decoded.allowNsfw)
        assertFalse(decoded.toDomain(AppPreferences()).allowNsfw)

        val missingFieldJson = """{"themeMode":"DARK"}"""
        val decodedLegacy = testJson.decodeFromString<BackupPreferencesDto>(missingFieldJson)
        assertTrue(decodedLegacy.allowNsfw)
        assertTrue(decodedLegacy.toDomain(AppPreferences(allowNsfw = false)).allowNsfw)
    }

    @Test
    fun jikanFetchGenres_sendsFilterAndMapsSortedValidGenres() = runTest {
        val requests = mutableListOf<String>()
        val engine = MockEngine { request ->
            requests += request.url.toString()
            respond(
                content = """
                    {
                      "data": [
                        { "mal_id": 24, "name": "Sci-Fi", "count": 3210 },
                        { "mal_id": 0, "name": "InvalidId", "count": 10 },
                        { "mal_id": 99, "name": "   ", "count": 5 },
                        { "mal_id": 1, "name": "Action", "count": 5111 },
                        { "mal_id": 8, "name": "Drama", "count": 2954 }
                      ]
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }

        val api = createJikanClient(engine)
        val result = api.fetchGenres(MediaType.ANIME, GenreCategory.THEMES).getOrThrow()

        assertEquals(1, requests.size)
        assertTrue(requests.single().contains("/genres/anime"))
        assertTrue(requests.single().contains("filter=themes"))
        assertEquals(listOf("Action", "Drama", "Sci-Fi"), result.map { it.name })
        assertEquals(listOf(1, 8, 24), result.map { it.id })
        assertEquals(listOf(5111, 2954, 3210), result.map { it.count })
        assertTrue(result.all { it.category == GenreCategory.THEMES })
    }

    @Test
    fun jikanFetchMediaByGenre_anime_separatesNsfwCacheAndRespectsPagination() = runTest {
        val requests = mutableListOf<String>()
        val engine = MockEngine { request ->
            val url = request.url.toString()
            requests += url
            val body = if (url.contains("sfw=true")) {
                """
                    {
                      "pagination": { "last_visible_page": 1, "has_next_page": false, "current_page": 1 },
                      "data": []
                    }
                """.trimIndent()
            } else {
                """
                    {
                      "pagination": { "last_visible_page": 12, "has_next_page": true, "current_page": 2 },
                      "data": [
                        {
                          "mal_id": 12345,
                          "title": "Sample Adult Anime",
                          "type": "OVA",
                          "episodes": 2,
                          "score": 7.1,
                          "members": 50000,
                          "status": "Finished Airing",
                          "genres": [{ "name": "Hentai" }],
                          "studios": [{ "name": "Studio X" }]
                        }
                      ]
                    }
                """.trimIndent()
            }
            respond(
                content = body,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }

        val api = createJikanClient(engine)
        val animeNsfw = api.fetchMediaByGenre(MediaType.ANIME, 12, page = 2, orderBy = "score", allowNsfw = true).getOrThrow()
        assertEquals(1, animeNsfw.items.size)
        assertTrue(animeNsfw.hasNextPage)
        assertEquals(2, animeNsfw.currentPage)
        assertEquals(12345, animeNsfw.items.single().malId)

        val animeSfw = api.fetchMediaByGenre(MediaType.ANIME, 12, page = 2, orderBy = "score", allowNsfw = false).getOrThrow()
        assertTrue(animeSfw.items.isEmpty())
        assertFalse(animeSfw.hasNextPage)

        val animeNsfwCached = api.fetchMediaByGenre(MediaType.ANIME, 12, page = 2, orderBy = "score", allowNsfw = true).getOrThrow()
        assertEquals(1, animeNsfwCached.items.size)

        assertEquals(2, requests.size)
        assertTrue(requests[0].contains("genres=12"))
        assertTrue(requests[0].contains("order_by=score"))
        assertTrue(requests[0].contains("sort=desc"))
        assertTrue(requests[0].contains("limit=25"))
        assertTrue(requests[0].contains("page=2"))
        assertTrue(requests[0].contains("sfw=false"))
        assertTrue(requests[1].contains("sfw=true"))
    }

    @Test
    fun jikanFetchMediaByGenre_manga_mapsMetadataAndPagination() = runTest {
        val requests = mutableListOf<String>()
        val engine = MockEngine { request ->
            requests += request.url.toString()
            respond(
                content = """
                    {
                      "pagination": { "last_visible_page": 5, "has_next_page": true, "current_page": 1 },
                      "data": [
                        {
                          "mal_id": 2,
                          "title": "Berserk",
                          "title_english": "Berserk",
                          "title_japanese": "ベルセルク",
                          "type": "Manga",
                          "status": "Publishing",
                          "score": 9.47,
                          "chapters": 376,
                          "volumes": 42,
                          "members": 700000,
                          "rank": 1,
                          "popularity": 1,
                          "synopsis": "Dark fantasy epic.",
                          "published": { "prop": { "from": { "year": 1989 } } },
                          "authors": [{ "name": "Miura, Kentarou" }],
                          "genres": [{ "name": "Action" }, { "name": "Fantasy" }]
                        }
                      ]
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }

        val api = createJikanClient(engine)
        val mangaPage = api.fetchMediaByGenre(MediaType.MANGA, 1, page = 1, orderBy = "members", allowNsfw = true).getOrThrow()
        assertTrue(mangaPage.hasNextPage)
        assertEquals(1, mangaPage.currentPage)
        val berserk = mangaPage.items.single()
        assertEquals(MediaType.MANGA, berserk.mediaType)
        assertEquals("currently_publishing", berserk.airingStatus)
        assertEquals(376, berserk.totalUnits)
        assertEquals(42, berserk.totalVolumes)
        assertEquals(1989, berserk.releaseYear)
        assertEquals(listOf("Miura, Kentarou"), berserk.studiosOrAuthors)
        assertEquals(setOf("Action", "Fantasy"), berserk.genres)
        assertEquals("Dark fantasy epic.", berserk.synopsis)

        assertEquals(1, requests.size)
        assertTrue(requests[0].contains("/manga?"))
        assertTrue(requests[0].contains("genres=1"))
        assertTrue(requests[0].contains("order_by=members"))
        assertTrue(requests[0].contains("sort=desc"))
        assertTrue(requests[0].contains("limit=25"))
        assertTrue(requests[0].contains("page=1"))
        assertTrue(requests[0].contains("sfw=false"))
    }

    @Test
    fun malApiClient_respectsAllowNsfwProviderOnDiscoveryEndpoints() = runTest {
        val requests = mutableListOf<String>()
        var allowNsfw = false
        val engine = MockEngine { request ->
            requests += request.url.toString()
            respond(
                content = """{"data":[]}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }

        val client = MalApiClient.createForTesting(
            httpClient = mockHttpClient(engine),
            allowNsfwProvider = { allowNsfw },
        )

        client.searchMedia("test", MediaType.ANIME)
        client.fetchSeasonalAnime(2026, "fall")
        client.fetchSuggestions()
        client.fetchRankings(MediaType.MANGA, "all")

        assertEquals(4, requests.size)
        assertTrue(requests.all { it.contains("nsfw=false") })

        requests.clear()
        allowNsfw = true

        client.searchMedia("test", MediaType.MANGA)
        client.fetchSeasonalAnime(2026, "fall")
        client.fetchSuggestions()
        client.fetchRankings(MediaType.ANIME, "all")

        assertEquals(4, requests.size)
        assertTrue(requests.all { it.contains("nsfw=true") })
    }

    @Test
    fun jikanFetchMediaByGenre_invalidGenreId_shortCircuitsWithoutNetwork() = runTest {
        var requestCount = 0
        val engine = MockEngine {
            requestCount += 1
            error("Unexpected network request")
        }

        val api = createJikanClient(engine)
        val result = api.fetchMediaByGenre(MediaType.ANIME, genreId = 0, page = 1).getOrThrow()

        assertEquals(0, requestCount)
        assertTrue(result.items.isEmpty())
        assertFalse(result.hasNextPage)
    }

    @Test
    fun jikanFetchTopOna_separatesNsfwAndSfwCache() = runTest {
        val requests = mutableListOf<String>()
        val engine = MockEngine { request ->
            val url = request.url.toString()
            requests += url
            val body = if (url.contains("sfw=true")) {
                """{"data":[]}"""
            } else {
                """{"data":[{"mal_id":777,"title":"Sample ONA","type":"ONA"}]}"""
            }
            respond(
                content = body,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }

        val api = createJikanClient(engine)
        val nsfwFirst = api.fetchTopOna(limit = 10, allowNsfw = true).getOrThrow()
        val sfwFirst = api.fetchTopOna(limit = 10, allowNsfw = false).getOrThrow()
        val nsfwCached = api.fetchTopOna(limit = 10, allowNsfw = true).getOrThrow()

        assertEquals(1, nsfwFirst.size)
        assertTrue(sfwFirst.isEmpty())
        assertEquals(1, nsfwCached.size)
        assertEquals(2, requests.size)
        assertTrue(requests[0].contains("sfw=false"))
        assertTrue(requests[1].contains("sfw=true"))
    }
}
