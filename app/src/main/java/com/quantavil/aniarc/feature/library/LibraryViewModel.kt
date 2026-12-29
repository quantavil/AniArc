package com.quantavil.aniarc.feature.library

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.domain.fake.FakeDetailExtras
import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubIndex
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.FilterState
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SortField
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.network.dub.DubInfoClient
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class LibraryUiState(
    val isLoading: Boolean = true,
    val mediaType: MediaType = MediaType.ANIME,
    val gridMode: Boolean = true,
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
    val showDubBadge: Boolean = true,
    val dubIndex: DubIndex = DubIndex(),
    val filter: FilterState = FilterState(status = ListStatus.CURRENT),
    val filteredItems: List<LibraryItem> = emptyList(),
    val statusCounts: Map<ListStatus?, Int> = emptyMap(),
    val availableGenres: List<String> = emptyList(),
    val availableFormats: List<String> = emptyList(),
    val isFilterSheetOpen: Boolean = false,
    val draftFilter: FilterState = FilterState(status = ListStatus.CURRENT),
    val draftMatchCount: Int = 0,
)

sealed interface LibraryUiEvent {
    data class ShowUndoAutoComplete(
        val title: String,
        val previousEntry: UserEntry,
    ) : LibraryUiEvent

    data class ShowMessage(
        val message: String,
    ) : LibraryUiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val dubInfoClient: DubInfoClient,
) : ViewModel() {

    private val _filter = MutableStateFlow(FilterState(status = ListStatus.CURRENT))
    private val _draftFilter = MutableStateFlow(FilterState(status = ListStatus.CURRENT))
    private val _isFilterSheetOpen = MutableStateFlow(false)
    private val _events = MutableSharedFlow<LibraryUiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<LibraryUiEvent> = _events.asSharedFlow()

    private val libraryPrefsFlow = preferencesRepository.preferences
        .map { prefs ->
            LibraryPrefs(
                mediaType = prefs.lastLibraryMediaType,
                gridMode = prefs.libraryGridMode,
                titleLanguage = prefs.titleLanguage,
                showDubBadge = prefs.showDubBadge,
                dubLanguage = prefs.dubLanguage,
                dubConfidence = prefs.dubConfidence,
                useDemoMode = prefs.useDemoMode,
            )
        }
        .distinctUntilChanged()

    init {
        viewModelScope.launch {
            libraryPrefsFlow
                .map { Triple(it.showDubBadge && !it.useDemoMode, it.dubLanguage, it.dubConfidence) }
                .distinctUntilChanged()
                .collectLatest { (shouldFetch, language, confidence) ->
                    if (shouldFetch) {
                        dubInfoClient.ensureLoaded(language, confidence)
                    }
                }
        }
    }

    private val entriesForActiveType = libraryPrefsFlow
        .map { it.mediaType }
        .distinctUntilChanged()
        .flatMapLatest { type ->
            mediaRepository.observeLibrary(type)
        }

    private val effectiveDubIndexFlow = combine(
        libraryPrefsFlow,
        dubInfoClient.dubIndex,
    ) { prefs, liveIndex ->
        if (prefs.useDemoMode) FakeDetailExtras.demoDubIndex() else liveIndex
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        combine(libraryPrefsFlow, effectiveDubIndexFlow, ::Pair),
        entriesForActiveType,
        _filter,
        _draftFilter,
        _isFilterSheetOpen,
    ) { (prefs, dubIndex), entries, filter, draftFilter, isSheetOpen ->
        val filtered = filterLibraryEntries(entries, filter, prefs.titleLanguage)
        val statusCounts = computeStatusCounts(entries)
        val availableGenres = collectAvailableGenres(entries)
        val availableFormats = collectAvailableFormats(entries)
        val effectiveDraft = draftFilter.copy(
            query = filter.query,
            status = filter.status,
        )
        val draftCount = if (isSheetOpen) {
            filterLibraryEntries(entries, effectiveDraft, prefs.titleLanguage).size
        } else {
            filtered.size
        }

        LibraryUiState(
            isLoading = false,
            mediaType = prefs.mediaType,
            gridMode = prefs.gridMode,
            titleLanguage = prefs.titleLanguage,
            showDubBadge = prefs.showDubBadge,
            dubIndex = dubIndex,
            filter = filter,
            filteredItems = filtered,
            statusCounts = statusCounts,
            availableGenres = availableGenres,
            availableFormats = availableFormats,
            isFilterSheetOpen = isSheetOpen,
            draftFilter = effectiveDraft,
            draftMatchCount = draftCount,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibraryUiState(),
    )

    fun selectMediaType(type: MediaType) {
        if (uiState.value.mediaType == type) return
        _filter.update { it.copy(formats = emptySet(), genres = emptySet()) }
        _draftFilter.update { it.copy(formats = emptySet(), genres = emptySet()) }
        viewModelScope.launch {
            preferencesRepository.setLastLibraryMediaType(type)
        }
    }

    fun toggleGridMode() {
        val nextGridMode = !uiState.value.gridMode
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
            val result = mediaRepository.incrementProgress(item.media.malId, item.media.mediaType)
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
        viewModelScope.launch {
            val result = mediaRepository.saveEntry(item.entry.copy(score = bounded))
            result.onFailure { error ->
                _events.emit(LibraryUiEvent.ShowMessage(error.message.orEmpty()))
            }
        }
    }

    fun deleteEntry(item: LibraryItem) {
        viewModelScope.launch {
            val result = mediaRepository.markForDeletion(item.media.malId, item.media.mediaType)
            result.onFailure { error ->
                _events.emit(LibraryUiEvent.ShowMessage(error.message.orEmpty()))
            }
        }
    }

    private data class LibraryPrefs(
        val mediaType: MediaType,
        val gridMode: Boolean,
        val titleLanguage: TitleLanguage,
        val showDubBadge: Boolean,
        val dubLanguage: DubLanguage,
        val dubConfidence: DubConfidence,
        val useDemoMode: Boolean,
    )

    companion object {
        val DEFAULT_SCORE_RANGE: IntRange = 0..10
        val DEFAULT_YEAR_RANGE: IntRange = 1970..2027
    }
}
