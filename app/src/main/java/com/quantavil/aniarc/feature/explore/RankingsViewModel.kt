package com.quantavil.aniarc.feature.explore

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.DetailExtrasRepository
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.sync.SyncCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

@Immutable
data class RankingsUiState(
    val mediaType: MediaType = MediaType.ANIME,
    val selectedRanking: String = RankingCategories.RANKING_AIRING,
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
    val items: ImmutableList<MediaItem> = persistentListOf(),
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val errorMessage: String? = null,
    val libraryEntriesMap: ImmutableMap<String, UserEntry> = persistentMapOf(),
    val enrichmentsMap: ImmutableMap<Pair<String, MediaType>, AiringEnrichment> = persistentMapOf(),
) {
    fun enrichmentFor(item: MediaItem): AiringEnrichment? = enrichmentsMap[item.mediaKey to item.mediaType]
}

@HiltViewModel
class RankingsViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val detailExtrasRepository: DetailExtrasRepository,
    private val preferencesRepository: PreferencesRepository,
    private val syncCoordinator: SyncCoordinator,
) : ViewModel() {

    private val initialPrefs = preferencesRepository.currentPreferences
    private val _uiState = MutableStateFlow(
        RankingsUiState(
            titleLanguage = initialPrefs?.titleLanguage ?: TitleLanguage.ENGLISH,
        ),
    )
    val uiState: StateFlow<RankingsUiState> = _uiState.asStateFlow()

    private val itemActions = ExploreItemActions(
        scope = viewModelScope,
        mediaRepository = mediaRepository,
        syncCoordinator = syncCoordinator,
        logLabel = "ranking",
    )
    val events: Flow<QuickAddEvent> = itemActions.events

    private val allEntriesByType = MutableStateFlow<Pair<Map<String, UserEntry>, Map<String, UserEntry>>>(
        emptyMap<String, UserEntry>() to emptyMap(),
    )
    private var loadJob: Job? = null
    private val loadRequestSeq = AtomicLong(0L)
    private var initializedRoute: Pair<MediaType, String>? = null
    private var lastObservedAllowNsfw: Boolean = initialPrefs?.allowNsfw ?: true

    init {
        viewModelScope.launch {
            preferencesRepository.preferences
                .map { it.titleLanguage }
                .distinctUntilChanged()
                .collect { titleLanguage ->
                    _uiState.update { it.copy(titleLanguage = titleLanguage) }
                }
        }

        viewModelScope.launch {
            preferencesRepository.preferences
                .map { it.allowNsfw }
                .distinctUntilChanged()
                .collect { allowNsfw ->
                    val changed = allowNsfw != lastObservedAllowNsfw
                    lastObservedAllowNsfw = allowNsfw
                    if (!changed || initializedRoute == null) return@collect

                    val current = _uiState.value
                    loadRankings(current.mediaType, current.selectedRanking)
                }
        }

        viewModelScope.launch {
            mediaRepository.observeEntriesByType().collect { (animeMap, mangaMap) ->
                allEntriesByType.value = animeMap to mangaMap
                _uiState.update { state ->
                    val activeMap = if (state.mediaType == MediaType.ANIME) animeMap else mangaMap
                    if (state.libraryEntriesMap == activeMap) state else state.copy(libraryEntriesMap = activeMap.toImmutableMap())
                }
            }
        }

        viewModelScope.launch {
            mediaRepository.observeAllEnrichmentsMap().collect { map ->
                _uiState.update { it.copy(enrichmentsMap = map.toImmutableMap()) }
            }
        }
    }

    fun initialize(mediaType: MediaType, initialRanking: String) {
        val valid = RankingCategories.rankingIdsFor(mediaType)
        val effectiveRanking = if (initialRanking in valid) initialRanking else valid.first()
        val key = mediaType to effectiveRanking
        if (initializedRoute == key) return
        initializedRoute = key
        loadRankings(mediaType, effectiveRanking)
    }

    fun onMediaTypeChange(newType: MediaType) {
        val current = _uiState.value
        if (current.mediaType == newType) return
        val nextRanking = RankingCategories.rankingIdsFor(newType).first()
        loadRankings(newType, nextRanking)
    }

    fun selectRanking(rankingType: String) {
        val current = _uiState.value
        val valid = RankingCategories.rankingIdsFor(current.mediaType)
        val effective = if (rankingType in valid) rankingType else valid.first()
        if (current.selectedRanking == effective && current.items.isNotEmpty() && !current.hasError) {
            return
        }
        loadRankings(current.mediaType, effective)
    }

    fun retry() {
        val current = _uiState.value
        loadRankings(current.mediaType, current.selectedRanking)
    }

    fun quickAdd(media: MediaItem) {
        itemActions.quickAdd(media, _uiState.value.titleLanguage)
    }

    private fun loadRankings(type: MediaType, rankingType: String) {
        loadJob?.cancel()
        val requestId = loadRequestSeq.incrementAndGet()
        val (animeMap, mangaMap) = allEntriesByType.value
        val activeMap = if (type == MediaType.ANIME) animeMap else mangaMap
        _uiState.update { state ->
            state.copy(
                mediaType = type,
                selectedRanking = rankingType,
                libraryEntriesMap = activeMap.toImmutableMap(),
                items = if (state.mediaType == type && state.selectedRanking == rankingType) {
                    state.items
                } else {
                    persistentListOf()
                },
                isLoading = true,
                hasError = false,
                errorMessage = null,
            )
        }
        loadJob = viewModelScope.launch {
            try {
                val result = if (type == MediaType.ANIME && rankingType == RankingCategories.RANKING_ONA) {
                    detailExtrasRepository.fetchTopOna(limit = JIKAN_ONA_LIMIT).onSuccess { items ->
                        mediaRepository.upsertMediaItems(items)
                    }
                } else {
                    mediaRepository.fetchRankings(type, rankingType)
                }
                if (requestId != loadRequestSeq.get()) return@launch
                val latest = _uiState.value
                if (latest.mediaType != type || latest.selectedRanking != rankingType) return@launch
                result
                    .onSuccess { items ->
                        _uiState.update {
                            it.copy(
                                items = items.toImmutableList(),
                                isLoading = false,
                                hasError = false,
                                errorMessage = null,
                            )
                        }
                        itemActions.enrichMissingItems(items, type, _uiState.value.enrichmentsMap)
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                hasError = true,
                                errorMessage = err.message?.takeIf { msg -> msg.isNotBlank() },
                            )
                        }
                    }
            } finally {
                if (requestId == loadRequestSeq.get()) {
                    _uiState.update { state ->
                        if (state.mediaType == type && state.selectedRanking == rankingType) {
                            state.copy(isLoading = false)
                        } else {
                            state
                        }
                    }
                }
            }
        }
    }

    private companion object {
        const val JIKAN_ONA_LIMIT = 25
    }
}
