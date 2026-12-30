package com.quantavil.aniarc.feature.explore

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.network.jikan.JikanApiClient
import com.quantavil.aniarc.core.sync.SyncCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

@Immutable
data class RankingsUiState(
    val mediaType: MediaType = MediaType.ANIME,
    val selectedRanking: String = RankingCategories.RANKING_AIRING,
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
    val items: List<MediaItem> = emptyList(),
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val errorMessage: String? = null,
    val libraryEntriesMap: Map<Int, UserEntry> = emptyMap(),
    val enrichmentsMap: Map<Pair<Int, MediaType>, AiringEnrichment> = emptyMap(),
) {
    fun enrichmentFor(item: MediaItem): AiringEnrichment? =
        enrichmentsMap[item.malId to item.mediaType]
}

@HiltViewModel
class RankingsViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val jikanApiClient: JikanApiClient,
    private val preferencesRepository: PreferencesRepository,
    private val syncCoordinator: SyncCoordinator,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        RankingsUiState(
            titleLanguage = preferencesRepository.currentPreferences?.titleLanguage ?: TitleLanguage.ENGLISH,
        ),
    )
    val uiState: StateFlow<RankingsUiState> = _uiState.asStateFlow()

    private val _events = Channel<QuickAddEvent>(Channel.BUFFERED)
    val events: Flow<QuickAddEvent> = _events.receiveAsFlow()

    private val allEntriesByType = MutableStateFlow<Pair<Map<Int, UserEntry>, Map<Int, UserEntry>>>(
        emptyMap<Int, UserEntry>() to emptyMap(),
    )
    private var loadJob: Job? = null
    private var initializedRoute: Pair<MediaType, String>? = null
    private val pendingAdds: MutableSet<Pair<Int, MediaType>> = ConcurrentHashMap.newKeySet()

    init {
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                _uiState.update { it.copy(titleLanguage = prefs.titleLanguage) }
            }
        }

        viewModelScope.launch {
            combine(
                mediaRepository.observeAllEntriesMap(MediaType.ANIME),
                mediaRepository.observeAllEntriesMap(MediaType.MANGA),
            ) { animeMap, mangaMap ->
                animeMap to mangaMap
            }.collect { (animeMap, mangaMap) ->
                allEntriesByType.value = animeMap to mangaMap
                _uiState.update { state ->
                    val activeMap = if (state.mediaType == MediaType.ANIME) animeMap else mangaMap
                    if (state.libraryEntriesMap == activeMap) state else state.copy(libraryEntriesMap = activeMap)
                }
            }
        }

        viewModelScope.launch {
            mediaRepository.observeAllEnrichmentsMap().collect { map ->
                _uiState.update { it.copy(enrichmentsMap = map) }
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
        val key = media.malId to media.mediaType
        if (!pendingAdds.add(key)) return
        viewModelScope.launch {
            try {
                val title = media.displayTitle(_uiState.value.titleLanguage)
                val result = mediaRepository.addToLibrary(media, ListStatus.PLANNING)
                result
                    .onSuccess {
                        _events.send(QuickAddEvent.AddedToLibrary(title, media.malId, media.mediaType))
                    }
                    .onFailure {
                        _events.send(QuickAddEvent.AddFailed(title))
                    }
            } finally {
                pendingAdds.remove(key)
            }
        }
    }

    private fun loadRankings(type: MediaType, rankingType: String) {
        loadJob?.cancel()
        val (animeMap, mangaMap) = allEntriesByType.value
        val activeMap = if (type == MediaType.ANIME) animeMap else mangaMap
        _uiState.update { state ->
            state.copy(
                mediaType = type,
                selectedRanking = rankingType,
                libraryEntriesMap = activeMap,
                items = if (state.mediaType == type && state.selectedRanking == rankingType) {
                    state.items
                } else {
                    emptyList()
                },
                isLoading = true,
                hasError = false,
                errorMessage = null,
            )
        }
        loadJob = viewModelScope.launch {
            try {
                val result = if (type == MediaType.ANIME && rankingType == RankingCategories.RANKING_ONA) {
                    jikanApiClient.fetchTopOna(limit = JIKAN_ONA_LIMIT).onSuccess { items ->
                        mediaRepository.upsertMediaItems(items)
                    }
                } else {
                    mediaRepository.fetchRankings(type, rankingType)
                }
                val latest = _uiState.value
                if (latest.mediaType != type || latest.selectedRanking != rankingType) return@launch
                result
                    .onSuccess { items ->
                        _uiState.update {
                            it.copy(
                                items = items,
                                isLoading = false,
                                hasError = false,
                                errorMessage = null,
                            )
                        }
                        enrichMissingItems(items, type)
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
            } catch (ce: CancellationException) {
                throw ce
            } finally {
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

    private fun enrichMissingItems(items: List<MediaItem>, type: MediaType) {
        val currentMap = _uiState.value.enrichmentsMap
        val missingIds = items
            .asSequence()
            .filter { it.mediaType == type }
            .map { it.malId }
            .filter { id -> (id to type) !in currentMap }
            .distinct()
            .take(SyncCoordinator.MAX_EXPLORE_ENRICH_IDS)
            .toList()
        if (missingIds.isEmpty()) return
        viewModelScope.launch {
            try {
                syncCoordinator.enrichMediaIds(missingIds, type)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Timber.w(e, "Failed to enrich ranking items for %s", type)
            }
        }
    }

    private companion object {
        const val JIKAN_ONA_LIMIT = 25
    }
}
