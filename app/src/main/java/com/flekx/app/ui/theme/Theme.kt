package com.flekx.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val FlekxDarkColorScheme = darkColorScheme(
    primary = NeonLime,
    onPrimary = OledBlack,
    primaryContainer = Surface3,
    onPrimaryContainer = NeonLime,
    secondary = NeonCyan,
    onSecondary = OledBlack,
    secondaryContainer = Surface3,
    onSecondaryContainer = NeonCyan,
    tertiary = MacroAmber,
    onTertiary = OledBlack,
    background = OledBlack,
    onBackground = TextPrimary,
    surface = Surface1,
    onSurface = TextPrimary,
    surfaceVariant = Surface2,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSubtle,
    error = MacroCoral,
    onError = OledBlack,
)

@Composable
fun FlekxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FlekxDarkColorScheme,
        typography = FlekxTypography,
        content = content,
    )
}
