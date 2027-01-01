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
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.data.TrackerRegistry
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.network.anilist.AniListAuthCancelledException
import com.quantavil.aniarc.core.network.anilist.AniListAuthManager
import com.quantavil.aniarc.core.network.anilist.AniListGraphQlClient
import com.quantavil.aniarc.core.network.anilist.AniListSessionExpiredException
import com.quantavil.aniarc.core.network.anilist.AniListStateMismatchException
import com.quantavil.aniarc.core.network.mal.AuthCancelledException
import com.quantavil.aniarc.core.network.mal.MalAuthManager
import com.quantavil.aniarc.core.network.mal.MalSessionExpiredException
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
    SYNCING_ANILIST,
}

@Immutable
data class AuthUiState(
    val phase: AuthPhase = AuthPhase.IDLE,
    val syncStage: MediaType? = null,
    val animeCount: Int = 0,
    val mangaCount: Int = 0,
    @param:StringRes val errorMessageRes: Int? = null,
    val canRetryInitialSync: Boolean = false,
    val isClientIdMissing: Boolean = BuildConfig.MAL_CLIENT_ID.isBlank(),
    val isAniListClientIdMissing: Boolean = BuildConfig.ANILIST_CLIENT_ID.isBlank(),
    val lastAttemptedProvider: TrackerProvider = TrackerProvider.MAL,
) {
    val isBusy: Boolean
        get() = phase == AuthPhase.EXCHANGING_TOKEN ||
            phase == AuthPhase.SYNCING_MAL ||
            phase == AuthPhase.SYNCING_ANILIST
}

sealed interface AuthEvent {
    data object NavigateToHome : AuthEvent
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val malAuthManager: MalAuthManager,
    private val malTrackerRepository: MalTrackerRepository,
    private val aniListAuthManager: AniListAuthManager,
    private val aniListGraphQlClient: AniListGraphQlClient,
    private val trackerRegistry: TrackerRegistry,
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AuthUiState(
            isClientIdMissing = !malAuthManager.isClientIdConfigured,
            isAniListClientIdMissing = !aniListAuthManager.isClientIdConfigured,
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
            aniListAuthManager.pendingCallbackUri
                .filterNotNull()
                .collect {
                    val uri = aniListAuthManager.consumePendingCallbackUri() ?: return@collect
                    handleAniListCallbackUri(uri)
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
        viewModelScope.launch {
            val aniListService = trackerRegistry.requireService(TrackerProvider.ANILIST)
            aniListService.syncProgress.collect { progress ->
                if (_uiState.value.phase == AuthPhase.SYNCING_ANILIST) {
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
                    isClientIdMissing = true,
                    lastAttemptedProvider = TrackerProvider.MAL,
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
                    lastAttemptedProvider = TrackerProvider.MAL,
                )
            }
            val authUri = createAuthUriOrShowError(
                missingClientIdRes = R.string.auth_error_missing_client_id,
                fallbackErrorRes = R.string.auth_error_token_exchange,
                block = malAuthManager::createAuthorizationUri,
            ) ?: return@launch

            launchCustomTab(
                context = context,
                authUri = authUri,
                browserUnavailableRes = R.string.auth_error_browser_unavailable,
            )
        }
    }

    fun startAniListLogin(context: Context) {
        if (_uiState.value.isBusy) return
        if (!aniListAuthManager.isClientIdConfigured) {
            _uiState.update {
                it.copy(
                    phase = AuthPhase.IDLE,
                    errorMessageRes = R.string.auth_error_missing_anilist_client_id,
                    canRetryInitialSync = false,
                    isAniListClientIdMissing = true,
                    lastAttemptedProvider = TrackerProvider.ANILIST,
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
                    lastAttemptedProvider = TrackerProvider.ANILIST,
                )
            }
            val authUri = createAuthUriOrShowError(
                missingClientIdRes = R.string.auth_error_missing_anilist_client_id,
                fallbackErrorRes = R.string.auth_error_anilist_sign_in,
                block = aniListAuthManager::createAuthorizationUri,
            ) ?: return@launch

            launchCustomTab(
                context = context,
                authUri = authUri,
                browserUnavailableRes = R.string.auth_error_anilist_browser_unavailable,
            )
        }
    }

    fun onBrowserResumedWithoutCallback() {
        val current = _uiState.value
        val noPendingCallback = malAuthManager.pendingCallbackUri.value == null &&
            aniListAuthManager.pendingCallbackUri.value == null
        if (current.phase == AuthPhase.AWAITING_BROWSER && noPendingCallback) {
            viewModelScope.launch {
                runCatchingNonCancel {
                    malAuthManager.cancelAuthorization()
                    aniListAuthManager.cancelAuthorization()
                }
            }
            _uiState.update { it.copy(phase = AuthPhase.IDLE) }
        }
    }

    fun handleCallbackUri(uri: Uri) {
        if (_uiState.value.isBusy) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    phase = AuthPhase.EXCHANGING_TOKEN,
                    errorMessageRes = null,
                    canRetryInitialSync = false,
                    lastAttemptedProvider = TrackerProvider.MAL,
                )
            }

            val tokenResult = runCatchingNonCancel {
                malAuthManager.handleCallbackUri(uri).getOrThrow()
            }

