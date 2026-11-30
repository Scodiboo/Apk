package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val AirDarkColorScheme = darkColorScheme(
    primary = CyanPulse,
    onPrimary = ObsidianBg,
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = CyanOnContainerDark,
    secondary = MintReady,
    onSecondary = ObsidianBg,
    secondaryContainer = MintContainerDark,
    onSecondaryContainer = MintOnContainerDark,
    tertiary = IndigoAccent,
    onTertiary = ObsidianBg,
    tertiaryContainer = IndigoContainerDark,
    onTertiaryContainer = TextPrimaryDark,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = SlateSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurfaceElevated,
    surfaceContainerHigh = SlateSurfaceBright,
    outline = SlateBorder,
    outlineVariant = SlateBorder.copy(alpha = 0.5f),
    error = CoralAlert,
    onError = ObsidianBg,
    errorContainer = CoralContainerDark,
    onErrorContainer = Color(0xFFFFD9DF)
)

private val AirLightColorScheme = lightColorScheme(
    primary = CyanPrimaryLight,
    onPrimary = WhiteSurface,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = CyanOnContainerLight,
    secondary = MintLight,
    onSecondary = WhiteSurface,
    secondaryContainer = MintContainerLight,
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = Color(0xFF4F46E5),
    onTertiary = WhiteSurface,
    background = AlabasterBg,
    onBackground = TextPrimaryLight,
    surface = WhiteSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = CoolSlateSurface,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLow = WhiteSurface,
    surfaceContainer = CoolSlateSurface,
    surfaceContainerHigh = Color(0xFFDFE8F3),
    outline = LightBorder,
    outlineVariant = LightBorder.copy(alpha = 0.6f),
    error = Color(0xFFE11D48),
    onError = WhiteSurface,
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF881337)
)

val AirShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AirTouchTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) AirDarkColorScheme else AirLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AirShapes,
        content = content
    )
}
