package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class StudioExtendedColors(
    val cyanGlow: Color = SoundcoreCyan,
    val cardBorder: Color = StudioBorder,
    val elevatedSurface: Color = StudioElevated,
    val emeraldActive: Color = EmeraldActive,
    val emeraldContainer: Color = EmeraldContainer,
    val amberWarning: Color = AmberWarning,
    val mutedText: Color = TextMuted
)

val LocalStudioColors = staticCompositionLocalOf { StudioExtendedColors() }

private val DarkStudioColorScheme = darkColorScheme(
    primary = SoundcoreBlue,
    onPrimary = Color.White,
    primaryContainer = SoundcoreBlueContainer,
    onPrimaryContainer = SoundcoreCyan,
    secondary = SoundcoreCyan,
    onSecondary = StudioObsidian,
    secondaryContainer = SoundcoreCyanContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = EmeraldActive,
    onTertiary = StudioObsidian,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldActive,
    background = StudioObsidian,
    onBackground = TextPrimary,
    surface = StudioSlate,
    onSurface = TextPrimary,
    surfaceVariant = StudioCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = StudioObsidian,
    surfaceContainerLow = StudioSlate,
    surfaceContainer = StudioCard,
    surfaceContainerHigh = StudioElevated,
    outline = StudioBorder,
    outlineVariant = StudioBorder.copy(alpha = 0.6f),
    error = CrimsonAlert,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonAlert
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SoundcoreCompanionTheme(
    content: @Composable () -> Unit
) {
    val extendedColors = StudioExtendedColors()
    CompositionLocalProvider(LocalStudioColors provides extendedColors) {
        MaterialTheme(
            colorScheme = DarkStudioColorScheme,
            typography = StudioTypography,
            shapes = StudioShapes,
            content = content
        )
    }
}
