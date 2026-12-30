package com.quantavil.aniarc.feature.detail

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.domain.fake.FakeDetailExtras
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.DubStatus
import com.quantavil.aniarc.core.domain.model.ExternalMediaLink
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaCharacter
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaReview
import com.quantavil.aniarc.core.domain.model.MediaScoreStats
import com.quantavil.aniarc.core.domain.model.MediaThemeSongs
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.network.dub.DubInfoClient
import com.quantavil.aniarc.core.network.jikan.JikanApiClient
import com.quantavil.aniarc.core.sync.SyncCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

enum class DetailTab {
    OVERVIEW,
    REVIEWS,
    CHARACTERS,
    MEDIA_STATS,
}

enum class ReviewSort {
    HELPFUL,
    NEWEST,
    HIGHEST_SCORE,
    LOWEST_SCORE,
}

enum class CharacterRoleFilter {
    ALL,
    MAIN,
    SUPPORTING,
}

enum class VaLanguageFilter {
    JP,
    EN,
    BOTH,
}

@Immutable
data class DetailUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val media: MediaItem? = null,
    val enrichment: AiringEnrichment? = null,
    val entry: UserEntry? = null,
    val relations: List<MediaRelation> = emptyList(),
    val recommendations: List<MediaItem> = emptyList(),
    val enrichmentsMap: Map<Pair<Int, MediaType>, AiringEnrichment> = emptyMap(),
    val broadcastInfo: String? = null,
    val sourceMaterial: String? = null,
    val serialization: String? = null,
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
    val activeTitleOverride: TitleLanguage? = null,
    val perTitleAccentEnabled: Boolean = true,
    val showDubBadge: Boolean = true,
    val useDemoMode: Boolean = false,
    val selectedTab: DetailTab = DetailTab.OVERVIEW,
    val dubStatus: DubStatus = DubStatus.UNKNOWN,
    // Reviews
    val reviews: List<MediaReview> = emptyList(),
    val isReviewsLoading: Boolean = false,
    val reviewsError: String? = null,
    val reviewsLoaded: Boolean = false,
    // Characters
    val characters: List<MediaCharacter> = emptyList(),
    val isCharactersLoading: Boolean = false,
    val charactersError: String? = null,
    val charactersLoaded: Boolean = false,
    // Score stats
    val scoreStats: MediaScoreStats? = null,
    val isScoreStatsLoading: Boolean = false,
    val scoreStatsError: String? = null,
    val scoreStatsLoaded: Boolean = false,
    // Videos
    val videos: List<MediaVideo> = emptyList(),
    val isVideosLoading: Boolean = false,
    val videosError: String? = null,
    val videosLoaded: Boolean = false,
    // Themes
    val themes: MediaThemeSongs? = null,
    val isThemesLoading: Boolean = false,
    val themesError: String? = null,
    val themesLoaded: Boolean = false,
    // External links
    val externalLinks: List<ExternalMediaLink> = emptyList(),
    val isExternalLinksLoading: Boolean = false,
    val externalLinksError: String? = null,
    val externalLinksLoaded: Boolean = false,
    // Local UI state
    val isEditorOpen: Boolean = false,
    val isDeleteDialogOpen: Boolean = false,
    val isSynopsisExpanded: Boolean = false,
    val isTitleLangSheetOpen: Boolean = false,
) {
    val effectiveTitleLanguage: TitleLanguage
        get() = activeTitleOverride ?: titleLanguage

    val isMediaStatsLoading: Boolean
        get() = isScoreStatsLoading || isVideosLoading || isThemesLoading || isExternalLinksLoading

    val mediaStatsLoaded: Boolean
        get() = scoreStatsLoaded && videosLoaded && themesLoaded && externalLinksLoaded

    val mediaStatsError: String?
        get() = scoreStatsError ?: videosError ?: themesError ?: externalLinksError
}

sealed interface DetailEvent {
    data class AutoCompleted(val previousEntry: UserEntry) : DetailEvent
    data class MovedToCurrent(val mediaType: MediaType) : DetailEvent
    data class EntryDeleted(val previousEntry: UserEntry) : DetailEvent
    data object AddedToLibrary : DetailEvent
    data object EntrySaved : DetailEvent
    data object EntryRestored : DetailEvent
    data class Error(val message: String?) : DetailEvent
}

