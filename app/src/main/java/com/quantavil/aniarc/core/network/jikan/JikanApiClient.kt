package com.quantavil.aniarc.core.network.jikan

import com.quantavil.aniarc.core.common.clockMsToTimeSource
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.di.BaseHttpClient
import com.quantavil.aniarc.core.domain.model.GenreCategory
import com.quantavil.aniarc.core.domain.model.GenreMediaPage
import com.quantavil.aniarc.core.domain.model.MalEntityDetail
import com.quantavil.aniarc.core.domain.model.MalEntityKind
import com.quantavil.aniarc.core.domain.model.MediaCharacter
import com.quantavil.aniarc.core.domain.model.MediaGenre
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaReview
import com.quantavil.aniarc.core.domain.model.MediaScoreStats
import com.quantavil.aniarc.core.domain.model.MediaThemeSongs
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.core.network.RetryAfterParser
import com.quantavil.aniarc.core.network.TokenBucketRateLimiter
import io.github.reactivecircus.cache4k.Cache
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext
import kotlin.time.Duration.Companion.milliseconds

/**
 * Lightweight client for Jikan v4-compatible supplemental detail endpoints (reviews, characters,
 * score statistics, videos, themes, external links).
 *
 * Uses Tenrai (`https://api.tenrai.org/v1`) as the primary endpoint with automatic failover to
 * Jikan (`https://api.jikan.moe/v4`) on timeout, network error, 5xx, 404, or 429 after retry.
 * Applies separate token-bucket rate limiters per host so a Tenrai 429 penalty never delays Jikan
 * failover, retries once on HTTP 429 per host, and caches responses in memory for 15 minutes per
 * `(endpoint, type, malId)` key so tab switches are instantaneous.
 */
