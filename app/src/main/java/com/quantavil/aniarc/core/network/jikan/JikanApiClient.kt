package com.quantavil.aniarc.core.network.jikan

import com.quantavil.aniarc.core.common.clockMsToTimeSource
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.di.BaseHttpClient
import com.quantavil.aniarc.core.domain.model.ExternalMediaLink
import com.quantavil.aniarc.core.domain.model.MalEntityDetail
import com.quantavil.aniarc.core.domain.model.MalEntityKind
import com.quantavil.aniarc.core.domain.model.MediaCharacter
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaReview
import com.quantavil.aniarc.core.domain.model.MediaScoreStats
import com.quantavil.aniarc.core.domain.model.MediaThemeSongs
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.core.domain.model.ReviewReactions
import com.quantavil.aniarc.core.domain.model.ScoreDistributionBucket
import com.quantavil.aniarc.core.domain.model.VoiceActorCredit
import com.quantavil.aniarc.core.network.anilist.TokenBucketRateLimiter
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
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
        ),
    )

    private data class CacheKey(
        val endpoint: String,
        val mediaType: MediaType,
        val malId: Int,
    )

    private sealed interface JikanCacheValue {
        data class Reviews(val items: List<MediaReview>) : JikanCacheValue
        data class Characters(val items: List<MediaCharacter>) : JikanCacheValue
        data class ScoreStats(val stats: MediaScoreStats) : JikanCacheValue
        data class Videos(val items: List<MediaVideo>) : JikanCacheValue
        data class Themes(val themes: MediaThemeSongs) : JikanCacheValue
        data class ExternalLinks(val items: List<ExternalMediaLink>) : JikanCacheValue
        data class TopOna(val items: List<MediaItem>) : JikanCacheValue
        data class EntityDetail(val detail: MalEntityDetail) : JikanCacheValue
    }

    private val cache = Cache.Builder<CacheKey, JikanCacheValue>()
        .timeSource(clockMsToTimeSource(clockMs))
        .expireAfterWrite(CACHE_TTL_MS.milliseconds)
        .maximumCacheSize(MAX_CACHE_ENTRIES)
        .build()

    suspend fun fetchReviews(
        malId: Int,
        type: MediaType,
        forceRefresh: Boolean = false,
    ): Result<List<MediaReview>> = cachedCall(
        key = CacheKey("reviews", type, malId),
        forceRefresh = forceRefresh,
        extract = { (it as? JikanCacheValue.Reviews)?.items },
        wrap = JikanCacheValue::Reviews,
    ) {
        val dto = getWithRetry<JikanReviewsResponseDto>(
            path = "${typeSegment(type)}/$malId/reviews",
            queryParams = mapOf("spoiler" to "true"),
        )
        dto.data.map { review ->
            MediaReview(
                malId = review.malId,
                username = review.user?.username?.takeIf { it.isNotBlank() } ?: "Anonymous",
                avatarUrl = review.user?.images?.bestUrl(),
                date = review.date?.takeIf { it.isNotBlank() },
                reviewText = review.review.orEmpty().trim(),
                score = (review.score ?: 0).coerceIn(0, 10),
                tags = review.tags.filter { it.isNotBlank() },
                isSpoiler = review.isSpoiler,
                isPreliminary = review.isPreliminary,
                helpfulCount = (review.reactions?.overall ?: 0).coerceAtLeast(0),
                episodesWatched = review.episodesWatched?.takeIf { it >= 0 },
                url = review.url?.takeIf { it.isNotBlank() },
                reactions = review.reactions?.let { r ->
                    ReviewReactions(
                        nice = (r.nice ?: 0).coerceAtLeast(0),
                        loveIt = (r.loveIt ?: 0).coerceAtLeast(0),
                        funny = (r.funny ?: 0).coerceAtLeast(0),
                        confusing = (r.confusing ?: 0).coerceAtLeast(0),
                        informative = (r.informative ?: 0).coerceAtLeast(0),
                        wellWritten = (r.wellWritten ?: 0).coerceAtLeast(0),
                        creative = (r.creative ?: 0).coerceAtLeast(0),
                    )
                } ?: ReviewReactions(),
            )
        }
    }

    suspend fun fetchCharacters(
        malId: Int,
        type: MediaType,
        forceRefresh: Boolean = false,
    ): Result<List<MediaCharacter>> = cachedCall(
        key = CacheKey("characters", type, malId),
        forceRefresh = forceRefresh,
        extract = { (it as? JikanCacheValue.Characters)?.items },
        wrap = JikanCacheValue::Characters,
    ) {
        val dto = getWithRetry<JikanCharactersResponseDto>(
            path = "${typeSegment(type)}/$malId/characters",
        )
        dto.data
            .mapNotNull { edge ->
                val character = edge.character ?: return@mapNotNull null
                val name = character.name?.trim()?.takeIf { it.isNotEmpty() }
                    ?: return@mapNotNull null
                val voiceActors = edge.voiceActors
                    .filter { va ->
                        val lang = va.language?.trim()?.lowercase(Locale.ROOT)
                        lang == "japanese" || lang == "english"
                    }
                    .mapNotNull { va ->
                        val person = va.person ?: return@mapNotNull null
                        val personName = person.name?.trim()?.takeIf { it.isNotEmpty() }
                            ?: return@mapNotNull null
                        VoiceActorCredit(
                            malId = person.malId,
                            name = personName,
                            imageUrl = person.images?.bestUrl(),
                            language = va.language?.trim().orEmpty(),
                        )
                    }
                MediaCharacter(
                    malId = character.malId,
                    name = name,
                    imageUrl = character.images?.bestUrl(),
                    role = edge.role?.trim().orEmpty(),
                    favorites = (edge.favorites ?: 0).coerceAtLeast(0),
                    voiceActors = voiceActors,
                )
            }
            .sortedWith(
                compareByDescending<MediaCharacter> {
                    it.role.equals("Main", ignoreCase = true)
                }.thenByDescending { it.favorites },
            )
            .take(MAX_CHARACTERS)
    }

    suspend fun fetchScoreStats(
        malId: Int,
        type: MediaType,
        forceRefresh: Boolean = false,
    ): Result<MediaScoreStats> = cachedCall(
        key = CacheKey("statistics", type, malId),
        forceRefresh = forceRefresh,
        extract = { (it as? JikanCacheValue.ScoreStats)?.stats },
        wrap = JikanCacheValue::ScoreStats,
    ) {
        val dto = getWithRetry<JikanStatisticsResponseDto>(
            path = "${typeSegment(type)}/$malId/statistics",
        )
        val stats = dto.data
        if (stats == null) {
            MediaScoreStats()
        } else {
            val watching = (stats.watching ?: stats.reading ?: 0).coerceAtLeast(0)
            val completed = (stats.completed ?: 0).coerceAtLeast(0)
            val onHold = (stats.onHold ?: 0).coerceAtLeast(0)
            val dropped = (stats.dropped ?: 0).coerceAtLeast(0)
            val planToWatch = (stats.planToWatch ?: stats.planToRead ?: 0).coerceAtLeast(0)
            val total = (stats.total ?: (watching + completed + onHold + dropped + planToWatch))
                .coerceAtLeast(0)
            val scores = stats.scores
                .mapNotNull { bucket ->
                    val score = bucket.score?.takeIf { it in 1..10 } ?: return@mapNotNull null
                    ScoreDistributionBucket(
                        score = score,
                        votes = (bucket.votes ?: 0).coerceAtLeast(0),
                        percentage = (bucket.percentage ?: 0f).coerceIn(0f, 100f),
                    )
                }
                .sortedBy { it.score }

            MediaScoreStats(
                watching = watching,
                completed = completed,
                onHold = onHold,
                dropped = dropped,
                planToWatch = planToWatch,
                total = total,
                scores = scores,
            )
        }
    }

    suspend fun fetchVideos(
        malId: Int,
        forceRefresh: Boolean = false,
    ): Result<List<MediaVideo>> = cachedCall(
        key = CacheKey("videos", MediaType.ANIME, malId),
        forceRefresh = forceRefresh,
        extract = { (it as? JikanCacheValue.Videos)?.items },
        wrap = JikanCacheValue::Videos,
    ) {
        val dto = getWithRetry<JikanVideosResponseDto>(
            path = "anime/$malId/videos",
        )
        val data = dto.data ?: return@cachedCall emptyList()
        val promos = data.promo.mapNotNull { promo ->
            val title = promo.title?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val thumbnail = promo.trailer?.images?.let { images ->
                images.maximumImageUrl?.takeIf { it.isNotBlank() }
                    ?: images.largeImageUrl?.takeIf { it.isNotBlank() }
                    ?: images.mediumImageUrl?.takeIf { it.isNotBlank() }
                    ?: images.imageUrl?.takeIf { it.isNotBlank() }
                    ?: images.smallImageUrl?.takeIf { it.isNotBlank() }
            }
            val watchUrl = promo.trailer?.url?.takeIf { it.isNotBlank() }
                ?: promo.trailer?.embedUrl?.takeIf { it.isNotBlank() }
            val youtubeId = extractYoutubeId(
                youtubeId = promo.trailer?.youtubeId,
                url = promo.trailer?.url,
                embedUrl = promo.trailer?.embedUrl,
            )
            MediaVideo(
                title = title,
                thumbnailUrl = thumbnail,
                watchUrl = watchUrl,
                kind = "Trailer",
                youtubeId = youtubeId,
                durationIso = promo.trailer?.duration?.takeIf { it.isNotBlank() },
                views = promo.trailer?.views?.takeIf { it >= 0L },
            )
        }
        val musicVideos = data.musicVideos.mapNotNull { mv ->
            val title = mv.title?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val thumbnail = mv.video?.images?.let { images ->
                images.maximumImageUrl?.takeIf { it.isNotBlank() }
                    ?: images.largeImageUrl?.takeIf { it.isNotBlank() }
                    ?: images.mediumImageUrl?.takeIf { it.isNotBlank() }
                    ?: images.imageUrl?.takeIf { it.isNotBlank() }
                    ?: images.smallImageUrl?.takeIf { it.isNotBlank() }
            }
            val watchUrl = mv.video?.url?.takeIf { it.isNotBlank() }
                ?: mv.video?.embedUrl?.takeIf { it.isNotBlank() }
            val youtubeId = extractYoutubeId(
                youtubeId = mv.video?.youtubeId,
                url = mv.video?.url,
                embedUrl = mv.video?.embedUrl,
            )
            MediaVideo(
                title = title,
                thumbnailUrl = thumbnail,
                watchUrl = watchUrl,
                kind = "Music Video",
                youtubeId = youtubeId,
                durationIso = mv.video?.duration?.takeIf { it.isNotBlank() },
                views = mv.video?.views?.takeIf { it >= 0L },
            )
        }
        val episodes = data.episodes.mapNotNull { ep ->
            val epTitle = listOfNotNull(
                ep.episode?.trim()?.takeIf { it.isNotEmpty() },
                ep.title?.trim()?.takeIf { it.isNotEmpty() },
            ).joinToString(" • ").ifBlank { return@mapNotNull null }
            MediaVideo(
                title = epTitle,
                thumbnailUrl = ep.images?.bestUrl(),
                watchUrl = ep.url?.takeIf { it.isNotBlank() },
                kind = "Episode",
            )
        }
        promos + musicVideos + episodes
    }

    suspend fun fetchThemes(
        malId: Int,
        forceRefresh: Boolean = false,
    ): Result<MediaThemeSongs> = cachedCall(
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

    suspend fun fetchExternalLinks(
        malId: Int,
        type: MediaType,
        forceRefresh: Boolean = false,
    ): Result<List<ExternalMediaLink>> = cachedCall(
        key = CacheKey("external", type, malId),
        forceRefresh = forceRefresh,
        extract = { (it as? JikanCacheValue.ExternalLinks)?.items },
        wrap = JikanCacheValue::ExternalLinks,
    ) {
        val dto = getWithRetry<JikanExternalResponseDto>(
            path = "${typeSegment(type)}/$malId/external",
        )
        dto.data.mapNotNull { link ->
            val name = link.name?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val url = link.url?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            ExternalMediaLink(name = name, url = url)
        }
    }

    suspend fun fetchTopOna(
        limit: Int = 25,
        forceRefresh: Boolean = false,
    ): Result<List<MediaItem>> {
        val safeLimit = limit.coerceIn(1, 25)
        return cachedCall(
            key = CacheKey("top_ona", MediaType.ANIME, safeLimit),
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
                ),
            )
            dto.data.mapNotNull(::mapTopAnimeToMediaItem)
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

    private suspend fun fetchPersonDetail(
        malId: Int,
        fallbackName: String,
    ): MalEntityDetail {
        val dto = getWithRetry<JikanPersonFullResponseDto>(path = "people/$malId/full").data
            ?: throw JikanApiException(HttpStatusCode.NotFound.value, "Person $malId not found")
        return mapPersonEntityDetail(dto, malId, fallbackName)
    }

    private suspend fun fetchCharacterDetail(
        malId: Int,
        fallbackName: String,
    ): MalEntityDetail {
        val dto = getWithRetry<JikanCharacterFullResponseDto>(path = "characters/$malId/full").data
            ?: throw JikanApiException(HttpStatusCode.NotFound.value, "Character $malId not found")
        return mapCharacterEntityDetail(dto, malId, fallbackName)
    }

    private suspend fun fetchProducerDetail(
        malId: Int,
        fallbackName: String,
    ): MalEntityDetail {
        val infoResult = runCatchingNonCancel {
            getWithRetry<JikanProducerFullResponseDto>(path = "producers/$malId/full").data
        }
        val animeResult = runCatchingNonCancel {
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
        val info = infoResult.getOrNull()
        val animeList = animeResult.getOrNull().orEmpty()
        if (info == null && animeList.isEmpty()) {
            throw infoResult.exceptionOrNull()
                ?: animeResult.exceptionOrNull()
                ?: JikanApiException(HttpStatusCode.NotFound.value, "Producer $malId not found")
        }
        return mapProducerEntityDetail(info, animeList, malId, fallbackName)
    }

    private suspend fun fetchMagazineDetail(
        malId: Int,
        fallbackName: String,
    ): MalEntityDetail {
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

    private fun mapTopAnimeToMediaItem(dto: JikanTopAnimeDto): MediaItem? {
        if (dto.malId <= 0) return null
        val title = dto.title?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val airingStatus = when (dto.status?.trim()?.lowercase(Locale.ROOT)) {
            "currently airing" -> "currently_airing"
            "finished airing" -> "finished_airing"
            "not yet aired" -> "not_yet_aired"
            null, "" -> ""
            else -> dto.status.trim().lowercase(Locale.ROOT).replace(' ', '_')
        }
        return MediaItem(
            malId = dto.malId,
            mediaType = MediaType.ANIME,
            titleRomaji = title,
            titleEnglish = dto.titleEnglish?.trim()?.takeIf { it.isNotEmpty() },
            titleNative = dto.titleJapanese?.trim()?.takeIf { it.isNotEmpty() },
            posterUrl = dto.images?.jpg?.largeImageUrl?.takeIf { it.isNotBlank() }
                ?: dto.images?.bestUrl(),
            format = dto.type.orEmpty().trim().lowercase(Locale.ROOT),
            airingStatus = airingStatus,
            totalUnits = dto.episodes?.takeIf { it > 0 },
            meanScore = dto.score?.takeIf { it > 0f },
            rank = dto.rank?.takeIf { it > 0 },
            popularity = dto.popularity?.takeIf { it > 0 },
            memberCount = dto.members?.takeIf { it > 0 },
            releaseYear = dto.year?.takeIf { it > 0 },
            season = dto.season?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() },
            studiosOrAuthors = dto.studios.mapNotNull { it.name?.trim()?.takeIf(String::isNotEmpty) },
            genres = dto.genres.mapNotNull { it.name?.trim()?.takeIf(String::isNotEmpty) }.toSet(),
            synopsis = dto.synopsis?.trim()?.takeIf { it.isNotEmpty() },
        )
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

        return runCatchingNonCancel {
            val result = block()
            if (shouldCache(result)) {
                cache.put(key, wrap(result))
            }
            result
        }
    }

    private suspend inline fun <reified T> getWithRetry(
        path: String,
        queryParams: Map<String, String> = emptyMap(),
    ): T {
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

    private suspend fun executeGet(
        url: String,
        queryParams: Map<String, String>,
    ): HttpResponse = withContext(Dispatchers.IO) {
        withTimeout(REQUEST_TIMEOUT_MS) {
            httpClient.get(url) {
                queryParams.forEach { (key, value) ->
                    parameter(key, value)
                }
            }
        }
    }

    private fun parseRetryAfterMs(response: HttpResponse): Long? {
        val raw = response.headers[HttpHeaders.RetryAfter]?.trim() ?: return null
        val seconds = raw.toLongOrNull() ?: return null
        return (seconds * 1_000L).coerceIn(0L, MAX_RETRY_AFTER_MS)
    }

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

        private val YOUTUBE_ID_REGEX = Regex("^[A-Za-z0-9_-]{6,20}$")
        private val YOUTUBE_URL_PATTERNS = listOf(
            Regex("""(?:youtu\.be/|youtube(?:-nocookie)?\.com/(?:embed|shorts|live|v)/)([A-Za-z0-9_-]{6,20})""", RegexOption.IGNORE_CASE),
            Regex("""[?&]v=([A-Za-z0-9_-]{6,20})""", RegexOption.IGNORE_CASE),
        )

        fun extractYoutubeId(
            youtubeId: String?,
            url: String?,
            embedUrl: String?,
        ): String? {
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

class JikanApiException(
    val statusCode: Int,
    override val message: String,
) : Exception(message)
