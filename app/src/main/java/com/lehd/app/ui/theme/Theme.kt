package com.lehd.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

// Tema LeHD: gelap permanen, mengikuti kiblat LeDocs.
private val LehdColorScheme = darkColorScheme(
    primary = LehdAccent,
    onPrimary = LehdOnAccent,
    secondary = LehdAccent,
    onSecondary = LehdOnAccent,
    background = LehdBackground,
    onBackground = LehdText,
    surface = LehdSurface,
    onSurface = LehdText,
    surfaceVariant = LehdSurfaceVariant,
    onSurfaceVariant = LehdTextMuted,
    error = LehdError,
    outline = LehdBorder
)

@Composable
fun LeHDTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LehdColorScheme,
        typography = LehdTypography,
        content = content
    )
}
