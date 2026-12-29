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
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class ExploreUiState(
    val query: String = "",
    val mediaType: MediaType = MediaType.ANIME,
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
    val isSearching: Boolean = false,
    val searchResults: List<MediaItem> = emptyList(),
    val searchError: String? = null,
    val recentSearches: List<String> = emptyList(),
    val selectedRanking: String = ExploreViewModel.RANKING_AIRING,
    val rankingItems: List<MediaItem> = emptyList(),
    val rankingError: String? = null,
    val seasonalYear: Int = ExploreViewModel.DEFAULT_SEASONAL_YEAR,
    val seasonalSeason: String = ExploreViewModel.DEFAULT_SEASONAL_SEASON,
    val seasonalItems: List<MediaItem> = emptyList(),
    val seasonalError: String? = null,
    val isLoadingSeasonal: Boolean = false,
    val isLoadingRankings: Boolean = false,
    val libraryEntriesMap: Map<Int, UserEntry> = emptyMap(),
    val enrichmentsMap: Map<Int, AiringEnrichment> = emptyMap(),
)

sealed interface ExploreEvent {
    data class AddedToLibrary(
        val title: String,
        val malId: Int,
        val mediaType: MediaType,
    ) : ExploreEvent

    data class AddFailed(
        val title: String,
    ) : ExploreEvent
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class ExploreViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExploreUiState())
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    private val _events = Channel<ExploreEvent>(Channel.BUFFERED)
    val events: Flow<ExploreEvent> = _events.receiveAsFlow()

    private var rankingsJob: Job? = null
    private var seasonalJob: Job? = null
    private var immediateSearchJob: Job? = null

    init {
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                _uiState.update { state ->
                    state.copy(
                        titleLanguage = prefs.titleLanguage,
                        recentSearches = prefs.recentSearches.take(MAX_RECENT_SEARCHES),
                    )
                }
            }
        }

        // Keep Room library cross-check map live for whichever media type is active.
        viewModelScope.launch {
            _uiState
                .map { it.mediaType }
                .distinctUntilChanged()
                .flatMapLatest { type -> mediaRepository.observeAllEntriesMap(type) }
                .collect { entriesMap ->
                    _uiState.update { it.copy(libraryEntriesMap = entriesMap) }
                }
        }

        // Keep Room AniList enrichments live so Explore rankings display HD covers and accents.
        viewModelScope.launch {
            _uiState
                .map { it.mediaType }
                .distinctUntilChanged()
                .flatMapLatest { type -> mediaRepository.observeLibrary(type) }
                .collect { libItems ->
                    val map = libItems
                        .mapNotNull { item -> item.enrichment?.let { item.media.malId to it } }
                        .toMap()
                    _uiState.update { it.copy(enrichmentsMap = map) }
                }
        }

        // 300ms debounced live search across query and Anime/Manga scope changes.
        viewModelScope.launch {
            _uiState
                .map { it.query.trim() to it.mediaType }
                .distinctUntilChanged()
                .debounce(SEARCH_DEBOUNCE_MS)
                .collectLatest { (trimmedQuery, type) ->
                    if (trimmedQuery.isBlank()) {
                        immediateSearchJob?.cancel()
                        _uiState.update {
                            it.copy(
                                isSearching = false,
                                searchResults = emptyList(),
                                searchError = null,
                            )
                        }
                        return@collectLatest
                    }
                    executeSearch(trimmedQuery, type)
                }
        }

        loadRankings(MediaType.ANIME, RANKING_AIRING)
        loadSeasonalChart(DEFAULT_SEASONAL_YEAR, DEFAULT_SEASONAL_SEASON)
    }

    fun onQueryChange(newQuery: String) {
        if (newQuery.isBlank()) {
            immediateSearchJob?.cancel()
            _uiState.update {
                it.copy(
                    query = newQuery,
                    isSearching = false,
                    searchResults = emptyList(),
                    searchError = null,
                )
            }
        } else {
            _uiState.update { it.copy(query = newQuery, searchError = null) }
        }
    }

    fun clearQuery() {
        immediateSearchJob?.cancel()
        _uiState.update {
            it.copy(
                query = "",
                isSearching = false,
                searchResults = emptyList(),
                searchError = null,
            )
        }
    }

    fun submitSearch(queryOverride: String? = null) {
        val raw = queryOverride ?: _uiState.value.query
        val trimmed = raw.trim()
        if (trimmed.isBlank()) {
            clearQuery()
            return
        }
        val mediaType = _uiState.value.mediaType
        _uiState.update { it.copy(query = trimmed, searchError = null) }
        viewModelScope.launch {
            preferencesRepository.addRecentSearch(trimmed)
        }
        immediateSearchJob?.cancel()
        immediateSearchJob = viewModelScope.launch {
            executeSearch(trimmed, mediaType)
        }
    }

    fun retrySearch() {
        val trimmed = _uiState.value.query.trim()
        if (trimmed.isBlank()) return
        val mediaType = _uiState.value.mediaType
        immediateSearchJob?.cancel()
        immediateSearchJob = viewModelScope.launch {
            executeSearch(trimmed, mediaType)
        }
    }

    fun onMediaTypeChange(newType: MediaType) {
        val current = _uiState.value
        if (current.mediaType == newType) return
        _uiState.update {
            it.copy(
                mediaType = newType,
                searchError = null,
                rankingError = null,
                searchResults = emptyList(),
            )
        }
        loadRankings(newType, current.selectedRanking)
    }

    fun selectRanking(rankingType: String) {
        val current = _uiState.value
        if (current.selectedRanking == rankingType && current.rankingItems.isNotEmpty() && current.rankingError == null) {
            return
        }
        _uiState.update { it.copy(selectedRanking = rankingType, rankingError = null) }
        loadRankings(current.mediaType, rankingType)
    }

    fun retryRankings() {
        val current = _uiState.value
        loadRankings(current.mediaType, current.selectedRanking)
    }

    fun loadSeasonalChart(year: Int, season: String) {
        val normalizedSeason = normalizeSeason(season)
        val clampedYear = year.coerceIn(MIN_SEASON_YEAR, MAX_SEASON_YEAR)
        seasonalJob?.cancel()
        _uiState.update {
            it.copy(
                seasonalYear = clampedYear,
                seasonalSeason = normalizedSeason,
                isLoadingSeasonal = true,
                seasonalError = null,
            )
        }
        seasonalJob = viewModelScope.launch {
            val result = mediaRepository.fetchSeasonalAnime(clampedYear, normalizedSeason)
            result
                .onSuccess { items ->
                    _uiState.update {
                        it.copy(
                            seasonalItems = items,
                            isLoadingSeasonal = false,
                            seasonalError = null,
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingSeasonal = false,
                            seasonalError = err.message ?: "Unable to load seasonal anime.",
                        )
                    }
                }
        }
    }

    fun retrySeasonalChart() {
        val current = _uiState.value
        loadSeasonalChart(current.seasonalYear, current.seasonalSeason)
    }

    fun removeRecentSearch(query: String) {
        viewModelScope.launch {
            preferencesRepository.removeRecentSearch(query)
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            preferencesRepository.clearRecentSearches()
        }
    }

    fun quickAdd(media: MediaItem) {
        viewModelScope.launch {
            val title = media.displayTitle(_uiState.value.titleLanguage)
            val result = mediaRepository.addToLibrary(media, ListStatus.PLANNING)
            result
                .onSuccess {
                    _events.send(ExploreEvent.AddedToLibrary(title, media.malId, media.mediaType))
                }
                .onFailure {
                    _events.send(ExploreEvent.AddFailed(title))
                }
        }
    }

    private suspend fun executeSearch(trimmedQuery: String, mediaType: MediaType) {
        _uiState.update { it.copy(isSearching = true, searchError = null) }
        val result = mediaRepository.searchMedia(trimmedQuery, mediaType)
        // Guard against stale results arriving after query/type changed.
        val latest = _uiState.value
        if (latest.query.trim() != trimmedQuery || latest.mediaType != mediaType) return
        result
            .onSuccess { items ->
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        searchResults = items,
                        searchError = null,
                    )
                }
            }
            .onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        searchError = err.message ?: "Unable to complete search.",
                    )
                }
            }
    }

    private fun loadRankings(type: MediaType, rankingType: String) {
        rankingsJob?.cancel()
        _uiState.update { it.copy(isLoadingRankings = true, rankingError = null) }
        rankingsJob = viewModelScope.launch {
            val result = mediaRepository.fetchRankings(type, rankingType)
            val latest = _uiState.value
            if (latest.mediaType != type || latest.selectedRanking != rankingType) return@launch
            result
                .onSuccess { items ->
                    _uiState.update {
                        it.copy(
                            rankingItems = items,
                            isLoadingRankings = false,
                            rankingError = null,
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingRankings = false,
                            rankingError = err.message ?: "Unable to load rankings.",
                        )
                    }
                }
        }
    }

    private fun normalizeSeason(season: String): String = when (season.trim().lowercase()) {
        SEASON_WINTER -> SEASON_WINTER
        SEASON_SPRING -> SEASON_SPRING
        SEASON_SUMMER -> SEASON_SUMMER
        SEASON_FALL -> SEASON_FALL
        else -> DEFAULT_SEASONAL_SEASON
    }

    companion object {
        const val SEARCH_DEBOUNCE_MS = 300L
        const val MAX_RECENT_SEARCHES = 8

        const val RANKING_AIRING = "airing"
        const val RANKING_UPCOMING = "upcoming"
        const val RANKING_ALL = "all"
        const val RANKING_POPULAR = "bypopularity"

        val RANKING_IDS: List<String> = listOf(
            RANKING_AIRING,
            RANKING_UPCOMING,
            RANKING_ALL,
            RANKING_POPULAR,
        )

        const val SEASON_WINTER = "winter"
        const val SEASON_SPRING = "spring"
        const val SEASON_SUMMER = "summer"
        const val SEASON_FALL = "fall"

        val SEASON_IDS: List<String> = listOf(
            SEASON_WINTER,
            SEASON_SPRING,
            SEASON_SUMMER,
            SEASON_FALL,
        )

        const val DEFAULT_SEASONAL_YEAR = 2027
        const val DEFAULT_SEASONAL_SEASON = SEASON_WINTER
        const val FALL_PREVIEW_YEAR = 2026
        const val MIN_SEASON_YEAR = 1970
        const val MAX_SEASON_YEAR = 2030
    }
}
