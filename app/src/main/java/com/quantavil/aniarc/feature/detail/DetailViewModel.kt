package com.quantavil.aniarc.feature.detail

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.domain.fake.FakeDetailExtras
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class DetailTab {
    OVERVIEW,
    REVIEWS,
    CHARACTERS,
    MEDIA_STATS,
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
    val reviews: List<MediaReview> = emptyList(),
    val isReviewsLoading: Boolean = false,
    val reviewsError: String? = null,
    val reviewsLoaded: Boolean = false,
    val characters: List<MediaCharacter> = emptyList(),
    val isCharactersLoading: Boolean = false,
    val charactersError: String? = null,
    val charactersLoaded: Boolean = false,
    val scoreStats: MediaScoreStats? = null,
    val videos: List<MediaVideo> = emptyList(),
    val themes: MediaThemeSongs? = null,
    val externalLinks: List<ExternalMediaLink> = emptyList(),
    val isMediaStatsLoading: Boolean = false,
    val mediaStatsError: String? = null,
    val mediaStatsLoaded: Boolean = false,
    val isEditorOpen: Boolean = false,
    val isDeleteDialogOpen: Boolean = false,
    val isSynopsisExpanded: Boolean = false,
    val isTitleLangSheetOpen: Boolean = false,
) {
    val effectiveTitleLanguage: TitleLanguage
        get() = activeTitleOverride ?: titleLanguage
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

    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    private val _events = Channel<DetailEvent>(Channel.BUFFERED)
    val events: Flow<DetailEvent> = _events.receiveAsFlow()

    private var currentKey: DetailKey? = null
    private var observationJob: Job? = null
    private var detailFetchJob: Job? = null
    private var dubJob: Job? = null
    private var reviewsJob: Job? = null
    private var charactersJob: Job? = null
    private var mediaStatsJob: Job? = null
    private var dubRequestedKey: Triple<DetailKey, com.quantavil.aniarc.core.domain.model.DubLanguage, com.quantavil.aniarc.core.domain.model.DubConfidence>? = null

    fun load(malId: Int, mediaType: MediaType) {
        val requestedKey = DetailKey(malId, mediaType)
        if (currentKey == requestedKey) return
        currentKey = requestedKey
        dubRequestedKey = null

        observationJob?.cancel()
        detailFetchJob?.cancel()
        dubJob?.cancel()
        reviewsJob?.cancel()
        charactersJob?.cancel()
        mediaStatsJob?.cancel()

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
                    val demoChanged = _uiState.value.useDemoMode != prefs.useDemoMode
                    _uiState.update { state ->
                        state.copy(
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
                            } catch (_: Throwable) {
                                // Best-effort dub badge lookup.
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
                mediaRepository.observeAllEnrichmentsMap().collect { map ->
                    _uiState.update { state -> state.copy(enrichmentsMap = map) }
                }
            }
        }

        fetchRemoteDetail(requestedKey)
    }

    fun selectTab(tab: DetailTab) {
        _uiState.update { it.copy(selectedTab = tab) }
        when (tab) {
            DetailTab.OVERVIEW -> Unit
            DetailTab.REVIEWS -> loadReviewsIfNeeded(force = false)
            DetailTab.CHARACTERS -> loadCharactersIfNeeded(force = false)
            DetailTab.MEDIA_STATS -> loadMediaStatsIfNeeded(force = false)
        }
    }

    fun retryReviews() {
        loadReviewsIfNeeded(force = true)
    }

    fun retryCharacters() {
        loadCharactersIfNeeded(force = true)
    }

    fun retryMediaStats() {
        loadMediaStatsIfNeeded(force = true)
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

        _uiState.update { it.copy(isReviewsLoading = true, reviewsError = null) }
        reviewsJob = viewModelScope.launch {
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
                throw ce
            }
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

        _uiState.update { it.copy(isCharactersLoading = true, charactersError = null) }
        charactersJob = viewModelScope.launch {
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
                throw ce
            }
        }
    }

    private fun loadMediaStatsIfNeeded(force: Boolean) {
        val key = currentKey ?: return
        val snapshot = _uiState.value
        if (!force && (snapshot.mediaStatsLoaded || snapshot.isMediaStatsLoading)) return

        mediaStatsJob?.cancel()
        if (snapshot.useDemoMode) {
            _uiState.update {
                it.copy(
                    scoreStats = FakeDetailExtras.scoreStatsFor(key.malId, key.mediaType),
                    videos = if (key.mediaType == MediaType.ANIME) {
                        FakeDetailExtras.videosFor(key.malId, key.mediaType)
                    } else {
                        emptyList()
                    },
                    themes = if (key.mediaType == MediaType.ANIME) {
                        FakeDetailExtras.themesFor(key.malId, key.mediaType)
                    } else {
                        null
                    },
                    externalLinks = FakeDetailExtras.externalLinksFor(key.malId, key.mediaType),
                    isMediaStatsLoading = false,
                    mediaStatsError = null,
                    mediaStatsLoaded = true,
                )
            }
            return
        }

        _uiState.update { it.copy(isMediaStatsLoading = true, mediaStatsError = null) }
        mediaStatsJob = viewModelScope.launch {
            try {
                coroutineScope {
                    val statsDeferred = async { jikanApiClient.fetchScoreStats(key.malId, key.mediaType) }
                    val videosDeferred = if (key.mediaType == MediaType.ANIME) {
                        async { jikanApiClient.fetchVideos(key.malId) }
                    } else {
                        null
                    }
                    val themesDeferred = if (key.mediaType == MediaType.ANIME) {
                        async { jikanApiClient.fetchThemes(key.malId) }
                    } else {
                        null
                    }
                    val linksDeferred = async { jikanApiClient.fetchExternalLinks(key.malId, key.mediaType) }

                    val statsResult = statsDeferred.await()
                    val videosResult = videosDeferred?.await()
                    val themesResult = themesDeferred?.await()
                    val linksResult = linksDeferred.await()

                    val anySuccess = statsResult.isSuccess ||
                        videosResult?.isSuccess == true ||
                        themesResult?.isSuccess == true ||
                        linksResult.isSuccess

                    val firstError = statsResult.exceptionOrNull()?.message
                        ?: videosResult?.exceptionOrNull()?.message
                        ?: themesResult?.exceptionOrNull()?.message
                        ?: linksResult.exceptionOrNull()?.message

                    _uiState.update { state ->
                        state.copy(
                            scoreStats = statsResult.getOrNull() ?: state.scoreStats,
                            videos = videosResult?.getOrNull() ?: state.videos,
                            themes = themesResult?.getOrNull() ?: state.themes,
                            externalLinks = linksResult.getOrNull() ?: state.externalLinks,
                            isMediaStatsLoading = false,
                            mediaStatsError = if (anySuccess) null else (firstError ?: "Unable to load stats and media"),
                            mediaStatsLoaded = anySuccess,
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            }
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

    private fun enrichRelatedAndRecommendations(
        relations: List<MediaRelation>,
        recommendations: List<MediaItem>,
    ) {
        val known = _uiState.value.enrichmentsMap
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
                } catch (_: Exception) {
                    // Best-effort artwork enrichment.
                }
            }
        }
        if (missingManga.isNotEmpty()) {
            viewModelScope.launch {
                try {
                    syncCoordinator.enrichMediaIds(missingManga, MediaType.MANGA)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    // Best-effort artwork enrichment.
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
