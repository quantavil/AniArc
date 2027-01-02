package com.quantavil.aniarc.feature.explore

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AnimeSeason
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.UserEntry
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

@Immutable
data class ExploreUiState(
    val query: String = "",
    val mediaType: MediaType = MediaType.ANIME,
    val allowNsfw: Boolean = true,
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
    val activeTracker: TrackerProvider = TrackerProvider.MAL,
    val isSearching: Boolean = false,
    val searchResults: ImmutableList<MediaItem> = persistentListOf(),
    val hasSearchError: Boolean = false,
    val searchError: String? = null,
    val recentSearches: ImmutableList<String> = persistentListOf(),
    val seasonalYear: Int = AnimeSeason.current().year,
    val seasonalSeason: String = AnimeSeason.current().season,
    val seasonalItems: ImmutableList<MediaItem> = persistentListOf(),
    val isLoadingSeasonal: Boolean = false,
    val hasSeasonalError: Boolean = false,
    val seasonalError: String? = null,
    val libraryEntriesMap: ImmutableMap<String, UserEntry> = persistentMapOf(),
    val enrichmentsMap: ImmutableMap<Pair<String, MediaType>, AiringEnrichment> = persistentMapOf(),
    val cachedArtworkItems: ImmutableList<MediaItem> = persistentListOf(),
    val cachedTileArtwork: ImmutableMap<Pair<MediaType, TrackerProvider>, ExploreTileArtwork> = persistentMapOf(),
) {
    fun enrichmentFor(item: MediaItem): AiringEnrichment? = enrichmentsMap[item.mediaKey to item.mediaType]
}

