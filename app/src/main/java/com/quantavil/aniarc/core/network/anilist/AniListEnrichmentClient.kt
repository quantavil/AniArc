package com.quantavil.aniarc.core.network.anilist

import com.quantavil.aniarc.core.di.BaseHttpClient
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.network.RetryAfterParser
import com.quantavil.aniarc.core.network.TokenBucketRateLimiter
import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class EnrichmentBatchResult(
    val enrichments: List<AiringEnrichment>,
    val succeededIds: Set<Int>,
    val failedIds: Set<Int>,
    val unmappedIds: Set<Int> = emptySet(),
    val lastError: Throwable? = null,
)

/**
 * Best-effort AniList GraphQL client for enriching MAL entries with wide banners, HD covers,
 * cover accent colors, and next-airing episode timestamps.
 *
 * Batches requests strictly at [MAX_BATCH_SIZE] (50) IDs per request, respects
 * [TokenBucketRateLimiter], and backs off on HTTP 429 using `Retry-After` or exponential delay.
 */
@Singleton
class AniListEnrichmentClient internal constructor(
    private val httpClient: HttpClient,
    private val rateLimiter: TokenBucketRateLimiter,
    private val json: Json,
    private val endpoint: String,
    private val clockMs: () -> Long,
    private val delayFn: suspend (Long) -> Unit,
) {
    @Inject
    constructor(
        @BaseHttpClient httpClient: HttpClient,
        rateLimiter: TokenBucketRateLimiter,
        json: Json,
    ) : this(
        httpClient = httpClient,
        rateLimiter = rateLimiter,
        json = json,
        endpoint = GRAPHQL_ENDPOINT,
        clockMs = { System.currentTimeMillis() },
        delayFn = { ms -> delay(ms) },
    )

    suspend fun fetchEnrichmentsDetailed(malIds: List<Int>, mediaType: MediaType): EnrichmentBatchResult {
        val uniqueIds = malIds.filter { it > 0 }.distinct()
        if (uniqueIds.isEmpty()) {
            return EnrichmentBatchResult(
                enrichments = emptyList(),
                succeededIds = emptySet(),
                failedIds = emptySet(),
            )
        }

        val chunks = uniqueIds.chunked(MAX_BATCH_SIZE)
        val collected = mutableListOf<AiringEnrichment>()
        val succeededIds = mutableSetOf<Int>()
        val failedIds = mutableSetOf<Int>()
        val unmappedIds = mutableSetOf<Int>()
        var lastFailure: Throwable? = null

        for (chunk in chunks) {
            val batchResult = fetchBatchWithRetry(chunk, mediaType)
            batchResult
                .onSuccess { items ->
                    val returnedIds = items.mapTo(mutableSetOf()) { it.malId }
                    succeededIds.addAll(returnedIds)
                    // IDs absent from a clean HTTP 200 response are recorded as unmapped so
                    // SyncCoordinator can negative-cache them until TTL expires.
                    unmappedIds.addAll(chunk.filter { it !in returnedIds })
                    collected.addAll(items)
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    failedIds.addAll(chunk)
                    lastFailure = error
                }
        }

        return EnrichmentBatchResult(
            enrichments = collected,
            succeededIds = succeededIds,
            failedIds = failedIds,
            unmappedIds = unmappedIds,
            lastError = lastFailure,
        )
    }

    suspend fun fetchEnrichments(malIds: List<Int>, mediaType: MediaType): Result<List<AiringEnrichment>> {
        val batch = fetchEnrichmentsDetailed(malIds, mediaType)
        return when {
            batch.failedIds.isEmpty() -> Result.success(batch.enrichments)

            batch.succeededIds.isEmpty() -> Result.failure(
                batch.lastError ?: IOException("AniList enrichment failed for all batches"),
            )

            else -> Result.failure(
                batch.lastError ?: IOException("AniList enrichment failed for ${batch.failedIds.size} item(s)"),
            )
        }
    }

    private suspend fun fetchBatchWithRetry(chunkIds: List<Int>, mediaType: MediaType): Result<List<AiringEnrichment>> {
        val payload = json.encodeToString(
            AniListGraphQlRequest(
                query = BATCH_ENRICHMENT_QUERY,
                variables = AniListBatchVariables(
                    idMalIn = chunkIds,
                    type = mediaType.name,
                    page = 1,
                    perPage = chunkIds.size.coerceAtMost(MAX_BATCH_SIZE),
                ),
            ),
        )

        var lastError: Throwable? = null

        for (attempt in 0..MAX_RETRIES) {
            try {
                rateLimiter.acquire()
                val response = httpClient.post(endpoint) {
                    contentType(ContentType.Application.Json)
                    setBody(payload)
                }
                rateLimiter.onResponse(
                    statusCode = response.status.value,
                    limitHeader = response.headers[HEADER_RATE_LIMIT_LIMIT],
                    remainingHeader = response.headers[HEADER_RATE_LIMIT_REMAINING],
                    resetEpochHeader = response.headers[HEADER_RATE_LIMIT_RESET],
                    retryAfterHeader = response.headers[HttpHeaders.RetryAfter],
                )

                when {
                    response.status == HttpStatusCode.TooManyRequests -> {
                        val backoffMs = parseRetryAfterMs(
                            headerValue = response.headers[HttpHeaders.RetryAfter],
                            attempt = attempt,
                            nowMs = clockMs(),
                        )
                        rateLimiter.recordRetryAfter(backoffMs)
                        lastError = IOException("AniList rate limited (HTTP 429)")
                        if (attempt < MAX_RETRIES) {
                            delayFn(backoffMs)
                            continue
                        }
                        return Result.failure(lastError)
                    }

                    response.status.value in 500..599 -> {
                        lastError = IOException("AniList server error (HTTP ${response.status.value})")
                        if (attempt < MAX_RETRIES) {
                            delayFn(exponentialBackoffMs(attempt))
                            continue
                        }
                        return Result.failure(lastError)
                    }

                    !response.status.isSuccess() -> {
                        return Result.failure(
                            IOException("AniList request failed (HTTP ${response.status.value})"),
                        )
                    }

                    else -> {
                        val body = response.bodyAsText()
                        val parsed = json.decodeFromString<AniListGraphQlResponse>(body)
                        val fetchedAt = clockMs()
                        val mediaList = parsed.data?.page?.media.orEmpty()
                        if (!parsed.errors.isNullOrEmpty()) {
                            val message = parsed.errors.firstNotNullOfOrNull { it.message }
                                ?: "Unknown GraphQL error"
                            return Result.failure(IOException("AniList GraphQL error: $message"))
                        }
                        val mapped = mediaList.mapNotNull { dto ->
                            dto.toDomain(mediaType = mediaType, fetchedAtMs = fetchedAt)
                        }
                        return Result.success(mapped)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                lastError = e
                if (attempt < MAX_RETRIES) {
                    delayFn(exponentialBackoffMs(attempt))
                    continue
                }
                return Result.failure(e)
            } catch (e: Exception) {
                return Result.failure(e)
            }
        }

        return Result.failure(lastError ?: IOException("AniList request exhausted retries"))
    }

    private fun AniListMediaDto.toDomain(mediaType: MediaType, fetchedAtMs: Long): AiringEnrichment? {
        val malIdValue = idMal ?: return null
        return AiringEnrichment(
            malId = malIdValue,
            mediaType = mediaType,
            anilistId = id,
            bannerUrl = bannerImage?.takeIf { it.isNotBlank() },
            hdCoverUrl = coverImage?.extraLarge?.takeIf { it.isNotBlank() },
            coverAccentHex = parseHexColor(coverImage?.color),
            nextEpisodeNumber = nextAiringEpisode?.episode,
            nextAiringAtEpochSec = nextAiringEpisode?.airingAt,
            fetchedAtEpochMs = fetchedAtMs,
        )
    }

    companion object {
        const val GRAPHQL_ENDPOINT = "https://graphql.anilist.co"
        const val MAX_BATCH_SIZE = 50
        const val MAX_RETRIES = 3
        const val INITIAL_BACKOFF_MS = 1_000L
        const val MAX_BACKOFF_MS = 60_000L

        const val BANNER_TTL_MS = 7L * 24 * 60 * 60 * 1000
        const val AIRING_TTL_MS = 6L * 60 * 60 * 1000

        private const val HEADER_RATE_LIMIT_LIMIT = "X-RateLimit-Limit"
        private const val HEADER_RATE_LIMIT_REMAINING = "X-RateLimit-Remaining"
        private const val HEADER_RATE_LIMIT_RESET = "X-RateLimit-Reset"

        private val HEX_COLOR_REGEX = Regex("^#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})$")

        private val BATCH_ENRICHMENT_QUERY = """
            query (${'$'}idMalIn: [Int], ${'$'}type: MediaType, ${'$'}page: Int, ${'$'}perPage: Int) {
              Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                media(idMal_in: ${'$'}idMalIn, type: ${'$'}type) {
                  id
                  idMal
                  bannerImage
                  coverImage {
                    extraLarge
                    color
                  }
                  nextAiringEpisode {
                    episode
                    airingAt
                  }
                }
              }
            }
        """.trimIndent()

        fun parseHexColor(hex: String?): Int? {
            val trimmed = hex?.trim().orEmpty()
            if (trimmed.isEmpty() || !HEX_COLOR_REGEX.matches(trimmed)) return null
            val digits = trimmed.substring(1)
            val parsed = digits.toLongOrNull(radix = 16) ?: return null
            return if (digits.length == 6) {
                (0xFF000000L or parsed).toInt()
            } else {
                parsed.toInt()
            }
        }

        internal fun parseRetryAfterMs(headerValue: String?, attempt: Int, nowMs: Long = System.currentTimeMillis()): Long {
            val parsed = RetryAfterParser.parseMs(
                headerValue = headerValue,
                nowMs = nowMs,
                maxMs = MAX_BACKOFF_MS,
                minimumMs = 1L,
            )
            return parsed ?: exponentialBackoffMs(attempt)
        }

        internal fun exponentialBackoffMs(attempt: Int): Long {
            val shift = attempt.coerceIn(0, 6)
            return (INITIAL_BACKOFF_MS * (1L shl shift)).coerceAtMost(MAX_BACKOFF_MS)
        }
    }
}
