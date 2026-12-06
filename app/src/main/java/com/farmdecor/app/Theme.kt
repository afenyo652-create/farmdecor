package com.farmdecor.app
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Farm Decor brand palette. Green leads; light green supports it; earth is the warm accent; dark anchors text and night mode. */
object FarmColors {
    val Green = Color(0xFF2E7D32)       // dominant brand colour
    val LightGreen = Color(0xFFC8E6C9)  // soft backgrounds, selected states
    val Earth = Color(0xFF7B5E52)       // warm accent: secondary buttons, soil tones
    val Dark = Color(0xFF14211A)        // deep green-black: text and dark mode
}

private val Light = lightColorScheme(
    primary = FarmColors.Green, onPrimary = Color.White, primaryContainer = FarmColors.LightGreen, onPrimaryContainer = Color(0xFF1B5E20),
    secondary = FarmColors.Earth, onSecondary = Color.White, secondaryContainer = Color(0xFFEFE6E1), onSecondaryContainer = Color(0xFF3E2723),
    tertiaryContainer = Color(0xFFFFE0B2), onTertiaryContainer = Color(0xFF5D3A00),
    background = Color(0xFFF8F6EF), surface = Color(0xFFFFFDF8), surfaceVariant = Color(0xFFECE6D8), onSurfaceVariant = Color(0xFF4A453A),
    onBackground = FarmColors.Dark, onSurface = FarmColors.Dark)
private val Night = darkColorScheme(
    primary = Color(0xFF81C784), onPrimary = Color(0xFF003300), primaryContainer = Color(0xFF1B5E20), onPrimaryContainer = FarmColors.LightGreen,
    secondary = Color(0xFFBCAAA4), onSecondary = FarmColors.Dark, secondaryContainer = Color(0xFF3E322D), onSecondaryContainer = Color(0xFFEFE6E1),
    tertiaryContainer = Color(0xFF4E3200), onTertiaryContainer = Color(0xFFFFE0B2),
    background = FarmColors.Dark, surface = Color(0xFF1B2A21), surfaceVariant = Color(0xFF2A3A2F), onSurfaceVariant = Color(0xFFCAD3C6),
    onBackground = Color(0xFFE6EBE3), onSurface = Color(0xFFE6EBE3))

@Composable fun FarmTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Night else Light, content = content)
