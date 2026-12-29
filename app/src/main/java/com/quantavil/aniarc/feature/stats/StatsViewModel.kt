package com.quantavil.aniarc.feature.stats

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.StatsSnapshot
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@Immutable
data class StatsUiState(
    val selectedScope: MediaType? = MediaType.ANIME,
    val stats: StatsSnapshot = StatsSnapshot(),
    val selectedScoreBar: Int? = null,
    val topRatedItems: List<LibraryItem> = emptyList(),
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val selectedScope = MutableStateFlow<MediaType?>(MediaType.ANIME)
    private val selectedScoreBar = MutableStateFlow<Int?>(null)

    private val statsFlow = selectedScope.flatMapLatest { scope ->
        mediaRepository.observeStats(scope)
    }

    private val topItemsFlow = selectedScope.flatMapLatest { scope ->
        mediaRepository.observeLibrary(scope).map { items ->
            items
                .filter { it.entry.score > 0 }
                .sortedWith(
                    compareByDescending<LibraryItem> { it.entry.score }
                        .thenByDescending { it.entry.progress }
                        .thenByDescending { it.media.meanScore ?: 0f },
                )
                .take(6)
        }
    }

    private val titleLangFlow = preferencesRepository.preferences.map { it.titleLanguage }

    val uiState: StateFlow<StatsUiState> = combine(
        selectedScope,
        statsFlow,
        selectedScoreBar,
        topItemsFlow,
        titleLangFlow,
    ) { scope, stats, scoreBar, topItems, titleLang ->
        StatsUiState(
            selectedScope = scope,
            stats = stats,
            selectedScoreBar = scoreBar,
            topRatedItems = topItems,
            titleLanguage = titleLang,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = StatsUiState(),
    )

    fun selectScope(scope: MediaType?) {
        if (selectedScope.value != scope) {
            selectedScope.value = scope
            selectedScoreBar.value = null
        }
    }

    fun toggleScoreBar(score: Int) {
        if (score !in 1..10) return
        selectedScoreBar.value = if (selectedScoreBar.value == score) null else score
    }
}
