package com.quantavil.aniarc.feature.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.sync.SyncCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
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

@HiltViewModel
class DetailViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val syncCoordinator: SyncCoordinator,
    private val supplementalLoader: DetailSupplementalLoader,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        preferencesRepository.currentPreferences.let { prefs ->
            DetailUiState(
                titleLanguage = prefs?.titleLanguage ?: TitleLanguage.ENGLISH,
                perTitleAccentEnabled = prefs?.perTitleAccent ?: true,
                showDubBadge = prefs?.showDubBadge ?: true,
            )
        },
    )
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    private val _events = Channel<DetailEvent>(Channel.BUFFERED)
    val events: Flow<DetailEvent> = _events.receiveAsFlow()

    private var currentKey: DetailKey? = null
    private var lastDemoMode: Boolean? = null
    private var hasStartedInitialSupplemental: Boolean = false
    private var observationJob: Job? = null
    private var detailFetchJob: Job? = null

    fun load(malId: Int, mediaType: MediaType) {
        val requestedKey = DetailKey(malId, mediaType)
        if (currentKey == requestedKey) return
        currentKey = requestedKey
        lastDemoMode = null
        hasStartedInitialSupplemental = false

        observationJob?.cancel()
        detailFetchJob?.cancel()
        supplementalLoader.cancelAll()

        _uiState.update {
            DetailUiState(
                isLoading = true,
                titleLanguage = it.titleLanguage,
                perTitleAccentEnabled = it.perTitleAccentEnabled,
                showDubBadge = it.showDubBadge,
            )
        }

        observationJob = viewModelScope.launch {
            launch {
                preferencesRepository.preferences.collect { prefs ->
                    val demoChanged = lastDemoMode != null && lastDemoMode != prefs.useDemoMode
                    lastDemoMode = prefs.useDemoMode

                    _uiState.update { state ->
                        val base = state.copy(
                            titleLanguage = prefs.titleLanguage,
                            perTitleAccentEnabled = prefs.perTitleAccent,
                            showDubBadge = prefs.showDubBadge,
                        )
                        if (demoChanged) {
                            base.copy(
                                reviews = persistentListOf(),
                                isReviewsLoading = false,
                                reviewsError = null,
                                reviewsLoaded = false,
                                characters = persistentListOf(),
                                isCharactersLoading = false,
                                charactersError = null,
                                charactersLoaded = false,
                                scoreStats = null,
                                isScoreStatsLoading = false,
                                scoreStatsError = null,
                                scoreStatsLoaded = false,
                                videos = persistentListOf(),
                                isVideosLoading = false,
                                videosError = null,
                                videosLoaded = false,
                                themes = null,
                                isThemesLoading = false,
                                themesError = null,
                                themesLoaded = false,
                                externalLinks = persistentListOf(),
                                isExternalLinksLoading = false,
                                externalLinksError = null,
                                externalLinksLoaded = false,
                            )
                        } else {
                            base
                        }
                    }

                    if (demoChanged) {
                        supplementalLoader.cancelSupplementalJobs()
                        hasStartedInitialSupplemental = true
                        supplementalLoader.startProgressiveLoad(viewModelScope, requestedKey, _uiState)
                    } else if (!hasStartedInitialSupplemental) {
                        hasStartedInitialSupplemental = true
                        supplementalLoader.startProgressiveLoad(viewModelScope, requestedKey, _uiState)
                    }

                    supplementalLoader.syncDubStatus(
                        scope = viewModelScope,
                        key = requestedKey,
                        showDubBadge = prefs.showDubBadge,
                        language = prefs.dubLanguage,
                        confidence = prefs.dubConfidence,
                        forceReload = demoChanged,
                        uiState = _uiState,
                    )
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
                    _uiState.update { state -> state.copy(relations = relations.toImmutableList()) }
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
                        _uiState.update { state -> state.copy(enrichmentsMap = filteredMap.toImmutableMap()) }
                    }
            }
        }

        fetchRemoteDetail(requestedKey)
    }

    fun selectTab(tab: DetailTab) {
        if (_uiState.value.selectedTab != tab) {
            _uiState.update { it.copy(selectedTab = tab) }
        }
    }

    fun retryReviews() {
        val key = currentKey ?: return
        supplementalLoader.loadReviewsIfNeeded(viewModelScope, key, force = true, uiState = _uiState)
    }

    fun retryCharacters() {
        val key = currentKey ?: return
        supplementalLoader.loadCharactersIfNeeded(viewModelScope, key, force = true, uiState = _uiState)
    }

    fun retryMediaStats() {
        val key = currentKey ?: return
        supplementalLoader.loadMediaStatsIfNeeded(viewModelScope, key, onlyFailed = true, uiState = _uiState)
    }

    fun retryScoreStats() {
        val key = currentKey ?: return
        supplementalLoader.retryScoreStats(viewModelScope, key, _uiState)
    }

    fun retryVideos() {
        val key = currentKey ?: return
        supplementalLoader.retryVideos(viewModelScope, key, _uiState)
    }

    fun retryThemes() {
        val key = currentKey ?: return
        supplementalLoader.retryThemes(viewModelScope, key, _uiState)
    }

    fun retryExternalLinks() {
        val key = currentKey ?: return
        supplementalLoader.retryExternalLinks(viewModelScope, key, _uiState)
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
                        relations = if (detail.relations.isNotEmpty()) detail.relations.toImmutableList() else state.relations,
                        recommendations = detail.recommendations.toImmutableList(),
                        studios = if (detail.studios.isNotEmpty()) detail.studios.toImmutableList() else state.studios,
                        broadcastInfo = detail.broadcastInfo,
                        sourceMaterial = detail.sourceMaterial,
                        serialization = detail.serialization,
                        startDate = detail.startDate,
                        endDate = detail.endDate,
                        numScoringUsers = detail.numScoringUsers,
                        ageRating = detail.ageRating,
                        background = detail.background,
                        pictures = detail.pictures.toImmutableList(),
                        scoreStats = run {
                            val initial = detail.initialScoreStats
                            val existing = state.scoreStats
                            if (existing == null) {
                                initial
                            } else {
                                val existingStatusSum = existing.watching + existing.completed +
                                    existing.onHold + existing.dropped + existing.planToWatch
                                val initialStatusSum = initial?.let {
                                    it.watching + it.completed + it.onHold + it.dropped + it.planToWatch
                                } ?: 0
                                if (existingStatusSum == 0 && initial != null && initialStatusSum > 0) {
                                    existing.copy(
                                        watching = initial.watching,
                                        completed = initial.completed,
                                        onHold = initial.onHold,
                                        dropped = initial.dropped,
                                        planToWatch = initial.planToWatch,
                                        total = maxOf(existing.total, initial.total),
                                    )
                                } else {
                                    existing
                                }
                            }
                        },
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
                runCatchingNonCancel {
                    syncCoordinator.enrichMediaIds(missingAnime, MediaType.ANIME)
                }.onFailure { e ->
                    Timber.w(e, "Failed to enrich related/recommended anime IDs")
                }
            }
        }
        if (missingManga.isNotEmpty()) {
            viewModelScope.launch {
                runCatchingNonCancel {
                    syncCoordinator.enrichMediaIds(missingManga, MediaType.MANGA)
                }.onFailure { e ->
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
                runCatchingNonCancel {
                    preferencesRepository.setTitleLanguage(lang)
                }.onFailure { throwable ->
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
