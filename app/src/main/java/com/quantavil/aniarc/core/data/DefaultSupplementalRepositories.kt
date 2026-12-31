package com.quantavil.aniarc.core.data

import com.quantavil.aniarc.core.common.normalizeArticleUrl
import com.quantavil.aniarc.core.domain.fake.FakeDetailExtras
import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubIndex
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.DubStatus
import com.quantavil.aniarc.core.domain.model.ExternalMediaLink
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
import com.quantavil.aniarc.core.domain.model.NewsArticle
import com.quantavil.aniarc.core.domain.model.NewsArticleDetail
import com.quantavil.aniarc.core.domain.repository.DetailExtrasRepository
import com.quantavil.aniarc.core.domain.repository.DubRepository
import com.quantavil.aniarc.core.domain.repository.NewsRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.network.dub.DubInfoClient
import com.quantavil.aniarc.core.network.jikan.JikanApiClient
import com.quantavil.aniarc.core.network.mal.MalNewsClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultDetailExtrasRepository @Inject constructor(
    private val jikanApiClient: JikanApiClient,
    private val preferencesRepository: PreferencesRepository,
) : DetailExtrasRepository {

    private suspend fun isDemoMode(): Boolean = preferencesRepository.currentPreferences?.useDemoMode
        ?: preferencesRepository.preferences.first().useDemoMode

    private suspend fun allowNsfw(): Boolean = preferencesRepository.currentPreferences?.allowNsfw
        ?: preferencesRepository.preferences.first().allowNsfw

    override suspend fun fetchReviews(
        malId: Int,
        type: MediaType,
        forceRefresh: Boolean,
    ): Result<List<MediaReview>> = if (isDemoMode()) {
        Result.success(FakeDetailExtras.reviewsFor(malId, type))
    } else {
        jikanApiClient.fetchReviews(malId, type, forceRefresh = forceRefresh)
    }

    override suspend fun fetchCharacters(
        malId: Int,
        type: MediaType,
        forceRefresh: Boolean,
    ): Result<List<MediaCharacter>> = if (isDemoMode()) {
        Result.success(FakeDetailExtras.charactersFor(malId, type))
    } else {
        jikanApiClient.fetchCharacters(malId, type, forceRefresh = forceRefresh)
    }

    override suspend fun fetchScoreStats(
        malId: Int,
        type: MediaType,
        forceRefresh: Boolean,
    ): Result<MediaScoreStats> = if (isDemoMode()) {
        Result.success(FakeDetailExtras.scoreStatsFor(malId, type))
    } else {
        jikanApiClient.fetchScoreStats(malId, type, forceRefresh = forceRefresh)
    }

    override suspend fun fetchVideos(
        malId: Int,
        mediaType: MediaType,
        forceRefresh: Boolean,
    ): Result<List<MediaVideo>> = if (isDemoMode()) {
        Result.success(
            if (mediaType == MediaType.ANIME) FakeDetailExtras.videosFor(malId, mediaType) else emptyList(),
        )
    } else {
        jikanApiClient.fetchVideos(malId, forceRefresh = forceRefresh)
    }

    override suspend fun fetchThemes(
        malId: Int,
        mediaType: MediaType,
        forceRefresh: Boolean,
    ): Result<MediaThemeSongs> = if (isDemoMode()) {
        Result.success(
            if (mediaType == MediaType.ANIME) {
                FakeDetailExtras.themesFor(malId, mediaType)
            } else {
                MediaThemeSongs()
            },
        )
    } else {
        jikanApiClient.fetchThemes(malId, forceRefresh = forceRefresh)
    }

    override suspend fun fetchExternalLinks(
        malId: Int,
        type: MediaType,
        forceRefresh: Boolean,
    ): Result<List<ExternalMediaLink>> = if (isDemoMode()) {
        Result.success(FakeDetailExtras.externalLinksFor(malId, type))
    } else {
        jikanApiClient.fetchExternalLinks(malId, type, forceRefresh = forceRefresh)
    }

    override suspend fun fetchTopOna(
        limit: Int,
        forceRefresh: Boolean,
    ): Result<List<MediaItem>> = if (isDemoMode()) {
        Result.success(emptyList())
    } else {
        jikanApiClient.fetchTopOna(
            limit = limit,
            allowNsfw = allowNsfw(),
            forceRefresh = forceRefresh,
        )
    }

    override suspend fun fetchGenres(
        type: MediaType,
        category: GenreCategory,
        forceRefresh: Boolean,
    ): Result<List<MediaGenre>> = if (isDemoMode()) {
        Result.success(FakeDetailExtras.genresFor(type, category))
    } else {
        jikanApiClient.fetchGenres(
            type = type,
            category = category,
            forceRefresh = forceRefresh,
        )
    }

    override suspend fun fetchMediaByGenre(
        type: MediaType,
        genreId: Int,
        page: Int,
        orderBy: String,
        allowNsfw: Boolean,
        forceRefresh: Boolean,
    ): Result<GenreMediaPage> = if (isDemoMode()) {
        Result.success(
            FakeDetailExtras.mediaByGenre(
                type = type,
                genreId = genreId,
                page = page,
                orderBy = orderBy,
                allowNsfw = allowNsfw,
            ),
        )
    } else {
        jikanApiClient.fetchMediaByGenre(
            type = type,
            genreId = genreId,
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
    ): Result<MalEntityDetail> = if (isDemoMode()) {
        Result.success(FakeDetailExtras.entityDetailFor(kind, malId, fallbackName))
    } else {
        jikanApiClient.fetchEntityDetail(
            kind = kind,
            malId = malId,
            fallbackName = fallbackName,
            forceRefresh = forceRefresh,
        )
    }
}

@Singleton
class DefaultNewsRepository @Inject constructor(
    private val malNewsClient: MalNewsClient,
    private val preferencesRepository: PreferencesRepository,
) : NewsRepository {

    private suspend fun isDemoMode(): Boolean = preferencesRepository.currentPreferences?.useDemoMode
        ?: preferencesRepository.preferences.first().useDemoMode

    override suspend fun fetchNews(limit: Int): Result<List<NewsArticle>> = if (isDemoMode()) {
        Result.success(FakeDetailExtras.newsArticles().take(limit.coerceAtLeast(0)))
    } else {
        malNewsClient.fetchNews(limit)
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
        return if (isDemoMode()) {
            Result.success(
                FakeDetailExtras.demoArticleDetail(
                    url = normalizedUrl,
                    title = fallbackTitle,
                    summary = fallbackSummary,
                    imageUrl = fallbackImageUrl,
                    publishedAt = fallbackPublishedAt,
                ),
            )
        } else {
            malNewsClient.fetchArticleDetail(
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
}

@Singleton
class DefaultDubRepository @Inject constructor(
    private val dubInfoClient: DubInfoClient,
    private val preferencesRepository: PreferencesRepository,
) : DubRepository {

    override fun observeDubIndex(): Flow<DubIndex> = combine(
        preferencesRepository.preferences.map { it.useDemoMode }.distinctUntilChanged(),
        dubInfoClient.dubIndex,
    ) { useDemo, liveIndex ->
        if (useDemo) FakeDetailExtras.demoDubIndex() else liveIndex
    }.distinctUntilChanged()

    override suspend fun ensureLoaded(language: DubLanguage, confidence: DubConfidence) {
        val useDemo = preferencesRepository.currentPreferences?.useDemoMode
            ?: preferencesRepository.preferences.first().useDemoMode
        if (!useDemo) {
            dubInfoClient.ensureLoaded(language, confidence)
        }
    }

    override suspend fun statusFor(
        malId: Int,
        type: MediaType,
        language: DubLanguage,
        confidence: DubConfidence,
    ): DubStatus {
        val useDemo = preferencesRepository.currentPreferences?.useDemoMode
            ?: preferencesRepository.preferences.first().useDemoMode
        if (useDemo) {
            return FakeDetailExtras.demoDubIndex().statusFor(malId, type)
        }
        dubInfoClient.ensureLoaded(language, confidence)
        return dubInfoClient.dubIndex.value.statusFor(malId, type)
    }
}
