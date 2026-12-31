package com.quantavil.aniarc.feature.detail

import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.repository.DetailExtrasRepository
import com.quantavil.aniarc.core.domain.repository.DubRepository
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/**
 * Coordinates Waves 1-3 supplemental loading (reviews, characters, score distribution,
 * videos, themes, external links) and dub badge observation for a single detail destination.
 */
class DetailSupplementalLoader @Inject constructor(
    private val detailExtrasRepository: DetailExtrasRepository,
    private val dubRepository: DubRepository,
) {
    private var dubJob: Job? = null
    private var supplementalWaveJob: Job? = null
    private var reviewsJob: Job? = null
    private var charactersJob: Job? = null
    private var mediaStatsWaveJob: Job? = null
    private var scoreStatsJob: Job? = null
    private var videosJob: Job? = null
    private var themesJob: Job? = null
    private var externalLinksJob: Job? = null
    private var dubRequestedKey: Triple<DetailKey, DubLanguage, DubConfidence>? = null

    private var waveGeneration: Long = 0L

    fun cancelAll() {
        dubJob?.cancel()
        dubRequestedKey = null
        cancelSupplementalJobs()
    }

    fun cancelSupplementalJobs() {
        waveGeneration++
        supplementalWaveJob?.cancel()
        reviewsJob?.cancel()
        charactersJob?.cancel()
        mediaStatsWaveJob?.cancel()
        scoreStatsJob?.cancel()
        videosJob?.cancel()
        themesJob?.cancel()
        externalLinksJob?.cancel()
    }

    fun syncDubStatus(
        scope: CoroutineScope,
        key: DetailKey,
        showDubBadge: Boolean,
        language: DubLanguage,
        confidence: DubConfidence,
        forceReload: Boolean,
        uiState: MutableStateFlow<DetailUiState>,
    ) {
        if (!showDubBadge || key.mediaType != MediaType.ANIME) {
            dubJob?.cancel()
            dubRequestedKey = null
            return
        }
        val desiredDubKey = Triple(key, language, confidence)
        if (!forceReload && dubRequestedKey == desiredDubKey) return
        dubRequestedKey = desiredDubKey
        dubJob?.cancel()
        dubJob = scope.launch {
            runCatchingNonCancel {
                dubRepository.ensureLoaded(
                    language = language,
                    confidence = confidence,
                )
            }.onFailure { e ->
                Timber.w(e, "Failed to load dub info for %s %d", key.mediaType, key.malId)
            }
            dubRepository.observeDubIndex().collect { index ->
                uiState.update { state ->
                    state.copy(dubStatus = index.statusFor(key.malId, key.mediaType))
                }
            }
        }
    }

    fun startProgressiveLoad(
        scope: CoroutineScope,
        key: DetailKey,
        uiState: MutableStateFlow<DetailUiState>,
    ) {
        val snapshot = uiState.value
        val isAnime = key.mediaType == MediaType.ANIME

        val needReviews = !snapshot.reviewsLoaded && !snapshot.isReviewsLoading
        val needCharacters = !snapshot.charactersLoaded && !snapshot.isCharactersLoading
        val needScores = !snapshot.scoreStatsLoaded && !snapshot.isScoreStatsLoading
        val needVideos = isAnime && !snapshot.videosLoaded && !snapshot.isVideosLoading
        val needThemes = isAnime && !snapshot.themesLoaded && !snapshot.isThemesLoading
        val needLinks = !snapshot.externalLinksLoaded && !snapshot.isExternalLinksLoading

        if (!isAnime) {
            markNonAnimeFieldsLoaded(uiState)
        }

        if (!needReviews && !needCharacters && !needScores && !needVideos && !needThemes && !needLinks) return

        // Mark queued sections loading upfront so fast-scrolling users see skeletons instead of empty states.
        uiState.update { state ->
            state.copy(
                isReviewsLoading = state.isReviewsLoading || needReviews,
                reviewsError = if (needReviews) null else state.reviewsError,
                isCharactersLoading = state.isCharactersLoading || needCharacters,
                charactersError = if (needCharacters) null else state.charactersError,
                isScoreStatsLoading = state.isScoreStatsLoading || needScores,
                scoreStatsError = if (needScores) null else state.scoreStatsError,
                isVideosLoading = state.isVideosLoading || needVideos,
                videosError = if (needVideos) null else state.videosError,
                isThemesLoading = state.isThemesLoading || needThemes,
                themesError = if (needThemes) null else state.themesError,
                isExternalLinksLoading = state.isExternalLinksLoading || needLinks,
                externalLinksError = if (needLinks) null else state.externalLinksError,
            )
        }

        supplementalWaveJob?.cancel()
        val generation = ++waveGeneration
        supplementalWaveJob = scope.launch {
            var completed = false
            try {
                // Wave 1 (2 concurrent requests matching the rate limiter): Reviews + Characters.
                if (needReviews || needCharacters) {
                    coroutineScope {
                        val r = if (needReviews) async { fetchReviews(key, uiState) } else null
                        val c = if (needCharacters) async { fetchCharacters(key, uiState) } else null
                        r?.await()
                        c?.await()
                    }
                    delay(WAVE_DELAY_MS)
                }
                // Wave 2: Score distribution + Videos (anime only).
                if (needScores || needVideos) {
                    coroutineScope {
                        val s = if (needScores) async { fetchScoreStats(key, uiState) } else null
                        val v = if (needVideos) async { fetchVideos(key, uiState) } else null
                        s?.await()
                        v?.await()
                    }
                    delay(WAVE_DELAY_MS)
                }
                // Wave 3: Theme songs (anime only) + External links.
                if (needThemes || needLinks) {
                    coroutineScope {
                        val t = if (needThemes) async { fetchThemes(key, uiState) } else null
                        val l = if (needLinks) async { fetchExternalLinks(key, uiState) } else null
                        t?.await()
                        l?.await()
                    }
                }
                completed = true
            } finally {
                if (!completed && generation == waveGeneration) {
                    uiState.update { state ->
                        state.copy(
                            isReviewsLoading = false,
                            isCharactersLoading = false,
                            isScoreStatsLoading = false,
                            isVideosLoading = false,
                            isThemesLoading = false,
                            isExternalLinksLoading = false,
                        )
                    }
                }
            }
        }
    }

    fun loadReviewsIfNeeded(
        scope: CoroutineScope,
        key: DetailKey,
        force: Boolean,
        uiState: MutableStateFlow<DetailUiState>,
    ) {
        val snapshot = uiState.value
        if (!force && (snapshot.reviewsLoaded || snapshot.isReviewsLoading)) return
        reviewsJob?.cancel()
        reviewsJob = scope.launch {
            fetchReviews(key, uiState)
        }
    }

    fun loadCharactersIfNeeded(
        scope: CoroutineScope,
        key: DetailKey,
        force: Boolean,
        uiState: MutableStateFlow<DetailUiState>,
    ) {
        val snapshot = uiState.value
        if (!force && (snapshot.charactersLoaded || snapshot.isCharactersLoading)) return
        charactersJob?.cancel()
        charactersJob = scope.launch {
            fetchCharacters(key, uiState)
        }
    }

    fun loadMediaStatsIfNeeded(
        scope: CoroutineScope,
        key: DetailKey,
        onlyFailed: Boolean,
        uiState: MutableStateFlow<DetailUiState>,
    ) {
        val snapshot = uiState.value
        val isAnime = key.mediaType == MediaType.ANIME

        val needScores = !snapshot.scoreStatsLoaded && !snapshot.isScoreStatsLoading &&
            (!onlyFailed || snapshot.scoreStatsError != null)
        val needVideos = isAnime && !snapshot.videosLoaded && !snapshot.isVideosLoading &&
            (!onlyFailed || snapshot.videosError != null)
        val needThemes = isAnime && !snapshot.themesLoaded && !snapshot.isThemesLoading &&
            (!onlyFailed || snapshot.themesError != null)
        val needLinks = !snapshot.externalLinksLoaded && !snapshot.isExternalLinksLoading &&
            (!onlyFailed || snapshot.externalLinksError != null)

        if (!isAnime) {
            markNonAnimeFieldsLoaded(uiState)
        }

        if (!needScores && !needVideos && !needThemes && !needLinks) return

        mediaStatsWaveJob?.cancel()
        mediaStatsWaveJob = scope.launch {
            // Wave 1 (max 2 concurrent requests for the rate limiter)
            if (needScores || needVideos) {
                coroutineScope {
                    val s = if (needScores) async { fetchScoreStats(key, uiState) } else null
                    val v = if (needVideos) async { fetchVideos(key, uiState) } else null
                    s?.await()
                    v?.await()
                }
            }
            // Wave 2 (max 2 concurrent requests)
            if (needThemes || needLinks) {
                coroutineScope {
                    val t = if (needThemes) async { fetchThemes(key, uiState) } else null
                    val l = if (needLinks) async { fetchExternalLinks(key, uiState) } else null
                    t?.await()
                    l?.await()
                }
            }
        }
    }

    fun retryScoreStats(
        scope: CoroutineScope,
        key: DetailKey,
        uiState: MutableStateFlow<DetailUiState>,
    ) {
        if (uiState.value.isScoreStatsLoading) return
        scoreStatsJob?.cancel()
        scoreStatsJob = scope.launch {
            fetchScoreStats(key, uiState)
        }
    }

    fun retryVideos(
        scope: CoroutineScope,
        key: DetailKey,
        uiState: MutableStateFlow<DetailUiState>,
    ) {
        if (key.mediaType != MediaType.ANIME || uiState.value.isVideosLoading) return
        videosJob?.cancel()
        videosJob = scope.launch {
            fetchVideos(key, uiState)
        }
    }

    fun retryThemes(
        scope: CoroutineScope,
        key: DetailKey,
        uiState: MutableStateFlow<DetailUiState>,
    ) {
        if (key.mediaType != MediaType.ANIME || uiState.value.isThemesLoading) return
        themesJob?.cancel()
        themesJob = scope.launch {
            fetchThemes(key, uiState)
        }
    }

    fun retryExternalLinks(
        scope: CoroutineScope,
        key: DetailKey,
        uiState: MutableStateFlow<DetailUiState>,
    ) {
        if (uiState.value.isExternalLinksLoading) return
        externalLinksJob?.cancel()
        externalLinksJob = scope.launch {
            fetchExternalLinks(key, uiState)
        }
    }

    private fun markNonAnimeFieldsLoaded(uiState: MutableStateFlow<DetailUiState>) {
        uiState.update {
            it.copy(
                videos = persistentListOf(),
                isVideosLoading = false,
                videosError = null,
                videosLoaded = true,
                themes = null,
                isThemesLoading = false,
                themesError = null,
                themesLoaded = true,
            )
        }
    }

    private suspend fun fetchReviews(
        key: DetailKey,
        uiState: MutableStateFlow<DetailUiState>,
    ) {
        uiState.update { it.copy(isReviewsLoading = true, reviewsError = null) }
        var finished = false
        try {
            detailExtrasRepository.fetchReviews(key.malId, key.mediaType)
                .onSuccess { list ->
                    finished = true
                    uiState.update {
                        it.copy(
                            reviews = list.toImmutableList(),
                            isReviewsLoading = false,
                            reviewsError = null,
                            reviewsLoaded = true,
                        )
                    }
                }
                .onFailure { throwable ->
                    finished = true
                    uiState.update {
                        it.copy(
                            isReviewsLoading = false,
                            reviewsError = throwable.message ?: "Unable to load reviews",
                        )
                    }
                }
        } finally {
            if (!finished) {
                uiState.update { it.copy(isReviewsLoading = false) }
            }
        }
    }

    private suspend fun fetchCharacters(
        key: DetailKey,
        uiState: MutableStateFlow<DetailUiState>,
    ) {
        uiState.update { it.copy(isCharactersLoading = true, charactersError = null) }
        var finished = false
        try {
            detailExtrasRepository.fetchCharacters(key.malId, key.mediaType)
                .onSuccess { list ->
                    finished = true
                    uiState.update {
                        it.copy(
                            characters = list.toImmutableList(),
                            isCharactersLoading = false,
                            charactersError = null,
                            charactersLoaded = true,
                        )
                    }
                }
                .onFailure { throwable ->
                    finished = true
                    uiState.update {
                        it.copy(
                            isCharactersLoading = false,
                            charactersError = throwable.message ?: "Unable to load characters",
                        )
                    }
                }
        } finally {
            if (!finished) {
                uiState.update { it.copy(isCharactersLoading = false) }
            }
        }
    }

    private suspend fun fetchScoreStats(
        key: DetailKey,
        uiState: MutableStateFlow<DetailUiState>,
    ) {
        uiState.update { it.copy(isScoreStatsLoading = true, scoreStatsError = null) }
        var finished = false
        try {
            detailExtrasRepository.fetchScoreStats(key.malId, key.mediaType)
                .onSuccess { stats ->
                    finished = true
                    uiState.update { state ->
                        val existing = state.scoreStats
                        val hasJikanStatusCounts = (stats.watching + stats.completed + stats.onHold + stats.dropped + stats.planToWatch) > 0
                        val mergedStats = if (!hasJikanStatusCounts && existing != null) {
                            stats.copy(
                                watching = existing.watching,
                                completed = existing.completed,
                                onHold = existing.onHold,
                                dropped = existing.dropped,
                                planToWatch = existing.planToWatch,
                                total = maxOf(stats.total, existing.total),
                            )
                        } else {
                            stats
                        }
                        state.copy(
                            scoreStats = mergedStats,
                            isScoreStatsLoading = false,
                            scoreStatsError = null,
                            scoreStatsLoaded = true,
                        )
                    }
                }
                .onFailure { throwable ->
                    finished = true
                    uiState.update {
                        it.copy(
                            isScoreStatsLoading = false,
                            scoreStatsError = throwable.message ?: "Unable to load score distribution",
                        )
                    }
                }
        } finally {
            if (!finished) {
                uiState.update { it.copy(isScoreStatsLoading = false) }
            }
        }
    }

    private suspend fun fetchVideos(
        key: DetailKey,
        uiState: MutableStateFlow<DetailUiState>,
    ) {
        uiState.update { it.copy(isVideosLoading = true, videosError = null) }
        var finished = false
        try {
            detailExtrasRepository.fetchVideos(key.malId, key.mediaType)
                .onSuccess { videos ->
                    finished = true
                    uiState.update {
                        it.copy(
                            videos = videos.toImmutableList(),
                            isVideosLoading = false,
                            videosError = null,
                            videosLoaded = true,
                        )
                    }
                }
                .onFailure { throwable ->
                    finished = true
                    uiState.update {
                        it.copy(
                            isVideosLoading = false,
                            videosError = throwable.message ?: "Unable to load videos",
                        )
                    }
                }
        } finally {
            if (!finished) {
                uiState.update { it.copy(isVideosLoading = false) }
            }
        }
    }

    private suspend fun fetchThemes(
        key: DetailKey,
        uiState: MutableStateFlow<DetailUiState>,
    ) {
        uiState.update { it.copy(isThemesLoading = true, themesError = null) }
        var finished = false
        try {
            detailExtrasRepository.fetchThemes(key.malId, key.mediaType)
                .onSuccess { themes ->
                    finished = true
                    uiState.update {
                        it.copy(
                            themes = themes,
                            isThemesLoading = false,
                            themesError = null,
                            themesLoaded = true,
                        )
                    }
                }
                .onFailure { throwable ->
                    finished = true
                    uiState.update {
                        it.copy(
                            isThemesLoading = false,
                            themesError = throwable.message ?: "Unable to load theme songs",
                        )
                    }
                }
        } finally {
            if (!finished) {
                uiState.update { it.copy(isThemesLoading = false) }
            }
        }
    }

    private suspend fun fetchExternalLinks(
        key: DetailKey,
        uiState: MutableStateFlow<DetailUiState>,
    ) {
        uiState.update { it.copy(isExternalLinksLoading = true, externalLinksError = null) }
        var finished = false
        try {
            detailExtrasRepository.fetchExternalLinks(key.malId, key.mediaType)
                .onSuccess { links ->
                    finished = true
                    uiState.update {
                        it.copy(
                            externalLinks = links.toImmutableList(),
                            isExternalLinksLoading = false,
                            externalLinksError = null,
                            externalLinksLoaded = true,
                        )
                    }
                }
                .onFailure { throwable ->
                    finished = true
                    uiState.update {
                        it.copy(
                            isExternalLinksLoading = false,
                            externalLinksError = throwable.message ?: "Unable to load external links",
                        )
                    }
                }
        } finally {
            if (!finished) {
                uiState.update { it.copy(isExternalLinksLoading = false) }
            }
        }
    }

    private companion object {
        const val WAVE_DELAY_MS = 120L
    }
}