@OptIn(FlowPreview::class)
@HiltViewModel
class ExploreViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val syncCoordinator: SyncCoordinator,
    private val artworkCache: ExploreTileArtworkCache,
) : ViewModel() {

    private val initialPrefs = preferencesRepository.currentPreferences
    private val initialSeason = AnimeSeason.current()
    private val initialSeasonKey = "${initialSeason.year}_${initialSeason.season}"
    private val _localState = MutableStateFlow(
        ExploreUiState(
            allowNsfw = initialPrefs?.allowNsfw ?: true,
            titleLanguage = initialPrefs?.titleLanguage ?: TitleLanguage.ENGLISH,
            activeTracker = initialPrefs?.activeTracker ?: TrackerProvider.MAL,
            recentSearches = (initialPrefs?.recentSearches?.take(MAX_RECENT_SEARCHES) ?: emptyList()).toImmutableList(),
            cachedTileArtwork = artworkCache.loadAll(initialSeasonKey).toImmutableMap(),
        ),
    )

    private val itemActions = ExploreItemActions(
        scope = viewModelScope,
        mediaRepository = mediaRepository,
        syncCoordinator = syncCoordinator,
        logLabel = "explore",
    )
    val events: Flow<QuickAddEvent> = itemActions.events

    private data class SearchRequest(val query: String, val mediaType: MediaType, val immediate: Boolean = false, val requestId: Long = 0L)

    private val requestSeq = AtomicLong(0L)
    private val searchRequests = MutableStateFlow<SearchRequest?>(null)

    private val entriesByTypeFlow = mediaRepository.observeEntriesByType()

    private data class ExplorePrefsSlice(
        val titleLanguage: TitleLanguage,
        val recentSearches: List<String>,
        val allowNsfw: Boolean,
        val activeTracker: TrackerProvider,
    )

    private val prefsSliceFlow = preferencesRepository.preferences
        .map { prefs ->
            ExplorePrefsSlice(
                titleLanguage = prefs.titleLanguage,
                recentSearches = prefs.recentSearches.take(MAX_RECENT_SEARCHES),
                allowNsfw = prefs.allowNsfw,
                activeTracker = prefs.activeTracker,
            )
        }
        .distinctUntilChanged()

    private val enrichmentsFlow = mediaRepository.observeAllEnrichmentsMap()

    private val artworkPoolsByTypeFlow = mediaRepository.observeArtworkPoolsByType(ARTWORK_POOL_LIMIT)

    val uiState: StateFlow<ExploreUiState> = combine(
        _localState,
        prefsSliceFlow,
        entriesByTypeFlow,
        enrichmentsFlow,
        artworkPoolsByTypeFlow,
    ) { local, prefsSlice, (animeMap, mangaMap), enrichments, (animePool, mangaPool) ->
        val activeMap = if (local.mediaType == MediaType.ANIME) animeMap else mangaMap
        val activePool = if (local.mediaType == MediaType.ANIME) animePool else mangaPool
        local.copy(
            allowNsfw = prefsSlice.allowNsfw,
            titleLanguage = prefsSlice.titleLanguage,
            activeTracker = prefsSlice.activeTracker,
            recentSearches = prefsSlice.recentSearches.toImmutableList(),
            libraryEntriesMap = activeMap.toImmutableMap(),
            enrichmentsMap = enrichments.toImmutableMap(),
            cachedArtworkItems = activePool.toImmutableList(),
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Lazily,
            initialValue = _localState.value,
        )

    private var seasonalJob: Job? = null
    private val seasonalRequestSeq = AtomicLong(0L)
    private val searchRequestSeq = AtomicLong(0L)
    private var lastObservedAllowNsfw: Boolean = initialPrefs?.allowNsfw ?: true
    private var lastObservedTracker: TrackerProvider = initialPrefs?.activeTracker ?: TrackerProvider.MAL

    init {
        // Single cancellable search pipeline: immediate submits bypass debounce; typing debounces 300ms.
        viewModelScope.launch {
            searchRequests
                .debounce { req -> if (req == null || req.immediate || req.query.isBlank()) 0L else SEARCH_DEBOUNCE_MS }
                .collectLatest { req ->
                    if (req == null || req.query.isBlank()) {
                        _localState.update {
                            it.copy(
                                isSearching = false,
                                searchResults = persistentListOf(),
                                hasSearchError = false,
                                searchError = null,
                            )
                        }
                        return@collectLatest
                    }
                    executeSearch(req.query, req.mediaType)
                }
        }

        // Reload active seasonal chart and search when NSFW preference changes.
        viewModelScope.launch {
            preferencesRepository.preferences
                .map { it.allowNsfw }
                .distinctUntilChanged()
                .collect { allowNsfw ->
                    val changed = allowNsfw != lastObservedAllowNsfw
                    lastObservedAllowNsfw = allowNsfw
                    if (!changed) return@collect

                    val current = _localState.value
                    if (current.seasonalItems.isNotEmpty() || current.isLoadingSeasonal) {
                        loadSeasonalChart(current.seasonalYear, current.seasonalSeason)
                    }
                    val trimmed = current.query.trim()
                    if (trimmed.isNotEmpty()) {
                        searchRequests.value = SearchRequest(
                            query = trimmed,
                            mediaType = current.mediaType,
                            immediate = true,
                            requestId = requestSeq.incrementAndGet(),
                        )
                    }
                }
        }

        // Reload search and seasonal chart when the active tracker changes.
        viewModelScope.launch {
            preferencesRepository.preferences
                .map { it.activeTracker }
                .distinctUntilChanged()
                .collect { tracker ->
                    val changed = tracker != lastObservedTracker
                    lastObservedTracker = tracker
                    if (!changed) return@collect

                    val current = _localState.value
                    _localState.update {
                        it.copy(
                            searchResults = persistentListOf(),
                            seasonalItems = persistentListOf(),
                            hasSearchError = false,
                            searchError = null,
                            hasSeasonalError = false,
                            seasonalError = null,
                        )
                    }
                    if (current.seasonalItems.isNotEmpty() || current.isLoadingSeasonal) {
                        loadSeasonalChart(current.seasonalYear, current.seasonalSeason)
                    }
                    val trimmed = current.query.trim()
                    if (trimmed.isNotEmpty()) {
                        searchRequests.value = SearchRequest(
                            query = trimmed,
                            mediaType = current.mediaType,
                            immediate = true,
                            requestId = requestSeq.incrementAndGet(),
                        )
                    }
                }
        }
    }

    fun onQueryChange(newQuery: String) {
        val trimmed = newQuery.trim()
        if (trimmed.isEmpty()) {
            searchRequests.value = null
            _localState.update {
                it.copy(
                    query = newQuery,
                    isSearching = false,
                    searchResults = persistentListOf(),
                    hasSearchError = false,
                    searchError = null,
                )
            }
        } else {
            val type = _localState.value.mediaType
            _localState.update { it.copy(query = newQuery, hasSearchError = false, searchError = null) }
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
        _localState.update {
            it.copy(
                query = "",
                isSearching = false,
                searchResults = persistentListOf(),
                hasSearchError = false,
                searchError = null,
            )
        }
    }

    fun submitSearch(queryOverride: String? = null) {
        val raw = queryOverride ?: _localState.value.query
        val trimmed = raw.trim()
        if (trimmed.isBlank()) {
            clearQuery()
            return
        }
        val mediaType = _localState.value.mediaType
        _localState.update { it.copy(query = trimmed, hasSearchError = false, searchError = null) }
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
        val trimmed = _localState.value.query.trim()
        if (trimmed.isBlank()) return
        searchRequests.value = SearchRequest(
            query = trimmed,
            mediaType = _localState.value.mediaType,
            immediate = true,
            requestId = requestSeq.incrementAndGet(),
        )
    }

    fun onMediaTypeChange(newType: MediaType) {
        val current = _localState.value
        if (current.mediaType == newType) return
        _localState.update {
            it.copy(
                mediaType = newType,
                isSearching = false,
                hasSearchError = false,
                searchError = null,
                searchResults = persistentListOf(),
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
        val current = _localState.value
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
        val requestId = seasonalRequestSeq.incrementAndGet()
        _localState.update {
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
                if (requestId != seasonalRequestSeq.get()) return@launch
                result
                    .onSuccess { items ->
                        _localState.update {
                            it.copy(
                                seasonalItems = items.toImmutableList(),
                                isLoadingSeasonal = false,
                                hasSeasonalError = false,
                                seasonalError = null,
                            )
                        }
                        itemActions.enrichMissingItems(items, MediaType.ANIME, uiState.value.enrichmentsMap)
                    }
                    .onFailure { err ->
                        _localState.update {
                            it.copy(
                                isLoadingSeasonal = false,
                                hasSeasonalError = true,
                                seasonalError = err.message?.takeIf { msg -> msg.isNotBlank() },
                            )
                        }
                    }
            } finally {
                if (requestId == seasonalRequestSeq.get()) {
                    _localState.update { state ->
                        if (state.seasonalYear == clampedYear && state.seasonalSeason == normalizedSeason) {
                            state.copy(isLoadingSeasonal = false)
                        } else {
                            state
                        }
                    }
                }
            }
        }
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
        itemActions.quickAdd(media, uiState.value.titleLanguage)
    }

    internal fun persistTileArtwork(mediaType: MediaType, tracker: TrackerProvider, seasonKey: String, artwork: ExploreTileArtwork) {
        val key = mediaType to tracker
        if (_localState.value.cachedTileArtwork[key] == artwork) return
        _localState.update { state ->
            val updated = LinkedHashMap(state.cachedTileArtwork)
            updated[key] = artwork
            state.copy(cachedTileArtwork = updated.toImmutableMap())
        }
        artworkCache.save(mediaType, tracker, seasonKey, artwork)
    }

    private suspend fun executeSearch(trimmedQuery: String, mediaType: MediaType) {
        val requestId = searchRequestSeq.incrementAndGet()
        _localState.update { it.copy(isSearching = true, hasSearchError = false, searchError = null) }
        try {
            val result = mediaRepository.searchMedia(trimmedQuery, mediaType)
            if (requestId != searchRequestSeq.get()) return
            val latest = _localState.value
            if (latest.query.trim() != trimmedQuery || latest.mediaType != mediaType) return
            result
                .onSuccess { items ->
                    _localState.update {
                        it.copy(
                            isSearching = false,
                            searchResults = items.toImmutableList(),
                            hasSearchError = false,
                            searchError = null,
                        )
                    }
                    itemActions.enrichMissingItems(items, mediaType, uiState.value.enrichmentsMap)
                }
                .onFailure { err ->
                    _localState.update {
                        it.copy(
                            isSearching = false,
                            hasSearchError = true,
                            searchError = err.message?.takeIf { msg -> msg.isNotBlank() },
                        )
                    }
                }
        } finally {
            if (requestId == searchRequestSeq.get()) {
                _localState.update { it.copy(isSearching = false) }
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
        const val ARTWORK_POOL_LIMIT = EXPLORE_ARTWORK_POOL_LIMIT

        const val SEASON_WINTER = AnimeSeason.WINTER
        const val SEASON_SPRING = AnimeSeason.SPRING
        const val SEASON_SUMMER = AnimeSeason.SUMMER
        const val SEASON_FALL = AnimeSeason.FALL

        val SEASON_IDS: List<String> = AnimeSeason.ALL

        val DEFAULT_SEASONAL_SEASON: String
            get() = AnimeSeason.current().season
        const val MIN_SEASON_YEAR = 1970
        const val MAX_SEASON_YEAR = 2030
    }
}
