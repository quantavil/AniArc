package com.quantavil.aniarc.feature.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.ExternalIds
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaKey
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
    private var hasStartedInitialSupplemental: Boolean = false
    private var observationJob: Job? = null
    private var detailFetchJob: Job? = null

    fun load(
        malId: Int,
        mediaType: MediaType,
        mediaKey: String? = null,
        anilistId: Int? = null,
    ) {
        val resolvedKey = mediaKey?.takeIf { it.isNotBlank() }
            ?: MediaKey.forIds(malId = malId.takeIf { it > 0 }, anilistId = anilistId).value
        val requestedKey = DetailKey(
            malId = malId,
            mediaType = mediaType,
            mediaKey = resolvedKey,
            anilistId = anilistId,
        )
        if (currentKey == requestedKey) return
        currentKey = requestedKey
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
                    _uiState.update { state ->
                        state.copy(
                            titleLanguage = prefs.titleLanguage,
                            perTitleAccentEnabled = prefs.perTitleAccent,
                            showDubBadge = prefs.showDubBadge,
                        )
                    }
                    if (!hasStartedInitialSupplemental) {
                        hasStartedInitialSupplemental = true
                        supplementalLoader.startProgressiveLoad(viewModelScope, requestedKey, _uiState)
                    }

                    supplementalLoader.syncDubStatus(
                        scope = viewModelScope,
                        key = requestedKey,
                        showDubBadge = prefs.showDubBadge,
                        language = prefs.dubLanguage,
                        confidence = prefs.dubConfidence,
                        forceReload = false,
                        uiState = _uiState,
                    )
                }
            }
            launch {
                mediaRepository.observeMediaItemByKey(resolvedKey, mediaType).collect { media ->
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
                mediaRepository.observeEntryByKey(resolvedKey, mediaType).collect { entry ->
                    _uiState.update { state -> state.copy(entry = entry) }
                }
            }
            launch {
                mediaRepository.observeEnrichmentByKey(resolvedKey, mediaType).collect { enrichment ->
                    if (enrichment != null) {
                        _uiState.update { state -> state.copy(enrichment = enrichment) }
                    }
                }
            }
            launch {
                mediaRepository.observeRelationsByKey(resolvedKey, mediaType).collect { relations ->
                    _uiState.update { state -> state.copy(relations = relations.toImmutableList()) }
                }
            }
            launch {
                val relevantKeysFlow = _uiState
                    .map { state ->
                        buildSet {
                            if (malId > 0) add(malId to mediaType)
                            state.relations.forEach { if (it.targetMalId > 0) add(it.targetMalId to it.targetType) }
                            state.recommendations.forEach { if (it.malId > 0) add(it.malId to it.mediaType) }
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
            val externalIds = ExternalIds(
                malId = key.malId.takeIf { it > 0 },
                anilistId = key.anilistId,
            )
            val result = mediaRepository.getMediaDetailByKey(
                mediaKey = key.effectiveMediaKey,
                externalIds = externalIds,
                type = key.mediaType,
            )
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
                    currentMedia = detail.media,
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
        currentMedia: MediaItem,
        relations: List<MediaRelation>,
        recommendations: List<MediaItem>,
    ) {
        val known = mediaRepository.observeAllEnrichmentsMap().first()
        val refreshCurrent = needsCurrentEnrichment(currentMedia, known)
        val missingAnime = collectEnrichmentIds(
            currentMedia = currentMedia,
            targetType = MediaType.ANIME,
            refreshCurrent = refreshCurrent,
            relations = relations,
            recommendations = recommendations,
            known = known,
        )
        val missingManga = collectEnrichmentIds(
            currentMedia = currentMedia,
            targetType = MediaType.MANGA,
            refreshCurrent = refreshCurrent,
            relations = relations,
            recommendations = recommendations,
            known = known,
        )

        if (missingAnime.isNotEmpty()) {
            launchEnrichment(missingAnime, MediaType.ANIME, "anime")
        }
        if (missingManga.isNotEmpty()) {
            launchEnrichment(missingManga, MediaType.MANGA, "manga")
        }
    }

    private fun needsCurrentEnrichment(
        media: MediaItem,
        known: Map<Pair<Int, MediaType>, AiringEnrichment>,
    ): Boolean {
        if (media.malId <= 0) return false
        val existing = known[media.malId to media.mediaType] ?: return true
        val isAiringOrUpcoming = media.airingStatus == "currently_airing" ||
            media.airingStatus == "not_yet_aired"
        if (media.mediaType != MediaType.ANIME || !isAiringOrUpcoming) return false
        val nowMs = System.currentTimeMillis()
        val staleByTtl = nowMs - existing.fetchedAtEpochMs >=
            com.quantavil.aniarc.core.network.anilist.AniListEnrichmentClient.AIRING_TTL_MS
        val expiredNextAiring = (existing.nextAiringAtEpochSec ?: 0L) <= (nowMs / 1_000L)
        return staleByTtl || expiredNextAiring
    }

    private fun collectEnrichmentIds(
        currentMedia: MediaItem,
        targetType: MediaType,
        refreshCurrent: Boolean,
        relations: List<MediaRelation>,
        recommendations: List<MediaItem>,
        known: Map<Pair<Int, MediaType>, AiringEnrichment>,
    ): List<Int> {
        val includeCurrent = currentMedia.mediaType == targetType && refreshCurrent
        return buildList {
            if (includeCurrent && currentMedia.malId > 0) add(currentMedia.malId)
            relations.filter { it.targetType == targetType && it.targetMalId > 0 }.forEach { add(it.targetMalId) }
            recommendations.filter { it.mediaType == targetType && it.malId > 0 }.forEach { add(it.malId) }
        }.filter { id ->
            (includeCurrent && id == currentMedia.malId) || (id to targetType) !in known
        }.distinct().take(SyncCoordinator.MAX_EXPLORE_ENRICH_IDS)
    }

    private fun launchEnrichment(
        ids: List<Int>,
        mediaType: MediaType,
        label: String,
    ) {
        viewModelScope.launch {
            runCatchingNonCancel {
                syncCoordinator.enrichMediaIds(ids, mediaType)
            }.onFailure { e ->
                Timber.w(e, "Failed to enrich related/recommended %s IDs", label)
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
            mediaRepository.incrementProgressByKey(key.effectiveMediaKey, key.mediaType)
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
            mediaRepository.markForDeletionByKey(key.effectiveMediaKey, key.mediaType)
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
