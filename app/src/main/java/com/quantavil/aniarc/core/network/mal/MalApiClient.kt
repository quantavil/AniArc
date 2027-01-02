package com.quantavil.aniarc.core.network.mal

import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.di.BaseHttpClient
import com.quantavil.aniarc.core.domain.model.AuthRequiredException
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.network.RetryAfterParser
import com.quantavil.aniarc.core.network.TokenBucketRateLimiter
import com.quantavil.aniarc.core.security.TokenStore
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.isSuccess
import io.ktor.util.AttributeKey
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

private val MalPublicCatalogRequest = AttributeKey<Boolean>("MalPublicCatalogRequest")

internal fun HttpClientConfig<*>.installMalBearerAuth(tokenStore: TokenStore, authManager: MalAuthManager) {
    install(Auth) {
        bearer {
            cacheTokens = false
            loadTokens {
                val tokens = tokenStore.readTokens() ?: return@loadTokens null
                val expiresSoon = tokens.expiresAtEpochMs > 0L &&
                    tokens.expiresAtEpochMs <= System.currentTimeMillis() + MalApiClient.TOKEN_REFRESH_SKEW_MS
                if (!expiresSoon) {
                    return@loadTokens BearerTokens(
                        accessToken = tokens.accessToken,
                        refreshToken = tokens.refreshToken,
                    )
                }
                val refreshResult = authManager.refreshToken(tokens.refreshToken)
                val refreshed = refreshResult.getOrNull()
                when {
                    refreshed != null -> BearerTokens(
                        accessToken = refreshed.accessToken,
                        refreshToken = refreshed.refreshToken,
                    )

                    refreshResult.exceptionOrNull() is AuthRequiredException -> null

                    else -> BearerTokens(
                        accessToken = tokens.accessToken,
                        refreshToken = tokens.refreshToken,
                    )
                }
            }
            refreshTokens {
                val staleRefresh = oldTokens?.refreshToken
                val refreshed = authManager.refreshToken(staleRefresh).getOrElse { err ->
                    if (err is AuthRequiredException) return@refreshTokens null
                    throw err
                }
                BearerTokens(
                    accessToken = refreshed.accessToken,
                    refreshToken = refreshed.refreshToken,
                )
            }
            sendWithoutRequest { request ->
                request.url.host == MalApiClient.MAL_API_HOST &&
                    request.attributes.getOrNull(MalPublicCatalogRequest) != true
            }
        }
    }
}

