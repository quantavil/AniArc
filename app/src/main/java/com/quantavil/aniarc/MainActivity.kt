package com.quantavil.aniarc

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.designsystem.theme.AniArcTheme
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.NewsLinkTarget
import com.quantavil.aniarc.core.domain.model.ThemeMode
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.network.anilist.AniListAuthManager
import com.quantavil.aniarc.core.network.anilist.AniListGraphQlClient
import com.quantavil.aniarc.core.network.anilist.AniListLinkTarget
import com.quantavil.aniarc.core.network.anilist.parseAniListLinkTarget
import com.quantavil.aniarc.core.network.mal.MalAuthManager
import com.quantavil.aniarc.core.network.mal.parseMalLinkTarget
import com.quantavil.aniarc.core.sync.AiringNotificationWorker
import com.quantavil.aniarc.navigation.AppNavDisplay
import com.quantavil.aniarc.navigation.AppRoute
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var preferencesRepository: PreferencesRepository

    @Inject
    lateinit var mediaRepository: MediaRepository

    @Inject
    lateinit var malAuthManager: MalAuthManager

    @Inject
    lateinit var aniListAuthManager: AniListAuthManager

    @Inject
    lateinit var aniListGraphQlClient: AniListGraphQlClient

    private val pendingDeepLink = MutableStateFlow<AppRoute?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        val startedAtMs = SystemClock.uptimeMillis()
        splashScreen.setKeepOnScreenCondition {
            preferencesRepository.currentPreferences == null &&
                (SystemClock.uptimeMillis() - startedAtMs) < PREFS_SPLASH_TIMEOUT_MS
        }

        enableEdgeToEdge()
        consumeDeepLinkIntent(intent)

        setContent {
            val prefsOrNull by preferencesRepository.preferences.collectAsStateWithLifecycle(
                initialValue = preferencesRepository.currentPreferences,
            )
            val deepLink by pendingDeepLink.collectAsStateWithLifecycle()
            val prefs = prefsOrNull

            LaunchedEffect(malAuthManager) {
                handleMalSessionExpiry()
            }

            LaunchedEffect(aniListAuthManager, aniListGraphQlClient) {
                handleAniListSessionExpiry()
            }

            val darkTheme = when (prefs?.themeMode ?: ThemeMode.DARK) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }

            AniArcTheme(
                darkTheme = darkTheme,
                dynamicColor = prefs?.dynamicColor ?: true,
                oledBlack = prefs?.oledBlack ?: false,
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    if (prefs != null) {
                        val canEnterApp = prefs.hasAnySignedInTracker || prefs.isGuestMode
                        AppNavDisplay(
                            startSignedIn = canEnterApp,
                            initialTab = prefs.lastActiveTab,
                            onTabChanged = { tab ->
                                lifecycleScope.launch {
                                    preferencesRepository.setLastActiveTab(tab)
                                }
                            },
                            sessionExpired = malAuthManager.sessionExpired,
                            deepLinkRoute = if (canEnterApp) deepLink else null,
                            onConsumeDeepLink = { pendingDeepLink.value = null },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeDeepLinkIntent(intent)
    }

    private suspend fun handleMalSessionExpiry() {
        malAuthManager.sessionExpired.collect {
            mediaRepository.clearProviderSession(TrackerProvider.MAL) {
                val currentPrefs = preferencesRepository.currentPreferences
                malAuthManager.clearSession()
                preferencesRepository.clearAuthSession()
                if (currentPrefs?.activeTracker == TrackerProvider.MAL && currentPrefs.anilistSignedIn) {
                    preferencesRepository.setActiveTracker(TrackerProvider.ANILIST)
                }
            }
            Toast.makeText(
                this@MainActivity,
                getString(R.string.auth_session_expired),
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    private suspend fun handleAniListSessionExpiry() {
        merge(
            aniListAuthManager.sessionExpired,
            aniListGraphQlClient.sessionExpired,
        ).collect {
            mediaRepository.clearProviderSession(TrackerProvider.ANILIST) {
                val currentPrefs = preferencesRepository.currentPreferences
                aniListAuthManager.signOut()
                preferencesRepository.clearAniListAuthSession()
                if (currentPrefs?.activeTracker == TrackerProvider.ANILIST && currentPrefs.isSignedIn) {
                    preferencesRepository.setActiveTracker(TrackerProvider.MAL)
                }
            }
            Toast.makeText(
                this@MainActivity,
                getString(R.string.auth_error_anilist_sign_in),
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    private fun consumeDeepLinkIntent(intent: Intent?) {
        if (intent == null) return
        val malId = intent.getIntExtra(AiringNotificationWorker.EXTRA_MAL_ID, -1)
        if (malId > 0) {
            val mediaTypeRaw = intent.getStringExtra(AiringNotificationWorker.EXTRA_MEDIA_TYPE)
            val mediaType = mediaTypeRaw?.let { runCatching { MediaType.valueOf(it) }.getOrNull() }
                ?: MediaType.ANIME
            pendingDeepLink.value = AppRoute.Detail(malId = malId, mediaType = mediaType)
            intent.removeExtra(AiringNotificationWorker.EXTRA_MAL_ID)
            intent.removeExtra(AiringNotificationWorker.EXTRA_MEDIA_TYPE)
            return
        }
        if (intent.action == Intent.ACTION_VIEW) {
            val url = intent.data?.toString() ?: return
            if (handleAniListDeepLink(url)) {
                intent.data = null
                return
            }
            val route = mapMalUrlToRoute(url) ?: return
            pendingDeepLink.value = route
            intent.data = null
        }
    }

    private fun handleAniListDeepLink(url: String): Boolean {
        val (anilistId, mediaType) = when (val target = parseAniListLinkTarget(url)) {
            is AniListLinkTarget.Anime -> target.anilistId to MediaType.ANIME
            is AniListLinkTarget.Manga -> target.anilistId to MediaType.MANGA
            else -> return false
        }
        lifecycleScope.launch {
            runCatchingNonCancel {
                aniListGraphQlClient.fetchMediaDetail(anilistId, mediaType)
            }.onSuccess { detail ->
                if (detail.media.malId > 0) {
                    pendingDeepLink.value = AppRoute.Detail(
                        malId = detail.media.malId,
                        mediaType = mediaType,
                    )
                } else {
                    Timber.w(
                        "Skipping AniList deep link without MAL id: type=%s anilistId=%d",
                        mediaType,
                        anilistId,
                    )
                }
            }.onFailure { error ->
                Timber.w(
                    error,
                    "Failed to resolve AniList deep link: type=%s anilistId=%d",
                    mediaType,
                    anilistId,
                )
            }
        }
        return true
    }

    private fun mapMalUrlToRoute(url: String): AppRoute? = when (val target = parseMalLinkTarget(url, "")) {
        is NewsLinkTarget.Anime -> AppRoute.Detail(malId = target.malId, mediaType = MediaType.ANIME)

        is NewsLinkTarget.Manga -> AppRoute.Detail(malId = target.malId, mediaType = MediaType.MANGA)

        is NewsLinkTarget.Entity -> AppRoute.MalEntity(
            kind = target.kind,
            malId = target.malId,
            name = target.name,
            url = url,
        )

        is NewsLinkTarget.News -> AppRoute.NewsArticle(
            url = target.url,
            title = "",
            summary = "",
        )

        is NewsLinkTarget.External -> null
    }

    private companion object {
        const val PREFS_SPLASH_TIMEOUT_MS = 500L
    }
}
