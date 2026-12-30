package com.quantavil.aniarc.feature.explore

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AnimeSeason
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.sync.SyncCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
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
    val seasonalYear: Int = AnimeSeason.current().year,
    val seasonalSeason: String = AnimeSeason.current().season,
    val seasonalItems: List<MediaItem> = emptyList(),
    val seasonalError: String? = null,
    val isLoadingSeasonal: Boolean = false,
    val isLoadingRankings: Boolean = false,
    val libraryEntriesMap: Map<Int, UserEntry> = emptyMap(),
    val enrichmentsMap: Map<Pair<Int, MediaType>, AiringEnrichment> = emptyMap(),
) {
    fun enrichmentFor(item: MediaItem): AiringEnrichment? =
        enrichmentsMap[item.malId to item.mediaType]
}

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
    private val syncCoordinator: SyncCoordinator,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExploreUiState())
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    private val _events = Channel<ExploreEvent>(Channel.BUFFERED)
    val events: Flow<ExploreEvent> = _events.receiveAsFlow()

    private data class SearchRequest(
        val query: String,
        val mediaType: MediaType,
        val nonce: Long,
        val immediate: Boolean = false,
    )

    private val searchRequests = MutableStateFlow<SearchRequest?>(null)
    private var searchNonce = 0L

    private var rankingsJob: Job? = null
    private var seasonalJob: Job? = null
    private var searchJob: Job? = null
    private var pendingAdds = mutableSetOf<Pair<Int, MediaType>>()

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

        // Observe ALL AniList enrichments keyed by (malId, mediaType) so non-library Explore cards also get HD art.
        viewModelScope.launch {
            mediaRepository.observeAllEnrichmentsMap().collect { map ->
                _uiState.update { it.copy(enrichmentsMap = map) }
            }
        }

        // Single cancellable search pipeline: immediate submits bypass debounce; typing debounces 300ms.
        viewModelScope.launch {
            searchRequests
                .debounce { req -> if (req == null || req.immediate || req.query.isBlank()) 0L else SEARCH_DEBOUNCE_MS }
                .collectLatest { req ->
                    if (req == null || req.query.isBlank()) {
                        searchJob?.cancel()
                        _uiState.update {
                            it.copy(
                                isSearching = false,
                                searchResults = emptyList(),
                                searchError = null,
                            )
                        }
                        return@collectLatest
                    }
                    executeSearch(req.query, req.mediaType)
                }
        }

        val initialSeason = AnimeSeason.current()
        loadSeasonalChart(initialSeason.year, initialSeason.season)
    }

    fun onQueryChange(newQuery: String) {
        val trimmed = newQuery.trim()
        if (trimmed.isEmpty()) {
            searchJob?.cancel()
            searchRequests.value = null
            _uiState.update {
                it.copy(
                    query = newQuery,
                    isSearching = false,
                    searchResults = emptyList(),
                    searchError = null,
                )
            }
        } else {
            val type = _uiState.value.mediaType
            _uiState.update { it.copy(query = newQuery, searchError = null) }
            searchRequests.value = SearchRequest(
                query = trimmed,
                mediaType = type,
                nonce = ++searchNonce,
                immediate = false,
            )
        }
    }

    fun clearQuery() {
        searchJob?.cancel()
        searchRequests.value = null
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
        searchRequests.value = SearchRequest(
            query = trimmed,
            mediaType = mediaType,
            nonce = ++searchNonce,
            immediate = true,
        )
    }

    fun retrySearch() {
        val trimmed = _uiState.value.query.trim()
        if (trimmed.isBlank()) return
        searchRequests.value = SearchRequest(
            query = trimmed,
            mediaType = _uiState.value.mediaType,
            nonce = ++searchNonce,
            immediate = true,
        )
    }

    fun onMediaTypeChange(newType: MediaType) {
        val current = _uiState.value
        if (current.mediaType == newType) return
        searchJob?.cancel()
        rankingsJob?.cancel()
        val validRankings = rankingIdsFor(newType)
        val nextRanking = validRankings.first()
        _uiState.update {
            it.copy(
                mediaType = newType,
                isSearching = false,
                searchError = null,
                searchResults = emptyList(),
                selectedRanking = nextRanking,
                rankingItems = emptyList(),
                rankingError = null,
            )
        }
        val trimmed = current.query.trim()
        if (trimmed.isNotEmpty()) {
            searchRequests.value = SearchRequest(
                query = trimmed,
                mediaType = newType,
                nonce = ++searchNonce,
                immediate = true,
            )
        } else {
            searchRequests.value = null
        }
    }

    fun selectRanking(rankingType: String) {
        val current = _uiState.value
        val valid = rankingIdsFor(current.mediaType)
        val effective = if (rankingType in valid) rankingType else valid.first()
        if (current.selectedRanking == effective && current.rankingItems.isNotEmpty() && current.rankingError == null) {
            return
        }
        _uiState.update { it.copy(selectedRanking = effective, rankingError = null) }
        loadRankings(current.mediaType, effective)
    }

    fun retryRankings() {
        val current = _uiState.value
        loadRankings(current.mediaType, current.selectedRanking)
    }

    fun initializeSeasonalChart(year: Int, season: String) {
        val normalizedSeason = normalizeSeason(season)
        val clampedYear = year.coerceIn(MIN_SEASON_YEAR, MAX_SEASON_YEAR)
        val current = _uiState.value
        if (current.seasonalYear == clampedYear &&
            current.seasonalSeason == normalizedSeason &&
            (current.seasonalItems.isNotEmpty() || current.isLoadingSeasonal)
        ) {
            return
        }
        loadSeasonalChart(clampedYear, normalizedSeason)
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
            try {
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
                        enrichMissingItems(items, MediaType.ANIME)
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(
                                isLoadingSeasonal = false,
                                seasonalError = err.message ?: "Unable to load seasonal anime.",
                            )
                        }
                    }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                _uiState.update { state ->
                    if (state.seasonalYear == clampedYear && state.seasonalSeason == normalizedSeason) {
                        state.copy(isLoadingSeasonal = false)
                    } else {
                        state
                    }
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
        val key = media.malId to media.mediaType
        if (!pendingAdds.add(key)) return
        viewModelScope.launch {
            try {
                val title = media.displayTitle(_uiState.value.titleLanguage)
                val result = mediaRepository.addToLibrary(media, ListStatus.PLANNING)
                result
                    .onSuccess {
                        _events.send(ExploreEvent.AddedToLibrary(title, media.malId, media.mediaType))
                    }
                    .onFailure {
                        _events.send(ExploreEvent.AddFailed(title))
                    }
            } finally {
                pendingAdds.remove(key)
            }
        }
    }

    private suspend fun executeSearch(trimmedQuery: String, mediaType: MediaType) {
        _uiState.update { it.copy(isSearching = true, searchError = null) }
        try {
            val result = mediaRepository.searchMedia(trimmedQuery, mediaType)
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
                    enrichMissingItems(items, mediaType)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            searchError = err.message ?: "Unable to complete search.",
                        )
                    }
                }
        } catch (ce: CancellationException) {
            throw ce
        } finally {
            _uiState.update { it.copy(isSearching = false) }
        }
    }

    private fun loadRankings(type: MediaType, rankingType: String) {
        rankingsJob?.cancel()
        _uiState.update { it.copy(isLoadingRankings = true, rankingError = null) }
        rankingsJob = viewModelScope.launch {
            try {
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
                        enrichMissingItems(items, type)
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(
                                isLoadingRankings = false,
                                rankingError = err.message ?: "Unable to load rankings.",
                            )
                        }
                    }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                _uiState.update { state ->
                    if (state.mediaType == type && state.selectedRanking == rankingType) {
                        state.copy(isLoadingRankings = false)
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
            } catch (_: Exception) {
                // Best-effort enrichment must never disrupt browsing.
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
        const val RANKING_TV = "tv"
        const val RANKING_MOVIE = "movie"
        const val RANKING_OVA = "ova"
        const val RANKING_SPECIAL = "special"
        const val RANKING_POPULAR = "bypopularity"
        const val RANKING_FAVORITE = "favorite"

        const val RANKING_MANGA = "manga"
        const val RANKING_ONESHOTS = "oneshots"
        const val RANKING_DOUJIN = "doujin"
        const val RANKING_NOVELS = "novels"
        const val RANKING_MANHWA = "manhwa"
        const val RANKING_MANHUA = "manhua"

        val ANIME_RANKING_IDS: List<String> = listOf(
            RANKING_AIRING,
            RANKING_UPCOMING,
            RANKING_ALL,
            RANKING_TV,
            RANKING_MOVIE,
            RANKING_OVA,
            RANKING_SPECIAL,
            RANKING_POPULAR,
            RANKING_FAVORITE,
        )

        val MANGA_RANKING_IDS: List<String> = listOf(
            RANKING_MANGA,
            RANKING_ALL,
            RANKING_ONESHOTS,
            RANKING_DOUJIN,
            RANKING_NOVELS,
            RANKING_MANHWA,
            RANKING_MANHUA,
            RANKING_POPULAR,
            RANKING_FAVORITE,
        )

        fun rankingIdsFor(type: MediaType): List<String> =
            if (type == MediaType.ANIME) ANIME_RANKING_IDS else MANGA_RANKING_IDS

        const val SEASON_WINTER = AnimeSeason.WINTER
        const val SEASON_SPRING = AnimeSeason.SPRING
        const val SEASON_SUMMER = AnimeSeason.SUMMER
        const val SEASON_FALL = AnimeSeason.FALL

        val SEASON_IDS: List<String> = AnimeSeason.ALL

        val DEFAULT_SEASONAL_YEAR: Int
            get() = AnimeSeason.current().year
        val DEFAULT_SEASONAL_SEASON: String
            get() = AnimeSeason.current().season
        const val MIN_SEASON_YEAR = 1970
        const val MAX_SEASON_YEAR = 2030
    }
}
