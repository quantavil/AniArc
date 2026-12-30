package com.quantavil.aniarc.core.designsystem.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val LocalOledBlack = staticCompositionLocalOf { false }
val LocalOverArtworkStatusBar = staticCompositionLocalOf { false }

object AniArcSpacing {
    val ScreenHorizontal = 16.dp
    val CardGutter = 12.dp
    val SectionVertical = 24.dp
    val Tight = 8.dp
    val Micro = 4.dp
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
