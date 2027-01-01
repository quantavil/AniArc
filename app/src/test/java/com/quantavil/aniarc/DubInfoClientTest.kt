package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubIndex
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.DubStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.network.dub.DubInfoClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class DubInfoClientTest {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    private fun createClient(engine: MockEngine): HttpClient = HttpClient(engine) {
        install(ContentNegotiation) {
            json(json)
        }
    }

    @Test
    fun ensureLoaded_fallsBackToStaleDiskCacheOnNetworkError() = runTest {
        val cacheDir = Files.createTempDirectory("dub-cache-stale").toFile()
        try {
            val nowMs = 1_800_000_000_000L
            val cacheFile = File(cacheDir, "normal_dubbed_english.json")
            cacheFile.writeText("""{"dubbed":[52991],"partial":[21]}""")
            cacheFile.setLastModified(nowMs - DubInfoClient.CACHE_TTL_MS - 60_000L)

            var requests = 0
            val client = DubInfoClient(
                httpClient = createClient(
                    MockEngine {
                        requests += 1
                        respond(content = "unavailable", status = HttpStatusCode.InternalServerError)
                    },
                ),
                json = json,
                baseRoot = "https://dub.example.test",
                cacheDir = cacheDir,
                clockMs = { nowMs },
            )

            client.ensureLoaded(DubLanguage.ENGLISH, DubConfidence.NORMAL)

            assertEquals(1, requests)
            assertTrue(client.dubIndex.value.loaded)
            assertEquals(DubLanguage.ENGLISH, client.dubIndex.value.language)
            assertEquals(DubConfidence.NORMAL, client.dubIndex.value.confidence)
            assertEquals(DubStatus.DUBBED, client.statusFor(52991, MediaType.ANIME))
            assertEquals(DubStatus.PARTIAL_DUB, client.statusFor(21, MediaType.ANIME))
        } finally {
            cacheDir.deleteRecursively()
        }
    }

    @Test
    fun ensureLoaded_backsOffAfterFailureAndRetriesAfterWindow() = runTest {
        val cacheDir = Files.createTempDirectory("dub-cache-backoff").toFile()
        try {
            var nowMs = 10_000_000L
            var requests = 0
            val client = DubInfoClient(
                httpClient = createClient(
                    MockEngine {
                        requests += 1
                        if (requests == 1) {
                            respond(content = "unavailable", status = HttpStatusCode.InternalServerError)
                        } else {
                            respond(
                                content = """{"dubbed":[100],"partial":[]}""",
                                status = HttpStatusCode.OK,
                                headers = headersOf(HttpHeaders.ContentType, ContentType.Text.Plain.toString()),
                            )
                        }
                    },
                ),
                json = json,
                baseRoot = "https://dub.example.test",
                cacheDir = cacheDir,
                clockMs = { nowMs },
            )

            client.ensureLoaded()
            assertEquals(1, requests)
            assertFalse(client.dubIndex.value.loaded)

            nowMs += DubInfoClient.FAILURE_BACKOFF_MS - 1L
            client.ensureLoaded()
            assertEquals("Calls inside failure backoff window must not hit network", 1, requests)

            nowMs += 2L
            client.ensureLoaded()
            assertEquals(2, requests)
            assertTrue(client.dubIndex.value.loaded)
            assertEquals(DubStatus.DUBBED, client.statusFor(100, MediaType.ANIME))
        } finally {
            cacheDir.deleteRecursively()
        }
    }

    @Test
    fun dubIndex_statusForRequiresMatchingLanguageConfidenceAndAnimeType() {
        val index = DubIndex(
            language = DubLanguage.ENGLISH,
            confidence = DubConfidence.NORMAL,
            dubbedIds = setOf(1),
            partialIds = setOf(2),
            loaded = true,
        )

        assertEquals(DubStatus.DUBBED, index.statusFor(1, MediaType.ANIME))
        assertEquals(DubStatus.DUBBED, index.statusFor(1, MediaType.ANIME, DubLanguage.ENGLISH, DubConfidence.NORMAL))
        assertEquals(DubStatus.PARTIAL_DUB, index.statusFor(2, MediaType.ANIME))
        assertEquals(DubStatus.SUB_ONLY, index.statusFor(3, MediaType.ANIME))
        assertEquals(DubStatus.UNKNOWN, index.statusFor(1, MediaType.ANIME, DubLanguage.SPANISH))
        assertEquals(DubStatus.UNKNOWN, index.statusFor(1, MediaType.ANIME, confidence = DubConfidence.LOW))
        assertEquals(DubStatus.UNKNOWN, index.statusFor(1, MediaType.MANGA))
        assertEquals(DubStatus.UNKNOWN, index.copy(loaded = false).statusFor(1, MediaType.ANIME))
    }
}
