package com.quantavil.aniarc.feature.auth

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.BuildConfig
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.domain.repository.TrackerRepository
import com.quantavil.aniarc.core.network.mal.AuthCancelledException
import com.quantavil.aniarc.core.network.mal.MalAuthManager
import com.quantavil.aniarc.core.network.mal.MalStateMismatchException
import com.quantavil.aniarc.core.network.mal.MalTrackerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
enum class AuthPhase {
    IDLE,
    AWAITING_BROWSER,
    EXCHANGING_TOKEN,
    SYNCING_MAL,
    PREPARING_DEMO,
}

@Immutable
data class AuthUiState(
    val phase: AuthPhase = AuthPhase.IDLE,
    val syncStage: MediaType? = null,
    val animeCount: Int = 0,
    val mangaCount: Int = 0,
    @param:StringRes val errorMessageRes: Int? = null,
    val canRetryInitialSync: Boolean = false,
    val highlightDemo: Boolean = false,
    val isClientIdMissing: Boolean = BuildConfig.MAL_CLIENT_ID.isBlank(),
) {
    val isBusy: Boolean
        get() = phase == AuthPhase.EXCHANGING_TOKEN ||
            phase == AuthPhase.SYNCING_MAL ||
            phase == AuthPhase.PREPARING_DEMO
}

