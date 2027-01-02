package com.quantavil.aniarc.feature.library

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.BadgeCorner
import com.quantavil.aniarc.core.domain.model.CardBadgeConfig
import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubIndex
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.FilterState
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.ScoreFormat
import com.quantavil.aniarc.core.domain.model.SortField
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.DubRepository
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@Immutable
data class LibraryUiState(
    val isLoading: Boolean = true,
    val mediaType: MediaType = MediaType.ANIME,
    val gridMode: Boolean = true,
    val libraryGridColumns: Int = AppPreferences.DEFAULT_LIBRARY_GRID_COLUMNS,
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
    val showDubBadge: Boolean = true,
    val badgeConfig: CardBadgeConfig = CardBadgeConfig(),
    val dubIndex: DubIndex = DubIndex(),
    val filter: FilterState = FilterState(status = ListStatus.CURRENT),
    val filteredItems: ImmutableList<LibraryItem> = persistentListOf(),
    val statusCounts: ImmutableMap<ListStatus?, Int> = persistentMapOf(),
    val availableGenres: ImmutableList<String> = persistentListOf(),
    val availableFormats: ImmutableList<String> = persistentListOf(),
    val isFilterSheetOpen: Boolean = false,
    val draftFilter: FilterState = FilterState(status = ListStatus.CURRENT),
    val draftMatchCount: Int = 0,
    val activeTracker: TrackerProvider = TrackerProvider.MAL,
    val anilistScoreFormat: ScoreFormat = ScoreFormat.POINT_10_DECIMAL,
)

sealed interface LibraryUiEvent {
    data class ShowUndoAutoComplete(val title: String, val previousEntry: UserEntry) : LibraryUiEvent

