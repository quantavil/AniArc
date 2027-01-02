package com.quantavil.aniarc.core.data

import com.quantavil.aniarc.core.common.normalizeArticleUrl
import com.quantavil.aniarc.core.domain.model.DetailExtrasBundle
import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubIndex
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.DubStatus
import com.quantavil.aniarc.core.domain.model.ExternalIds
import com.quantavil.aniarc.core.domain.model.GenreCategory
import com.quantavil.aniarc.core.domain.model.GenreMediaPage
import com.quantavil.aniarc.core.domain.model.MalEntityDetail
import com.quantavil.aniarc.core.domain.model.MalEntityKind
import com.quantavil.aniarc.core.domain.model.MediaCharacter
import com.quantavil.aniarc.core.domain.model.MediaGenre
import com.quantavil.aniarc.core.domain.model.MediaKey
import com.quantavil.aniarc.core.domain.model.MediaReview
import com.quantavil.aniarc.core.domain.model.MediaScoreStats
import com.quantavil.aniarc.core.domain.model.MediaTag
import com.quantavil.aniarc.core.domain.model.MediaThemeSongs
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.core.domain.model.NewsArticle
import com.quantavil.aniarc.core.domain.model.NewsArticleDetail
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.capabilities
import com.quantavil.aniarc.core.domain.repository.DetailExtrasRepository
import com.quantavil.aniarc.core.domain.repository.DubRepository
import com.quantavil.aniarc.core.domain.repository.NewsRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.network.anilist.AniListGraphQlClient
import com.quantavil.aniarc.core.network.dub.DubInfoClient
import com.quantavil.aniarc.core.network.jikan.JikanApiClient
import com.quantavil.aniarc.core.network.mal.MalNewsClient
import io.github.reactivecircus.cache4k.Cache
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

/**
 * Single provider-routed [DetailExtrasRepository] codifying the Provider Priority Policy:
 * - MAL: Tenrai -> Jikan for community/themes/genres/entities; AniList trailer -> Tenrai -> Jikan for videos.
 * - AniList: AniList GraphQL first. Never silently falls back to MAL/Jikan for Reviews or Score Stats.
 *   Characters and Videos may fall back to Tenrai -> Jikan only on AniList failure when `malId` exists.
 *   Themes use Tenrai -> Jikan when `malId` exists, else return empty cleanly.
 */
