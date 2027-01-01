package com.quantavil.aniarc.core.designsystem.theme

import android.app.Activity
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val LocalOledBlack = staticCompositionLocalOf { false }
val LocalOverArtworkStatusBar = staticCompositionLocalOf { false }
val LocalReducedMotion = compositionLocalOf { false }
val LocalTabActive = compositionLocalOf { true }

private fun readSystemReducedMotion(resolver: android.content.ContentResolver): Boolean = runCatching {
    Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f ||
        Settings.Global.getFloat(resolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f) == 0f
}.getOrDefault(false)

@Composable
private fun rememberSystemReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    var reducedMotion by remember(resolver) {
        mutableStateOf(readSystemReducedMotion(resolver))
    }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reducedMotion = readSystemReducedMotion(resolver)
            }
        }
        runCatching {
            listOf(
                Settings.Global.ANIMATOR_DURATION_SCALE,
                Settings.Global.TRANSITION_ANIMATION_SCALE,
            ).forEach { key ->
                resolver.registerContentObserver(Settings.Global.getUriFor(key), false, observer)
            }
        }
        reducedMotion = readSystemReducedMotion(resolver)
        onDispose {
            runCatching { resolver.unregisterContentObserver(observer) }
        }
    }
    return reducedMotion
}

object AniArcSpacing {
    val ScreenHorizontal = 16.dp
    val CardGutter = 12.dp
    val SectionVertical = 24.dp
    val DockClearance = 112.dp
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AniArcTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    oledBlack: Boolean = false,
    accentColorArgb: Int? = null,
    overArtworkStatusBar: Boolean = false,
    content: @Composable () -> Unit,
) {
    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            val scheme = if (darkTheme) {
                dynamicDarkColorScheme(context)
            } else {
                dynamicLightColorScheme(context)
            }
            if (darkTheme && oledBlack) scheme.withOledSurfaces() else scheme
        }

        darkTheme -> aniArcDarkColorScheme().let { if (oledBlack) it.withOledSurfaces() else it }

        else -> aniArcLightColorScheme()
    }
    val colorScheme = baseScheme.withDetailAccent(accentColorArgb, darkTheme)
    val reducedMotion = rememberSystemReducedMotion()

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme && !overArtworkStatusBar
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalOledBlack provides (darkTheme && oledBlack),
        LocalOverArtworkStatusBar provides overArtworkStatusBar,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            typography = AniArcTypography,
            shapes = AniArcShapes,
            motionScheme = MotionScheme.expressive(),
            content = content,
        )
    }
}
