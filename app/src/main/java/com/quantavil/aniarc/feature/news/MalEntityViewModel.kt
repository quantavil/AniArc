package com.quantavil.aniarc.feature.news

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.domain.model.MalEntityDetail
import com.quantavil.aniarc.core.domain.model.MalEntityKind
import com.quantavil.aniarc.core.domain.repository.DetailExtrasRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@Immutable
data class MalEntityUiState(
    val kind: MalEntityKind = MalEntityKind.PERSON,
    val malId: Int = 0,
    val fallbackName: String = "",
    val url: String = "",
    val detail: MalEntityDetail? = null,
    val isLoading: Boolean = false,
    val loadFailed: Boolean = false,
)

@HiltViewModel
class MalEntityViewModel @Inject constructor(
    private val detailExtrasRepository: DetailExtrasRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MalEntityUiState())
    val uiState: StateFlow<MalEntityUiState> = _uiState.asStateFlow()

    private var activeKey: Pair<MalEntityKind, Int>? = null
    private var loadJob: Job? = null

    fun load(
        kind: MalEntityKind,
        malId: Int,
        fallbackName: String,
        url: String,
        forceRetry: Boolean = false,
    ) {
        val key = kind to malId
        val hasActiveData = _uiState.value.detail != null || _uiState.value.isLoading
        if (!forceRetry && activeKey == key && hasActiveData) {
            return
        }
        activeKey = key
        loadJob?.cancel()

        _uiState.value = MalEntityUiState(
            kind = kind,
            malId = malId,
            fallbackName = fallbackName,
            url = url,
            isLoading = true,
            loadFailed = false,
        )

        loadJob = viewModelScope.launch {
            detailExtrasRepository.fetchEntityDetail(
                kind = kind,
                malId = malId,
                fallbackName = fallbackName,
                forceRefresh = forceRetry,
            )
                .onSuccess { detail ->
                    _uiState.update { state ->
                        state.copy(
                            detail = detail,
                            isLoading = false,
                            loadFailed = false,
                        )
                    }
                }
                .onFailure { error ->
                    Timber.w(error, "Failed to load MAL entity %s #%d", kind, malId)
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            loadFailed = true,
                        )
                    }
                }
        }
    }

    fun retry() {
        val state = _uiState.value
        if (state.malId <= 0) return
        load(
            kind = state.kind,
            malId = state.malId,
            fallbackName = state.fallbackName,
            url = state.url,
            forceRetry = true,
        )
    }
}