            if (tokenResult.isFailure) {
                val error = tokenResult.exceptionOrNull()
                if (error is AuthCancelledException) {
                    _uiState.update { it.copy(phase = AuthPhase.IDLE, errorMessageRes = null) }
                    return@launch
                }
                val messageRes = when (error) {
                    is MalStateMismatchException -> R.string.auth_error_state_mismatch
                    is MalSessionExpiredException -> R.string.auth_error_session_expired
                    else -> R.string.auth_error_token_exchange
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

    fun handleAniListCallbackUri(uri: Uri) {
        if (_uiState.value.isBusy) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    phase = AuthPhase.EXCHANGING_TOKEN,
                    errorMessageRes = null,
                    canRetryInitialSync = false,
                    lastAttemptedProvider = TrackerProvider.ANILIST,
                )
            }

            val tokenResult = runCatchingNonCancel {
                aniListAuthManager.handleCallbackUri(uri).getOrThrow()
            }

            if (tokenResult.isFailure) {
                val error = tokenResult.exceptionOrNull()
                val messageRes = when (error) {
                    is AniListAuthCancelledException -> R.string.auth_error_anilist_cancelled
                    is AniListStateMismatchException -> R.string.auth_error_anilist_state_mismatch
                    is AniListSessionExpiredException -> R.string.auth_error_session_expired
                    else -> R.string.auth_error_anilist_sign_in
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

            completeAniListSignIn()
        }
    }

    fun retry(context: Context) {
        val state = _uiState.value
        if (state.canRetryInitialSync) {
            viewModelScope.launch {
                when (state.lastAttemptedProvider) {
                    TrackerProvider.ANILIST -> completeAniListSignIn()
                    TrackerProvider.MAL -> performInitialSync()
                }
            }
        } else {
            when (state.lastAttemptedProvider) {
                TrackerProvider.ANILIST -> startAniListLogin(context)
                TrackerProvider.MAL -> startMalLogin(context)
            }
        }
    }

    fun continueAsGuest() {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            runCatchingNonCancel {
                malAuthManager.clearSession()
                aniListAuthManager.signOut()
                preferencesRepository.clearAuthSession()
                preferencesRepository.clearAniListAuthSession()
                preferencesRepository.setGuestMode(true)
            }
            _events.send(AuthEvent.NavigateToHome)
        }
    }

    private suspend fun createAuthUriOrShowError(
        @StringRes missingClientIdRes: Int,
        @StringRes fallbackErrorRes: Int,
        block: suspend () -> Uri,
    ): Uri? = try {
        block()
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: IllegalArgumentException) {
        _uiState.update {
            it.copy(
                phase = AuthPhase.IDLE,
                errorMessageRes = missingClientIdRes,
            )
        }
        null
    } catch (_: Exception) {
        _uiState.update {
            it.copy(
                phase = AuthPhase.IDLE,
                errorMessageRes = fallbackErrorRes,
            )
        }
        null
    }

    private fun launchCustomTab(
        context: Context,
        authUri: Uri,
        @StringRes browserUnavailableRes: Int,
    ) {
        try {
            val customTabsIntent = CustomTabsIntent.Builder()
                .setShowTitle(true)
                .build()
            customTabsIntent.launchUrl(context, authUri)
        } catch (_: ActivityNotFoundException) {
            _uiState.update {
                it.copy(
                    phase = AuthPhase.IDLE,
                    errorMessageRes = browserUnavailableRes,
                )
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
                lastAttemptedProvider = TrackerProvider.MAL,
            )
        }

        var navigated = false
        try {
            val profileResult = malTrackerRepository.fetchCurrentUser()
            if (profileResult.isFailure) {
                failInitialSync(R.string.auth_error_initial_sync)
                return
            }
            val profile = profileResult.getOrThrow()

            val syncResult = mediaRepository.syncWithTracker(TrackerProvider.MAL)
            if (syncResult.isFailure) {
                failInitialSync(R.string.auth_error_initial_sync)
                return
            }

            preferencesRepository.setAuthSession(
                username = profile.username,
                avatarUrl = profile.avatarUrl,
            )
            preferencesRepository.setActiveTracker(TrackerProvider.MAL)
            preferencesRepository.setLastSyncedEpochMs(System.currentTimeMillis())
            navigated = true
            _events.send(AuthEvent.NavigateToHome)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            failInitialSync(R.string.auth_error_initial_sync)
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

    private suspend fun completeAniListSignIn() {
        val aniListService = trackerRegistry.requireService(TrackerProvider.ANILIST)
        aniListService.resetSyncProgress()
        _uiState.update {
            it.copy(
                phase = AuthPhase.SYNCING_ANILIST,
                syncStage = MediaType.ANIME,
                animeCount = 0,
                mangaCount = 0,
                errorMessageRes = null,
                canRetryInitialSync = false,
                lastAttemptedProvider = TrackerProvider.ANILIST,
            )
        }

        var navigated = false
        try {
            val result = aniListGraphQlClient.fetchCurrentUser()
            val syncResult = mediaRepository.syncWithTracker(TrackerProvider.ANILIST)
            if (syncResult.isFailure) {
                failInitialSync(R.string.auth_error_anilist_initial_sync)
                return
            }

            preferencesRepository.setAniListAuthSession(
                username = result.profile.username,
                avatarUrl = result.profile.avatarUrl,
                scoreFormat = result.scoreFormat,
            )
            preferencesRepository.setActiveTracker(TrackerProvider.ANILIST)
            preferencesRepository.setLastSyncedEpochMs(System.currentTimeMillis())
            navigated = true
            _events.send(AuthEvent.NavigateToHome)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            failInitialSync(R.string.auth_error_anilist_initial_sync)
        } finally {
            if (!navigated) {
                _uiState.update { state ->
                    if (state.phase == AuthPhase.SYNCING_ANILIST) {
                        state.copy(phase = AuthPhase.IDLE)
                    } else {
                        state
                    }
                }
            }
        }
    }

    private fun failInitialSync(@StringRes messageRes: Int) {
        _uiState.update {
            it.copy(
                phase = AuthPhase.IDLE,
                errorMessageRes = messageRes,
                canRetryInitialSync = true,
            )
        }
    }
}
