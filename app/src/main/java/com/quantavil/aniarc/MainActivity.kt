package com.quantavil.aniarc

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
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
import com.quantavil.aniarc.core.domain.model.ThemeMode
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.sync.WorkManagerSyncScheduler
import com.quantavil.aniarc.navigation.AppNavDisplay
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var preferencesRepository: PreferencesRepository

    @Inject
    lateinit var workManagerSyncScheduler: WorkManagerSyncScheduler

    @Volatile
    private var isFirstPrefsReady: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.colorMode = ActivityInfo.COLOR_MODE_WIDE_COLOR_GAMUT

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
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }

    private companion object {
        const val PREFS_SPLASH_TIMEOUT_MS = 500L
    }
}
