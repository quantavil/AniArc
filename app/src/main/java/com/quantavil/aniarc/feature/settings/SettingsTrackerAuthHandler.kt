package com.quantavil.aniarc.feature.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.network.anilist.AniListAuthCancelledException
import com.quantavil.aniarc.core.network.anilist.AniListAuthManager
import com.quantavil.aniarc.core.network.anilist.AniListGraphQlClient
import com.quantavil.aniarc.core.network.anilist.AniListStateMismatchException
import com.quantavil.aniarc.core.network.mal.AuthCancelledException
import com.quantavil.aniarc.core.network.mal.MalAuthManager
import com.quantavil.aniarc.core.network.mal.MalStateMismatchException
import com.quantavil.aniarc.core.network.mal.MalTrackerRepository
import timber.log.Timber
import javax.inject.Inject

/**
 * Handles in-Settings OAuth connect flows and immediate post-connect list syncs for MAL and AniList.
 */
class SettingsTrackerAuthHandler @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val mediaRepository: MediaRepository,
    private val malAuthManager: MalAuthManager,
    private val malTrackerRepository: MalTrackerRepository,
    private val aniListAuthManager: AniListAuthManager,
    private val aniListGraphQlClient: AniListGraphQlClient,
) {
    suspend fun launchMalLogin(context: Context): String? {
        val authUri = runCatchingNonCancel {
            malAuthManager.createAuthorizationUri()
        }.getOrElse { error ->
            Timber.w(error, "Failed to create MAL authorization URI")
            return context.getString(
                R.string.settings_msg_mal_sign_in_failed,
                error.message ?: context.getString(R.string.auth_error_token_exchange),
            )
        }
        return launchCustomTab(context, authUri)
    }

    suspend fun launchAniListLogin(context: Context): String? {
        val authUri = runCatchingNonCancel {
            aniListAuthManager.createAuthorizationUri()
        }.getOrElse { error ->
            Timber.w(error, "Failed to create AniList authorization URI")
            return context.getString(
                R.string.settings_msg_anilist_sign_in_failed,
                error.message ?: context.getString(R.string.auth_error_anilist_sign_in),
            )
        }
        return launchCustomTab(context, authUri)
    }

    suspend fun completeMalCallback(context: Context, uri: Uri): String? {
        val tokenResult = malAuthManager.handleCallbackUri(uri)
        if (tokenResult.isFailure) {
            val error = tokenResult.exceptionOrNull()
            if (error is AuthCancelledException) return null
            Timber.w(error, "MAL OAuth callback failed")
            return if (error is MalStateMismatchException) {
                context.getString(R.string.auth_error_state_mismatch)
            } else {
                context.getString(
                    R.string.settings_msg_mal_sign_in_failed,
                    error?.message ?: context.getString(R.string.auth_error_token_exchange),
                )
            }
        }
        return runCatchingNonCancel {
            malTrackerRepository.fetchCurrentUser().getOrThrow()
        }.fold(
            onSuccess = { profile ->
                preferencesRepository.setAuthSession(
                    username = profile.username,
                    avatarUrl = profile.avatarUrl,
                )
                runCatchingNonCancel {
                    mediaRepository.syncWithTracker(TrackerProvider.MAL).getOrThrow()
                }.onFailure { error ->
                    Timber.w(error, "Initial MAL sync from Settings failed")
                }
                context.getString(R.string.settings_msg_mal_connected, profile.username)
            },
            onFailure = { error ->
                Timber.w(error, "Failed to fetch MAL user profile")
                runCatchingNonCancel { malAuthManager.clearSession() }
                context.getString(
                    R.string.settings_msg_mal_sign_in_failed,
                    error.message ?: error.javaClass.simpleName,
                )
            },
        )
    }

    suspend fun completeAniListCallback(context: Context, uri: Uri): String? {
        val tokenResult = aniListAuthManager.handleCallbackUri(uri)
        if (tokenResult.isFailure) {
            val error = tokenResult.exceptionOrNull()
            if (error is AniListAuthCancelledException) return null
            Timber.w(error, "AniList OAuth callback failed")
            return if (error is AniListStateMismatchException) {
                context.getString(R.string.auth_error_anilist_state_mismatch)
            } else {
                context.getString(
                    R.string.settings_msg_anilist_sign_in_failed,
                    error?.message ?: context.getString(R.string.auth_error_anilist_sign_in),
                )
            }
        }
        return runCatchingNonCancel {
            aniListGraphQlClient.fetchCurrentUser()
        }.fold(
            onSuccess = { viewer ->
                preferencesRepository.setAniListAuthSession(
                    username = viewer.profile.username,
                    avatarUrl = viewer.profile.avatarUrl,
                    scoreFormat = viewer.scoreFormat,
                )
                runCatchingNonCancel {
                    mediaRepository.syncWithTracker(TrackerProvider.ANILIST).getOrThrow()
                }.onFailure { error ->
                    Timber.w(error, "Initial AniList sync from Settings failed")
                }
                context.getString(R.string.settings_msg_anilist_connected, viewer.profile.username)
            },
            onFailure = { error ->
                Timber.w(error, "Failed to fetch AniList Viewer profile")
                runCatchingNonCancel { aniListAuthManager.signOut() }
                context.getString(
                    R.string.settings_msg_anilist_sign_in_failed,
                    error.message ?: error.javaClass.simpleName,
                )
            },
        )
    }

    private fun launchCustomTab(context: Context, authUri: Uri): String? = try {
        val customTabsIntent = CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()
        customTabsIntent.launchUrl(context, authUri)
        null
    } catch (e: ActivityNotFoundException) {
        Timber.w(e, "No browser available for OAuth")
        context.getString(R.string.auth_error_browser_unavailable)
    }
}
