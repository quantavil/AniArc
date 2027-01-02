package com.quantavil.aniarc.feature.detail

import androidx.annotation.StringRes
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.DubStatus
import com.quantavil.aniarc.core.domain.model.MediaKey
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/**
 * Coordinates Waves 1-3 supplemental loading (reviews, characters, score distribution,
 * videos, themes) and dub badge observation for a single detail destination.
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
        if (!showDubBadge || key.mediaType != MediaType.ANIME || !key.hasMalId) {
            dubJob?.cancel()
            dubRequestedKey = null
            uiState.update { state -> state.copy(dubStatus = DubStatus.UNKNOWN) }
            return
        }
        val desiredDubKey = Triple(key, language, confidence)
        if (!forceReload && dubRequestedKey == desiredDubKey) return
        dubRequestedKey = desiredDubKey
        dubJob?.cancel()
        dubJob = scope.launch {
            var retryDelayMs = DUB_RETRY_INITIAL_MS
            var attempts = 0
            var ready = false
            while (isActive && !ready && attempts < MAX_DUB_RETRY_ATTEMPTS) {
                attempts += 1
                runCatchingNonCancel {
                    dubRepository.ensureLoaded(
                        language = language,
                        confidence = confidence,
                    )
                }.onFailure { e ->
                    Timber.w(e, "Failed to load dub info for %s %d", key.mediaType, key.malId)
                }
                val index = dubRepository.observeDubIndex().first()
                ready = index.loaded && index.language == language && index.confidence == confidence
                if (!ready && attempts < MAX_DUB_RETRY_ATTEMPTS) {
                    delay(retryDelayMs)
                    retryDelayMs = (retryDelayMs * 2L).coerceAtMost(DUB_RETRY_MAX_MS)
                }
            }
            dubRepository.observeDubIndex().collect { index ->
                uiState.update { state ->
                    state.copy(dubStatus = index.statusFor(key.malId, key.mediaType, language, confidence))
                }
            }
        }
    }

    fun startProgressiveLoad(scope: CoroutineScope, key: DetailKey, uiState: MutableStateFlow<DetailUiState>) {
        if (!key.hasAnyProviderId) {
            markAllSupplementalLoaded(uiState)
            return
        }
        val snapshot = uiState.value
        val isAnime = key.mediaType == MediaType.ANIME

        val needReviews = !snapshot.reviewsLoaded && !snapshot.isReviewsLoading
        val needCharacters = !snapshot.charactersLoaded && !snapshot.isCharactersLoading
        val needScores = !snapshot.scoreStatsLoaded && !snapshot.isScoreStatsLoading
        val needVideos = isAnime && !snapshot.videosLoaded && !snapshot.isVideosLoading
        val needThemes = isAnime && !snapshot.themesLoaded && !snapshot.isThemesLoading
        val needTags = !snapshot.mediaTagsLoaded

        if (!isAnime) {
            markNonAnimeFieldsLoaded(uiState)
        }

        val hasMissingSections = listOf(needReviews, needCharacters, needScores, needVideos, needThemes, needTags).any { it }
        if (!hasMissingSections) return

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
                // Wave 3: Theme songs (anime only) + community tags (reuses cached AniList bundle).
                if (needThemes) {
                    fetchThemes(key, uiState)
                }
                if (needTags) {
                    fetchTags(key, uiState)
                }
                completed = true
            } finally {
                if (!completed && generation == waveGeneration) {
                    uiState.update { state ->
                        state.copy(
                            isReviewsLoading = if (needReviews) false else state.isReviewsLoading,
                            isCharactersLoading = if (needCharacters) false else state.isCharactersLoading,
                            isScoreStatsLoading = if (needScores) false else state.isScoreStatsLoading,
                            isVideosLoading = if (needVideos) false else state.isVideosLoading,
                            isThemesLoading = if (needThemes) false else state.isThemesLoading,
                        )
                    }
                }
            }
        }
    }

    fun loadReviewsIfNeeded(scope: CoroutineScope, key: DetailKey, force: Boolean, uiState: MutableStateFlow<DetailUiState>) {
        if (!key.hasAnyProviderId) return
        val snapshot = uiState.value
        if (!force && (snapshot.reviewsLoaded || snapshot.isReviewsLoading)) return
        reviewsJob?.cancel()
        reviewsJob = scope.launch {
            fetchReviews(key, uiState, forceRefresh = force)
        }
    }

    fun loadCharactersIfNeeded(scope: CoroutineScope, key: DetailKey, force: Boolean, uiState: MutableStateFlow<DetailUiState>) {
        if (!key.hasAnyProviderId) return
        val snapshot = uiState.value
        if (!force && (snapshot.charactersLoaded || snapshot.isCharactersLoading)) return
        charactersJob?.cancel()
        charactersJob = scope.launch {
            fetchCharacters(key, uiState, forceRefresh = force)
        }
    }

    fun loadMediaStatsIfNeeded(scope: CoroutineScope, key: DetailKey, onlyFailed: Boolean, uiState: MutableStateFlow<DetailUiState>) {
        if (!key.hasAnyProviderId) return
        val snapshot = uiState.value
        val isAnime = key.mediaType == MediaType.ANIME

        val needScores = !snapshot.scoreStatsLoaded && !snapshot.isScoreStatsLoading &&
            (!onlyFailed || snapshot.scoreStatsError != null)
        val needVideos = isAnime && !snapshot.videosLoaded && !snapshot.isVideosLoading &&
            (!onlyFailed || snapshot.videosError != null)
        val needThemes = isAnime && !snapshot.themesLoaded && !snapshot.isThemesLoading &&
            (!onlyFailed || snapshot.themesError != null)

        if (!isAnime) {
            markNonAnimeFieldsLoaded(uiState)
        }

        if (!needScores && !needVideos && !needThemes) return

        mediaStatsWaveJob?.cancel()
        mediaStatsWaveJob = scope.launch {
            // Wave 1 (max 2 concurrent requests for the rate limiter)
            if (needScores || needVideos) {
                coroutineScope {
                    val s = if (needScores) async { fetchScoreStats(key, uiState, forceRefresh = onlyFailed) } else null
                    val v = if (needVideos) async { fetchVideos(key, uiState, forceRefresh = onlyFailed) } else null
                    s?.await()
                    v?.await()
                }
            }
            // Wave 2
            if (needThemes) {
                fetchThemes(key, uiState, forceRefresh = onlyFailed)
            }
        }
    }

    fun retryScoreStats(scope: CoroutineScope, key: DetailKey, uiState: MutableStateFlow<DetailUiState>) {
        if (!key.hasAnyProviderId || uiState.value.isScoreStatsLoading) return
        scoreStatsJob?.cancel()
        scoreStatsJob = scope.launch {
            fetchScoreStats(key, uiState, forceRefresh = true)
        }
    }

    fun retryVideos(scope: CoroutineScope, key: DetailKey, uiState: MutableStateFlow<DetailUiState>) {
        if (!key.hasAnyProviderId || key.mediaType != MediaType.ANIME || uiState.value.isVideosLoading) return
        videosJob?.cancel()
        videosJob = scope.launch {
            fetchVideos(key, uiState, forceRefresh = true)
        }
    }

    fun retryThemes(scope: CoroutineScope, key: DetailKey, uiState: MutableStateFlow<DetailUiState>) {
        if (!key.hasAnyProviderId || key.mediaType != MediaType.ANIME || uiState.value.isThemesLoading) return
        themesJob?.cancel()
        themesJob = scope.launch {
            fetchThemes(key, uiState, forceRefresh = true)
        }
    }

    private fun markAllSupplementalLoaded(uiState: MutableStateFlow<DetailUiState>) {
        uiState.update {
            it.copy(
                reviews = persistentListOf(),
                isReviewsLoading = false,
                reviewsError = null,
                reviewsLoaded = true,
                characters = persistentListOf(),
                isCharactersLoading = false,
                charactersError = null,
                charactersLoaded = true,
                isScoreStatsLoading = false,
                scoreStatsError = null,
                scoreStatsLoaded = true,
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

    private suspend fun <T> fetchSection(
        uiState: MutableStateFlow<DetailUiState>,
        onStart: (DetailUiState) -> DetailUiState,
        clearLoading: (DetailUiState) -> DetailUiState,
        fetch: suspend () -> Result<T>,
        onSuccess: (DetailUiState, T) -> DetailUiState,
        onFailure: (DetailUiState, Int) -> DetailUiState,
        @StringRes errorRes: Int,
    ) {
        uiState.update(onStart)
        var finished = false
        try {
            fetch()
                .onSuccess { value ->
                    finished = true
                    uiState.update { onSuccess(it, value) }
                }
                .onFailure { throwable ->
                    Timber.w(throwable, "Detail supplemental section request failed")
                    finished = true
                    uiState.update { onFailure(it, errorRes) }
                }
        } finally {
            if (!finished) {
                uiState.update(clearLoading)
            }
        }
    }

    private suspend fun fetchTags(key: DetailKey, uiState: MutableStateFlow<DetailUiState>, forceRefresh: Boolean = false) {
        val result = detailExtrasRepository.fetchTags(
            mediaKey = MediaKey(key.effectiveMediaKey),
            externalIds = key.externalIds(),
            type = key.mediaType,
            forceRefresh = forceRefresh,
        )
        result.onSuccess { tags ->
            uiState.update { state ->
                state.copy(
                    mediaTags = tags.toImmutableList(),
                    mediaTagsLoaded = true,
                )
            }
        }
    }

    private suspend fun fetchReviews(key: DetailKey, uiState: MutableStateFlow<DetailUiState>, forceRefresh: Boolean = false) {
        fetchSection(
            uiState = uiState,
            onStart = { it.copy(isReviewsLoading = true, reviewsError = null) },
            clearLoading = { it.copy(isReviewsLoading = false) },
            fetch = {
                detailExtrasRepository.fetchReviews(
                    mediaKey = MediaKey(key.effectiveMediaKey),
                    externalIds = key.externalIds(),
                    type = key.mediaType,
                    forceRefresh = forceRefresh,
                )
            },
            onSuccess = { state, list ->
                state.copy(
                    reviews = list.toImmutableList(),
                    isReviewsLoading = false,
                    reviewsError = null,
                    reviewsLoaded = true,
                )
            },
            onFailure = { state, res ->
                state.copy(isReviewsLoading = false, reviewsError = res)
            },
            errorRes = R.string.detail_error_default,
        )
    }

    private suspend fun fetchCharacters(key: DetailKey, uiState: MutableStateFlow<DetailUiState>, forceRefresh: Boolean = false) {
        fetchSection(
            uiState = uiState,
            onStart = { it.copy(isCharactersLoading = true, charactersError = null) },
            clearLoading = { it.copy(isCharactersLoading = false) },
            fetch = {
                detailExtrasRepository.fetchCharacters(
                    mediaKey = MediaKey(key.effectiveMediaKey),
                    externalIds = key.externalIds(),
                    type = key.mediaType,
                    forceRefresh = forceRefresh,
                )
            },
            onSuccess = { state, list ->
                state.copy(
                    characters = list.toImmutableList(),
                    isCharactersLoading = false,
                    charactersError = null,
                    charactersLoaded = true,
                )
            },
            onFailure = { state, res ->
                state.copy(isCharactersLoading = false, charactersError = res)
            },
            errorRes = R.string.detail_error_default,
        )
    }

    private suspend fun fetchScoreStats(key: DetailKey, uiState: MutableStateFlow<DetailUiState>, forceRefresh: Boolean = false) {
        fetchSection(
            uiState = uiState,
            onStart = { it.copy(isScoreStatsLoading = true, scoreStatsError = null) },
            clearLoading = { it.copy(isScoreStatsLoading = false) },
            fetch = {
                detailExtrasRepository.fetchScoreStats(
                    mediaKey = MediaKey(key.effectiveMediaKey),
                    externalIds = key.externalIds(),
                    type = key.mediaType,
                    forceRefresh = forceRefresh,
                )
            },
            onSuccess = { state, stats ->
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
            },
            onFailure = { state, res ->
                state.copy(isScoreStatsLoading = false, scoreStatsError = res)
            },
            errorRes = R.string.detail_error_default,
        )
    }

    private suspend fun fetchVideos(key: DetailKey, uiState: MutableStateFlow<DetailUiState>, forceRefresh: Boolean = false) {
        if (!key.hasAnyProviderId) return
        fetchSection(
            uiState = uiState,
            onStart = { it.copy(isVideosLoading = true, videosError = null) },
            clearLoading = { it.copy(isVideosLoading = false) },
            fetch = {
                detailExtrasRepository.fetchVideos(
                    mediaKey = MediaKey(key.effectiveMediaKey),
                    externalIds = key.externalIds(),
                    mediaType = key.mediaType,
                    forceRefresh = forceRefresh,
                )
            },
            onSuccess = { state, videos ->
                state.copy(
                    videos = videos.toImmutableList(),
                    isVideosLoading = false,
                    videosError = null,
                    videosLoaded = true,
                )
            },
            onFailure = { state, res ->
                state.copy(isVideosLoading = false, videosError = res)
            },
            errorRes = R.string.detail_error_default,
        )
    }

    private suspend fun fetchThemes(key: DetailKey, uiState: MutableStateFlow<DetailUiState>, forceRefresh: Boolean = false) {
        if (!key.hasAnyProviderId) return
        fetchSection(
            uiState = uiState,
            onStart = { it.copy(isThemesLoading = true, themesError = null) },
            clearLoading = { it.copy(isThemesLoading = false) },
            fetch = {
                detailExtrasRepository.fetchThemes(
                    mediaKey = MediaKey(key.effectiveMediaKey),
                    externalIds = key.externalIds(),
                    mediaType = key.mediaType,
                    forceRefresh = forceRefresh,
                )
            },
            onSuccess = { state, themes ->
                state.copy(
                    themes = themes,
                    isThemesLoading = false,
                    themesError = null,
                    themesLoaded = true,
                )
            },
            onFailure = { state, res ->
                state.copy(isThemesLoading = false, themesError = res)
            },
            errorRes = R.string.detail_error_default,
        )
    }

    private companion object {
        const val WAVE_DELAY_MS = 120L
        const val DUB_RETRY_INITIAL_MS = 5_000L
        const val DUB_RETRY_MAX_MS = 60_000L
        const val MAX_DUB_RETRY_ATTEMPTS = 5
    }
}
