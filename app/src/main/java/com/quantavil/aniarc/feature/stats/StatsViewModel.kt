package com.quantavil.aniarc.feature.stats

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.domain.StatsCalculator
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.StatsSnapshot
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

enum class StatusBreakdownMode { COUNT, DAYS }
enum class GenreSortMode { COUNT, SCORE }
enum class TasteInsightMode { LIKED_MORE, RATED_LOWER }

@Immutable
data class StatsUiState(
    val isLoading: Boolean = false,
    val selectedScope: MediaType? = MediaType.ANIME,
    val stats: StatsSnapshot = StatsSnapshot(),
    val selectedScoreBar: Int? = null,
    val statusMode: StatusBreakdownMode = StatusBreakdownMode.COUNT,
    val genreMode: GenreSortMode = GenreSortMode.COUNT,
    val tasteMode: TasteInsightMode = TasteInsightMode.LIKED_MORE,
    val topRatedItems: ImmutableList<LibraryItem> = persistentListOf(),
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
    val activeTracker: TrackerProvider = TrackerProvider.MAL,
)

private data class ComputedScopeStats(val stats: StatsSnapshot, val topRatedItems: List<LibraryItem>)

private data class ComputedAllScopes(val byScope: Map<MediaType?, ComputedScopeStats>)

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val selectedScope = MutableStateFlow<MediaType?>(MediaType.ANIME)
    private val selectedScoreBar = MutableStateFlow<Int?>(null)
    private val statusMode = MutableStateFlow(StatusBreakdownMode.COUNT)
    private val genreMode = MutableStateFlow(GenreSortMode.COUNT)
    private val tasteMode = MutableStateFlow(TasteInsightMode.LIKED_MORE)

    // Single Room subscription computing Anime, Manga, and Overview together off the main thread,
    // so switching scopes is instant with zero empty-state or skeleton flashes.
    private val computedAllFlow = mediaRepository.observeLibrary(type = null)
        .map { allItems ->
            val animeItems = ArrayList<LibraryItem>()
            val mangaItems = ArrayList<LibraryItem>()
            for (item in allItems) {
                if (item.media.mediaType == MediaType.ANIME) animeItems.add(item) else mangaItems.add(item)
            }
            fun computeScope(items: List<LibraryItem>): ComputedScopeStats {
                val stats = StatsCalculator.compute(items)
                val topItems = items
                    .filter { it.entry.score > 0 }
                    .sortedWith(
                        compareByDescending<LibraryItem> { it.entry.score }
                            .thenByDescending { it.entry.progress }
                            .thenByDescending { it.media.meanScore ?: 0f },
                    )
                    .take(12)
                return ComputedScopeStats(stats = stats, topRatedItems = topItems)
            }
            ComputedAllScopes(
                byScope = mapOf(
                    MediaType.ANIME to computeScope(animeItems),
                    MediaType.MANGA to computeScope(mangaItems),
                    null to computeScope(allItems),
                ),
            )
        }
        .flowOn(Dispatchers.Default)

    private val displayPrefsFlow = preferencesRepository.preferences
        .map { it.titleLanguage to it.activeTracker }
        .distinctUntilChanged()

    private val modesFlow = combine(
        selectedScoreBar,
        statusMode,
        genreMode,
        tasteMode,
    ) { scoreBar, statusM, genreM, tasteM ->
        StatsModes(scoreBar, statusM, genreM, tasteM)
    }

    private val initialTitleLanguage = preferencesRepository.currentPreferences?.titleLanguage ?: TitleLanguage.ENGLISH
    private val initialTracker = preferencesRepository.currentPreferences?.activeTracker ?: TrackerProvider.MAL

    val uiState: StateFlow<StatsUiState> = combine(
        selectedScope,
        computedAllFlow,
        modesFlow,
        displayPrefsFlow,
    ) { scope, computedAll, modes, (titleLang, tracker) ->
        val computed = computedAll.byScope[scope] ?: ComputedScopeStats(StatsSnapshot(), emptyList())
        StatsUiState(
            isLoading = false,
            selectedScope = scope,
            stats = computed.stats,
            selectedScoreBar = modes.selectedScoreBar,
            statusMode = modes.statusMode,
            genreMode = modes.genreMode,
            tasteMode = modes.tasteMode,
            topRatedItems = computed.topRatedItems.toImmutableList(),
            titleLanguage = titleLang,
            activeTracker = tracker,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = StatsUiState(
                isLoading = true,
                titleLanguage = initialTitleLanguage,
                activeTracker = initialTracker,
            ),
        )

    fun selectScope(scope: MediaType?) {
        if (selectedScope.value != scope) {
            selectedScope.value = scope
            selectedScoreBar.value = null
            if (scope != MediaType.ANIME) {
                statusMode.value = StatusBreakdownMode.COUNT
            }
        }
    }

    fun toggleScoreBar(score: Int) {
        if (score !in 1..10) return
        selectedScoreBar.value = if (selectedScoreBar.value == score) null else score
    }

    fun selectStatusMode(mode: StatusBreakdownMode) {
        statusMode.value = mode
    }

    fun selectGenreMode(mode: GenreSortMode) {
        genreMode.value = mode
    }

    fun selectTasteMode(mode: TasteInsightMode) {
        tasteMode.value = mode
    }

    private data class StatsModes(
        val selectedScoreBar: Int?,
        val statusMode: StatusBreakdownMode,
        val genreMode: GenreSortMode,
        val tasteMode: TasteInsightMode,
    )
}
