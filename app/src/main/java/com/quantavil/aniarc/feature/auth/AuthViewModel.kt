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
import com.quantavil.aniarc.core.network.mal.AuthCancelledException
import com.quantavil.aniarc.core.network.mal.MalAuthManager
import com.quantavil.aniarc.core.network.mal.MalStateMismatchException
import com.quantavil.aniarc.core.network.mal.MalTrackerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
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
            val authUri = try {
                malAuthManager.createAuthorizationUri()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: IllegalArgumentException) {
                _uiState.update {
                    it.copy(
                        phase = AuthPhase.IDLE,
                        errorMessageRes = R.string.auth_error_missing_client_id,
                        highlightDemo = true,
                    )
                }
                return@launch
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        phase = AuthPhase.IDLE,
                        errorMessageRes = R.string.auth_error_token_exchange,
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

            val tokenResult = try {
                malAuthManager.handleCallbackUri(uri)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(t)
            }

            if (tokenResult.isFailure) {
                val error = tokenResult.exceptionOrNull()
                if (error is AuthCancelledException) {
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
            var navigated = false
            try {
                mediaRepository.seedDemoDataIfEmpty()
                preferencesRepository.setAuthSession(
                    username = demoUsername,
                    avatarUrl = null,
                    demoMode = true,
                )
                preferencesRepository.setLastSyncedEpochMs(System.currentTimeMillis())
                navigated = true
                _events.send(AuthEvent.NavigateToHome)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        phase = AuthPhase.IDLE,
                        errorMessageRes = R.string.auth_error_initial_sync,
                        canRetryInitialSync = false,
                    )
                }
            } finally {
                if (!navigated) {
                    _uiState.update { state ->
                        if (state.phase == AuthPhase.PREPARING_DEMO) state.copy(phase = AuthPhase.IDLE) else state
                    }
                }
            }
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

        var navigated = false
        try {
            val profileResult = malTrackerRepository.fetchCurrentUser()
            if (profileResult.isFailure) {
                failInitialSync()
                return
            }
            val profile = profileResult.getOrThrow()

            // Set auth session before syncing so SwitchingTrackerRepository routes to MAL, not fail-closed.
            preferencesRepository.setAuthSession(
                username = profile.username,
                avatarUrl = profile.avatarUrl,
                demoMode = false,
            )

            val syncResult = mediaRepository.syncWithTracker()
            if (syncResult.isFailure) {
                failInitialSync()
                return
            }

            preferencesRepository.setLastSyncedEpochMs(System.currentTimeMillis())
            navigated = true
            _events.send(AuthEvent.NavigateToHome)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            failInitialSync()
        } finally {
            if (!navigated) {
                _uiState.update { state ->
                    if (state.phase == AuthPhase.SYNCING_MAL) {
                        state.copy(phase = AuthPhase.IDLE)
                    } else {
                        state
                    }
                }
            }
        }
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