@Singleton
class MalApiClient internal constructor(
    private val client: HttpClient,
    private val allowNsfwProvider: suspend () -> Boolean = { true },
    private val clientIdProvider: () -> String = { "" },
    private val rateLimiter: TokenBucketRateLimiter? = null,
) {
    @Inject
    constructor(
        @BaseHttpClient baseHttpClient: HttpClient,
        tokenStore: TokenStore,
        authManager: MalAuthManager,
        preferencesRepository: PreferencesRepository,
    ) : this(
        client = baseHttpClient.config {
            installMalBearerAuth(tokenStore = tokenStore, authManager = authManager)
        },
        allowNsfwProvider = {
            preferencesRepository.currentPreferences?.allowNsfw
                ?: preferencesRepository.preferences.first().allowNsfw
        },
        clientIdProvider = { com.quantavil.aniarc.BuildConfig.MAL_CLIENT_ID },
        rateLimiter = TokenBucketRateLimiter(
            capacity = MAL_RATE_LIMIT_CAPACITY,
            refillWindowMs = MAL_RATE_LIMIT_WINDOW_MS,
            clockMs = { System.currentTimeMillis() },
            delayFn = { ms -> delay(ms) },
            monotonicClockMs = { System.nanoTime() / 1_000_000L },
        ),
    )

    private suspend fun pace() {
        rateLimiter?.acquire()
    }

    private fun HttpRequestBuilder.attachClientId() {
        val clientId = clientIdProvider()
        if (clientId.isNotBlank()) {
            header("X-MAL-CLIENT-ID", clientId)
        }
    }

    private fun HttpRequestBuilder.markPublicCatalogRequest() {
        attributes.put(MalPublicCatalogRequest, true)
    }

    private suspend fun executeGetWithRetry(block: suspend () -> HttpResponse): HttpResponse {
        var attempt = 0
        while (true) {
            pace()
            val response = block()
            val statusCode = response.status.value
            val isRetryable = statusCode == HttpStatusCode.TooManyRequests.value || statusCode in SERVER_ERROR_RANGE
            if (!isRetryable || attempt >= MAX_GET_RETRIES) {
                return response
            }
            val delayMs = RetryAfterParser.parseMs(
                headerValue = response.headers[HttpHeaders.RetryAfter],
                nowMs = System.currentTimeMillis(),
                maxMs = MAX_RETRY_BACKOFF_MS,
            ) ?: (INITIAL_RETRY_BACKOFF_MS * (1L shl attempt))
            if (statusCode == HttpStatusCode.TooManyRequests.value) {
                rateLimiter?.recordRetryAfter(delayMs)
            }
            delay(delayMs)
            attempt += 1
        }
    }

    suspend fun fetchCurrentUser(): MalUserProfileDto {
        val response = executeGetWithRetry {
            client.get("$BASE_URL/users/@me") {
                parameter("fields", "id,name,picture")
            }
        }
        ensureSuccess(response)
        return response.body()
    }

    suspend fun fetchFullUserList(type: MediaType, onPageLoaded: ((Int) -> Unit)? = null): List<Pair<MediaItem, UserEntry>> {
        val listPath = if (type == MediaType.ANIME) "animelist" else "mangalist"
        val fields = if (type == MediaType.ANIME) ANIME_LIST_FIELDS else MANGA_LIST_FIELDS

        val results = mutableListOf<Pair<MediaItem, UserEntry>>()
        val visitedUrls = mutableSetOf<String>()
        var nextUrl: String? = null
        var isFirstPage = true

        while (isFirstPage || (nextUrl != null && visitedUrls.add(nextUrl))) {
            val response = if (isFirstPage) {
                isFirstPage = false
                val firstPageResponse = executeGetWithRetry {
                    client.get("$BASE_URL/users/@me/$listPath") {
                        parameter("limit", 1000)
                        parameter("nsfw", true)
                        parameter("fields", fields)
                    }
                }
                visitedUrls += firstPageResponse.call.request.url.toString()
                firstPageResponse
            } else {
                val cursorUrl = nextUrl ?: break
                if (!isPinnedMalApiUrl(cursorUrl)) {
                    throw SecurityException("Rejected unexpected MAL paging URL")
                }
                executeGetWithRetry {
                    client.get(cursorUrl)
                }
            }
            ensureSuccess(response)
            val page: MalPagedResponse<MalListEdgeDto> = response.body()
            for (edge in page.data) {
                MalMappers.mapListEdgeToPair(edge, type)?.let { results.add(it) }
            }
            onPageLoaded?.invoke(results.size)
            nextUrl = page.paging?.next?.takeIf { it.isNotBlank() }
        }
        return results
    }

    suspend fun patchEntry(entry: UserEntry): UserEntry {
        pace()
        val mediaPath = mediaPathSegment(entry.mediaType)
        val params = MalMappers.buildPatchFormParams(entry)
        val response = client.patch("$BASE_URL/$mediaPath/${entry.malId}/my_list_status") {
            setBody(
                FormDataContent(
                    Parameters.build {
                        for ((key, value) in params) {
                            append(key, value)
                        }
                    },
                ),
            )
        }
        ensureSuccess(response)
        val dto: MalListStatusDto = response.body()
        return MalMappers.mapListStatusToUserEntry(entry.malId, entry.mediaType, dto)
    }

    suspend fun deleteEntry(malId: Int, type: MediaType) {
        pace()
        val mediaPath = mediaPathSegment(type)
        val response = client.delete("$BASE_URL/$mediaPath/$malId/my_list_status")
        if (response.status == HttpStatusCode.OK ||
            response.status == HttpStatusCode.NotFound ||
            response.status == HttpStatusCode.NoContent
        ) {
            return
        }
        if (response.status == HttpStatusCode.Unauthorized) {
            throw AuthRequiredException("MyAnimeList authentication expired (401)")
        }
        val body = runCatchingNonCancel { response.bodyAsText() }.getOrDefault("").take(MAX_ERROR_BODY_CHARS)
        throw MalApiException(response.status.value, body.ifBlank { response.status.description })
    }

    suspend fun searchMedia(query: String, type: MediaType, limit: Int = 25, offset: Int = 0): List<MediaItem> {
        val mediaPath = mediaPathSegment(type)
        val fields = if (type == MediaType.ANIME) ANIME_SUMMARY_FIELDS else MANGA_SUMMARY_FIELDS
        val allowNsfw = allowNsfwProvider()
        val response = executeGetWithRetry {
            client.get("$BASE_URL/$mediaPath") {
                markPublicCatalogRequest()
                attachClientId()
                parameter("q", query)
                parameter("limit", limit.coerceIn(1, 100))
                parameter("offset", offset.coerceAtLeast(0))
                parameter("nsfw", allowNsfw)
                parameter("fields", fields)
            }
        }
        ensureSuccess(response)
        val page: MalPagedResponse<MalListEdgeDto> = response.body()
        return page.data.map { MalMappers.mapNodeToMediaItem(it.node, type) }
    }

    suspend fun fetchSeasonalAnime(year: Int, season: String, limit: Int = 50): List<MediaItem> {
        val allowNsfw = allowNsfwProvider()
        val response = executeGetWithRetry {
            client.get("$BASE_URL/anime/season/$year/${season.lowercase()}") {
                markPublicCatalogRequest()
                attachClientId()
                parameter("sort", "anime_num_list_users")
                parameter("limit", limit.coerceIn(1, 500))
                parameter("nsfw", allowNsfw)
                parameter("fields", ANIME_SUMMARY_FIELDS)
            }
        }
        ensureSuccess(response)
        val page: MalPagedResponse<MalListEdgeDto> = response.body()
        return page.data.map { MalMappers.mapNodeToMediaItem(it.node, MediaType.ANIME) }
    }

    suspend fun fetchSuggestions(limit: Int = 20): List<MediaItem> {
        val allowNsfw = allowNsfwProvider()
        val response = executeGetWithRetry {
            client.get("$BASE_URL/anime/suggestions") {
                parameter("limit", limit.coerceIn(1, 100))
                parameter("nsfw", allowNsfw)
                parameter("fields", ANIME_SUMMARY_FIELDS)
            }
        }
        ensureSuccess(response)
        val page: MalPagedResponse<MalListEdgeDto> = response.body()
        return page.data.map { MalMappers.mapNodeToMediaItem(it.node, MediaType.ANIME) }
    }

    suspend fun fetchRankings(type: MediaType, rankingType: String, limit: Int = 30): List<MediaItem> {
        val mediaPath = mediaPathSegment(type)
        val fields = if (type == MediaType.ANIME) ANIME_SUMMARY_FIELDS else MANGA_SUMMARY_FIELDS
        val allowNsfw = allowNsfwProvider()
        val response = executeGetWithRetry {
            client.get("$BASE_URL/$mediaPath/ranking") {
                markPublicCatalogRequest()
                attachClientId()
                parameter("ranking_type", rankingType)
                parameter("limit", limit.coerceIn(1, 500))
                parameter("nsfw", allowNsfw)
                parameter("fields", fields)
            }
        }
        ensureSuccess(response)
        val page: MalPagedResponse<MalRankingEdgeDto> = response.body()
        return page.data.map { MalMappers.mapNodeToMediaItem(it.node, type, fallbackRank = it.ranking?.rank) }
    }

    suspend fun fetchMediaDetail(malId: Int, type: MediaType): MediaDetail {
        val mediaPath = mediaPathSegment(type)
        val fields = if (type == MediaType.ANIME) ANIME_DETAIL_FIELDS else MANGA_DETAIL_FIELDS
        val response = executeGetWithRetry {
            client.get("$BASE_URL/$mediaPath/$malId") {
                markPublicCatalogRequest()
                attachClientId()
                parameter("fields", fields)
            }
        }
        ensureSuccess(response)
        val node: MalMediaNodeDto = response.body()
        return MalMappers.mapDetailDtoToMediaDetail(node, type)
    }

    private suspend fun ensureSuccess(response: HttpResponse) {
        if (!response.status.isSuccess()) {
            val body = runCatchingNonCancel { response.bodyAsText() }.getOrDefault("").take(MAX_ERROR_BODY_CHARS)
            val message = body.ifBlank { response.status.description }
            if (response.status == HttpStatusCode.Unauthorized) {
                throw AuthRequiredException(
                    message = "MyAnimeList authentication expired (401)",
                    cause = MalApiException(response.status.value, message),
                )
            }
            throw MalApiException(response.status.value, message)
        }
    }

    private fun mediaPathSegment(type: MediaType): String = if (type == MediaType.ANIME) "anime" else "manga"

    companion object {
        private const val MAX_ERROR_BODY_CHARS = 240
        private const val MAX_GET_RETRIES = 2
        private const val INITIAL_RETRY_BACKOFF_MS = 500L
        private const val MAX_RETRY_BACKOFF_MS = 5_000L
        private val SERVER_ERROR_RANGE = 500..599
        private const val MAL_RATE_LIMIT_CAPACITY = 3
        private const val MAL_RATE_LIMIT_WINDOW_MS = 1_000L

        const val MAL_API_HOST = "api.myanimelist.net"
        const val BASE_URL = "https://$MAL_API_HOST/v2"
        const val TOKEN_REFRESH_SKEW_MS = 60_000L

        const val ANIME_LIST_FIELDS =
            "list_status{status,score,num_episodes_watched,num_times_rewatched,start_date,finish_date,comments,updated_at}," +
                "num_episodes,average_episode_duration,mean,rank,popularity,genres,media_type,status,start_season,alternative_titles,studios"

        const val MANGA_LIST_FIELDS =
            "list_status{status,score,num_chapters_read,num_volumes_read,num_times_reread,start_date,finish_date,comments,updated_at}," +
                "num_chapters,num_volumes,mean,rank,popularity,genres,media_type,status,start_date,alternative_titles,authors{first_name,last_name}"

        private const val ANIME_SUMMARY_FIELDS =
            "num_episodes,average_episode_duration,mean,rank,popularity,num_list_users,genres,media_type,status,start_season,alternative_titles,studios,synopsis"

        private const val MANGA_SUMMARY_FIELDS =
            "num_chapters,num_volumes,mean,rank,popularity,num_list_users,genres,media_type,status,start_date,alternative_titles,authors{first_name,last_name},synopsis"

        private const val ANIME_DETAIL_FIELDS =
            "alternative_titles,synopsis,mean,rank,popularity,num_list_users,num_scoring_users," +
                "genres,media_type,status,num_episodes,average_episode_duration," +
                "start_date,end_date,start_season,studios,broadcast,source,rating,background,pictures,statistics," +
                "my_list_status{status,score,num_episodes_watched,num_times_rewatched," +
                "start_date,finish_date,comments,updated_at}," +
                "related_anime{main_picture,mean,media_type,num_list_users},related_manga{main_picture,mean,media_type,num_list_users}," +
                "recommendations{alternative_titles,main_picture,mean,media_type,num_episodes,num_list_users}"

        private const val MANGA_DETAIL_FIELDS =
            "alternative_titles,synopsis,mean,rank,popularity,num_list_users,num_scoring_users," +
                "genres,media_type,status,num_chapters,num_volumes," +
                "start_date,end_date,background,pictures,authors{first_name,last_name},serialization," +
                "my_list_status{status,score,num_chapters_read,num_volumes_read," +
                "num_times_reread,start_date,finish_date,comments,updated_at}," +
                "related_anime{main_picture,mean,media_type,num_list_users},related_manga{main_picture,mean,media_type,num_list_users}," +
                "recommendations{alternative_titles,main_picture,mean,media_type,num_chapters,num_list_users}"

        internal fun isPinnedMalApiUrl(rawUrl: String): Boolean {
            val parsed = runCatching { Url(rawUrl.trim()) }.getOrNull() ?: return false
            val validPort = parsed.specifiedPort == 0 || parsed.specifiedPort == URLProtocol.HTTPS.defaultPort
            val hasUserInfo = !parsed.user.isNullOrEmpty() || !parsed.password.isNullOrEmpty()
            return parsed.protocol == URLProtocol.HTTPS &&
                parsed.host.equals(MAL_API_HOST, ignoreCase = true) &&
                validPort &&
                !hasUserInfo &&
                parsed.encodedPath.startsWith("/v2/")
        }

        internal fun createForTesting(
            httpClient: HttpClient,
            allowNsfwProvider: suspend () -> Boolean = { true },
            rateLimiter: TokenBucketRateLimiter? = null,
            clientIdProvider: () -> String = { "" },
        ): MalApiClient = MalApiClient(
            client = httpClient,
            allowNsfwProvider = allowNsfwProvider,
            clientIdProvider = clientIdProvider,
            rateLimiter = rateLimiter,
        )
    }
}
