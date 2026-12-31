package com.quantavil.aniarc.feature.explore

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AnimeSeason
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

@Immutable
data class SeasonalChartUiState(
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
    val seasonalYear: Int = AnimeSeason.current().year,
    val seasonalSeason: String = AnimeSeason.current().season,
    val seasonalItems: ImmutableList<MediaItem> = persistentListOf(),
    val hasSeasonalError: Boolean = false,
    val seasonalError: String? = null,
    val isLoadingSeasonal: Boolean = false,
    val libraryEntriesMap: ImmutableMap<Int, UserEntry> = persistentMapOf(),
    val enrichmentsMap: ImmutableMap<Pair<Int, MediaType>, AiringEnrichment> = persistentMapOf(),
) {
    fun enrichmentFor(item: MediaItem): AiringEnrichment? = enrichmentsMap[item.malId to item.mediaType]
}

@HiltViewModel
class SeasonalChartViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    syncCoordinator: SyncCoordinator,
) : ViewModel() {

    private val initialPrefs = preferencesRepository.currentPreferences
    private val _localState = MutableStateFlow(
        SeasonalChartUiState(
            titleLanguage = initialPrefs?.titleLanguage ?: TitleLanguage.ENGLISH,
        ),
    )

    private val itemActions = ExploreItemActions(
        scope = viewModelScope,
        mediaRepository = mediaRepository,
        syncCoordinator = syncCoordinator,
        logLabel = "seasonal",
    )
    val events: Flow<QuickAddEvent> = itemActions.events

    private val prefsSliceFlow = preferencesRepository.preferences
        .map { prefs -> prefs.titleLanguage to prefs.allowNsfw }
        .distinctUntilChanged()

    private val animeEntriesFlow = mediaRepository.observeAllEntriesMap(MediaType.ANIME)
    private val enrichmentsFlow = mediaRepository.observeAllEnrichmentsMap()

    val uiState: StateFlow<SeasonalChartUiState> = combine(
        _localState,
        prefsSliceFlow,
        animeEntriesFlow,
        enrichmentsFlow,
    ) { local, (titleLang, _), animeEntries, enrichments ->
        local.copy(
            titleLanguage = titleLang,
            libraryEntriesMap = animeEntries.toImmutableMap(),
            enrichmentsMap = enrichments.toImmutableMap(),
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = _localState.value,
        )

    private var seasonalJob: Job? = null
    private val seasonalRequestSeq = AtomicLong(0L)
    private var lastObservedAllowNsfw: Boolean = initialPrefs?.allowNsfw ?: true

    init {
        viewModelScope.launch {
            preferencesRepository.preferences
                .map { it.allowNsfw }
                .distinctUntilChanged()
                .collect { allowNsfw ->
                    val changed = allowNsfw != lastObservedAllowNsfw
                    lastObservedAllowNsfw = allowNsfw
                    if (!changed) return@collect

                    val current = _localState.value
                    if (current.seasonalItems.isNotEmpty() || current.hasSeasonalError || current.isLoadingSeasonal) {
                        loadSeasonalChart(current.seasonalYear, current.seasonalSeason)
                    }
                }
        }
    }

    fun initializeSeasonalChart(year: Int, season: String) {
        val normalizedSeason = normalizeSeason(season)
        val clampedYear = year.coerceIn(ExploreViewModel.MIN_SEASON_YEAR, ExploreViewModel.MAX_SEASON_YEAR)
        val current = _localState.value
        val matchesCurrent = current.seasonalYear == clampedYear && current.seasonalSeason == normalizedSeason
        val hasDataOrFlight = current.seasonalItems.isNotEmpty() || current.isLoadingSeasonal
        if (matchesCurrent && hasDataOrFlight) {
            return
        }
        loadSeasonalChart(clampedYear, normalizedSeason)
    }

    fun loadSeasonalChart(year: Int, season: String) {
        val normalizedSeason = normalizeSeason(season)
        val clampedYear = year.coerceIn(ExploreViewModel.MIN_SEASON_YEAR, ExploreViewModel.MAX_SEASON_YEAR)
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

    fun retrySeasonalChart() {
        val current = _localState.value
        loadSeasonalChart(current.seasonalYear, current.seasonalSeason)
    }

    fun quickAdd(media: MediaItem) {
        itemActions.quickAdd(media, uiState.value.titleLanguage)
    }

    private fun normalizeSeason(season: String): String = when (season.trim().lowercase()) {
        AnimeSeason.WINTER -> AnimeSeason.WINTER
        AnimeSeason.SPRING -> AnimeSeason.SPRING
        AnimeSeason.SUMMER -> AnimeSeason.SUMMER
        AnimeSeason.FALL -> AnimeSeason.FALL
        else -> AnimeSeason.current().season
    }
}