@HiltViewModel
class DetailViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val syncCoordinator: SyncCoordinator,
    private val jikanApiClient: JikanApiClient,
    private val dubInfoClient: DubInfoClient,
) : ViewModel() {

    private data class DetailKey(val malId: Int, val mediaType: MediaType)

    private val _uiState = MutableStateFlow(
        preferencesRepository.currentPreferences.let { prefs ->
            DetailUiState(
                titleLanguage = prefs?.titleLanguage ?: TitleLanguage.ENGLISH,
                perTitleAccentEnabled = prefs?.perTitleAccent ?: true,
                showDubBadge = prefs?.showDubBadge ?: true,
                useDemoMode = prefs?.useDemoMode ?: false,
            )
        },
    )
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    private val _events = Channel<DetailEvent>(Channel.BUFFERED)
    val events: Flow<DetailEvent> = _events.receiveAsFlow()

    private var currentKey: DetailKey? = null
    private var hasSeenPreferences: Boolean = false
    private var hasStartedInitialSupplemental: Boolean = false
    private var observationJob: Job? = null
    private var detailFetchJob: Job? = null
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

    fun load(malId: Int, mediaType: MediaType) {
        val requestedKey = DetailKey(malId, mediaType)
        if (currentKey == requestedKey) return
        currentKey = requestedKey
        hasSeenPreferences = false
        hasStartedInitialSupplemental = false
        dubRequestedKey = null

        observationJob?.cancel()
        detailFetchJob?.cancel()
        dubJob?.cancel()
        cancelSupplementalJobs()

        _uiState.update {
            DetailUiState(
                isLoading = true,
                titleLanguage = it.titleLanguage,
                perTitleAccentEnabled = it.perTitleAccentEnabled,
                showDubBadge = it.showDubBadge,
                useDemoMode = it.useDemoMode,
            )
        }

        observationJob = viewModelScope.launch {
            launch {
                preferencesRepository.preferences.collect { prefs ->
                    val demoChanged = hasSeenPreferences && _uiState.value.useDemoMode != prefs.useDemoMode
                    hasSeenPreferences = true

                    _uiState.update { state ->
                        val base = state.copy(
                            titleLanguage = prefs.titleLanguage,
                            perTitleAccentEnabled = prefs.perTitleAccent,
                            showDubBadge = prefs.showDubBadge,
                            useDemoMode = prefs.useDemoMode,
                            dubStatus = if (prefs.useDemoMode) {
                                FakeDetailExtras.demoDubIndex().statusFor(malId, mediaType)
                            } else if (demoChanged) {
                                dubInfoClient.statusFor(malId, mediaType)
                            } else {
                                state.dubStatus
                            },
                        )
                        if (demoChanged) {
                            base.copy(
                                reviews = emptyList(),
                                isReviewsLoading = false,
                                reviewsError = null,
                                reviewsLoaded = false,
                                characters = emptyList(),
                                isCharactersLoading = false,
                                charactersError = null,
                                charactersLoaded = false,
                                scoreStats = null,
                                isScoreStatsLoading = false,
                                scoreStatsError = null,
                                scoreStatsLoaded = false,
                                videos = emptyList(),
                                isVideosLoading = false,
                                videosError = null,
                                videosLoaded = false,
                                themes = null,
                                isThemesLoading = false,
                                themesError = null,
                                themesLoaded = false,
                                externalLinks = emptyList(),
                                isExternalLinksLoading = false,
                                externalLinksError = null,
                                externalLinksLoaded = false,
                            )
                        } else {
                            base
                        }
                    }

                    if (demoChanged) {
                        cancelSupplementalJobs()
                        hasStartedInitialSupplemental = true
                        startProgressiveSupplementalLoad(requestedKey)
                    } else if (!hasStartedInitialSupplemental) {
                        hasStartedInitialSupplemental = true
                        startProgressiveSupplementalLoad(requestedKey)
                    }

                    val desiredDubKey = Triple(requestedKey, prefs.dubLanguage, prefs.dubConfidence)
                    if (!prefs.useDemoMode && prefs.showDubBadge && mediaType == MediaType.ANIME && dubRequestedKey != desiredDubKey) {
                        dubRequestedKey = desiredDubKey
                        dubJob?.cancel()
                        dubJob = launch {
                            try {
                                dubInfoClient.ensureLoaded(
                                    language = prefs.dubLanguage,
                                    confidence = prefs.dubConfidence,
                                )
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (e: Exception) {
                                Timber.w(e, "Failed to load dub info for %s %d", mediaType, malId)
                            }
                            dubInfoClient.dubIndex.collect { index ->
                                _uiState.update { state ->
                                    if (!state.useDemoMode) {
                                        state.copy(dubStatus = index.statusFor(malId, mediaType))
                                    } else {
                                        state
                                    }
                                }
                            }
                        }
                    } else if (prefs.useDemoMode || !prefs.showDubBadge) {
                        dubJob?.cancel()
                        dubRequestedKey = null
                    }
                }
            }
            launch {
                mediaRepository.observeMediaItem(malId, mediaType).collect { media ->
                    if (media != null) {
                        _uiState.update { state ->
                            state.copy(
                                media = media,
                                isLoading = false,
                                error = null,
                            )
                        }
                    }
                }
            }
            launch {
                mediaRepository.observeEntry(malId, mediaType).collect { entry ->
                    _uiState.update { state -> state.copy(entry = entry) }
                }
            }
            launch {
                mediaRepository.observeEnrichment(malId, mediaType).collect { enrichment ->
                    if (enrichment != null) {
                        _uiState.update { state -> state.copy(enrichment = enrichment) }
                    }
                }
            }
            launch {
                mediaRepository.observeRelations(malId, mediaType).collect { relations ->
                    _uiState.update { state -> state.copy(relations = relations) }
                }
            }
            launch {
                val relevantKeysFlow = _uiState
                    .map { state ->
                        buildSet {
                            add(malId to mediaType)
                            state.relations.forEach { add(it.targetMalId to it.targetType) }
                            state.recommendations.forEach { add(it.malId to it.mediaType) }
                        }
                    }
                    .distinctUntilChanged()

                combine(
                    mediaRepository.observeAllEnrichmentsMap(),
                    relevantKeysFlow,
                ) { allMap, relevantKeys ->
                    buildMap {
                        for (k in relevantKeys) {
                            allMap[k]?.let { put(k, it) }
                        }
                    }
                }
                    .distinctUntilChanged()
                    .collect { filteredMap ->
                        _uiState.update { state -> state.copy(enrichmentsMap = filteredMap) }
                    }
            }
        }

        fetchRemoteDetail(requestedKey)
    }

    private fun cancelSupplementalJobs() {
        supplementalWaveJob?.cancel()
        reviewsJob?.cancel()
        charactersJob?.cancel()
        mediaStatsWaveJob?.cancel()
        scoreStatsJob?.cancel()
        videosJob?.cancel()
        themesJob?.cancel()
        externalLinksJob?.cancel()
    }

    fun selectTab(tab: DetailTab) {
        if (_uiState.value.selectedTab != tab) {
            _uiState.update { it.copy(selectedTab = tab) }
        }
    }

    private fun startProgressiveSupplementalLoad(key: DetailKey) {
        val snapshot = _uiState.value
        val isAnime = key.mediaType == MediaType.ANIME

        if (snapshot.useDemoMode) {
            _uiState.update {
                it.copy(
                    reviews = FakeDetailExtras.reviewsFor(key.malId, key.mediaType),
                    isReviewsLoading = false,
                    reviewsError = null,
                    reviewsLoaded = true,
                    characters = FakeDetailExtras.charactersFor(key.malId, key.mediaType),
                    isCharactersLoading = false,
                    charactersError = null,
                    charactersLoaded = true,
                    scoreStats = FakeDetailExtras.scoreStatsFor(key.malId, key.mediaType),
                    isScoreStatsLoading = false,
                    scoreStatsError = null,
                    scoreStatsLoaded = true,
                    videos = if (isAnime) FakeDetailExtras.videosFor(key.malId, key.mediaType) else emptyList(),
                    isVideosLoading = false,
                    videosError = null,
                    videosLoaded = true,
                    themes = if (isAnime) FakeDetailExtras.themesFor(key.malId, key.mediaType) else null,
                    isThemesLoading = false,
                    themesError = null,
                    themesLoaded = true,
                    externalLinks = FakeDetailExtras.externalLinksFor(key.malId, key.mediaType),
                    isExternalLinksLoading = false,
                    externalLinksError = null,
                    externalLinksLoaded = true,
                )
            }
            return
        }

        val needReviews = !snapshot.reviewsLoaded && !snapshot.isReviewsLoading
        val needCharacters = !snapshot.charactersLoaded && !snapshot.isCharactersLoading
        val needScores = !snapshot.scoreStatsLoaded && !snapshot.isScoreStatsLoading
        val needVideos = isAnime && !snapshot.videosLoaded && !snapshot.isVideosLoading
        val needThemes = isAnime && !snapshot.themesLoaded && !snapshot.isThemesLoading
        val needLinks = !snapshot.externalLinksLoaded && !snapshot.isExternalLinksLoading

        if (!isAnime) {
            _uiState.update {
                it.copy(
                    videos = emptyList(),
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

        if (!needReviews && !needCharacters && !needScores && !needVideos && !needThemes && !needLinks) return

        // Mark queued sections loading upfront so fast-scrolling users see skeletons instead of empty states.
        _uiState.update { state ->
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
        supplementalWaveJob = viewModelScope.launch {
            try {
                // Wave 1 (2 concurrent requests matching JikanApiClient's 2-token limiter): Reviews + Characters.
                if (needReviews || needCharacters) {
                    coroutineScope {
                        val r = if (needReviews) async { fetchReviewsSection(key) } else null
                        val c = if (needCharacters) async { fetchCharactersSection(key) } else null
                        r?.await()
                        c?.await()
                    }
                    delay(120L)
                }
                // Wave 2: Score distribution + Videos (anime only).
                if (needScores || needVideos) {
                    coroutineScope {
                        val s = if (needScores) async { fetchScoreStatsSection(key) } else null
                        val v = if (needVideos) async { fetchVideosSection(key) } else null
                        s?.await()
                        v?.await()
                    }
                    delay(120L)
                }
                // Wave 3: Theme songs (anime only) + External links.
                if (needThemes || needLinks) {
                    coroutineScope {
                        val t = if (needThemes) async { fetchThemesSection(key) } else null
                        val l = if (needLinks) async { fetchExternalLinksSection(key) } else null
                        t?.await()
                        l?.await()
                    }
                }
            } catch (ce: CancellationException) {
                _uiState.update { state ->
                    state.copy(
                        isReviewsLoading = false,
                        isCharactersLoading = false,
                        isScoreStatsLoading = false,
                        isVideosLoading = false,
                        isThemesLoading = false,
                        isExternalLinksLoading = false,
                    )
                }
                throw ce
            }
        }
    }

    private suspend fun fetchReviewsSection(key: DetailKey) {
        _uiState.update { it.copy(isReviewsLoading = true, reviewsError = null) }
        try {
            jikanApiClient.fetchReviews(key.malId, key.mediaType)
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(
                            reviews = list,
                            isReviewsLoading = false,
                            reviewsError = null,
                            reviewsLoaded = true,
                        )
                    }
                }
                .onFailure { throwable ->
                    _uiState.update {
                        it.copy(
                            isReviewsLoading = false,
                            reviewsError = throwable.message ?: "Unable to load reviews",
                        )
                    }
                }
        } catch (ce: CancellationException) {
            _uiState.update { it.copy(isReviewsLoading = false) }
            throw ce
        }
    }

    private suspend fun fetchCharactersSection(key: DetailKey) {
        _uiState.update { it.copy(isCharactersLoading = true, charactersError = null) }
        try {
            jikanApiClient.fetchCharacters(key.malId, key.mediaType)
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(
                            characters = list,
                            isCharactersLoading = false,
                            charactersError = null,
                            charactersLoaded = true,
                        )
                    }
                }
                .onFailure { throwable ->
                    _uiState.update {
                        it.copy(
                            isCharactersLoading = false,
                            charactersError = throwable.message ?: "Unable to load characters",
                        )
                    }
                }
        } catch (ce: CancellationException) {
            _uiState.update { it.copy(isCharactersLoading = false) }
            throw ce
        }
    }

    fun retryReviews() {
        loadReviewsIfNeeded(force = true)
    }

    fun retryCharacters() {
        loadCharactersIfNeeded(force = true)
    }

    fun retryMediaStats() {
        loadMediaStatsIfNeeded(onlyFailed = true)
    }

    fun retryScoreStats() {
        val key = currentKey ?: return
        val snapshot = _uiState.value
        if (snapshot.isScoreStatsLoading) return
        scoreStatsJob?.cancel()
        if (snapshot.useDemoMode) {
            _uiState.update {
                it.copy(
                    scoreStats = FakeDetailExtras.scoreStatsFor(key.malId, key.mediaType),
                    isScoreStatsLoading = false,
                    scoreStatsError = null,
                    scoreStatsLoaded = true,
                )
            }
            return
        }
        scoreStatsJob = viewModelScope.launch {
            fetchScoreStatsSection(key)
        }
    }

    fun retryVideos() {
        val key = currentKey ?: return
        if (key.mediaType != MediaType.ANIME) return
        val snapshot = _uiState.value
        if (snapshot.isVideosLoading) return
        videosJob?.cancel()
        if (snapshot.useDemoMode) {
            _uiState.update {
                it.copy(
                    videos = FakeDetailExtras.videosFor(key.malId, key.mediaType),
                    isVideosLoading = false,
                    videosError = null,
                    videosLoaded = true,
                )
            }
            return
        }
        videosJob = viewModelScope.launch {
            fetchVideosSection(key)
        }
    }

    fun retryThemes() {
        val key = currentKey ?: return
        if (key.mediaType != MediaType.ANIME) return
        val snapshot = _uiState.value
        if (snapshot.isThemesLoading) return
        themesJob?.cancel()
        if (snapshot.useDemoMode) {
            _uiState.update {
                it.copy(
                    themes = FakeDetailExtras.themesFor(key.malId, key.mediaType),
                    isThemesLoading = false,
                    themesError = null,
                    themesLoaded = true,
                )
            }
            return
        }
        themesJob = viewModelScope.launch {
            fetchThemesSection(key)
        }
    }

    fun retryExternalLinks() {
        val key = currentKey ?: return
        val snapshot = _uiState.value
        if (snapshot.isExternalLinksLoading) return
        externalLinksJob?.cancel()
        if (snapshot.useDemoMode) {
            _uiState.update {
                it.copy(
                    externalLinks = FakeDetailExtras.externalLinksFor(key.malId, key.mediaType),
                    isExternalLinksLoading = false,
                    externalLinksError = null,
                    externalLinksLoaded = true,
                )
            }
            return
        }
        externalLinksJob = viewModelScope.launch {
            fetchExternalLinksSection(key)
        }
    }

    private fun loadReviewsIfNeeded(force: Boolean) {
        val key = currentKey ?: return
        val snapshot = _uiState.value
        if (!force && (snapshot.reviewsLoaded || snapshot.isReviewsLoading)) return

        reviewsJob?.cancel()
        if (snapshot.useDemoMode) {
            _uiState.update {
                it.copy(
                    reviews = FakeDetailExtras.reviewsFor(key.malId, key.mediaType),
                    isReviewsLoading = false,
                    reviewsError = null,
                    reviewsLoaded = true,
                )
            }
            return
        }

        reviewsJob = viewModelScope.launch {
            fetchReviewsSection(key)
        }
    }

    private fun loadCharactersIfNeeded(force: Boolean) {
        val key = currentKey ?: return
        val snapshot = _uiState.value
        if (!force && (snapshot.charactersLoaded || snapshot.isCharactersLoading)) return

        charactersJob?.cancel()
        if (snapshot.useDemoMode) {
            _uiState.update {
                it.copy(
                    characters = FakeDetailExtras.charactersFor(key.malId, key.mediaType),
                    isCharactersLoading = false,
                    charactersError = null,
                    charactersLoaded = true,
                )
            }
            return
        }

        charactersJob = viewModelScope.launch {
            fetchCharactersSection(key)
        }
    }

    private fun loadMediaStatsIfNeeded(onlyFailed: Boolean) {
        val key = currentKey ?: return
        val snapshot = _uiState.value
        val isAnime = key.mediaType == MediaType.ANIME

        if (snapshot.useDemoMode) {
            _uiState.update {
                it.copy(
                    scoreStats = FakeDetailExtras.scoreStatsFor(key.malId, key.mediaType),
                    isScoreStatsLoading = false,
                    scoreStatsError = null,
                    scoreStatsLoaded = true,
                    videos = if (isAnime) FakeDetailExtras.videosFor(key.malId, key.mediaType) else emptyList(),
                    isVideosLoading = false,
                    videosError = null,
                    videosLoaded = true,
                    themes = if (isAnime) FakeDetailExtras.themesFor(key.malId, key.mediaType) else null,
                    isThemesLoading = false,
                    themesError = null,
                    themesLoaded = true,
                    externalLinks = FakeDetailExtras.externalLinksFor(key.malId, key.mediaType),
                    isExternalLinksLoading = false,
                    externalLinksError = null,
                    externalLinksLoaded = true,
                )
            }
            return
        }

        val needScores = !snapshot.scoreStatsLoaded && !snapshot.isScoreStatsLoading &&
            (!onlyFailed || snapshot.scoreStatsError != null)
        val needVideos = isAnime && !snapshot.videosLoaded && !snapshot.isVideosLoading &&
            (!onlyFailed || snapshot.videosError != null)
        val needThemes = isAnime && !snapshot.themesLoaded && !snapshot.isThemesLoading &&
            (!onlyFailed || snapshot.themesError != null)
        val needLinks = !snapshot.externalLinksLoaded && !snapshot.isExternalLinksLoading &&
            (!onlyFailed || snapshot.externalLinksError != null)

        if (!isAnime) {
            _uiState.update {
                it.copy(
                    videos = emptyList(),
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

        if (!needScores && !needVideos && !needThemes && !needLinks) return

        mediaStatsWaveJob?.cancel()
        mediaStatsWaveJob = viewModelScope.launch {
            try {
                // Wave 1 (max 2 concurrent requests for the 2-token limiter)
                if (needScores || needVideos) {
                    coroutineScope {
                        val s = if (needScores) async { fetchScoreStatsSection(key) } else null
                        val v = if (needVideos) async { fetchVideosSection(key) } else null
                        s?.await()
                        v?.await()
                    }
                }
                // Wave 2 (max 2 concurrent requests)
                if (needThemes || needLinks) {
                    coroutineScope {
                        val t = if (needThemes) async { fetchThemesSection(key) } else null
                        val l = if (needLinks) async { fetchExternalLinksSection(key) } else null
                        t?.await()
                        l?.await()
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            }
        }
    }

    private suspend fun fetchScoreStatsSection(key: DetailKey) {
        _uiState.update { it.copy(isScoreStatsLoading = true, scoreStatsError = null) }
        try {
            jikanApiClient.fetchScoreStats(key.malId, key.mediaType)
                .onSuccess { stats ->
                    _uiState.update {
                        it.copy(
                            scoreStats = stats,
                            isScoreStatsLoading = false,
                            scoreStatsError = null,
                            scoreStatsLoaded = true,
                        )
                    }
                }
                .onFailure { throwable ->
                    _uiState.update {
                        it.copy(
                            isScoreStatsLoading = false,
                            scoreStatsError = throwable.message ?: "Unable to load score distribution",
                        )
                    }
                }
        } catch (ce: CancellationException) {
            _uiState.update { it.copy(isScoreStatsLoading = false) }
            throw ce
        }
    }

    private suspend fun fetchVideosSection(key: DetailKey) {
        _uiState.update { it.copy(isVideosLoading = true, videosError = null) }
        try {
            jikanApiClient.fetchVideos(key.malId)
                .onSuccess { videos ->
                    _uiState.update {
                        it.copy(
                            videos = videos,
                            isVideosLoading = false,
                            videosError = null,
                            videosLoaded = true,
                        )
                    }
                }
                .onFailure { throwable ->
                    _uiState.update {
                        it.copy(
                            isVideosLoading = false,
                            videosError = throwable.message ?: "Unable to load videos",
                        )
                    }
                }
        } catch (ce: CancellationException) {
            _uiState.update { it.copy(isVideosLoading = false) }
            throw ce
        }
    }

    private suspend fun fetchThemesSection(key: DetailKey) {
        _uiState.update { it.copy(isThemesLoading = true, themesError = null) }
        try {
            jikanApiClient.fetchThemes(key.malId)
                .onSuccess { themes ->
                    _uiState.update {
                        it.copy(
                            themes = themes,
                            isThemesLoading = false,
                            themesError = null,
                            themesLoaded = true,
                        )
                    }
                }
                .onFailure { throwable ->
                    _uiState.update {
                        it.copy(
                            isThemesLoading = false,
                            themesError = throwable.message ?: "Unable to load theme songs",
                        )
                    }
                }
        } catch (ce: CancellationException) {
            _uiState.update { it.copy(isThemesLoading = false) }
            throw ce
        }
    }

    private suspend fun fetchExternalLinksSection(key: DetailKey) {
        _uiState.update { it.copy(isExternalLinksLoading = true, externalLinksError = null) }
        try {
            jikanApiClient.fetchExternalLinks(key.malId, key.mediaType)
                .onSuccess { links ->
                    _uiState.update {
                        it.copy(
                            externalLinks = links,
                            isExternalLinksLoading = false,
                            externalLinksError = null,
                            externalLinksLoaded = true,
                        )
                    }
                }
                .onFailure { throwable ->
                    _uiState.update {
                        it.copy(
                            isExternalLinksLoading = false,
                            externalLinksError = throwable.message ?: "Unable to load external links",
                        )
                    }
                }
        } catch (ce: CancellationException) {
            _uiState.update { it.copy(isExternalLinksLoading = false) }
            throw ce
        }
    }

    fun retry() {
        val key = currentKey ?: return
        _uiState.update { it.copy(isLoading = it.media == null, error = null) }
        fetchRemoteDetail(key)
    }

    private fun fetchRemoteDetail(key: DetailKey) {
        detailFetchJob?.cancel()
        detailFetchJob = viewModelScope.launch {
            val result = mediaRepository.getMediaDetail(key.malId, key.mediaType)
            result.onSuccess { detail ->
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        error = null,
                        media = detail.media,
                        enrichment = listOfNotNull(state.enrichment, detail.enrichment).maxByOrNull { e ->
                            val hasArt = !e.hdCoverUrl.isNullOrBlank() || !e.bannerUrl.isNullOrBlank()
                            if (hasArt) e.fetchedAtEpochMs.coerceAtLeast(1L) else 0L
                        },
                        relations = if (detail.relations.isNotEmpty()) detail.relations else state.relations,
                        recommendations = detail.recommendations,
                        broadcastInfo = detail.broadcastInfo,
                        sourceMaterial = detail.sourceMaterial,
                        serialization = detail.serialization,
                    )
                }
                enrichRelatedAndRecommendations(
                    relations = detail.relations,
                    recommendations = detail.recommendations,
                )
            }.onFailure { throwable ->
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        error = if (state.media == null) {
                            throwable.message ?: "Unable to load details"
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }

    private suspend fun enrichRelatedAndRecommendations(
        relations: List<MediaRelation>,
        recommendations: List<MediaItem>,
    ) {
        val known = mediaRepository.observeAllEnrichmentsMap().first()
        val missingAnime = buildList {
            relations.filter { it.targetType == MediaType.ANIME }.forEach { add(it.targetMalId) }
            recommendations.filter { it.mediaType == MediaType.ANIME }.forEach { add(it.malId) }
        }.filter { (it to MediaType.ANIME) !in known }.distinct().take(SyncCoordinator.MAX_EXPLORE_ENRICH_IDS)

        val missingManga = buildList {
            relations.filter { it.targetType == MediaType.MANGA }.forEach { add(it.targetMalId) }
            recommendations.filter { it.mediaType == MediaType.MANGA }.forEach { add(it.malId) }
        }.filter { (it to MediaType.MANGA) !in known }.distinct().take(SyncCoordinator.MAX_EXPLORE_ENRICH_IDS)

        if (missingAnime.isNotEmpty()) {
            viewModelScope.launch {
                try {
                    syncCoordinator.enrichMediaIds(missingAnime, MediaType.ANIME)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Timber.w(e, "Failed to enrich related/recommended anime IDs")
                }
            }
        }
        if (missingManga.isNotEmpty()) {
            viewModelScope.launch {
                try {
                    syncCoordinator.enrichMediaIds(missingManga, MediaType.MANGA)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Timber.w(e, "Failed to enrich related/recommended manga IDs")
                }
            }
        }
    }

    fun addToLibrary(status: ListStatus) {
        val media = _uiState.value.media ?: return
        viewModelScope.launch {
            mediaRepository.addToLibrary(media, status)
                .onSuccess {
                    _events.send(DetailEvent.AddedToLibrary)
                }
                .onFailure { throwable ->
                    _events.send(DetailEvent.Error(throwable.message))
                }
        }
    }

    fun incrementProgress() {
        val key = currentKey ?: return
        viewModelScope.launch {
            mediaRepository.incrementProgress(key.malId, key.mediaType)
                .onSuccess { result ->
                    if (result.movedToCurrent) {
                        _events.send(DetailEvent.MovedToCurrent(key.mediaType))
                    }
                    if (result.autoCompleted) {
                        _events.send(DetailEvent.AutoCompleted(result.previousEntry))
                    }
                }
                .onFailure { throwable ->
                    _events.send(DetailEvent.Error(throwable.message))
                }
        }
    }

    fun decrementProgress() {
        val current = _uiState.value.entry ?: return
        if (current.progress <= 0) return
        val nextProgress = (current.progress - 1).coerceAtLeast(0)
        val totalUnits = _uiState.value.media?.totalUnits?.takeIf { it > 0 }
        val dropOutOfCompleted = current.status == ListStatus.COMPLETED &&
            (totalUnits == null || nextProgress < totalUnits)
        val updated = current.copy(
            progress = nextProgress,
            status = if (dropOutOfCompleted) ListStatus.CURRENT else current.status,
            finishDate = if (dropOutOfCompleted) null else current.finishDate,
        )
        viewModelScope.launch {
            mediaRepository.saveEntry(updated)
                .onFailure { throwable ->
                    _events.send(DetailEvent.Error(throwable.message))
                }
        }
    }

    fun saveEntry(updated: UserEntry) {
        val media = _uiState.value.media
        val maxUnits = media?.totalUnits?.takeIf { it > 0 }
        val maxVolumes = media?.totalVolumes?.takeIf { it > 0 }
        val sanitized = updated.copy(
            progress = updated.progress.coerceIn(0, maxUnits ?: Int.MAX_VALUE),
            volumesProgress = if (updated.mediaType == MediaType.MANGA) {
                updated.volumesProgress.coerceIn(0, maxVolumes ?: Int.MAX_VALUE)
            } else {
                0
            },
            score = updated.score.coerceIn(0, 10),
            repeatCount = updated.repeatCount.coerceAtLeast(0),
            startDate = updated.startDate?.trim()?.ifBlank { null },
            finishDate = updated.finishDate?.trim()?.ifBlank { null },
            notes = updated.notes?.trim()?.ifBlank { null },
        )
        viewModelScope.launch {
            mediaRepository.saveEntry(sanitized)
                .onSuccess {
                    _uiState.update { it.copy(isEditorOpen = false) }
                    _events.send(DetailEvent.EntrySaved)
                }
                .onFailure { throwable ->
                    _events.send(DetailEvent.Error(throwable.message))
                }
        }
    }

    fun requestDelete() {
        _uiState.update { it.copy(isDeleteDialogOpen = true) }
    }

    fun confirmDelete() {
        val key = currentKey ?: return
        val previous = _uiState.value.entry
        _uiState.update { it.copy(isDeleteDialogOpen = false, isEditorOpen = false) }
        viewModelScope.launch {
            mediaRepository.markForDeletion(key.malId, key.mediaType)
                .onSuccess {
                    if (previous != null) {
                        _events.send(DetailEvent.EntryDeleted(previous))
                    }
                }
                .onFailure { throwable ->
                    _events.send(DetailEvent.Error(throwable.message))
                }
        }
    }

    fun dismissDelete() {
        _uiState.update { it.copy(isDeleteDialogOpen = false) }
    }

    fun openEditor() {
        if (_uiState.value.entry != null) {
            _uiState.update { it.copy(isEditorOpen = true) }
        }
    }

    fun dismissEditor() {
        _uiState.update { it.copy(isEditorOpen = false) }
    }

    fun openTitleLanguagePicker() {
        _uiState.update { it.copy(isTitleLangSheetOpen = true) }
    }

    fun dismissTitleLanguagePicker() {
        _uiState.update { it.copy(isTitleLangSheetOpen = false) }
    }

    fun selectTitleLanguage(lang: TitleLanguage, persistAsDefault: Boolean) {
        _uiState.update {
            it.copy(
                activeTitleOverride = lang,
                isTitleLangSheetOpen = false,
            )
        }
        if (persistAsDefault) {
            viewModelScope.launch {
                try {
                    preferencesRepository.setTitleLanguage(lang)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (throwable: Throwable) {
                    _events.send(DetailEvent.Error(throwable.message))
                }
            }
        }
    }

    fun cycleTitleLanguage() {
        _uiState.update { state ->
            val current = state.effectiveTitleLanguage
            val media = state.media
            val available = buildList {
                add(TitleLanguage.ROMAJI)
                if (media != null) {
                    if (!media.titleEnglish.isNullOrBlank() && media.titleEnglish != media.titleRomaji) {
                        add(TitleLanguage.ENGLISH)
                    }
                    if (!media.titleNative.isNullOrBlank() && media.titleNative != media.titleRomaji) {
                        add(TitleLanguage.NATIVE)
                    }
                }
            }
            val next = if (available.size <= 1) {
                when (current) {
                    TitleLanguage.ROMAJI -> TitleLanguage.ENGLISH
                    TitleLanguage.ENGLISH -> TitleLanguage.NATIVE
                    TitleLanguage.NATIVE -> TitleLanguage.ROMAJI
                }
            } else {
                val idx = available.indexOf(current)
                available[(idx + 1) % available.size]
            }
            state.copy(activeTitleOverride = next)
        }
    }

    fun toggleSynopsis() {
        _uiState.update { it.copy(isSynopsisExpanded = !it.isSynopsisExpanded) }
    }

    fun undo(previousEntry: UserEntry) {
        viewModelScope.launch {
            mediaRepository.restoreEntry(previousEntry)
                .onSuccess {
                    _events.send(DetailEvent.EntryRestored)
                }
                .onFailure { throwable ->
                    _events.send(DetailEvent.Error(throwable.message))
                }
        }
    }
}
