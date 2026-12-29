package com.suhaas.pratinitya.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.suhaas.pratinitya.domain.model.AppPreferences
import com.suhaas.pratinitya.domain.model.AppThemeMode

val LocalIsEInkTheme = staticCompositionLocalOf { false }
val LocalAppPreferences = compositionLocalOf { AppPreferences() }

private val LightColorScheme = lightColorScheme(
    primary = PratinityaBlue,
    onPrimary = PratinityaSurface,
    primaryContainer = PratinityaBlue.copy(alpha = 0.14f),
    onPrimaryContainer = PratinityaBlue,
    secondary = PratinityaTextSecondary,
    onSecondary = PratinityaSurface,
    secondaryContainer = PratinityaBlue.copy(alpha = 0.12f),
    onSecondaryContainer = PratinityaTextPrimary,
    background = PratinityaBackground,
    onBackground = PratinityaTextPrimary,
    surface = PratinityaSurface,
    onSurface = PratinityaTextPrimary,
    surfaceVariant = PratinityaSurfaceVariant,
    onSurfaceVariant = PratinityaTextSecondary,
    surfaceContainerLow = PratinityaBackground,
    surfaceContainer = PratinityaSurfaceVariant,
    surfaceContainerHigh = Color(0xFFE7EAF0),
    outline = PratinityaOutline,
    outlineVariant = Color(0xFFE6E9EF),
    inversePrimary = PratinityaDarkBlue,
    error = PriorityHighColor,
    onError = PratinityaSurface
)

private val DarkColorScheme = darkColorScheme(
    primary = PratinityaDarkBlue,
    onPrimary = Color(0xFF0A1426),
    primaryContainer = PratinityaDarkBlue.copy(alpha = 0.22f),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = PratinityaDarkTextSecondary,
    onSecondary = PratinityaDarkBackground,
    secondaryContainer = PratinityaDarkBlue.copy(alpha = 0.20f),
    onSecondaryContainer = PratinityaDarkTextPrimary,
    background = PratinityaDarkBackground,
    onBackground = PratinityaDarkTextPrimary,
    surface = PratinityaDarkSurface,
    onSurface = PratinityaDarkTextPrimary,
    surfaceVariant = PratinityaDarkSurfaceVariant,
    onSurfaceVariant = PratinityaDarkTextSecondary,
    surfaceContainerLow = PratinityaDarkBackground,
    surfaceContainer = PratinityaDarkSurfaceVariant,
    surfaceContainerHigh = PratinityaDarkSurfaceHigh,
    outline = PratinityaDarkOutline,
    outlineVariant = Color(0xFF2B303A),
    inversePrimary = PratinityaBlue,
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2B0B0B)
)

private val EInkColorScheme = lightColorScheme(
    primary = EInkInkPrimary,
    onPrimary = EInkBackground,
    primaryContainer = Color(0xFFE6E6E6),
    onPrimaryContainer = EInkInkPrimary,
    secondary = EInkInkSecondary,
    onSecondary = EInkBackground,
    secondaryContainer = Color(0xFFEBEBEB),
    onSecondaryContainer = EInkInkPrimary,
    background = EInkBackground,
    onBackground = EInkInkPrimary,
    surface = EInkSurface,
    onSurface = EInkInkPrimary,
    surfaceVariant = EInkSurfaceVariant,
    onSurfaceVariant = EInkInkSecondary,
    surfaceContainerLow = EInkBackground,
    surfaceContainer = EInkSurfaceVariant,
    surfaceContainerHigh = Color(0xFFE6E6E6),
    outline = EInkOutline,
    outlineVariant = EInkOutlineVariant,
    inversePrimary = EInkBackground,
    error = EInkInkPrimary,
    onError = EInkBackground
)

@Composable
fun PratinityaTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    preferences: AppPreferences = AppPreferences(themeMode = themeMode),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isEInk = themeMode == AppThemeMode.E_INK
    val targetScheme = when (themeMode) {
        AppThemeMode.SYSTEM -> if (systemDark) DarkColorScheme else LightColorScheme
        AppThemeMode.LIGHT -> LightColorScheme
        AppThemeMode.DARK -> DarkColorScheme
        AppThemeMode.E_INK -> EInkColorScheme
    }
    CompositionLocalProvider(
        LocalIsEInkTheme provides isEInk,
        LocalAppPreferences provides preferences
    ) {
        MaterialTheme(
            colorScheme = targetScheme,
            typography = Typography,
            content = content
        )
    }
}
