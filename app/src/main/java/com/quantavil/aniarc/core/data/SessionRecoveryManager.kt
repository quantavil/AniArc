package com.quantavil.aniarc.core.data

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.network.anilist.AniListAuthManager
import com.quantavil.aniarc.core.network.mal.MalAuthManager
import com.quantavil.aniarc.core.sync.AiringNotificationWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reconciles provider session state when stored tokens disappear (expired refresh token or
 * background token clearing). Safe to call repeatedly and from background workers without UI.
 */
@Singleton
class SessionRecoveryManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val malAuthManager: MalAuthManager,
    private val aniListAuthManager: AniListAuthManager,
) {
    private val clearMutex = Mutex()

    suspend fun recoverStaleSessions() {
        val malHasTokens = runCatchingNonCancel { malAuthManager.observeHasTokens().first() }
            .onFailure { Timber.w(it, "Failed to check MAL token availability during recovery") }
            .getOrNull()
        if (malHasTokens == false) {
            recoverIfStale(TrackerProvider.MAL, hasTokens = false)
        }
        val aniListHasTokens = runCatchingNonCancel { aniListAuthManager.observeHasTokens().first() }
            .onFailure { Timber.w(it, "Failed to check AniList token availability during recovery") }
            .getOrNull()
        if (aniListHasTokens == false) {
            recoverIfStale(TrackerProvider.ANILIST, hasTokens = false)
        }
    }

    suspend fun recoverIfStale(provider: TrackerProvider, hasTokens: Boolean) {
        if (hasTokens) return
        val prefs = preferencesRepository.currentPreferences
            ?: preferencesRepository.preferences.first()
        val signedIn = when (provider) {
            TrackerProvider.MAL -> prefs.isSignedIn
            TrackerProvider.ANILIST -> prefs.anilistSignedIn
        }
        if (!signedIn) return
        Timber.w("Stored credentials missing for %s while session is marked signed in; clearing session", provider)
        clearProviderSession(provider)
    }

    suspend fun clearProviderSession(provider: TrackerProvider) = clearMutex.withLock {
        val prefs = preferencesRepository.currentPreferences
            ?: preferencesRepository.preferences.first()
        val hasRemainingSignedInTracker = when (provider) {
            TrackerProvider.MAL -> prefs.anilistSignedIn
            TrackerProvider.ANILIST -> prefs.isSignedIn
        }
        val clearAuth: suspend () -> Unit = {
            clearProviderAuthState(
                provider = provider,
                malSignedIn = prefs.isSignedIn,
                aniListSignedIn = prefs.anilistSignedIn,
            )
        }
        if (!hasRemainingSignedInTracker) {
            clearLocalAlertState()
        } else {
            AiringNotificationWorker.clearAlertState(context, provider)
        }
        runCatchingNonCancel {
            mediaRepository.clearProviderSession(provider, clearAuth)
        }.onFailure { error ->
            Timber.w(error, "Database cleanup failed while clearing %s session; clearing auth state", provider)
            runCatchingNonCancel { clearAuth() }
                .onFailure { clearError ->
                    Timber.w(clearError, "Failed to clear %s auth state after session recovery error", provider)
                }
        }
    }

    fun clearLocalAlertState() {
        AiringNotificationWorker.clearAlertState(context)
        NotificationManagerCompat.from(context).cancelAll()
    }

    private suspend fun clearProviderAuthState(provider: TrackerProvider, malSignedIn: Boolean, aniListSignedIn: Boolean) {
        when (provider) {
            TrackerProvider.MAL -> {
                malAuthManager.clearSession()
                preferencesRepository.clearAuthSession()
                val current = preferencesRepository.currentPreferences
                if (current?.activeTracker == TrackerProvider.MAL && aniListSignedIn) {
                    preferencesRepository.setActiveTracker(TrackerProvider.ANILIST)
                }
            }

            TrackerProvider.ANILIST -> {
                aniListAuthManager.signOut()
                preferencesRepository.clearAniListAuthSession()
                val current = preferencesRepository.currentPreferences
                if (current?.activeTracker == TrackerProvider.ANILIST && malSignedIn) {
                    preferencesRepository.setActiveTracker(TrackerProvider.MAL)
                }
            }
        }
    }
}
