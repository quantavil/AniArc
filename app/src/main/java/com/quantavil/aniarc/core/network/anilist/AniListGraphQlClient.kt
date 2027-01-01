package com.quantavil.aniarc.core.network.anilist

import com.quantavil.aniarc.core.common.clockMsToTimeSource
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.di.BaseHttpClient
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AuthRequiredException
import com.quantavil.aniarc.core.domain.model.DetailExtrasBundle
import com.quantavil.aniarc.core.domain.model.GenreCategory
import com.quantavil.aniarc.core.domain.model.GenreMediaPage
import com.quantavil.aniarc.core.domain.model.HomeCatalogKey
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaGenre
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.core.domain.model.PermanentSyncException
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.network.TokenBucketRateLimiter
import io.github.reactivecircus.cache4k.Cache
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds

data class AniListHomeBatchResult(
    val results: Map<HomeCatalogKey, Result<List<MediaItem>>>,
    val enrichments: List<AiringEnrichment>,
)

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

    private sealed interface AniListCacheValue {
        data class DetailExtras(val bundle: DetailExtrasBundle) : AniListCacheValue
        data class Trailer(val videos: List<MediaVideo>) : AniListCacheValue
        data class Genres(val items: List<MediaGenre>) : AniListCacheValue
        data class GenreMedia(val page: GenreMediaPage) : AniListCacheValue
    }

    private val cache = Cache.Builder<String, AniListCacheValue>()
        .timeSource(clockMsToTimeSource(clockMs))
        .expireAfterWrite(CACHE_TTL_MS.milliseconds)
        .maximumCacheSize(MAX_CACHE_ENTRIES)
        .build()

    private val inFlightLock = Mutex()
    private val inFlight = mutableMapOf<String, CompletableDeferred<Result<AniListCacheValue>>>()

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

    suspend fun fetchFullUserList(type: MediaType, onProgress: (Int) -> Unit = {}): List<Pair<MediaItem, AniListRemoteEntry>> {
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

    suspend fun searchMedia(query: String, type: MediaType, limit: Int = DEFAULT_SEARCH_LIMIT, page: Int = 1): List<MediaItem> {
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

    suspend fun fetchSeasonalAnime(year: Int, season: String, limit: Int = MAX_PAGE_SIZE): List<MediaItem> {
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

    suspend fun fetchRankings(type: MediaType, rankingType: String, limit: Int = DEFAULT_RANKING_LIMIT): List<MediaItem> {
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

    suspend fun fetchMediaDetail(anilistMediaId: Int, type: MediaType): MediaDetail {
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

    suspend fun fetchHomeCatalogBatch(
        groups: Set<HomeCatalogKey>,
        year: Int,
        season: String,
        limit: Int = DEFAULT_HOME_BATCH_LIMIT,
    ): AniListHomeBatchResult {
        val requestableGroups = groups.filter { it in HOME_BATCH_SPECS }.toSet()
        if (requestableGroups.isEmpty()) {
            return AniListHomeBatchResult(results = emptyMap(), enrichments = emptyList())
        }
        val safeSeason = season.trim().uppercase(Locale.ROOT).takeIf { it in VALID_SEASONS } ?: "WINTER"
        val safeLimit = limit.coerceIn(1, MAX_PAGE_SIZE)
        val allowNsfw = allowNsfwProvider()
        val query = buildHomeCatalogBatchQuery(
            groups = requestableGroups,
            year = year,
            season = safeSeason,
            limit = safeLimit,
            allowNsfw = allowNsfw,
        )
        val variables = buildJsonObject {
            if (!allowNsfw) put("isAdult", false)
        }
        val data = execute<JsonObject>(
            query = query,
            variables = variables,
            requireAuth = false,
            isMutation = false,
        )
        val fetchedAtMs = clockMs()
        val results = LinkedHashMap<HomeCatalogKey, Result<List<MediaItem>>>(requestableGroups.size)
        val enrichments = LinkedHashMap<Pair<String, MediaType>, AiringEnrichment>()

        for (group in requestableGroups) {
            val spec = HOME_BATCH_SPECS.getValue(group)
            val pageJson = data[spec.alias]
            if (pageJson == null || pageJson is JsonNull) {
                results[group] = Result.success(emptyList())
                continue
            }
            val pageDto = runCatching {
                json.decodeFromJsonElement<AniListTrackerPageDto>(pageJson)
            }.getOrElse { error ->
                results[group] = Result.failure(IOException("Malformed AniList batch group ${spec.alias}", error))
                continue
            }
            val items = pageDto.media.mapIndexed { index, dto ->
                val item = AniListMappers.mapMediaItem(
                    dto = dto,
                    fallbackType = spec.mediaType,
                    fallbackRank = if (spec.assignRank) index + 1 else null,
                )
                AniListMappers.mapAiringEnrichment(dto, item.mediaType, fetchedAtMs)?.let { enrich ->
                    val key = enrich.mediaKey to enrich.mediaType
                    if (key !in enrichments) {
                        enrichments[key] = enrich
                    }
                }
                item
            }
            results[group] = Result.success(items)
        }
        return AniListHomeBatchResult(
            results = results,
            enrichments = enrichments.values.toList(),
        )
    }

    suspend fun fetchDetailExtras(
        anilistId: Int? = null,
        malId: Int? = null,
        type: MediaType,
        forceRefresh: Boolean = false,
    ): Result<DetailExtrasBundle> {
        val validAniListId = anilistId?.takeIf { it > 0 }
        val validMalId = malId?.takeIf { it > 0 }
        if (validAniListId == null && validMalId == null) {
            return Result.failure(IllegalArgumentException("AniList or MAL ID is required for detail extras"))
        }
        val cacheKey = "extras:${type.name}:${validAniListId ?: 0}:${validMalId ?: 0}"
        return cachedCall(
            key = cacheKey,
            forceRefresh = forceRefresh,
            extract = { (it as? AniListCacheValue.DetailExtras)?.bundle },
            wrap = AniListCacheValue::DetailExtras,
        ) {
            val variables = buildJsonObject {
                if (validAniListId != null) {
                    put("id", validAniListId)
                } else {
                    put("idMal", checkNotNull(validMalId))
                }
                put("type", type.name)
            }
            val data = execute<AniListDetailExtrasData>(
                query = DETAIL_EXTRAS_QUERY,
                variables = variables,
                requireAuth = false,
                isMutation = false,
            )
            val media = data.media ?: throw IOException("AniList detail extras response was empty")
            AniListMappers.mapDetailExtrasBundle(media)
        }
    }

    suspend fun fetchTrailer(
        anilistId: Int? = null,
        malId: Int? = null,
        type: MediaType = MediaType.ANIME,
        forceRefresh: Boolean = false,
    ): Result<List<MediaVideo>> {
        val validAniListId = anilistId?.takeIf { it > 0 }
        val validMalId = malId?.takeIf { it > 0 }
        if (validAniListId == null && validMalId == null) {
            return Result.success(emptyList())
        }
        if (!forceRefresh) {
            val extrasKey = "extras:${type.name}:${validAniListId ?: 0}:${validMalId ?: 0}"
            val cachedExtras = (cache.get(extrasKey) as? AniListCacheValue.DetailExtras)?.bundle
            if (cachedExtras != null) {
                return Result.success(cachedExtras.videos)
            }
        }
        val cacheKey = "trailer:${type.name}:${validAniListId ?: 0}:${validMalId ?: 0}"
        return cachedCall(
            key = cacheKey,
            forceRefresh = forceRefresh,
            extract = { (it as? AniListCacheValue.Trailer)?.videos },
            wrap = AniListCacheValue::Trailer,
        ) {
            val variables = buildJsonObject {
                if (validAniListId != null) {
                    put("id", validAniListId)
                } else {
                    put("idMal", checkNotNull(validMalId))
                }
                put("type", type.name)
            }
            val data = execute<AniListTrailerData>(
                query = MEDIA_TRAILER_QUERY,
                variables = variables,
                requireAuth = false,
                isMutation = false,
            )
            AniListMappers.mapTrailerVideos(data.media?.trailer)
        }
    }

    suspend fun fetchGenres(
        category: GenreCategory = GenreCategory.GENRES,
        forceRefresh: Boolean = false,
    ): Result<List<MediaGenre>> {
        val allowNsfw = allowNsfwProvider()
        if (category == GenreCategory.THEMES || category == GenreCategory.DEMOGRAPHICS) {
            return Result.success(emptyList())
        }
        if (category == GenreCategory.EXPLICIT) {
            return if (allowNsfw) {
                Result.success(
                    listOf(
                        MediaGenre(
                            id = EXPLICIT_HENTAI_ID,
                            name = "Hentai",
                            count = 0,
                            category = GenreCategory.EXPLICIT,
                            key = "Hentai",
                        ),
                    ),
                )
            } else {
                Result.success(emptyList())
            }
        }
        val cacheKey = "genres:${category.name}:${if (allowNsfw) "nsfw" else "sfw"}"
        return cachedCall(
            key = cacheKey,
            forceRefresh = forceRefresh,
            extract = { (it as? AniListCacheValue.Genres)?.items },
            wrap = AniListCacheValue::Genres,
            shouldCache = { it.isNotEmpty() },
        ) {
            val data = execute<AniListGenreCollectionData>(
                query = GENRE_COLLECTION_QUERY,
                variables = JsonObject(emptyMap()),
                requireAuth = false,
                isMutation = false,
            )
            data.genreCollection
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .filter { allowNsfw || !it.equals("Hentai", ignoreCase = true) }
                .sortedBy { it.lowercase(Locale.ROOT) }
                .mapIndexed { index, name ->
                    MediaGenre(
                        id = index + 1,
                        name = name,
                        count = 0,
                        category = GenreCategory.GENRES,
                        key = name,
                    )
                }
        }
    }

    suspend fun fetchMediaByGenre(
        type: MediaType,
        genreKey: String,
        page: Int = 1,
        orderBy: String = "members",
        allowNsfw: Boolean = true,
        forceRefresh: Boolean = false,
    ): Result<GenreMediaPage> {
        val trimmed = genreKey.trim()
        val safePage = page.coerceAtLeast(1)
        if (trimmed.isEmpty()) {
            return Result.success(GenreMediaPage(items = emptyList(), hasNextPage = false, currentPage = safePage))
        }
        val sortKey = when (orderBy) {
            "score" -> "SCORE_DESC"
            "start_date" -> "START_DATE_DESC"
            else -> "POPULARITY_DESC"
        }
        val cacheKey = "genre_media:${type.name}:$trimmed:$sortKey:$safePage:${if (allowNsfw) "nsfw" else "sfw"}"
        return cachedCall(
            key = cacheKey,
            forceRefresh = forceRefresh,
            extract = { (it as? AniListCacheValue.GenreMedia)?.page },
            wrap = AniListCacheValue::GenreMedia,
        ) {
            val variables = buildJsonObject {
                put("type", type.name)
                putJsonArray("genreIn") { add(JsonPrimitive(trimmed)) }
                putJsonArray("sort") { add(JsonPrimitive(sortKey)) }
                if (!allowNsfw) put("isAdult", false)
                put("page", safePage)
                put("perPage", GENRE_PAGE_LIMIT)
            }
            val data = execute<AniListTrackerPageData>(
                query = GENRE_MEDIA_QUERY,
                variables = variables,
                requireAuth = false,
                isMutation = false,
            )
            val items = data.page?.media.orEmpty().map { dto ->
                AniListMappers.mapMediaItem(dto, fallbackType = type)
            }
            GenreMediaPage(
                items = items,
                hasNextPage = data.page?.pageInfo?.hasNextPage == true,
                currentPage = data.page?.pageInfo?.currentPage?.takeIf { it > 0 } ?: safePage,
            )
        }
    }

    private suspend fun <T> cachedCall(
        key: String,
        forceRefresh: Boolean,
        extract: (AniListCacheValue) -> T?,
        wrap: (T) -> AniListCacheValue,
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
                inFlight[key]?.takeIf { !it.isCompleted } ?: CompletableDeferred<Result<AniListCacheValue>>().also {
                    inFlight[key] = it
                    owner = true
                }
            }
            if (!owner) {
                val shared = gate.await()
                if (shared.exceptionOrNull() is CancellationException) {
                    continue
                }
                return shared.map { value -> extract(value) ?: error("Cached value type mismatch for $key") }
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

    private fun buildSaveVariables(anilistMediaId: Int, entry: UserEntry, isRepeating: Boolean, isPrivate: Boolean): JsonObject =
        buildJsonObject {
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

    private suspend fun buildRankingVariables(type: MediaType, rankingType: String, limit: Int): JsonObject {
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
        val countryFilter = RANKING_COUNTRY_MAP[normalized]
        val allowNsfw = allowNsfwProvider()
        return buildJsonObject {
            put("type", type.name)
            if (!allowNsfw) put("isAdult", false)
            put("page", 1)
            put("perPage", limit.coerceIn(1, MAX_PAGE_SIZE))
            putJsonArray("sort") { add(JsonPrimitive(sortKey)) }
            statusFilter?.let { put("status", it) }
            formatFilter?.let { put("format", it) }
            countryFilter?.let { put("countryOfOrigin", it) }
        }
    }

    private suspend fun resolveBearerToken(requireAuth: Boolean): String? {
        val token = tokenProvider()?.takeIf { it.isNotBlank() }
        if (requireAuth && token == null) {
            throw AuthRequiredException("Authentication required to contact AniList")
        }
        return token
    }

    private suspend inline fun <reified T> execute(query: String, variables: JsonObject, requireAuth: Boolean, isMutation: Boolean): T {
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

    private suspend inline fun <reified T> handleResponse(response: HttpResponse, isMutation: Boolean, attempt: Int): T? {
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

    private suspend fun <T> retryOrThrow(attempt: Int, delayMs: Long, errorMessage: String): T? {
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

    private fun buildHomeCatalogBatchQuery(
        groups: Set<HomeCatalogKey>,
        year: Int,
        season: String,
        limit: Int,
        allowNsfw: Boolean,
    ): String {
        val header = if (allowNsfw) "query" else "query (${'$'}isAdult: Boolean)"
        val adultArg = if (allowNsfw) "" else ", isAdult: ${'$'}isAdult"
        val body = buildString {
            groups.forEach { group ->
                val spec = HOME_BATCH_SPECS.getValue(group)
                val args = buildList {
                    if (group == HomeCatalogKey.SEASONAL) {
                        add("season: $season")
                        add("seasonYear: $year")
                    }
                    add("type: ${spec.mediaType.name}")
                    add("sort: [${spec.sort}]")
                    spec.status?.let { add("status: $it") }
                    spec.format?.let { add("format: $it") }
                    spec.countryOfOrigin?.let { add("countryOfOrigin: $it") }
                }.joinToString(", ")
                appendLine(
                    """
                    ${spec.alias}: Page(page: 1, perPage: $limit) {
                      media($args$adultArg) {
                        $MEDIA_FIELDS
                      }
                    }
                    """.trimIndent(),
                )
            }
        }
        return "$header {\n$body\n}"
    }

    private data class HomeBatchSpec(
        val alias: String,
        val mediaType: MediaType,
        val sort: String,
        val status: String? = null,
        val format: String? = null,
        val countryOfOrigin: String? = null,
        val assignRank: Boolean = false,
    )

    companion object {
        private const val MAX_RETRIES = 3
        private const val MAX_PAGE_SIZE = 50
        private const val DEFAULT_SEARCH_LIMIT = 25
        private const val DEFAULT_RANKING_LIMIT = 30
        private const val DEFAULT_HOME_BATCH_LIMIT = 18
        private const val GENRE_PAGE_LIMIT = 25
        private const val CACHE_TTL_MS = 15L * 60L * 1_000L
        private const val MAX_CACHE_ENTRIES = 120L
        private const val EXPLICIT_HENTAI_ID = 12
        private const val MAX_ERROR_BODY_CHARS = 240

        private const val HEADER_RATE_LIMIT_LIMIT = "X-RateLimit-Limit"
        private const val HEADER_RATE_LIMIT_REMAINING = "X-RateLimit-Remaining"
        private const val HEADER_RATE_LIMIT_RESET = "X-RateLimit-Reset"

        private val SERVER_ERROR_RANGE = 500..599
        private val PERMANENT_CLIENT_ERROR_CODES = setOf(400, 403, 404, 422)
        private val VALID_SEASONS = setOf("WINTER", "SPRING", "SUMMER", "FALL")

        private val RANKING_FORMAT_MAP = mapOf(
            "tv" to "TV",
            "movie" to "MOVIE",
            "ova" to "OVA",
            "ona" to "ONA",
            "special" to "SPECIAL",
            "manga" to "MANGA",
            "manhwa" to "MANGA",
            "manhua" to "MANGA",
            "novels" to "NOVEL",
            "lightnovels" to "NOVEL",
            "oneshots" to "ONE_SHOT",
        )

        private val RANKING_COUNTRY_MAP = mapOf(
            "manhwa" to "KR",
            "manhua" to "CN",
        )

        private val HOME_BATCH_SPECS: Map<HomeCatalogKey, HomeBatchSpec> = mapOf(
            HomeCatalogKey.SEASONAL to HomeBatchSpec("seasonal", MediaType.ANIME, "POPULARITY_DESC"),
            HomeCatalogKey.UPCOMING to HomeBatchSpec("upcoming", MediaType.ANIME, "POPULARITY_DESC", status = "NOT_YET_RELEASED"),
            HomeCatalogKey.AIRING to HomeBatchSpec("airing", MediaType.ANIME, "SCORE_DESC", status = "RELEASING"),
            HomeCatalogKey.TOP_ANIME to HomeBatchSpec("topAnime", MediaType.ANIME, "SCORE_DESC", assignRank = true),
            HomeCatalogKey.TOP_TV_SERIES to HomeBatchSpec("topTvSeries", MediaType.ANIME, "SCORE_DESC", format = "TV", assignRank = true),
            HomeCatalogKey.TOP_MOVIES to HomeBatchSpec("topMovies", MediaType.ANIME, "SCORE_DESC", format = "MOVIE", assignRank = true),
            HomeCatalogKey.TOP_OVAS to HomeBatchSpec("topOvas", MediaType.ANIME, "SCORE_DESC", format = "OVA", assignRank = true),
            HomeCatalogKey.TOP_ONAS to HomeBatchSpec("topOnas", MediaType.ANIME, "SCORE_DESC", format = "ONA", assignRank = true),
            HomeCatalogKey.TOP_SPECIALS to HomeBatchSpec(
                "topSpecials",
                MediaType.ANIME,
                "SCORE_DESC",
                format = "SPECIAL",
                assignRank = true,
            ),
            HomeCatalogKey.POPULAR_ANIME to HomeBatchSpec("popularAnime", MediaType.ANIME, "POPULARITY_DESC"),
            HomeCatalogKey.MOST_FAVORITED_ANIME to HomeBatchSpec("mostFavoritedAnime", MediaType.ANIME, "FAVOURITES_DESC"),
            HomeCatalogKey.TOP_MANGA to HomeBatchSpec("topManga", MediaType.MANGA, "SCORE_DESC", assignRank = true),
            HomeCatalogKey.TOP_ONESHOTS to HomeBatchSpec(
                "topOneshots",
                MediaType.MANGA,
                "SCORE_DESC",
                format = "ONE_SHOT",
                assignRank = true,
            ),
            HomeCatalogKey.TOP_LIGHT_NOVELS to HomeBatchSpec(
                "topLightNovels",
                MediaType.MANGA,
                "SCORE_DESC",
                format = "NOVEL",
                assignRank = true,
            ),
            HomeCatalogKey.TOP_NOVELS to HomeBatchSpec("topNovels", MediaType.MANGA, "SCORE_DESC", format = "NOVEL", assignRank = true),
            HomeCatalogKey.TOP_MANHWA to HomeBatchSpec(
                "topManhwa",
                MediaType.MANGA,
                "SCORE_DESC",
                format = "MANGA",
                countryOfOrigin = "KR",
                assignRank = true,
            ),
            HomeCatalogKey.TOP_MANHUA to HomeBatchSpec(
                "topManhua",
                MediaType.MANGA,
                "SCORE_DESC",
                format = "MANGA",
                countryOfOrigin = "CN",
                assignRank = true,
            ),
            HomeCatalogKey.POPULAR_MANGA to HomeBatchSpec("popularManga", MediaType.MANGA, "POPULARITY_DESC"),
            HomeCatalogKey.MOST_FAVORITED_MANGA to HomeBatchSpec("mostFavoritedManga", MediaType.MANGA, "FAVOURITES_DESC"),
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
              ${'$'}format: MediaFormat,
              ${'$'}countryOfOrigin: CountryCode
            ) {
              Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                media(
                  type: ${'$'}type,
                  isAdult: ${'$'}isAdult,
                  sort: ${'$'}sort,
                  status: ${'$'}status,
                  format: ${'$'}format,
                  countryOfOrigin: ${'$'}countryOfOrigin
                ) {
                  $MEDIA_FIELDS
                }
              }
            }
        """.trimIndent()

        private val DETAIL_EXTRAS_QUERY = """
            query (${'$'}id: Int, ${'$'}idMal: Int, ${'$'}type: MediaType) {
              Media(id: ${'$'}id, idMal: ${'$'}idMal, type: ${'$'}type) {
                id
                idMal
                reviews(sort: RATING_DESC, perPage: 20) {
                  nodes {
                    id
                    summary
                    body(asHtml: false)
                    score
                    rating
                    ratingAmount
                    createdAt
                    siteUrl
                    user {
                      name
                      avatar {
                        large
                        medium
                      }
                    }
                  }
                }
                characters(sort: [ROLE, RELEVANCE], perPage: 25) {
                  edges {
                    role
                    node {
                      id
                      name {
                        full
                      }
                      image {
                        large
                        medium
                      }
                      favourites
                    }
                    voiceActors(language: JAPANESE) {
                      id
                      name {
                        full
                      }
                      image {
                        large
                        medium
                      }
                      languageV2
                    }
                  }
                }
                stats {
                  scoreDistribution {
                    score
                    amount
                  }
                  statusDistribution {
                    status
                    amount
                  }
                }
                trailer {
                  id
                  site
                  thumbnail
                }
              }
            }
        """.trimIndent()

        private val MEDIA_TRAILER_QUERY = """
            query (${'$'}id: Int, ${'$'}idMal: Int, ${'$'}type: MediaType) {
              Media(id: ${'$'}id, idMal: ${'$'}idMal, type: ${'$'}type) {
                trailer {
                  id
                  site
                  thumbnail
                }
              }
            }
        """.trimIndent()

        private val GENRE_COLLECTION_QUERY = """
            query {
              GenreCollection
            }
        """.trimIndent()

        private val GENRE_MEDIA_QUERY = """
            query (
              ${'$'}type: MediaType,
              ${'$'}genreIn: [String],
              ${'$'}sort: [MediaSort],
              ${'$'}isAdult: Boolean,
              ${'$'}page: Int,
              ${'$'}perPage: Int
            ) {
              Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                pageInfo {
                  currentPage
                  hasNextPage
                }
                media(
                  type: ${'$'}type,
                  genre_in: ${'$'}genreIn,
                  sort: ${'$'}sort,
                  isAdult: ${'$'}isAdult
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
