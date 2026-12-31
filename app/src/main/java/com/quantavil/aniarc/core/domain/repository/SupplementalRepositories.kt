package com.quantavil.aniarc.core.domain.repository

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
import kotlinx.coroutines.flow.Flow

interface DetailExtrasRepository {
    suspend fun fetchReviews(
        malId: Int,
        type: MediaType,
        forceRefresh: Boolean = false,
    ): Result<List<MediaReview>>

    suspend fun fetchCharacters(
        malId: Int,
        type: MediaType,
        forceRefresh: Boolean = false,
    ): Result<List<MediaCharacter>>

    suspend fun fetchScoreStats(
        malId: Int,
        type: MediaType,
        forceRefresh: Boolean = false,
    ): Result<MediaScoreStats>

    suspend fun fetchVideos(
        malId: Int,
        mediaType: MediaType = MediaType.ANIME,
        forceRefresh: Boolean = false,
    ): Result<List<MediaVideo>>

    suspend fun fetchThemes(
        malId: Int,
        mediaType: MediaType = MediaType.ANIME,
        forceRefresh: Boolean = false,
    ): Result<MediaThemeSongs>

    suspend fun fetchExternalLinks(
        malId: Int,
        type: MediaType,
        forceRefresh: Boolean = false,
    ): Result<List<ExternalMediaLink>>

    suspend fun fetchTopOna(
        limit: Int = 25,
        forceRefresh: Boolean = false,
    ): Result<List<MediaItem>>

    suspend fun fetchGenres(
        type: MediaType,
        category: GenreCategory = GenreCategory.GENRES,
        forceRefresh: Boolean = false,
    ): Result<List<MediaGenre>>

    suspend fun fetchMediaByGenre(
        type: MediaType,
        genreId: Int,
        page: Int = 1,
        orderBy: String = "members",
        allowNsfw: Boolean = true,
        forceRefresh: Boolean = false,
    ): Result<GenreMediaPage>

    suspend fun fetchEntityDetail(
        kind: MalEntityKind,
        malId: Int,
        fallbackName: String = "",
        forceRefresh: Boolean = false,
    ): Result<MalEntityDetail>
}

interface NewsRepository {
    suspend fun fetchNews(limit: Int = 15): Result<List<NewsArticle>>

    suspend fun fetchArticleDetail(
        url: String,
        fallbackTitle: String = "",
        fallbackSummary: String = "",
        fallbackImageUrl: String? = null,
        fallbackPublishedAt: String? = null,
        forceRefresh: Boolean = false,
    ): Result<NewsArticleDetail>
}

interface DubRepository {
    fun observeDubIndex(): Flow<DubIndex>

    suspend fun ensureLoaded(language: DubLanguage, confidence: DubConfidence)

    suspend fun statusFor(
        malId: Int,
        type: MediaType,
        language: DubLanguage,
        confidence: DubConfidence,
    ): DubStatus
}
