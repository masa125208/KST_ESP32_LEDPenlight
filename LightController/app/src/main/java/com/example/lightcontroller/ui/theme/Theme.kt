package com.example.lightcontroller.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// app-debug(RingLightController)と同一のダーク×アンバー配色
val Amber = Color(0xFFFFC46B)
val AmberDeep = Color(0xFFE39B2D)
val Sky = Color(0xFF8FD3FF)
val Mint = Color(0xFF6FE7B7)
val Rose = Color(0xFFFF7A8A)
val AppBackground = Color(0xFF0B0E13)
val AppSurface = Color(0xFF141A22)
val AppSurfaceHigh = Color(0xFF1C2430)
val AppOutline = Color(0xFF39424F)
val TextPrimary = Color(0xFFE9EEF5)
val TextSecondary = Color(0xFF9DA9B8)

private val DarkColors = darkColorScheme(
    primary = Amber, onPrimary = Color(0xFF241600),
    primaryContainer = Color(0xFF453014), onPrimaryContainer = Color(0xFFFFDDA8),
    inversePrimary = AmberDeep,
    secondary = Sky, onSecondary = Color(0xFF001E2F),
    secondaryContainer = Color(0xFF123246), onSecondaryContainer = Color(0xFFC7E8FF),
    tertiary = Mint, onTertiary = Color(0xFF002117),
    background = AppBackground, onBackground = TextPrimary,
    surface = AppSurface, onSurface = TextPrimary,
    surfaceVariant = AppSurfaceHigh, onSurfaceVariant = TextSecondary,
    inverseSurface = TextPrimary, inverseOnSurface = AppBackground,
    error = Rose, onError = Color(0xFF2A0005),
    errorContainer = Color(0xFF4A1018), onErrorContainer = Color(0xFFFFD9DD),
    outline = AppOutline, outlineVariant = Color(0xFF2A333F),
    scrim = Color.Black
)

@Composable
fun LightControllerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColors, content = content)
}
