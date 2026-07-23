package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val StudioDarkColorScheme = darkColorScheme(
    primary = AccentTeal,
    secondary = AccentMagenta,
    tertiary = AccentYellow,
    background = StudioBlack,
    surface = StudioCharcoal,
    onPrimary = StudioBlack,
    onSecondary = StudioBlack,
    onTertiary = StudioBlack,
    onBackground = TextMain,
    onSurface = TextMain,
    surfaceVariant = StudioCard,
    onSurfaceVariant = TextMuted
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = Typography,
        content = content
    )
}
