// Leveling Up colours. Taken from the old Unterwegs design tokens ("dusk" background, warm lantern accent).
package com.example.levelingup.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Night = Color(0xFF0F1020)
val Dusk = Color(0xFF1C1A2E)
val Mist = Color(0xFF2B2A40)
val Paper = Color(0xFFF5EFE4)
val Ink = Color(0xFF1E1B2E)
val Muted = Color(0xFFB9B4C9)
val Lantern = Color(0xFFF4B860)
val Sprechen = Color(0xFFEF7B5B)
val Hoeren = Color(0xFF4FB6B0)

private val DarkColors = darkColorScheme(
    primary = Lantern,
    onPrimary = Ink,
    secondary = Hoeren,
    tertiary = Sprechen,
    background = Night,
    onBackground = Paper,
    surface = Dusk,
    onSurface = Paper,
    surfaceVariant = Mist,
    onSurfaceVariant = Muted,
    error = Sprechen,
)

private val LightColors = lightColorScheme(
    primary = Color(0xFFB9781F),
    onPrimary = Color.White,
    secondary = Color(0xFF2E8A85),
    tertiary = Sprechen,
    background = Paper,
    onBackground = Ink,
    surface = Color(0xFFFFFBF4),
    onSurface = Ink,
    surfaceVariant = Color(0xFFEAE2D3),
    onSurfaceVariant = Color(0xFF5A556B),
)

@Composable
fun AppTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
