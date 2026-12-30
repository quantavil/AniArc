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
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

@Immutable
data class ExploreUiState(
    val query: String = "",
    val mediaType: MediaType = MediaType.ANIME,
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
    val isSearching: Boolean = false,
    val searchResults: List<MediaItem> = emptyList(),
    val hasSearchError: Boolean = false,
    val searchError: String? = null,
    val recentSearches: List<String> = emptyList(),
    val seasonalYear: Int = AnimeSeason.current().year,
    val seasonalSeason: String = AnimeSeason.current().season,
    val seasonalItems: List<MediaItem> = emptyList(),
    val hasSeasonalError: Boolean = false,
    val seasonalError: String? = null,
    val isLoadingSeasonal: Boolean = false,
    val libraryEntriesMap: Map<Int, UserEntry> = emptyMap(),
    val enrichmentsMap: Map<Pair<Int, MediaType>, AiringEnrichment> = emptyMap(),
) {
    fun enrichmentFor(item: MediaItem): AiringEnrichment? =
        enrichmentsMap[item.malId to item.mediaType]
}

@OptIn(FlowPreview::class)
@HiltViewModel
class ExploreViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val syncCoordinator: SyncCoordinator,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        preferencesRepository.currentPreferences.let { prefs ->
            ExploreUiState(
                titleLanguage = prefs?.titleLanguage ?: TitleLanguage.ENGLISH,
                recentSearches = prefs?.recentSearches?.take(MAX_RECENT_SEARCHES) ?: emptyList(),
            )
        },
    )
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    private val _events = Channel<QuickAddEvent>(Channel.BUFFERED)
    val events: Flow<QuickAddEvent> = _events.receiveAsFlow()

    private data class SearchRequest(
        val query: String,
        val mediaType: MediaType,
        val immediate: Boolean = false,
        val requestId: Long = 0L,
    )

    private val requestSeq = AtomicLong(0L)
    private val searchRequests = MutableStateFlow<SearchRequest?>(null)
    private val allEntriesByType = MutableStateFlow<Pair<Map<Int, UserEntry>, Map<Int, UserEntry>>>(
        emptyMap<Int, UserEntry>() to emptyMap(),
    )

    private var seasonalJob: Job? = null
    private val pendingAdds: MutableSet<Pair<Int, MediaType>> = ConcurrentHashMap.newKeySet()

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

        // Keep both anime and manga Room library maps warm so switching tabs never flashes mismatched IDs.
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
                        _uiState.update {
                            it.copy(
                                isSearching = false,
                                searchResults = emptyList(),
                                hasSearchError = false,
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
            searchRequests.value = null
            _uiState.update {
                it.copy(
                    query = newQuery,
                    isSearching = false,
                    searchResults = emptyList(),
                    hasSearchError = false,
                    searchError = null,
                )
            }
        } else {
            val type = _uiState.value.mediaType
            _uiState.update { it.copy(query = newQuery, hasSearchError = false, searchError = null) }
            searchRequests.value = SearchRequest(
                query = trimmed,
                mediaType = type,
                immediate = false,
                requestId = requestSeq.incrementAndGet(),
            )
        }
    }

    fun clearQuery() {
        searchRequests.value = null
        _uiState.update {
            it.copy(
                query = "",
                isSearching = false,
                searchResults = emptyList(),
                hasSearchError = false,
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
        _uiState.update { it.copy(query = trimmed, hasSearchError = false, searchError = null) }
        viewModelScope.launch {
            preferencesRepository.addRecentSearch(trimmed)
        }
        searchRequests.value = SearchRequest(
            query = trimmed,
            mediaType = mediaType,
            immediate = true,
            requestId = requestSeq.incrementAndGet(),
        )
    }

    fun retrySearch() {
        val trimmed = _uiState.value.query.trim()
        if (trimmed.isBlank()) return
        searchRequests.value = SearchRequest(
            query = trimmed,
            mediaType = _uiState.value.mediaType,
            immediate = true,
            requestId = requestSeq.incrementAndGet(),
        )
    }

    fun onMediaTypeChange(newType: MediaType) {
        val current = _uiState.value
        if (current.mediaType == newType) return
        val (animeMap, mangaMap) = allEntriesByType.value
        val activeMap = if (newType == MediaType.ANIME) animeMap else mangaMap
        _uiState.update {
            it.copy(
                mediaType = newType,
                libraryEntriesMap = activeMap,
                isSearching = false,
                hasSearchError = false,
                searchError = null,
                searchResults = emptyList(),
            )
        }
        val trimmed = current.query.trim()
        if (trimmed.isNotEmpty()) {
            searchRequests.value = SearchRequest(
                query = trimmed,
                mediaType = newType,
                immediate = true,
                requestId = requestSeq.incrementAndGet(),
            )
        } else {
            searchRequests.value = null
        }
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
                hasSeasonalError = false,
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
                                hasSeasonalError = false,
                                seasonalError = null,
                            )
                        }
                        enrichMissingItems(items, MediaType.ANIME)
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(
                                isLoadingSeasonal = false,
                                hasSeasonalError = true,
                                seasonalError = err.message?.takeIf { msg -> msg.isNotBlank() },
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

    private suspend fun executeSearch(trimmedQuery: String, mediaType: MediaType) {
        _uiState.update { it.copy(isSearching = true, hasSearchError = false, searchError = null) }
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
                            hasSearchError = false,
                            searchError = null,
                        )
                    }
                    enrichMissingItems(items, mediaType)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            hasSearchError = true,
                            searchError = err.message?.takeIf { msg -> msg.isNotBlank() },
                        )
                    }
                }
        } catch (ce: CancellationException) {
            throw ce
        } finally {
            _uiState.update { it.copy(isSearching = false) }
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
                Timber.w(e, "Failed to enrich explore items for %s", type)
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