@Singleton
class ProviderRoutedDetailExtrasRepository @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val aniListGraphQlClient: AniListGraphQlClient,
    private val jikanApiClient: JikanApiClient,
) : DetailExtrasRepository {

    private val failedDetailExtrasCache = Cache.Builder<String, Throwable>()
        .expireAfterWrite(DETAIL_EXTRAS_FAILURE_TTL)
        .maximumCacheSize(MAX_FAILED_DETAIL_EXTRAS_ENTRIES)
        .build()

    private suspend fun activeTracker(): TrackerProvider = preferencesRepository.currentPreferences?.activeTracker
        ?: preferencesRepository.preferences.first().activeTracker

    private fun resolveMalId(mediaKey: MediaKey, externalIds: ExternalIds): Int? = externalIds.malId?.takeIf { it > 0 }
        ?: mediaKey.malIdOrNull()

    private fun resolveAniListId(mediaKey: MediaKey, externalIds: ExternalIds): Int? = externalIds.anilistId?.takeIf { it > 0 }
        ?: mediaKey.anilistIdOrNull()

    private suspend fun fetchAniListDetailExtras(
        anilistId: Int?,
        malId: Int?,
        type: MediaType,
        forceRefresh: Boolean,
    ): Result<DetailExtrasBundle> {
        val cacheKey = "${type.name}:${anilistId ?: 0}:${malId ?: 0}"
        if (forceRefresh) {
            failedDetailExtrasCache.invalidate(cacheKey)
        } else {
            failedDetailExtrasCache.get(cacheKey)?.let { cachedError ->
                return Result.failure(cachedError)
            }
        }
        return aniListGraphQlClient.fetchDetailExtras(
            anilistId = anilistId,
            malId = malId,
            type = type,
            forceRefresh = forceRefresh,
        ).onFailure { error ->
            failedDetailExtrasCache.put(cacheKey, error)
        }
    }

    override suspend fun fetchReviews(
        mediaKey: MediaKey,
        externalIds: ExternalIds,
        type: MediaType,
        forceRefresh: Boolean,
    ): Result<List<MediaReview>> {
        val provider = activeTracker()
        val malId = resolveMalId(mediaKey, externalIds)
        val anilistId = resolveAniListId(mediaKey, externalIds)
        return when (provider) {
            TrackerProvider.MAL -> {
                if (malId == null) {
                    Result.success(emptyList())
                } else {
                    jikanApiClient.fetchReviews(malId, type, forceRefresh = forceRefresh)
                }
            }

            TrackerProvider.ANILIST -> {
                // Never fall back to MAL/Jikan reviews on AniList failure to avoid mixing community reviews.
                fetchAniListDetailExtras(
                    anilistId = anilistId,
                    malId = malId,
                    type = type,
                    forceRefresh = forceRefresh,
                ).map { it.reviews }
            }
        }
    }

    override suspend fun fetchCharacters(
        mediaKey: MediaKey,
        externalIds: ExternalIds,
        type: MediaType,
        forceRefresh: Boolean,
    ): Result<List<MediaCharacter>> {
        val provider = activeTracker()
        val malId = resolveMalId(mediaKey, externalIds)
        val anilistId = resolveAniListId(mediaKey, externalIds)
        return when (provider) {
            TrackerProvider.MAL -> {
                if (malId == null) {
                    Result.success(emptyList())
                } else {
                    jikanApiClient.fetchCharacters(malId, type, forceRefresh = forceRefresh)
                }
            }

            TrackerProvider.ANILIST -> {
                val primary = fetchAniListDetailExtras(
                    anilistId = anilistId,
                    malId = malId,
                    type = type,
                    forceRefresh = forceRefresh,
                ).map { it.characters }
                if (primary.isFailure && malId != null) {
                    jikanApiClient.fetchCharacters(malId, type, forceRefresh = forceRefresh)
                } else {
                    primary
                }
            }
        }
    }

    override suspend fun fetchScoreStats(
        mediaKey: MediaKey,
        externalIds: ExternalIds,
        type: MediaType,
        forceRefresh: Boolean,
    ): Result<MediaScoreStats> {
        val provider = activeTracker()
        val malId = resolveMalId(mediaKey, externalIds)
        val anilistId = resolveAniListId(mediaKey, externalIds)
        return when (provider) {
            TrackerProvider.MAL -> {
                if (malId == null) {
                    Result.failure(NoSuchElementException("MAL ID unavailable for score stats"))
                } else {
                    jikanApiClient.fetchScoreStats(malId, type, forceRefresh = forceRefresh)
                }
            }

            TrackerProvider.ANILIST -> {
                // Never fall back to MAL/Jikan score distributions on AniList failure.
                fetchAniListDetailExtras(
                    anilistId = anilistId,
                    malId = malId,
                    type = type,
                    forceRefresh = forceRefresh,
                ).map { it.scoreStats }
            }
        }
    }

    override suspend fun fetchVideos(
        mediaKey: MediaKey,
        externalIds: ExternalIds,
        mediaType: MediaType,
        forceRefresh: Boolean,
    ): Result<List<MediaVideo>> {
        val provider = activeTracker()
        val malId = resolveMalId(mediaKey, externalIds)
        val anilistId = resolveAniListId(mediaKey, externalIds)
        return when (provider) {
            TrackerProvider.MAL -> {
                val anilistTrailer = aniListGraphQlClient.fetchTrailer(
                    anilistId = anilistId,
                    malId = malId,
                    type = mediaType,
                    forceRefresh = forceRefresh,
                ).getOrNull()
                if (!anilistTrailer.isNullOrEmpty()) {
                    Result.success(anilistTrailer)
                } else if (malId != null) {
                    jikanApiClient.fetchVideos(malId, forceRefresh = forceRefresh)
                } else {
                    Result.success(emptyList())
                }
            }

            TrackerProvider.ANILIST -> {
                val primary = fetchAniListDetailExtras(
                    anilistId = anilistId,
                    malId = malId,
                    type = mediaType,
                    forceRefresh = forceRefresh,
                ).map { it.videos }
                if (primary.isFailure && malId != null) {
                    jikanApiClient.fetchVideos(malId, forceRefresh = forceRefresh)
                } else {
                    primary
                }
            }
        }
    }

    override suspend fun fetchTags(
        mediaKey: MediaKey,
        externalIds: ExternalIds,
        type: MediaType,
        forceRefresh: Boolean,
    ): Result<List<MediaTag>> {
        val provider = activeTracker()
        val malId = resolveMalId(mediaKey, externalIds)
        val anilistId = resolveAniListId(mediaKey, externalIds)
        return when (provider) {
            TrackerProvider.MAL -> Result.success(emptyList())

            TrackerProvider.ANILIST -> fetchAniListDetailExtras(
                anilistId = anilistId,
                malId = malId,
                type = type,
                forceRefresh = forceRefresh,
            ).map { it.tags }
        }
    }

    override suspend fun fetchThemes(
        mediaKey: MediaKey,
        externalIds: ExternalIds,
        mediaType: MediaType,
        forceRefresh: Boolean,
    ): Result<MediaThemeSongs> {
        val malId = resolveMalId(mediaKey, externalIds) ?: return Result.success(MediaThemeSongs())
        return jikanApiClient.fetchThemes(malId, forceRefresh = forceRefresh)
    }

    override suspend fun fetchGenres(type: MediaType, category: GenreCategory, forceRefresh: Boolean): Result<List<MediaGenre>> =
        when (activeTracker()) {
            TrackerProvider.MAL -> jikanApiClient.fetchGenres(
                type = type,
                category = category,
                forceRefresh = forceRefresh,
            )

            TrackerProvider.ANILIST -> aniListGraphQlClient.fetchGenres(
                category = category,
                forceRefresh = forceRefresh,
                type = type,
            )
        }

    override suspend fun fetchMediaByGenre(
        type: MediaType,
        genreKey: String,
        page: Int,
        orderBy: String,
        allowNsfw: Boolean,
        forceRefresh: Boolean,
    ): Result<GenreMediaPage> = when (activeTracker()) {
        TrackerProvider.MAL -> {
            val numericId = genreKey.trim().toIntOrNull()
            if (numericId == null || numericId <= 0) {
                Result.success(GenreMediaPage(items = emptyList(), hasNextPage = false, currentPage = page.coerceAtLeast(1)))
            } else {
                jikanApiClient.fetchMediaByGenre(
                    type = type,
                    genreId = numericId,
                    page = page,
                    orderBy = orderBy,
                    allowNsfw = allowNsfw,
                    forceRefresh = forceRefresh,
                )
            }
        }

        TrackerProvider.ANILIST -> aniListGraphQlClient.fetchMediaByGenre(
            type = type,
            genreKey = genreKey,
            page = page,
            orderBy = orderBy,
            allowNsfw = allowNsfw,
            forceRefresh = forceRefresh,
        )
    }

    override suspend fun fetchEntityDetail(
        kind: MalEntityKind,
        malId: Int,
        fallbackName: String,
        forceRefresh: Boolean,
    ): Result<MalEntityDetail> {
        if (malId <= 0) {
            return Result.failure(IllegalArgumentException("Valid MAL entity ID is required"))
        }
        return jikanApiClient.fetchEntityDetail(
            kind = kind,
            malId = malId,
            fallbackName = fallbackName,
            forceRefresh = forceRefresh,
        )
    }

    private companion object {
        val DETAIL_EXTRAS_FAILURE_TTL = 15.seconds
        const val MAX_FAILED_DETAIL_EXTRAS_ENTRIES = 64L
    }
}

