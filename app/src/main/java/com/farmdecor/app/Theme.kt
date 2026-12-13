package com.farmdecor.app
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Farm Decor brand palette. */
object FarmColors {
    val Green = Color(0xFF2E7D32)
    val LightGreen = Color(0xFFC8E6C9)
    val Earth = Color(0xFF7B5E52)
    val Dark = Color(0xFF14211A)
    val Cream = Color(0xFFF8F6EF)
    val White = Color(0xFFFFFDF8)
    val SoftLavender = Color(0xFFE7E1E8)
    val Border = Color(0xFF817B82)
    val Error = Color(0xFFBA1A1A)
}
private val Light = lightColorScheme(
    primary = FarmColors.Green, onPrimary = Color.White,
    primaryContainer = FarmColors.LightGreen, onPrimaryContainer = Color(0xFF1B5E20),
    inversePrimary = Color(0xFF9AD49B),
    secondary = FarmColors.Earth, onSecondary = Color.White,
    secondaryContainer = Color(0xFFEFE6E1), onSecondaryContainer = Color(0xFF3E2723),
    tertiary = Color(0xFF557A46), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0EBCF), onTertiaryContainer = Color(0xFF263D1C),
    error = FarmColors.Error, onError = Color.White,
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
    background = FarmColors.Cream, onBackground = FarmColors.Dark,
    surface = FarmColors.White, onSurface = FarmColors.Dark,
    surfaceVariant = FarmColors.SoftLavender, onSurfaceVariant = Color(0xFF4A453A),
    surfaceTint = FarmColors.Green, inverseSurface = Color(0xFF29332B),
    inverseOnSurface = Color(0xFFF0F1E9), outline = FarmColors.Border,
    outlineVariant = Color(0xFFD2CCC9), scrim = Color.Black,
    surfaceBright = Color(0xFFFFFDF8), surfaceDim = Color(0xFFE0DED7),
    surfaceContainer = Color(0xFFF0EEE8), surfaceContainerHigh = Color(0xFFEAE8E2),
    surfaceContainerHighest = Color(0xFFE4E2DC), surfaceContainerLow = Color(0xFFF6F4EE),
    surfaceContainerLowest = Color.White
)
private val Night = darkColorScheme(
    primary = Color(0xFF81C784), onPrimary = Color(0xFF003300),
    primaryContainer = Color(0xFF1B5E20), onPrimaryContainer = FarmColors.LightGreen,
    inversePrimary = FarmColors.Green,
    secondary = Color(0xFFBCAAA4), onSecondary = Color(0xFF2B1D18),
    secondaryContainer = Color(0xFF3E322D), onSecondaryContainer = Color(0xFFEFE6E1),
    tertiary = Color(0xFFB4D39E), onTertiary = Color(0xFF20351A),
    tertiaryContainer = Color(0xFF384F2D), onTertiaryContainer = Color(0xFFD0E8BD),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
    background = FarmColors.Dark, onBackground = Color(0xFFE6EBE3),
    surface = Color(0xFF1B2A21), onSurface = Color(0xFFE6EBE3),
    surfaceVariant = Color(0xFF2A3A2F), onSurfaceVariant = Color(0xFFCAD3C6),
    surfaceTint = Color(0xFF81C784), inverseSurface = Color(0xFFE6EBE3),
    inverseOnSurface = Color(0xFF1B2A21), outline = Color(0xFF8D9A8E),
    outlineVariant = Color(0xFF414F43), scrim = Color.Black,
    surfaceBright = Color(0xFF344438), surfaceDim = Color(0xFF101A13),
    surfaceContainer = Color(0xFF202F25), surfaceContainerHigh = Color(0xFF29392E),
    surfaceContainerHighest = Color(0xFF344438), surfaceContainerLow = Color(0xFF1B2A21),
    surfaceContainerLowest = Color(0xFF0C150F)
)
@Composable fun FarmTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Night else Light, content = content)
