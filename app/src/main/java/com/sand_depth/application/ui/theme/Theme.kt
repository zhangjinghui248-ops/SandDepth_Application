package com.sand_depth.application.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = SandDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEFF3),
    onPrimaryContainer = Color(0xFF071F36),
    secondary = SandGold,
    onSecondary = Color.White,
    secondaryContainer = SandGoldSoft,
    onSecondaryContainer = Color(0xFF064D59),
    tertiary = MintAccent,
    onTertiary = SandDark,
    background = SandIvory,
    onBackground = SandInk,
    surface = SandSurface,
    onSurface = SandInk,
    surfaceVariant = SandSurfaceVariant,
    onSurfaceVariant = SandInkSoft,
    outline = SandOutline,
    error = DangerRed,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF17445D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF123F56),
    onPrimaryContainer = Color(0xFFC8F7FC),
    secondary = Color(0xFF58D8E7),
    onSecondary = Color(0xFF002E38),
    secondaryContainer = Color(0xFF0C4656),
    onSecondaryContainer = Color(0xFFC2F4FA),
    tertiary = MintAccent,
    onTertiary = SandDark,
    background = Color(0xFF07121D),
    onBackground = Color(0xFFEAF3F7),
    surface = Color(0xFF0C1D2B),
    onSurface = Color(0xFFEAF3F7),
    surfaceVariant = Color(0xFF152B3B),
    onSurfaceVariant = Color(0xFFB8C8D2),
    outline = Color(0xFF607887),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

@Composable
fun Application01Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = SandTypography,
        content = content
    )
}

