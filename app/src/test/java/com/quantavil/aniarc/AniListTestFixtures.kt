package com.quantavil.aniarc

import com.quantavil.aniarc.core.network.TokenBucketRateLimiter
import com.quantavil.aniarc.core.network.anilist.AniListGraphQlClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import kotlinx.serialization.json.Json

internal val aniListTestJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
}

internal fun createAniListTestRateLimiter(clockMs: () -> Long = { 1_000L }, delayFn: suspend (Long) -> Unit = {}): TokenBucketRateLimiter =
    TokenBucketRateLimiter(
        capacity = 50,
        refillWindowMs = 60_000L,
        clockMs = clockMs,
        delayFn = delayFn,
    )

internal fun createAniListTestClient(
    engine: MockEngine,
    rateLimiter: TokenBucketRateLimiter = createAniListTestRateLimiter(),
    tokenProvider: suspend () -> String? = { "test-access-token" },
    onUnauthorized: suspend () -> Unit = {},
    clockMs: () -> Long = { 1_700_000_000_000L },
    delayFn: suspend (Long) -> Unit = {},
    allowNsfwProvider: suspend () -> Boolean = { true },
    json: Json = aniListTestJson,
): AniListGraphQlClient = AniListGraphQlClient(
    httpClient = HttpClient(engine),
    rateLimiter = rateLimiter,
    json = json,
    endpoint = "https://graphql.anilist.co",
    clockMs = clockMs,
    delayFn = delayFn,
    tokenProvider = tokenProvider,
    onUnauthorized = onUnauthorized,
    allowNsfwProvider = allowNsfwProvider,
)
