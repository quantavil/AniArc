package com.quantavil.aniarc

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quantavil.aniarc.core.designsystem.theme.AniArcTheme
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.ThemeMode
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.network.mal.MalAuthManager
import com.quantavil.aniarc.core.sync.AiringNotificationWorker
import com.quantavil.aniarc.core.sync.WorkManagerSyncScheduler
import com.quantavil.aniarc.navigation.AppNavDisplay
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var preferencesRepository: PreferencesRepository

    @Inject
    lateinit var workManagerSyncScheduler: WorkManagerSyncScheduler

    @Inject
    lateinit var malAuthManager: MalAuthManager

    @Volatile
    private var isFirstPrefsReady: Boolean = false

    private val pendingDeepLink = MutableStateFlow<Pair<Int, MediaType>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeDeepLinkIntent(intent)

        isFirstPrefsReady = preferencesRepository.currentPreferences != null
        val contentView: View = findViewById(android.R.id.content)
        if (!isFirstPrefsReady) {
            val startedAtMs = SystemClock.uptimeMillis()
            val preDrawListener = object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    val ready = isFirstPrefsReady ||
                        preferencesRepository.currentPreferences != null ||
                        (SystemClock.uptimeMillis() - startedAtMs) > PREFS_SPLASH_TIMEOUT_MS
                    return if (ready) {
                        contentView.viewTreeObserver.removeOnPreDrawListener(this)
                        true
                    } else {
                        false
                    }
                }
            }
            contentView.viewTreeObserver.addOnPreDrawListener(preDrawListener)
        }

        setContent {
            val prefsOrNull by preferencesRepository.preferences.collectAsStateWithLifecycle(
                initialValue = preferencesRepository.currentPreferences,
            )
            val deepLink by pendingDeepLink.collectAsStateWithLifecycle()
            val prefs = prefsOrNull

            LaunchedEffect(prefs) {
                if (prefs != null) {
                    isFirstPrefsReady = true
                }
            }

            LaunchedEffect(prefs?.airingNotifications, prefs?.isSignedIn, prefs?.useDemoMode) {
                if (prefs != null) {
                    workManagerSyncScheduler.scheduleAiringNotifications(prefs.airingNotifications)
                    workManagerSyncScheduler.schedulePeriodicSync(prefs.isSignedIn && !prefs.useDemoMode)
                }
            }

            LaunchedEffect(malAuthManager) {
                malAuthManager.sessionExpired.collect {
                    workManagerSyncScheduler.cancelAllSyncWork()
                    preferencesRepository.clearAuthSession()
                    Toast.makeText(
                        this@MainActivity,
                        getString(R.string.auth_session_expired),
                        Toast.LENGTH_LONG,
                    ).show()
                }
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
                        AppNavDisplay(
                            startSignedIn = prefs.isSignedIn,
                            sessionExpired = malAuthManager.sessionExpired,
                            deepLinkDetail = if (prefs.isSignedIn) deepLink else null,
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

    private fun consumeDeepLinkIntent(intent: Intent?) {
        if (intent == null) return
        val malId = intent.getIntExtra(AiringNotificationWorker.EXTRA_MAL_ID, -1)
        if (malId <= 0) return
        val mediaTypeRaw = intent.getStringExtra(AiringNotificationWorker.EXTRA_MEDIA_TYPE)
        val mediaType = mediaTypeRaw?.let { runCatching { MediaType.valueOf(it) }.getOrNull() }
            ?: MediaType.ANIME
        pendingDeepLink.value = malId to mediaType
        intent.removeExtra(AiringNotificationWorker.EXTRA_MAL_ID)
        intent.removeExtra(AiringNotificationWorker.EXTRA_MEDIA_TYPE)
    }

    private companion object {
        const val PREFS_SPLASH_TIMEOUT_MS = 500L
    }
}
