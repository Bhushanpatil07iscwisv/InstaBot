package com.instabot.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = MintLight,
    onPrimary = CharcoalBg,
    secondary = LavenderLight,
    onSecondary = CharcoalBg,
    background = CharcoalBg,
    onBackground = TextLight,
    surface = CharcoalSurface,
    onSurface = TextLight,
    surfaceVariant = CharcoalCard,
    onSurfaceVariant = TextMuted,
    outline = CharcoalBorder
)

private val LightColorScheme = lightColorScheme(
    primary = MintPrimary,
    onPrimary = CreamSurface,
    secondary = LavenderAccent,
    onSecondary = CreamSurface,
    background = CreamBg,
    onBackground = TextDark,
    surface = CreamSurface,
    onSurface = TextDark,
    surfaceVariant = CreamCard,
    onSurfaceVariant = TextMuted,
    outline = CreamBorder
)

@Composable
fun InstaBotTheme(
    darkTheme: Boolean = true, // Default to sleek dark mode
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