    data class ShowMessage(val message: String) : LibraryUiEvent
}

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val dubRepository: DubRepository,
) : ViewModel() {

    private val _selectedMediaType = MutableStateFlow<MediaType?>(null)
    private val _gridModeOverride = MutableStateFlow<Boolean?>(null)
    private val _filter = MutableStateFlow(FilterState(status = ListStatus.CURRENT))
    private val _draftFilter = MutableStateFlow(FilterState(status = ListStatus.CURRENT))
    private val _isFilterSheetOpen = MutableStateFlow(false)
    private val _events = MutableSharedFlow<LibraryUiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<LibraryUiEvent> = _events.asSharedFlow()

    private val libraryPrefsFlow = combine(
        preferencesRepository.preferences
            .map { prefs ->
                LibraryPrefs(
                    mediaType = prefs.lastLibraryMediaType,
                    gridMode = prefs.libraryGridMode,
                    libraryGridColumns = prefs.libraryGridColumns,
                    titleLanguage = prefs.titleLanguage,
                    showDubBadge = prefs.showDubBadge,
                    badgeConfig = CardBadgeConfig(
                        showMalScore = prefs.showMalScoreBadge,
                        malScoreCorner = prefs.malScoreBadgeCorner,
                        showUserScore = prefs.showUserScoreBadge,
                        userScoreCorner = prefs.userScoreBadgeCorner,
                        showDubBadge = prefs.showDubBadge,
                        dubBadgeCorner = prefs.dubBadgeCorner,
                    ),
                    dubLanguage = prefs.dubLanguage,
                    dubConfidence = prefs.dubConfidence,
                    activeTracker = prefs.activeTracker,
                    anilistScoreFormat = prefs.anilistScoreFormat,
                )
            }
            .distinctUntilChanged(),
        _selectedMediaType,
        _gridModeOverride,
    ) { prefs, overrideType, overrideGrid ->
        prefs.copy(
            mediaType = overrideType ?: prefs.mediaType,
            gridMode = overrideGrid ?: prefs.gridMode,
        )
    }.distinctUntilChanged()

    init {
        viewModelScope.launch {
            preferencesRepository.preferences
                .map { it.lastLibraryMediaType to it.libraryGridMode }
                .distinctUntilChanged()
                .collect { (persistedType, persistedGrid) ->
                    if (_selectedMediaType.value == persistedType) {
                        _selectedMediaType.value = null
                    }
                    if (_gridModeOverride.value == persistedGrid) {
                        _gridModeOverride.value = null
                    }
                }
        }
        viewModelScope.launch {
            libraryPrefsFlow
                .map { Triple(it.showDubBadge, it.dubLanguage, it.dubConfidence) }
                .distinctUntilChanged()
                .collectLatest { (shouldFetch, language, confidence) ->
                    if (shouldFetch) {
                        dubRepository.ensureLoaded(language, confidence)
                    }
                }
        }
    }

    // Keep both Anime and Manga meta warm so toggling switches atomically on the next frame
    // without ever pairing the new tab with the old tab's entries.
    private val animeMetaFlow = mediaRepository.observeLibrary(MediaType.ANIME)
        .map { entries ->
            EntriesMeta(
                entries = entries,
                statusCounts = computeStatusCounts(entries),
                availableGenres = collectAvailableGenres(entries),
                availableFormats = collectAvailableFormats(entries),
            )
        }
        .flowOn(Dispatchers.Default)
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), replay = 1)
    private val mangaMetaFlow = mediaRepository.observeLibrary(MediaType.MANGA)
        .map { entries ->
            EntriesMeta(
                entries = entries,
                statusCounts = computeStatusCounts(entries),
                availableGenres = collectAvailableGenres(entries),
                availableFormats = collectAvailableFormats(entries),
            )
        }
        .flowOn(Dispatchers.Default)
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), replay = 1)

    private val allMetaFlow = combine(animeMetaFlow, mangaMetaFlow, ::Pair)

    private val effectiveDubIndexFlow = dubRepository.observeDubIndex()

    private val initialPrefs = preferencesRepository.currentPreferences

    val uiState: StateFlow<LibraryUiState> = combine(
        combine(libraryPrefsFlow, effectiveDubIndexFlow, ::Pair),
        allMetaFlow,
        _filter,
        _draftFilter,
        _isFilterSheetOpen,
    ) { (prefs, dubIndex), (animeMeta, mangaMeta), filter, draftFilter, isSheetOpen ->
        val meta = if (prefs.mediaType == MediaType.ANIME) animeMeta else mangaMeta
        val filtered = filterLibraryEntries(meta.entries, filter, prefs.titleLanguage)
        val effectiveDraft = draftFilter.copy(
            query = filter.query,
            status = filter.status,
        )
        val draftCount = if (isSheetOpen) {
            filterLibraryEntries(meta.entries, effectiveDraft, prefs.titleLanguage).size
        } else {
            filtered.size
        }

        LibraryUiState(
            isLoading = false,
            mediaType = prefs.mediaType,
            gridMode = prefs.gridMode,
            libraryGridColumns = prefs.libraryGridColumns,
            titleLanguage = prefs.titleLanguage,
            showDubBadge = prefs.showDubBadge,
            badgeConfig = prefs.badgeConfig,
            dubIndex = dubIndex,
            filter = filter,
            filteredItems = filtered.toImmutableList(),
            statusCounts = meta.statusCounts.toImmutableMap(),
            availableGenres = meta.availableGenres.toImmutableList(),
            availableFormats = meta.availableFormats.toImmutableList(),
            isFilterSheetOpen = isSheetOpen,
            draftFilter = effectiveDraft,
            draftMatchCount = draftCount,
            activeTracker = prefs.activeTracker,
            anilistScoreFormat = prefs.anilistScoreFormat,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = LibraryUiState(
                isLoading = true,
                mediaType = initialPrefs?.lastLibraryMediaType ?: MediaType.ANIME,
                gridMode = initialPrefs?.libraryGridMode ?: true,
                libraryGridColumns = initialPrefs?.libraryGridColumns ?: AppPreferences.DEFAULT_LIBRARY_GRID_COLUMNS,
                titleLanguage = initialPrefs?.titleLanguage ?: TitleLanguage.ENGLISH,
                showDubBadge = initialPrefs?.showDubBadge ?: true,
                badgeConfig = CardBadgeConfig(
                    showMalScore = initialPrefs?.showMalScoreBadge ?: true,
                    malScoreCorner = initialPrefs?.malScoreBadgeCorner ?: BadgeCorner.TOP_START,
                    showUserScore = initialPrefs?.showUserScoreBadge ?: true,
                    userScoreCorner = initialPrefs?.userScoreBadgeCorner ?: BadgeCorner.TOP_END,
                    showDubBadge = initialPrefs?.showDubBadge ?: true,
                    dubBadgeCorner = initialPrefs?.dubBadgeCorner ?: BadgeCorner.BOTTOM_START,
                ),
                activeTracker = initialPrefs?.activeTracker ?: TrackerProvider.MAL,
                anilistScoreFormat = initialPrefs?.anilistScoreFormat ?: ScoreFormat.POINT_10_DECIMAL,
            ),
        )

    fun selectMediaType(type: MediaType) {
        if ((_selectedMediaType.value ?: uiState.value.mediaType) == type) return
        // Switch immediately in memory so the toggle and cached list update on the next frame.
        _selectedMediaType.value = type
        _filter.update { it.copy(formats = emptySet(), genres = emptySet()) }
        _draftFilter.update { it.copy(formats = emptySet(), genres = emptySet()) }
        viewModelScope.launch {
            preferencesRepository.setLastLibraryMediaType(type)
        }
    }

    fun toggleGridMode() {
        val currentGridMode = _gridModeOverride.value ?: uiState.value.gridMode
        val nextGridMode = !currentGridMode
        // Flip immediately in memory so the layout toggle does not wait on DataStore disk I/O.
        _gridModeOverride.value = nextGridMode
        viewModelScope.launch {
            preferencesRepository.setLibraryGridMode(nextGridMode)
        }
    }

    fun selectStatus(status: ListStatus?) {
        _filter.update { it.copy(status = status) }
        _draftFilter.update { it.copy(status = status) }
    }

    fun onQueryChange(query: String) {
        _filter.update { it.copy(query = query) }
        _draftFilter.update { it.copy(query = query) }
    }

    fun clearAllFilters() {
        val cleared = FilterState(status = uiState.value.filter.status)
        _filter.value = cleared
        _draftFilter.value = cleared
    }

    fun openFilterSheet() {
        _draftFilter.value = _filter.value
        _isFilterSheetOpen.value = true
    }

    fun dismissFilterSheet() {
        _isFilterSheetOpen.value = false
    }

    fun applyFilterSheet() {
        val current = _filter.value
        _filter.value = _draftFilter.value.copy(
            query = current.query,
            status = current.status,
        )
        _isFilterSheetOpen.value = false
    }

    fun resetDraftFilter() {
        val current = _filter.value
        _draftFilter.value = FilterState(
            query = current.query,
            status = current.status,
        )
    }

    fun setDraftSortField(field: SortField) {
        _draftFilter.update { it.copy(sortField = field) }
    }

    fun toggleDraftSortDirection() {
        _draftFilter.update { it.copy(ascending = !it.ascending) }
    }

    fun setDraftUseMalScore(useMalScore: Boolean) {
        _draftFilter.update { it.copy(useMalScoreForRange = useMalScore) }
    }

    fun setDraftScoreRange(range: IntRange?) {
        val normalized = if (range == DEFAULT_SCORE_RANGE) null else range
        _draftFilter.update { it.copy(scoreRange = normalized) }
    }

    fun setDraftYearRange(range: IntRange?) {
        val normalized = if (range == DEFAULT_YEAR_RANGE) null else range
        _draftFilter.update { it.copy(yearRange = normalized) }
    }

    fun toggleDraftFormat(format: String) {
        _draftFilter.update { current ->
            val updated = if (format in current.formats) {
                current.formats - format
            } else {
                current.formats + format
            }
            current.copy(formats = updated)
        }
    }

    fun toggleDraftGenre(genre: String) {
        _draftFilter.update { current ->
            val updated = if (genre in current.genres) {
                current.genres - genre
            } else {
                current.genres + genre
            }
            current.copy(genres = updated)
        }
    }

    fun incrementProgress(item: LibraryItem) {
        viewModelScope.launch {
            val result = mediaRepository.incrementProgressByKey(item.media.mediaKey, item.media.mediaType)
            result.onSuccess { update ->
                if (update.autoCompleted) {
                    val title = item.media.displayTitle(uiState.value.titleLanguage)
                    _events.emit(
                        LibraryUiEvent.ShowUndoAutoComplete(
                            title = title,
                            previousEntry = update.previousEntry,
                        ),
                    )
                }
            }.onFailure { error ->
                _events.emit(
                    LibraryUiEvent.ShowMessage(error.message.orEmpty()),
                )
            }
        }
    }

    fun decrementProgress(item: LibraryItem) {
        val current = item.entry
        if (current.progress <= 0) return
        val nextProgress = (current.progress - 1).coerceAtLeast(0)
        val totalUnits = item.media.totalUnits?.takeIf { it > 0 }
        val dropOutOfCompleted = current.status == ListStatus.COMPLETED &&
            (totalUnits == null || nextProgress < totalUnits)
        val updated = current.copy(
            progress = nextProgress,
            status = if (dropOutOfCompleted) ListStatus.CURRENT else current.status,
            finishDate = if (dropOutOfCompleted) null else current.finishDate,
        )
        viewModelScope.launch {
            val result = mediaRepository.saveEntry(updated)
            result.onFailure { error ->
                _events.emit(LibraryUiEvent.ShowMessage(error.message.orEmpty()))
            }
        }
    }

    fun incrementVolume(item: LibraryItem) {
        val maxVolumes = item.media.totalVolumes
        val nextVolume = item.entry.volumesProgress + 1
        val clamped = if (maxVolumes != null && maxVolumes > 0) {
            nextVolume.coerceAtMost(maxVolumes)
        } else {
            nextVolume
        }
        if (clamped == item.entry.volumesProgress) return

        viewModelScope.launch {
            val result = mediaRepository.saveEntry(item.entry.copy(volumesProgress = clamped))
            result.onFailure { error ->
                _events.emit(LibraryUiEvent.ShowMessage(error.message.orEmpty()))
            }
        }
    }

    fun decrementVolume(item: LibraryItem) {
        if (item.entry.volumesProgress <= 0) return
        val nextVolume = (item.entry.volumesProgress - 1).coerceAtLeast(0)
        viewModelScope.launch {
            val result = mediaRepository.saveEntry(item.entry.copy(volumesProgress = nextVolume))
            result.onFailure { error ->
                _events.emit(LibraryUiEvent.ShowMessage(error.message.orEmpty()))
            }
        }
    }

    fun undoAutoComplete(previousEntry: UserEntry) {
        viewModelScope.launch {
            val result = mediaRepository.restoreEntry(previousEntry)
            result.onFailure { error ->
                _events.emit(LibraryUiEvent.ShowMessage(error.message.orEmpty()))
            }
        }
    }

    fun updateStatus(item: LibraryItem, status: ListStatus) {
        if (item.entry.status == status) return
        viewModelScope.launch {
            val result = mediaRepository.saveEntry(item.entry.copy(status = status))
            result.onFailure { error ->
                _events.emit(LibraryUiEvent.ShowMessage(error.message.orEmpty()))
            }
        }
    }

    fun updateScore(item: LibraryItem, score: Int) {
        val bounded = score.coerceIn(0, 10)
        if (item.entry.score == bounded) return
        val nextScoreRaw = if (bounded > 0) bounded * 10f else null
        viewModelScope.launch {
            val result = mediaRepository.saveEntry(
                item.entry.copy(
                    score = bounded,
                    scoreRaw = nextScoreRaw,
                ),
            )
            result.onFailure { error ->
                _events.emit(LibraryUiEvent.ShowMessage(error.message.orEmpty()))
            }
        }
    }

    fun updateScoreRaw(item: LibraryItem, scoreRaw: Float?) {
        val normalizedRaw = scoreRaw?.coerceIn(0f, 100f)?.takeIf { it > 0f }
        if (item.entry.scoreRaw == normalizedRaw) return
        val derivedScore = ScoreFormat.toMalInt10(normalizedRaw)
        viewModelScope.launch {
            val result = mediaRepository.saveEntry(
                item.entry.copy(
                    score = derivedScore,
                    scoreRaw = normalizedRaw,
                ),
            )
            result.onFailure { error ->
                _events.emit(LibraryUiEvent.ShowMessage(error.message.orEmpty()))
            }
        }
    }

    fun deleteEntry(item: LibraryItem) {
        viewModelScope.launch {
            val result = mediaRepository.markForDeletionByKey(item.media.mediaKey, item.media.mediaType)
            result.onFailure { error ->
                _events.emit(LibraryUiEvent.ShowMessage(error.message.orEmpty()))
            }
        }
    }

    private data class EntriesMeta(
        val entries: List<LibraryItem>,
        val statusCounts: Map<ListStatus?, Int>,
        val availableGenres: List<String>,
        val availableFormats: List<String>,
    )

    private data class LibraryPrefs(
        val mediaType: MediaType,
        val gridMode: Boolean,
        val libraryGridColumns: Int,
        val titleLanguage: TitleLanguage,
        val showDubBadge: Boolean,
        val badgeConfig: CardBadgeConfig,
        val dubLanguage: DubLanguage,
        val dubConfidence: DubConfidence,
        val activeTracker: TrackerProvider,
        val anilistScoreFormat: ScoreFormat,
    )

    companion object {
        val DEFAULT_SCORE_RANGE: IntRange = 0..10
        val DEFAULT_YEAR_RANGE: IntRange = 1970..(LocalDate.now().year + 2)
    }
}