sealed interface AuthEvent {
    data object NavigateToHome : AuthEvent
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val malAuthManager: MalAuthManager,
    private val malTrackerRepository: MalTrackerRepository,
    private val trackerRepository: TrackerRepository,
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AuthUiState(
            highlightDemo = !malAuthManager.isClientIdConfigured,
            isClientIdMissing = !malAuthManager.isClientIdConfigured,
        ),
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _events = Channel<AuthEvent>(capacity = Channel.BUFFERED)
    val events: Flow<AuthEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            malAuthManager.pendingCallbackUri
                .filterNotNull()
                .collect {
                    val uri = malAuthManager.consumePendingCallbackUri() ?: return@collect
                    handleCallbackUri(uri)
                }
        }
        viewModelScope.launch {
            malTrackerRepository.syncProgress.collect { progress ->
                if (_uiState.value.phase == AuthPhase.SYNCING_MAL) {
                    _uiState.update { state ->
                        state.copy(
                            syncStage = progress.activeType ?: state.syncStage,
                            animeCount = progress.animeCount,
                            mangaCount = progress.mangaCount,
                        )
                    }
                }
            }
        }
    }

    fun startMalLogin(context: Context) {
        if (_uiState.value.isBusy) return
        if (!malAuthManager.isClientIdConfigured) {
            _uiState.update {
                it.copy(
                    phase = AuthPhase.IDLE,
                    errorMessageRes = R.string.auth_error_missing_client_id,
                    canRetryInitialSync = false,
                    highlightDemo = true,
                    isClientIdMissing = true,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    phase = AuthPhase.AWAITING_BROWSER,
                    errorMessageRes = null,
                    canRetryInitialSync = false,
                )
            }
            val authUri = runCatching { malAuthManager.createAuthorizationUri() }
                .getOrElse {
                    _uiState.update {
                        it.copy(
                            phase = AuthPhase.IDLE,
                            errorMessageRes = R.string.auth_error_missing_client_id,
                            highlightDemo = true,
                        )
                    }
                    return@launch
                }

            try {
                val customTabsIntent = CustomTabsIntent.Builder()
                    .setShowTitle(true)
                    .build()
                customTabsIntent.launchUrl(context, authUri)
            } catch (_: ActivityNotFoundException) {
                _uiState.update {
                    it.copy(
                        phase = AuthPhase.IDLE,
                        errorMessageRes = R.string.auth_error_browser_unavailable,
                        highlightDemo = true,
                    )
                }
            }
        }
    }

    fun onBrowserResumedWithoutCallback() {
        val current = _uiState.value
        if (current.phase == AuthPhase.AWAITING_BROWSER && malAuthManager.pendingCallbackUri.value == null) {
            _uiState.update { it.copy(phase = AuthPhase.IDLE) }
        }
    }

    fun handleCallbackUri(uri: Uri) {
        if (_uiState.value.phase == AuthPhase.EXCHANGING_TOKEN ||
            _uiState.value.phase == AuthPhase.SYNCING_MAL
        ) {
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    phase = AuthPhase.EXCHANGING_TOKEN,
                    errorMessageRes = null,
                    canRetryInitialSync = false,
                )
            }

            val tokenResult = malAuthManager.handleCallbackUri(uri)
            if (tokenResult.isFailure) {
                val error = tokenResult.exceptionOrNull()
                if (error is AuthCancelledException) {
                    // Canceling Custom Tabs resets cleanly without an error dialog.
                    _uiState.update { it.copy(phase = AuthPhase.IDLE, errorMessageRes = null) }
                    return@launch
                }
                val messageRes = if (error is MalStateMismatchException) {
                    R.string.auth_error_state_mismatch
                } else {
                    R.string.auth_error_token_exchange
                }
                _uiState.update {
                    it.copy(
                        phase = AuthPhase.IDLE,
                        errorMessageRes = messageRes,
                        canRetryInitialSync = false,
                    )
                }
                return@launch
            }

            performInitialSync()
        }
    }

    fun retry(context: Context) {
        if (_uiState.value.canRetryInitialSync) {
            viewModelScope.launch { performInitialSync() }
        } else {
            startMalLogin(context)
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessageRes = null) }
    }

    fun continueWithDemo(demoUsername: String) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    phase = AuthPhase.PREPARING_DEMO,
                    errorMessageRes = null,
                    canRetryInitialSync = false,
                )
            }
            mediaRepository.seedDemoDataIfEmpty()
            preferencesRepository.setAuthSession(
                username = demoUsername,
                avatarUrl = null,
                demoMode = true,
            )
            preferencesRepository.setLastSyncedEpochMs(System.currentTimeMillis())
            _events.send(AuthEvent.NavigateToHome)
        }
    }

    private suspend fun performInitialSync() {
        malTrackerRepository.resetSyncProgress()
        _uiState.update {
            it.copy(
                phase = AuthPhase.SYNCING_MAL,
                syncStage = MediaType.ANIME,
                animeCount = 0,
                mangaCount = 0,
                errorMessageRes = null,
                canRetryInitialSync = false,
            )
        }

        val profileResult = malTrackerRepository.fetchCurrentUser()
        if (profileResult.isFailure) {
            failInitialSync()
            return
        }
        val profile = profileResult.getOrThrow()

        val syncResult = if (trackerRepository.providerId == malTrackerRepository.providerId) {
            // Production binding active: Room persists synced items directly while MalTrackerRepository streams counts.
            mediaRepository.syncWithTracker()
        } else {
            // Fallback before Wave 3 binds MalTrackerRepository into CoreModules.
            val animeRes = malTrackerRepository.syncFullUserList(MediaType.ANIME)
            if (animeRes.isFailure) {
                failInitialSync()
                return
            }
            _uiState.update { it.copy(syncStage = MediaType.MANGA, animeCount = animeRes.getOrThrow().size) }
            val mangaRes = malTrackerRepository.syncFullUserList(MediaType.MANGA)
            if (mangaRes.isFailure) {
                failInitialSync()
                return
            }
            val animeMedia = animeRes.getOrThrow().map { it.first }
            val mangaMedia = mangaRes.getOrThrow().map { it.first }
            mediaRepository.upsertMediaItems(animeMedia + mangaMedia)
            _uiState.update { it.copy(mangaCount = mangaRes.getOrThrow().size) }
            Result.success(Unit)
        }

        if (syncResult.isFailure) {
            failInitialSync()
            return
        }

        preferencesRepository.setAuthSession(
            username = profile.username,
            avatarUrl = profile.avatarUrl,
            demoMode = false,
        )
        preferencesRepository.setLastSyncedEpochMs(System.currentTimeMillis())
        _events.send(AuthEvent.NavigateToHome)
    }

    private fun failInitialSync() {
        _uiState.update {
            it.copy(
                phase = AuthPhase.IDLE,
                errorMessageRes = R.string.auth_error_initial_sync,
                canRetryInitialSync = true,
            )
        }
    }
}
