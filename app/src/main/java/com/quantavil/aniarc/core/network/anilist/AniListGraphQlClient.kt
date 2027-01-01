package com.quantavil.aniarc.core.network.anilist

import com.quantavil.aniarc.core.di.BaseHttpClient
import com.quantavil.aniarc.core.domain.model.AuthRequiredException
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.PermanentSyncException
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.network.TokenBucketRateLimiter
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Full-featured AniList GraphQL client for authenticated user list sync, mutations,
 * catalog discovery, and media detail lookups.
 *
 * Token reads and session expiry delegate to [AniListAuthManager]. Always forwards
 * `X-RateLimit-*` and `Retry-After` headers to [TokenBucketRateLimiter] and treats
 * non-empty GraphQL `errors` as failures.
 */
@Singleton
class AniListGraphQlClient internal constructor(
    private val httpClient: HttpClient,
    private val rateLimiter: TokenBucketRateLimiter,
    private val json: Json,
    private val endpoint: String,
    private val clockMs: () -> Long,
    private val delayFn: suspend (Long) -> Unit,
    private val tokenProvider: suspend () -> String?,
    private val onUnauthorized: suspend () -> Unit,
    private val allowNsfwProvider: suspend () -> Boolean = { true },
) {
    @Inject
    constructor(
        @BaseHttpClient httpClient: HttpClient,
        rateLimiter: TokenBucketRateLimiter,
        json: Json,
        authManager: AniListAuthManager,
        preferencesRepository: PreferencesRepository,
    ) : this(
        httpClient = httpClient,
        rateLimiter = rateLimiter,
        json = json,
        endpoint = AniListEnrichmentClient.GRAPHQL_ENDPOINT,
        clockMs = { System.currentTimeMillis() },
        delayFn = { ms -> delay(ms) },
        tokenProvider = { authManager.getAccessToken() },
        onUnauthorized = { authManager.expireSession() },
        allowNsfwProvider = {
            preferencesRepository.currentPreferences?.allowNsfw
                ?: preferencesRepository.preferences.first().allowNsfw
        },
    )

    suspend fun fetchCurrentUser(): AniListViewerResult {
        val data = execute<AniListViewerData>(
            query = VIEWER_QUERY,
            variables = JsonObject(emptyMap()),
            requireAuth = true,
            isMutation = false,
        )
        val viewer = data.viewer ?: throw IOException("AniList Viewer response was empty")
        return AniListViewerResult(
            profile = AniListMappers.mapViewerProfile(viewer),
            userId = viewer.id,
            scoreFormat = AniListMappers.parseScoreFormat(viewer.mediaListOptions?.scoreFormat),
        )
    }

    suspend fun fetchFullUserList(
        type: MediaType,
        onProgress: (Int) -> Unit = {},
    ): List<Pair<MediaItem, AniListRemoteEntry>> {
        val viewer = fetchCurrentUser()
        val variables = buildJsonObject {
            put("userId", viewer.userId)
            put("type", type.name)
        }
        val data = execute<AniListMediaListCollectionData>(
            query = MEDIA_LIST_COLLECTION_QUERY,
            variables = variables,
            requireAuth = true,
            isMutation = false,
        )
        val collection = data.mediaListCollection ?: return emptyList()
        val deduped = AniListMappers.deduplicateMediaListEntries(collection)
        val mapped = deduped.mapNotNull { entryDto ->
            val mediaDto = entryDto.media ?: return@mapNotNull null
            val media = AniListMappers.mapMediaItem(mediaDto, fallbackType = type)
            val remoteEntry = AniListMappers.mapUserEntry(entryDto, mediaType = type)
            media to remoteEntry
        }
        onProgress(mapped.size)
        return mapped
    }

    suspend fun saveMediaListEntry(
        anilistMediaId: Int,
        entry: UserEntry,
        isRepeating: Boolean = entry.isRepeating,
        isPrivate: Boolean = entry.isPrivate,
    ): AniListRemoteEntry {
        val variables = buildSaveVariables(
            anilistMediaId = anilistMediaId,
            entry = entry,
            isRepeating = isRepeating,
            isPrivate = isPrivate,
        )
        val data = execute<AniListSaveMediaListEntryData>(
            query = SAVE_MEDIA_LIST_ENTRY_MUTATION,
            variables = variables,
            requireAuth = true,
            isMutation = true,
        )
        val saved = data.saveMediaListEntry ?: throw IOException("AniList SaveMediaListEntry returned empty data")
        return AniListMappers.mapUserEntry(saved, mediaType = entry.mediaType)
    }

    suspend fun deleteMediaListEntry(remoteEntryId: String) {
        val entryId = remoteEntryId.trim().toIntOrNull()
            ?: throw PermanentSyncException(
                statusCode = HttpStatusCode.BadRequest.value,
                message = "Invalid AniList MediaList entry id: $remoteEntryId",
            )
        val variables = buildJsonObject {
            put("id", entryId)
        }
        val data = execute<AniListDeleteMediaListEntryData>(
            query = DELETE_MEDIA_LIST_ENTRY_MUTATION,
            variables = variables,
            requireAuth = true,
            isMutation = true,
        )
        if (data.deleteMediaListEntry?.deleted != true) {
            throw IOException("AniList DeleteMediaListEntry did not confirm deletion for entry $entryId")
        }
    }

    suspend fun searchMedia(
        query: String,
        type: MediaType,
        limit: Int = DEFAULT_SEARCH_LIMIT,
        page: Int = 1,
    ): List<MediaItem> {
        val allowNsfw = allowNsfwProvider()
        val variables = buildJsonObject {
            put("search", query)
            put("type", type.name)
            if (!allowNsfw) put("isAdult", false)
            put("page", page.coerceAtLeast(1))
            put("perPage", limit.coerceIn(1, MAX_PAGE_SIZE))
        }
        val data = execute<AniListTrackerPageData>(
            query = SEARCH_MEDIA_QUERY,
            variables = variables,
            requireAuth = false,
            isMutation = false,
        )
        return data.page?.media.orEmpty().map { dto ->
            AniListMappers.mapMediaItem(dto, fallbackType = type)
        }
    }

    suspend fun fetchSeasonalAnime(
        year: Int,
        season: String,
        limit: Int = MAX_PAGE_SIZE,
    ): List<MediaItem> {
        val allowNsfw = allowNsfwProvider()
        val variables = buildJsonObject {
            put("season", season.trim().uppercase(Locale.ROOT))
            put("seasonYear", year)
            if (!allowNsfw) put("isAdult", false)
            put("page", 1)
            put("perPage", limit.coerceIn(1, MAX_PAGE_SIZE))
        }
        val data = execute<AniListTrackerPageData>(
            query = SEASONAL_ANIME_QUERY,
            variables = variables,
            requireAuth = false,
            isMutation = false,
        )
        return data.page?.media.orEmpty().map { dto ->
            AniListMappers.mapMediaItem(dto, fallbackType = MediaType.ANIME)
        }
    }

    suspend fun fetchRankings(
        type: MediaType,
        rankingType: String,
        limit: Int = DEFAULT_RANKING_LIMIT,
    ): List<MediaItem> {
        val variables = buildRankingVariables(type = type, rankingType = rankingType, limit = limit)
        val data = execute<AniListTrackerPageData>(
            query = RANKINGS_QUERY,
            variables = variables,
            requireAuth = false,
            isMutation = false,
        )
        return data.page?.media.orEmpty().mapIndexed { index, dto ->
            AniListMappers.mapMediaItem(dto, fallbackType = type, fallbackRank = index + 1)
        }
    }

    suspend fun fetchMediaDetail(
        anilistMediaId: Int,
        type: MediaType,
    ): MediaDetail {
        val variables = buildJsonObject {
            put("id", anilistMediaId)
            put("type", type.name)
        }
        val data = execute<AniListSingleMediaData>(
            query = MEDIA_DETAIL_QUERY,
            variables = variables,
            requireAuth = false,
            isMutation = false,
        )
        val media = data.media ?: throw IOException("AniList Media detail response was empty for id=$anilistMediaId")
        return AniListMappers.mapMediaDetail(
            dto = media,
            fallbackType = type,
            fetchedAtMs = clockMs(),
        )
    }

    private fun buildSaveVariables(
        anilistMediaId: Int,
        entry: UserEntry,
        isRepeating: Boolean,
        isPrivate: Boolean,
    ): JsonObject = buildJsonObject {
        put("mediaId", anilistMediaId)
        put("status", AniListMappers.mapStatusToAniList(entry.status, isRepeating))
        put("scoreRaw", AniListMappers.toScoreRaw100(entry))
        put("progress", entry.progress.coerceAtLeast(0))
        if (entry.mediaType == MediaType.MANGA) {
            put("progressVolumes", entry.volumesProgress.coerceAtLeast(0))
        }
        put("repeat", entry.repeatCount.coerceAtLeast(0))
        put("private", isPrivate)
        val notes = entry.notes?.takeIf { it.isNotBlank() }
        if (notes != null) {
            put("notes", notes)
        } else {
            put("notes", JsonNull)
        }
        val start = AniListMappers.parseFuzzyDate(entry.startDate)
        if (start != null) {
            putJsonObject("startedAt") {
                put("year", start.year)
                put("month", start.month)
                put("day", start.day)
            }
        } else {
            put("startedAt", JsonNull)
        }
        val finish = AniListMappers.parseFuzzyDate(entry.finishDate)
        if (finish != null) {
            putJsonObject("completedAt") {
                put("year", finish.year)
                put("month", finish.month)
                put("day", finish.day)
            }
        } else {
            put("completedAt", JsonNull)
        }
    }

    private suspend fun buildRankingVariables(
        type: MediaType,
        rankingType: String,
        limit: Int,
    ): JsonObject {
        val normalized = rankingType.trim().lowercase(Locale.ROOT)
        val sortKey = when (normalized) {
            "bypopularity" -> "POPULARITY_DESC"
            "favorite" -> "FAVOURITES_DESC"
            "upcoming" -> "POPULARITY_DESC"
            "airing" -> "SCORE_DESC"
            else -> "SCORE_DESC"
        }
        val statusFilter = when (normalized) {
            "upcoming" -> "NOT_YET_RELEASED"
            "airing" -> "RELEASING"
            else -> null
        }
        val formatFilter = RANKING_FORMAT_MAP[normalized]
        val allowNsfw = allowNsfwProvider()
        return buildJsonObject {
            put("type", type.name)
            if (!allowNsfw) put("isAdult", false)
            put("page", 1)
            put("perPage", limit.coerceIn(1, MAX_PAGE_SIZE))
            putJsonArray("sort") { add(JsonPrimitive(sortKey)) }
            statusFilter?.let { put("status", it) }
            formatFilter?.let { put("format", it) }
        }
    }

    private suspend fun resolveBearerToken(requireAuth: Boolean): String? {
        val token = tokenProvider()?.takeIf { it.isNotBlank() }
        if (requireAuth && token == null) {
            throw AuthRequiredException("Authentication required to contact AniList")
        }
        return token
    }

    private suspend inline fun <reified T> execute(
        query: String,
        variables: JsonObject,
        requireAuth: Boolean,
        isMutation: Boolean,
    ): T {
        val token = resolveBearerToken(requireAuth)
        val payload = json.encodeToString(AniListTrackerRequest(query = query, variables = variables))
        var lastError: Throwable? = null

        for (attempt in 0..MAX_RETRIES) {
            try {
                rateLimiter.acquire()
                val response = httpClient.post(endpoint) {
                    contentType(ContentType.Application.Json)
                    token?.let { header(HttpHeaders.Authorization, "Bearer $it") }
                    setBody(payload)
                }
                forwardRateLimitHeaders(response)
                val outcome = handleResponse<T>(response, isMutation, attempt)
                if (outcome != null) return outcome
            } catch (e: IOException) {
                lastError = e
                if (isMutation || attempt >= MAX_RETRIES) throw e
                delayFn(AniListEnrichmentClient.exponentialBackoffMs(attempt))
            }
        }
        throw lastError ?: IOException("AniList request exhausted retries")
    }

    private suspend fun forwardRateLimitHeaders(response: HttpResponse) {
        rateLimiter.onResponse(
            statusCode = response.status.value,
            limitHeader = response.headers[HEADER_RATE_LIMIT_LIMIT],
            remainingHeader = response.headers[HEADER_RATE_LIMIT_REMAINING],
            resetEpochHeader = response.headers[HEADER_RATE_LIMIT_RESET],
            retryAfterHeader = response.headers[HttpHeaders.RetryAfter],
        )
    }

    private suspend inline fun <reified T> handleResponse(
        response: HttpResponse,
        isMutation: Boolean,
        attempt: Int,
    ): T? {
        val statusCode = response.status.value
        return when {
            statusCode == HttpStatusCode.Unauthorized.value -> {
                onUnauthorized()
                failUnauthorized()
            }

            statusCode == HttpStatusCode.TooManyRequests.value -> {
                val backoffMs = AniListEnrichmentClient.parseRetryAfterMs(
                    headerValue = response.headers[HttpHeaders.RetryAfter],
                    attempt = attempt,
                    nowMs = clockMs(),
                )
                rateLimiter.recordRetryAfter(backoffMs)
                retryOrThrow(attempt, backoffMs, "AniList rate limited (HTTP 429)")
            }

            statusCode in PERMANENT_CLIENT_ERROR_CODES && isMutation -> {
                val detail = response.bodyAsText().take(MAX_ERROR_BODY_CHARS)
                failMutationRejected(statusCode, detail)
            }

            statusCode in SERVER_ERROR_RANGE -> {
                retryOrThrow(
                    attempt = attempt,
                    delayMs = AniListEnrichmentClient.exponentialBackoffMs(attempt),
                    errorMessage = "AniList server error (HTTP $statusCode)",
                )
            }

            !response.status.isSuccess() -> {
                failRequest(statusCode)
            }

            else -> decodeGraphQlBody(response.bodyAsText())
        }
    }

    private fun failUnauthorized(): Nothing = throw AuthRequiredException("AniList session expired (HTTP 401)")

    private fun failMutationRejected(statusCode: Int, detail: String): Nothing = throw PermanentSyncException(
        statusCode = statusCode,
        message = "AniList mutation rejected (HTTP $statusCode): $detail",
    )

    private fun failRequest(statusCode: Int): Nothing = throw IOException("AniList request failed (HTTP $statusCode)")

    private suspend fun <T> retryOrThrow(
        attempt: Int,
        delayMs: Long,
        errorMessage: String,
    ): T? {
        if (attempt < MAX_RETRIES) {
            delayFn(delayMs)
            return null
        }
        throw IOException(errorMessage)
    }

    private inline fun <reified T> decodeGraphQlBody(body: String): T {
        val parsed = decodeResponse<T>(body)
        if (!parsed.errors.isNullOrEmpty()) {
            val message = parsed.errors.firstNotNullOfOrNull { it.message } ?: "Unknown GraphQL error"
            failGraphQl("AniList GraphQL error: $message")
        }
        return parsed.data ?: failGraphQl("AniList GraphQL response contained no data")
    }

    private inline fun <reified T> decodeResponse(body: String): AniListTrackerResponse<T> = try {
        json.decodeFromString<AniListTrackerResponse<T>>(body)
    } catch (e: IllegalArgumentException) {
        throw IOException("Malformed AniList response", e)
    }

    private fun failGraphQl(message: String): Nothing = throw IOException(message)

    companion object {
        private const val MAX_RETRIES = 3
        private const val MAX_PAGE_SIZE = 50
        private const val DEFAULT_SEARCH_LIMIT = 25
        private const val DEFAULT_RANKING_LIMIT = 30
        private const val MAX_ERROR_BODY_CHARS = 240

        private const val HEADER_RATE_LIMIT_LIMIT = "X-RateLimit-Limit"
        private const val HEADER_RATE_LIMIT_REMAINING = "X-RateLimit-Remaining"
        private const val HEADER_RATE_LIMIT_RESET = "X-RateLimit-Reset"

        private val SERVER_ERROR_RANGE = 500..599
        private val PERMANENT_CLIENT_ERROR_CODES = setOf(400, 403, 404, 422)

        private val RANKING_FORMAT_MAP = mapOf(
            "tv" to "TV",
            "movie" to "MOVIE",
            "ova" to "OVA",
            "ona" to "ONA",
            "special" to "SPECIAL",
            "manga" to "MANGA",
            "novels" to "NOVEL",
            "lightnovels" to "NOVEL",
            "oneshots" to "ONE_SHOT",
        )

        private const val MEDIA_FIELDS = """
            id
            idMal
            type
            title {
              romaji
              english
              native
            }
            coverImage {
              extraLarge
              large
              medium
              color
            }
            bannerImage
            format
            status
            episodes
            chapters
            volumes
            duration
            averageScore
            popularity
            favourites
            season
            seasonYear
            startDate {
              year
              month
              day
            }
            endDate {
              year
              month
              day
            }
            genres
            description(asHtml: false)
            source
            isAdult
            nextAiringEpisode {
              episode
              airingAt
            }
            studios(isMain: true) {
              nodes {
                id
                name
              }
            }
        """

        private val VIEWER_QUERY = """
            query {
              Viewer {
                id
                name
                avatar {
                  large
                  medium
                }
                mediaListOptions {
                  scoreFormat
                }
              }
            }
        """.trimIndent()

        private val MEDIA_LIST_COLLECTION_QUERY = """
            query (${'$'}userId: Int, ${'$'}type: MediaType) {
              MediaListCollection(userId: ${'$'}userId, type: ${'$'}type) {
                lists {
                  name
                  isCustomList
                  entries {
                    id
                    mediaId
                    status
                    score(format: POINT_100)
                    progress
                    progressVolumes
                    repeat
                    private
                    notes
                    startedAt { year month day }
                    completedAt { year month day }
                    updatedAt
                    media {
                      $MEDIA_FIELDS
                    }
                  }
                }
              }
            }
        """.trimIndent()

        private val SAVE_MEDIA_LIST_ENTRY_MUTATION = """
            mutation (
              ${'$'}mediaId: Int,
              ${'$'}status: MediaListStatus,
              ${'$'}scoreRaw: Int,
              ${'$'}progress: Int,
              ${'$'}progressVolumes: Int,
              ${'$'}repeat: Int,
              ${'$'}private: Boolean,
              ${'$'}notes: String,
              ${'$'}startedAt: FuzzyDateInput,
              ${'$'}completedAt: FuzzyDateInput
            ) {
              SaveMediaListEntry(
                mediaId: ${'$'}mediaId,
                status: ${'$'}status,
                scoreRaw: ${'$'}scoreRaw,
                progress: ${'$'}progress,
                progressVolumes: ${'$'}progressVolumes,
                repeat: ${'$'}repeat,
                private: ${'$'}private,
                notes: ${'$'}notes,
                startedAt: ${'$'}startedAt,
                completedAt: ${'$'}completedAt
              ) {
                id
                mediaId
                status
                score(format: POINT_100)
                progress
                progressVolumes
                repeat
                private
                notes
                startedAt { year month day }
                completedAt { year month day }
                updatedAt
                media {
                  id
                  idMal
                }
              }
            }
        """.trimIndent()

        private val DELETE_MEDIA_LIST_ENTRY_MUTATION = """
            mutation (${'$'}id: Int) {
              DeleteMediaListEntry(id: ${'$'}id) {
                deleted
              }
            }
        """.trimIndent()

        private val SEARCH_MEDIA_QUERY = """
            query (
              ${'$'}search: String,
              ${'$'}type: MediaType,
              ${'$'}isAdult: Boolean,
              ${'$'}page: Int,
              ${'$'}perPage: Int
            ) {
              Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                media(search: ${'$'}search, type: ${'$'}type, isAdult: ${'$'}isAdult) {
                  $MEDIA_FIELDS
                }
              }
            }
        """.trimIndent()

        private val SEASONAL_ANIME_QUERY = """
            query (
              ${'$'}season: MediaSeason,
              ${'$'}seasonYear: Int,
              ${'$'}isAdult: Boolean,
              ${'$'}page: Int,
              ${'$'}perPage: Int
            ) {
              Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                media(
                  season: ${'$'}season,
                  seasonYear: ${'$'}seasonYear,
                  type: ANIME,
                  isAdult: ${'$'}isAdult,
                  sort: POPULARITY_DESC
                ) {
                  $MEDIA_FIELDS
                }
              }
            }
        """.trimIndent()

        private val RANKINGS_QUERY = """
            query (
              ${'$'}type: MediaType,
              ${'$'}isAdult: Boolean,
              ${'$'}page: Int,
              ${'$'}perPage: Int,
              ${'$'}sort: [MediaSort],
              ${'$'}status: MediaStatus,
              ${'$'}format: MediaFormat
            ) {
              Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                media(
                  type: ${'$'}type,
                  isAdult: ${'$'}isAdult,
                  sort: ${'$'}sort,
                  status: ${'$'}status,
                  format: ${'$'}format
                ) {
                  $MEDIA_FIELDS
                }
              }
            }
        """.trimIndent()

        private val MEDIA_DETAIL_QUERY = """
            query (${'$'}id: Int, ${'$'}type: MediaType) {
              Media(id: ${'$'}id, type: ${'$'}type) {
                $MEDIA_FIELDS
                relations {
                  edges {
                    relationType
                    node {
                      id
                      idMal
                      type
                      title {
                        romaji
                        english
                        native
                      }
                      coverImage {
                        extraLarge
                        large
                      }
                      averageScore
                    }
                  }
                }
                recommendations(page: 1, perPage: 15, sort: RATING_DESC) {
                  nodes {
                    mediaRecommendation {
                      $MEDIA_FIELDS
                    }
                  }
                }
              }
            }
        """.trimIndent()
    }
}
