package com.aivar.audiobookagent.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

private val DarkColorScheme = darkColorScheme(
    primary = Amber,
    onPrimary = DarkAppColors.background,
    primaryContainer = DarkAppColors.amberContainer,
    onPrimaryContainer = DarkAppColors.amberLight,
    secondary = CoverViolet,
    onSecondary = DarkAppColors.onBackground,
    background = DarkAppColors.background,
    onBackground = DarkAppColors.onBackground,
    surface = DarkAppColors.surface,
    onSurface = DarkAppColors.onSurface,
    surfaceVariant = DarkAppColors.surfaceVariant,
    onSurfaceVariant = DarkAppColors.onSurfaceVariant,
    error = Error,
    onError = DarkAppColors.background,
    outline = DarkAppColors.border
)

private val LightColorScheme = lightColorScheme(
    primary = Amber,
    onPrimary = LightAppColors.background,
    primaryContainer = LightAppColors.amberContainer,
    onPrimaryContainer = LightAppColors.amberLight,
    secondary = CoverViolet,
    onSecondary = LightAppColors.onBackground,
    background = LightAppColors.background,
    onBackground = LightAppColors.onBackground,
    surface = LightAppColors.surface,
    onSurface = LightAppColors.onSurface,
    surfaceVariant = LightAppColors.surfaceVariant,
    onSurfaceVariant = LightAppColors.onSurfaceVariant,
    error = Error,
    onError = LightAppColors.background,
    outline = LightAppColors.border
)

@Composable
fun AudiobookAgentTheme(darkMode: Boolean = true, content: @Composable () -> Unit) {
    val appColors = if (darkMode) DarkAppColors else LightAppColors
    val colorScheme = if (darkMode) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalAppColors provides appColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography(),
            content = content
        )
    }
}