@Singleton
class JikanApiClient internal constructor(
    private val httpClient: HttpClient,
    private val rateLimiter: TokenBucketRateLimiter,
    private val baseUrl: String,
    private val fallbackBaseUrl: String? = FALLBACK_BASE_URL,
    private val clockMs: () -> Long,
    private val delayFn: suspend (Long) -> Unit,
    private val fallbackRateLimiter: TokenBucketRateLimiter = TokenBucketRateLimiter(
        capacity = DEFAULT_RATE_CAPACITY,
        refillWindowMs = DEFAULT_RATE_WINDOW_MS,
        clockMs = clockMs,
        delayFn = delayFn,
        monotonicClockMs = { System.nanoTime() / 1_000_000L },
    ),
) {
    @Inject
    constructor(
        @BaseHttpClient httpClient: HttpClient,
    ) : this(
        httpClient = httpClient,
        rateLimiter = TokenBucketRateLimiter(
            capacity = DEFAULT_RATE_CAPACITY,
            refillWindowMs = DEFAULT_RATE_WINDOW_MS,
            clockMs = { System.currentTimeMillis() },
            delayFn = { ms -> delay(ms) },
            monotonicClockMs = { System.nanoTime() / 1_000_000L },
        ),
        baseUrl = DEFAULT_BASE_URL,
        fallbackBaseUrl = FALLBACK_BASE_URL,
        clockMs = { System.currentTimeMillis() },
        delayFn = { ms -> delay(ms) },
        fallbackRateLimiter = TokenBucketRateLimiter(
            capacity = DEFAULT_RATE_CAPACITY,
            refillWindowMs = DEFAULT_RATE_WINDOW_MS,
            clockMs = { System.currentTimeMillis() },
            delayFn = { ms -> delay(ms) },
            monotonicClockMs = { System.nanoTime() / 1_000_000L },
        ),
    )

    constructor(
        httpClient: HttpClient,
        rateLimiter: TokenBucketRateLimiter,
        baseUrl: String = DEFAULT_BASE_URL,
        fallbackBaseUrl: String? = FALLBACK_BASE_URL,
    ) : this(
        httpClient = httpClient,
        rateLimiter = rateLimiter,
        baseUrl = baseUrl,
        fallbackBaseUrl = fallbackBaseUrl,
        clockMs = { System.currentTimeMillis() },
        delayFn = { ms -> delay(ms) },
        fallbackRateLimiter = TokenBucketRateLimiter(
            capacity = DEFAULT_RATE_CAPACITY,
            refillWindowMs = DEFAULT_RATE_WINDOW_MS,
            clockMs = { System.currentTimeMillis() },
            delayFn = { ms -> delay(ms) },
            monotonicClockMs = { System.nanoTime() / 1_000_000L },
        ),
    )

    private data class CacheKey(val endpoint: String, val mediaType: MediaType, val malId: Int)

    private sealed interface JikanCacheValue {
        data class Reviews(val items: List<MediaReview>) : JikanCacheValue
        data class Characters(val items: List<MediaCharacter>) : JikanCacheValue
        data class ScoreStats(val stats: MediaScoreStats) : JikanCacheValue
        data class Videos(val items: List<MediaVideo>) : JikanCacheValue
        data class Themes(val themes: MediaThemeSongs) : JikanCacheValue
        data class TopOna(val items: List<MediaItem>) : JikanCacheValue
        data class GenreList(val items: List<MediaGenre>) : JikanCacheValue
        data class GenreMedia(val page: GenreMediaPage) : JikanCacheValue
        data class EntityDetail(val detail: MalEntityDetail) : JikanCacheValue
    }

    private val cache = Cache.Builder<CacheKey, JikanCacheValue>()
        .timeSource(clockMsToTimeSource(clockMs))
        .expireAfterWrite(CACHE_TTL_MS.milliseconds)
        .maximumCacheSize(MAX_CACHE_ENTRIES)
        .build()

    private val inFlightLock = Mutex()
    private val inFlight = mutableMapOf<CacheKey, CompletableDeferred<Result<JikanCacheValue>>>()

    suspend fun fetchReviews(malId: Int, type: MediaType, forceRefresh: Boolean = false): Result<List<MediaReview>> = cachedCall(
        key = CacheKey("reviews", type, malId),
        forceRefresh = forceRefresh,
        extract = { (it as? JikanCacheValue.Reviews)?.items },
        wrap = JikanCacheValue::Reviews,
    ) {
        val dto = getWithRetry<JikanReviewsResponseDto>(
            path = "${typeSegment(type)}/$malId/reviews",
            queryParams = mapOf("spoiler" to "true", "preliminary" to "true"),
        )
        mapReviewsResponse(dto)
    }

    suspend fun fetchCharacters(malId: Int, type: MediaType, forceRefresh: Boolean = false): Result<List<MediaCharacter>> = cachedCall(
        key = CacheKey("characters", type, malId),
        forceRefresh = forceRefresh,
        extract = { (it as? JikanCacheValue.Characters)?.items },
        wrap = JikanCacheValue::Characters,
    ) {
        val dto = getWithRetry<JikanCharactersResponseDto>(
            path = "${typeSegment(type)}/$malId/characters",
        )
        mapCharactersResponse(dto, MAX_CHARACTERS)
    }

    suspend fun fetchScoreStats(malId: Int, type: MediaType, forceRefresh: Boolean = false): Result<MediaScoreStats> = cachedCall(
        key = CacheKey("statistics", type, malId),
        forceRefresh = forceRefresh,
        extract = { (it as? JikanCacheValue.ScoreStats)?.stats },
        wrap = JikanCacheValue::ScoreStats,
    ) {
        val dto = getWithRetry<JikanStatisticsResponseDto>(
            path = "${typeSegment(type)}/$malId/statistics",
        )
        mapScoreStatsResponse(dto)
    }

    suspend fun fetchVideos(malId: Int, forceRefresh: Boolean = false): Result<List<MediaVideo>> = cachedCall(
        key = CacheKey("videos", MediaType.ANIME, malId),
        forceRefresh = forceRefresh,
        extract = { (it as? JikanCacheValue.Videos)?.items },
        wrap = JikanCacheValue::Videos,
    ) {
        val dto = getWithRetry<JikanVideosResponseDto>(
            path = "anime/$malId/videos",
        )
        mapVideosResponse(dto)
    }

    suspend fun fetchThemes(malId: Int, forceRefresh: Boolean = false): Result<MediaThemeSongs> = cachedCall(
        key = CacheKey("themes", MediaType.ANIME, malId),
        forceRefresh = forceRefresh,
        extract = { (it as? JikanCacheValue.Themes)?.themes },
        wrap = JikanCacheValue::Themes,
    ) {
        val dto = getWithRetry<JikanThemesResponseDto>(
            path = "anime/$malId/themes",
        )
        MediaThemeSongs(
            openings = dto.data?.openings?.map(String::trim)?.filter(String::isNotEmpty).orEmpty(),
            endings = dto.data?.endings?.map(String::trim)?.filter(String::isNotEmpty).orEmpty(),
        )
    }

    suspend fun fetchTopOna(limit: Int = 25, allowNsfw: Boolean = true, forceRefresh: Boolean = false): Result<List<MediaItem>> {
        val safeLimit = limit.coerceIn(1, 25)
        val nsfwKey = if (allowNsfw) "nsfw" else "sfw"
        return cachedCall(
            key = CacheKey("top_ona_$nsfwKey", MediaType.ANIME, safeLimit),
            forceRefresh = forceRefresh,
            extract = { (it as? JikanCacheValue.TopOna)?.items },
            wrap = JikanCacheValue::TopOna,
            shouldCache = { it.isNotEmpty() },
        ) {
            val dto = getWithRetry<JikanTopAnimeResponseDto>(
                path = "top/anime",
                queryParams = mapOf(
                    "type" to "ona",
                    "limit" to safeLimit.toString(),
                    "sfw" to (!allowNsfw).toString(),
                ),
            )
            dto.data.mapNotNull(::mapTopAnimeToMediaItem)
        }
    }

    suspend fun fetchGenres(
        type: MediaType,
        category: GenreCategory = GenreCategory.GENRES,
        forceRefresh: Boolean = false,
    ): Result<List<MediaGenre>> {
        if (category == GenreCategory.TAGS) return Result.success(emptyList())
        return cachedCall(
            key = CacheKey("genres_${category.apiFilter}", type, 0),
            forceRefresh = forceRefresh,
            extract = { (it as? JikanCacheValue.GenreList)?.items },
            wrap = JikanCacheValue::GenreList,
            shouldCache = { it.isNotEmpty() },
        ) {
            val dto = getWithRetry<JikanGenresResponseDto>(
                path = "genres/${typeSegment(type)}",
                queryParams = mapOf("filter" to category.apiFilter),
            )
            dto.data
                .mapNotNull { genre ->
                    val name = genre.name?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                    if (genre.malId <= 0) return@mapNotNull null
                    MediaGenre(
                        id = genre.malId,
                        name = name,
                        count = (genre.count ?: 0).coerceAtLeast(0),
                        category = category,
                    )
                }
                .sortedBy { it.name.lowercase(Locale.ROOT) }
        }
    }

    suspend fun fetchMediaByGenre(
        type: MediaType,
        genreId: Int,
        page: Int = 1,
        orderBy: String = "members",
        allowNsfw: Boolean = true,
        forceRefresh: Boolean = false,
    ): Result<GenreMediaPage> {
        val safePage = page.coerceAtLeast(1)
        if (genreId <= 0) {
            return Result.success(
                GenreMediaPage(items = emptyList(), hasNextPage = false, currentPage = safePage),
            )
        }
        val safeOrderBy = when (orderBy) {
            "score" -> "score"
            "start_date" -> "start_date"
            else -> "members"
        }
        val nsfwKey = if (allowNsfw) "nsfw" else "sfw"
        val cacheEndpoint = "genre_media_${safeOrderBy}_${safePage}_$nsfwKey"
        return cachedCall(
            key = CacheKey(cacheEndpoint, type, genreId),
            forceRefresh = forceRefresh,
            extract = { (it as? JikanCacheValue.GenreMedia)?.page },
            wrap = JikanCacheValue::GenreMedia,
        ) {
            val queryParams = mapOf(
                "genres" to genreId.toString(),
                "order_by" to safeOrderBy,
                "sort" to "desc",
                "limit" to GENRE_PAGE_LIMIT.toString(),
                "page" to safePage.toString(),
                "sfw" to (!allowNsfw).toString(),
            )
            when (type) {
                MediaType.ANIME -> {
                    val dto = getWithRetry<JikanTopAnimeResponseDto>(
                        path = "anime",
                        queryParams = queryParams,
                    )
                    GenreMediaPage(
                        items = dto.data.mapNotNull(::mapTopAnimeToMediaItem),
                        hasNextPage = dto.pagination?.hasNextPage == true,
                        currentPage = dto.pagination?.currentPage?.takeIf { it > 0 } ?: safePage,
                    )
                }

                MediaType.MANGA -> {
                    val dto = getWithRetry<JikanMangaListResponseDto>(
                        path = "manga",
                        queryParams = queryParams,
                    )
                    GenreMediaPage(
                        items = dto.data.mapNotNull(::mapMangaToMediaItem),
                        hasNextPage = dto.pagination?.hasNextPage == true,
                        currentPage = dto.pagination?.currentPage?.takeIf { it > 0 } ?: safePage,
                    )
                }
            }
        }
    }

    suspend fun fetchEntityDetail(
        kind: MalEntityKind,
        malId: Int,
        fallbackName: String = "",
        forceRefresh: Boolean = false,
    ): Result<MalEntityDetail> {
        val cacheMediaType = if (kind == MalEntityKind.MAGAZINE) MediaType.MANGA else MediaType.ANIME
        return cachedCall(
            key = CacheKey("entity_${kind.name.lowercase(Locale.ROOT)}", cacheMediaType, malId),
            forceRefresh = forceRefresh,
            extract = { (it as? JikanCacheValue.EntityDetail)?.detail },
            wrap = JikanCacheValue::EntityDetail,
        ) {
            when (kind) {
                MalEntityKind.PERSON -> fetchPersonDetail(malId, fallbackName)
                MalEntityKind.CHARACTER -> fetchCharacterDetail(malId, fallbackName)
                MalEntityKind.PRODUCER -> fetchProducerDetail(malId, fallbackName)
                MalEntityKind.MAGAZINE -> fetchMagazineDetail(malId, fallbackName)
            }
        }
    }

    private suspend fun fetchPersonDetail(malId: Int, fallbackName: String): MalEntityDetail {
        val dto = getWithRetry<JikanPersonFullResponseDto>(path = "people/$malId/full").data
            ?: throw JikanApiException(HttpStatusCode.NotFound.value, "Person $malId not found")
        return mapPersonEntityDetail(dto, malId, fallbackName)
    }

    private suspend fun fetchCharacterDetail(malId: Int, fallbackName: String): MalEntityDetail {
        val dto = getWithRetry<JikanCharacterFullResponseDto>(path = "characters/$malId/full").data
            ?: throw JikanApiException(HttpStatusCode.NotFound.value, "Character $malId not found")
        return mapCharacterEntityDetail(dto, malId, fallbackName)
    }

    private suspend fun fetchProducerDetail(malId: Int, fallbackName: String): MalEntityDetail = coroutineScope {
        val infoDeferred = async {
            runCatchingNonCancel {
                getWithRetry<JikanProducerFullResponseDto>(path = "producers/$malId/full").data
            }
        }
        val animeDeferred = async {
            runCatchingNonCancel {
                getWithRetry<JikanTopAnimeResponseDto>(
                    path = "anime",
                    queryParams = mapOf(
                        "producers" to malId.toString(),
                        "order_by" to "score",
                        "sort" to "desc",
                        "limit" to MAX_ENTITY_CATALOG.toString(),
                    ),
                ).data
            }
        }
        val infoResult = infoDeferred.await()
        val animeResult = animeDeferred.await()
        val info = infoResult.getOrNull()
        val animeList = animeResult.getOrNull().orEmpty()
        if (info == null && animeList.isEmpty()) {
            throw infoResult.exceptionOrNull()
                ?: animeResult.exceptionOrNull()
                ?: JikanApiException(HttpStatusCode.NotFound.value, "Producer $malId not found")
        }
        mapProducerEntityDetail(info, animeList, malId, fallbackName)
    }

    private suspend fun fetchMagazineDetail(malId: Int, fallbackName: String): MalEntityDetail {
        val mangaList = getWithRetry<JikanMangaListResponseDto>(
            path = "manga",
            queryParams = mapOf(
                "magazines" to malId.toString(),
                "order_by" to "score",
                "sort" to "desc",
                "limit" to MAX_ENTITY_CATALOG.toString(),
            ),
        ).data
        return mapMagazineEntityDetail(mangaList, malId, fallbackName)
    }

    private suspend fun <T> cachedCall(
        key: CacheKey,
        forceRefresh: Boolean = false,
        extract: (JikanCacheValue) -> T?,
        wrap: (T) -> JikanCacheValue,
        shouldCache: (T) -> Boolean = { true },
        block: suspend () -> T,
    ): Result<T> {
        if (!forceRefresh) {
            cache.get(key)?.let(extract)?.let { cached ->
                return Result.success(cached)
            }
        }

        while (true) {
            var owner = false
            val gate = inFlightLock.withLock {
                inFlight[key]?.takeIf { !it.isCompleted } ?: CompletableDeferred<Result<JikanCacheValue>>().also {
                    inFlight[key] = it
                    owner = true
                }
            }
            if (!owner) {
                val shared = gate.await()
                val failure = shared.exceptionOrNull()
                if (failure is CancellationException) {
                    // The originating caller was cancelled; retry with a new owner.
                    continue
                }
                return shared.map { value ->
                    extract(value) ?: error("Cached value type mismatch for $key")
                }
            }
            try {
                val result = runCatchingNonCancel {
                    val value = block()
                    if (shouldCache(value)) {
                        cache.put(key, wrap(value))
                    }
                    value
                }
                gate.complete(result.map(wrap))
                return result
            } catch (ce: CancellationException) {
                gate.complete(Result.failure(ce))
                throw ce
            } finally {
                inFlightLock.withLock {
                    if (inFlight[key] === gate) {
                        inFlight.remove(key)
                    }
                }
            }
        }
    }

    private suspend inline fun <reified T> getWithRetry(path: String, queryParams: Map<String, String> = emptyMap()): T {
        val normalizedPrimary = baseUrl.trimEnd('/')
        val candidates = buildList {
            add(normalizedPrimary to rateLimiter)
            fallbackBaseUrl
                ?.trimEnd('/')
                ?.takeIf { it.isNotEmpty() && !it.equals(normalizedPrimary, ignoreCase = true) }
                ?.let { add(it to fallbackRateLimiter) }
        }

        var lastError: Throwable? = null
        for ((candidateBase, limiter) in candidates) {
            try {
                return fetchFromBase(candidateBase, limiter, path, queryParams)
            } catch (timeout: TimeoutCancellationException) {
                if (!coroutineContext.isActive) throw timeout
                lastError = timeout
            } catch (e: JikanApiException) {
                if (e.statusCode == HttpStatusCode.BadRequest.value ||
                    e.statusCode == HttpStatusCode.UnprocessableEntity.value
                ) {
                    throw e
                }
                lastError = e
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                lastError = e
            }
        }

        throw lastError ?: JikanApiException(
            statusCode = 0,
            message = "Jikan request failed with no available endpoint for $path",
        )
    }

    private suspend inline fun <reified T> fetchFromBase(
        targetBaseUrl: String,
        limiter: TokenBucketRateLimiter,
        path: String,
        queryParams: Map<String, String>,
    ): T {
        val url = "${targetBaseUrl.trimEnd('/')}/${path.trimStart('/')}"
        limiter.acquire()
        var response = executeGet(url, queryParams)

        if (response.status == HttpStatusCode.TooManyRequests) {
            val retryAfterMs = parseRetryAfterMs(response) ?: DEFAULT_RETRY_AFTER_MS
            limiter.recordRetryAfter(retryAfterMs)
            delayFn(retryAfterMs)
            limiter.acquire()
            response = executeGet(url, queryParams)
        }

        if (!response.status.isSuccess()) {
            throw JikanApiException(
                statusCode = response.status.value,
                message = "Jikan request failed (${response.status.value}) for $path",
            )
        }

        return withContext(Dispatchers.IO) {
            withTimeout(REQUEST_TIMEOUT_MS) {
                response.body()
            }
        }
    }

    private suspend fun executeGet(url: String, queryParams: Map<String, String>): HttpResponse = withContext(Dispatchers.IO) {
        withTimeout(REQUEST_TIMEOUT_MS) {
            httpClient.get(url) {
                queryParams.forEach { (key, value) ->
                    parameter(key, value)
                }
            }
        }
    }

    private fun parseRetryAfterMs(response: HttpResponse): Long? = RetryAfterParser.parseMs(
        headerValue = response.headers[HttpHeaders.RetryAfter],
        nowMs = clockMs(),
        maxMs = MAX_RETRY_AFTER_MS,
    )

    private fun typeSegment(type: MediaType): String = when (type) {
        MediaType.ANIME -> "anime"
        MediaType.MANGA -> "manga"
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.tenrai.org/v1"
        const val FALLBACK_BASE_URL = "https://api.jikan.moe/v4"
        const val REQUEST_TIMEOUT_MS = 10_000L
        const val DEFAULT_RATE_CAPACITY = 2
        const val DEFAULT_RATE_WINDOW_MS = 1_100L
        const val CACHE_TTL_MS = 15L * 60L * 1_000L
        private const val MAX_CACHE_ENTRIES = 200L
        const val DEFAULT_RETRY_AFTER_MS = 1_200L
        const val MAX_RETRY_AFTER_MS = 5_000L
        const val MAX_CHARACTERS = 40
        private const val MAX_ENTITY_CATALOG = 20
        private const val GENRE_PAGE_LIMIT = 25

        private val YOUTUBE_ID_REGEX = Regex("^[A-Za-z0-9_-]{6,20}$")
        private val YOUTUBE_URL_PATTERNS = listOf(
            Regex("""(?:youtu\.be/|youtube(?:-nocookie)?\.com/(?:embed|shorts|live|v)/)([A-Za-z0-9_-]{6,20})""", RegexOption.IGNORE_CASE),
            Regex("""[?&]v=([A-Za-z0-9_-]{6,20})""", RegexOption.IGNORE_CASE),
        )

        fun extractYoutubeId(youtubeId: String?, url: String?, embedUrl: String?): String? {
            val direct = youtubeId?.trim()?.takeIf { YOUTUBE_ID_REGEX.matches(it) }
            if (direct != null) return direct

            for (candidate in listOfNotNull(url, embedUrl)) {
                val trimmed = candidate.trim()
                if (trimmed.isEmpty()) continue
                for (pattern in YOUTUBE_URL_PATTERNS) {
                    val match = pattern.find(trimmed)?.groupValues?.getOrNull(1)
                    if (match != null && YOUTUBE_ID_REGEX.matches(match)) {
                        return match
                    }
                }
            }
            return null
        }
    }
}

class JikanApiException(val statusCode: Int, override val message: String) : Exception(message)
