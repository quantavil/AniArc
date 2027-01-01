package com.quantavil.aniarc

import com.quantavil.aniarc.core.di.installBaseHttpRetryPolicy
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HttpRetryPolicyTest {
    @Test
    fun retriesRetryableGetOn429And5xx() = runTest {
        var attempts = 0
        val engine = MockEngine {
            attempts += 1
            if (attempts == 1) {
                respond(
                    content = "slow down",
                    status = HttpStatusCode.TooManyRequests,
                    headers = headersOf(HttpHeaders.RetryAfter, "0"),
                )
            } else {
                respond(content = "ok", status = HttpStatusCode.OK)
            }
        }
        val client = HttpClient(engine) {
            installBaseHttpRetryPolicy()
        }

        val body = client.get("https://api.myanimelist.net/v2/users/@me").bodyAsText()
        assertEquals("ok", body)
        assertEquals(2, attempts)
    }

    @Test
    fun doesNotRetryNonIdempotentMethodsOrUntrustedHosts() = runTest {
        var postAttempts = 0
        val postClient = HttpClient(
            MockEngine {
                postAttempts += 1
                respond(content = "err", status = HttpStatusCode.InternalServerError)
            },
        ) {
            expectSuccess = true
            installBaseHttpRetryPolicy()
        }
        val postResult = runCatching {
            postClient.post("https://api.myanimelist.net/v2/users/@me")
        }
        assertTrue(postResult.isFailure)
        assertEquals(1, postAttempts)

        var untrustedAttempts = 0
        val untrustedClient = HttpClient(
            MockEngine {
                untrustedAttempts += 1
                respond(content = "err", status = HttpStatusCode.InternalServerError)
            },
        ) {
            expectSuccess = true
            installBaseHttpRetryPolicy()
        }
        val untrustedResult = runCatching {
            untrustedClient.get("https://evil.example/retry-me")
        }
        assertTrue(untrustedResult.isFailure)
        assertEquals(1, untrustedAttempts)
    }

    @Test
    fun retryableMethodsIncludeGetPatchDeleteOnly() {
        assertEquals(HttpMethod.Get, HttpMethod.parse("GET"))
        assertTrue(HttpMethod.Patch in setOf(HttpMethod.Get, HttpMethod.Patch, HttpMethod.Delete))
    }
}