@Singleton
class DefaultNewsRepository @Inject constructor(
    private val malNewsClient: MalNewsClient,
    private val preferencesRepository: PreferencesRepository,
) : NewsRepository {

    override suspend fun fetchNews(limit: Int): Result<List<NewsArticle>> {
        val activeTracker = preferencesRepository.currentPreferences?.activeTracker
            ?: preferencesRepository.preferences.first().activeTracker
        if (!activeTracker.capabilities.supportsNativeNews) {
            return Result.success(emptyList())
        }
        return malNewsClient.fetchNews(limit)
    }

    override suspend fun fetchArticleDetail(
        url: String,
        fallbackTitle: String,
        fallbackSummary: String,
        fallbackImageUrl: String?,
        fallbackPublishedAt: String?,
        forceRefresh: Boolean,
    ): Result<NewsArticleDetail> {
        val normalizedUrl = normalizeArticleUrl(url)
        return malNewsClient.fetchArticleDetail(
            url = normalizedUrl,
            forceRefresh = forceRefresh,
        ).map { detail ->
            detail.copy(
                title = detail.title?.takeIf { it.isNotBlank() } ?: fallbackTitle.takeIf { it.isNotBlank() },
                heroImageUrl = detail.heroImageUrl?.takeIf { it.isNotBlank() } ?: fallbackImageUrl,
                publishedLabel = detail.publishedLabel?.takeIf { it.isNotBlank() } ?: fallbackPublishedAt,
            )
        }
    }
}

@Singleton
class DefaultDubRepository @Inject constructor(private val dubInfoClient: DubInfoClient) : DubRepository {

    override fun observeDubIndex(): Flow<DubIndex> = dubInfoClient.dubIndex

    override suspend fun ensureLoaded(language: DubLanguage, confidence: DubConfidence) {
        dubInfoClient.ensureLoaded(language, confidence)
    }

    override suspend fun statusFor(malId: Int, type: MediaType, language: DubLanguage, confidence: DubConfidence): DubStatus {
        dubInfoClient.ensureLoaded(language, confidence)
        return dubInfoClient.dubIndex.value.statusFor(malId, type, language, confidence)
    }
}
