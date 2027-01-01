package com.quantavil.aniarc.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

internal fun aniArcDarkColorScheme(): ColorScheme = darkColorScheme(
    primary = AniArcPrimaryDark,
    onPrimary = AniArcOnPrimaryDark,
    primaryContainer = AniArcPrimaryContainerDark,
    onPrimaryContainer = AniArcOnPrimaryContainerDark,
    secondary = AniArcSecondaryDark,
    onSecondary = AniArcOnSecondaryDark,
    secondaryContainer = AniArcSecondaryContainerDark,
    onSecondaryContainer = AniArcOnSecondaryContainerDark,
    tertiary = AniArcTertiaryDark,
    onTertiary = AniArcOnTertiaryDark,
    tertiaryContainer = AniArcTertiaryContainerDark,
    onTertiaryContainer = AniArcOnTertiaryContainerDark,
    error = AniArcErrorDark,
    onError = AniArcOnErrorDark,
    errorContainer = AniArcErrorContainerDark,
    onErrorContainer = AniArcOnErrorContainerDark,
    background = AniArcBackgroundDark,
    onBackground = AniArcOnBackgroundDark,
    surface = AniArcSurfaceDark,
    onSurface = AniArcOnSurfaceDark,
    surfaceVariant = AniArcSurfaceVariantDark,
    onSurfaceVariant = AniArcOnSurfaceVariantDark,
    outline = AniArcOutlineDark,
    outlineVariant = AniArcOutlineVariantDark,
)

internal fun aniArcLightColorScheme(): ColorScheme = lightColorScheme(
    primary = AniArcPrimaryLight,
    onPrimary = AniArcOnPrimaryLight,
    primaryContainer = AniArcPrimaryContainerLight,
    onPrimaryContainer = AniArcOnPrimaryContainerLight,
    secondary = AniArcSecondaryLight,
    onSecondary = AniArcOnSecondaryLight,
    secondaryContainer = AniArcSecondaryContainerLight,
    onSecondaryContainer = AniArcOnSecondaryContainerLight,
    tertiary = AniArcTertiaryLight,
    onTertiary = AniArcOnTertiaryLight,
    tertiaryContainer = AniArcTertiaryContainerLight,
    onTertiaryContainer = AniArcOnTertiaryContainerLight,
    error = AniArcErrorLight,
    onError = AniArcOnErrorLight,
    errorContainer = AniArcErrorContainerLight,
    onErrorContainer = AniArcOnErrorContainerLight,
    background = AniArcBackgroundLight,
    onBackground = AniArcOnBackgroundLight,
    surface = AniArcSurfaceLight,
    onSurface = AniArcOnSurfaceLight,
    surfaceVariant = AniArcSurfaceVariantLight,
    onSurfaceVariant = AniArcOnSurfaceVariantLight,
    outline = AniArcOutlineLight,
    outlineVariant = AniArcOutlineVariantLight,
)

/**
 * Applies true OLED black background surfaces while preserving tonal containers.
 * Lifts [ColorScheme.outlineVariant] slightly toward [OledOutline] so subtle card
 * borders (typically drawn at 25–28% alpha) remain visible against pure black.
 */
internal fun ColorScheme.withOledSurfaces(): ColorScheme = copy(
    background = OledBackground,
    onBackground = OledOnSurface,
    surface = OledSurface,
    onSurface = OledOnSurface,
    surfaceVariant = OledSurfaceVariant,
    onSurfaceVariant = OledOnSurfaceVariant,
    surfaceTint = OledBackground,
    surfaceDim = OledBackground,
    surfaceBright = OledSurfaceBright,
    surfaceContainerLowest = OledSurfaceContainerLowest,
    surfaceContainerLow = OledSurfaceContainerLow,
    surfaceContainer = OledSurfaceContainer,
    surfaceContainerHigh = OledSurfaceContainerHigh,
    surfaceContainerHighest = OledSurfaceContainerHighest,
    inverseSurface = OledInverseSurface,
    inverseOnSurface = OledInverseOnSurface,
    outline = OledOutline,
    outlineVariant = lerp(OledOutlineVariant, OledOutline, 0.28f),
    scrim = OledBackground,
)

/**
 * Gently shifts the accent roles toward an AniList cover accent color without
 * re-running expensive bitmap palette extraction.
 */
fun ColorScheme.withDetailAccent(accentArgb: Int?, isDark: Boolean): ColorScheme {
    if (accentArgb == null) return this
    val accent = Color(accentArgb or (0xFF shl 24))
    val accentLum = accent.luminance()
    val darkInkLum = AniArcOnBackgroundLight.luminance()
    val lightInkLum = OnScrimColor.luminance()
    val darkContrast = (maxOf(accentLum, darkInkLum) + 0.05f) / (minOf(accentLum, darkInkLum) + 0.05f)
    val lightContrast = (maxOf(accentLum, lightInkLum) + 0.05f) / (minOf(accentLum, lightInkLum) + 0.05f)
    val onAccent = if (darkContrast >= lightContrast) AniArcOnBackgroundLight else OnScrimColor
    val container = if (isDark) accent.copy(alpha = 0.24f) else accent.copy(alpha = 0.16f)
    val onContainer = if (isDark) OnScrimColor else AniArcOnBackgroundLight
    return copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = container,
        onPrimaryContainer = onContainer,
    )
}
