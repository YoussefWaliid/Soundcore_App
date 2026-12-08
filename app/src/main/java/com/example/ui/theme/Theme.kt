package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Immutable
data class AudioMateSemanticColors(
    val connected: Color,
    val warning: Color
)

val LocalAudioMateColors = staticCompositionLocalOf {
    AudioMateSemanticColors(
        connected = StatusConnectedLight,
        warning = StatusWarningLight
    )
}

private val LightColorScheme = lightColorScheme(
    primary = MateBlueLight,
    onPrimary = MateOnBlueLight,
    primaryContainer = MateBlueContainerLight,
    onPrimaryContainer = MateOnBlueContainerLight,
    secondary = MateTealLight,
    secondaryContainer = MateTealContainerLight,
    background = MateBgLight,
    onBackground = MateTextPrimaryLight,
    surface = MateSurfaceLight,
    onSurface = MateTextPrimaryLight,
    surfaceVariant = MateSurfaceVariantLight,
    onSurfaceVariant = MateTextSecondaryLight,
    surfaceContainerLow = MateSurfaceLight,
    surfaceContainer = MateSurfaceVariantLight
)

private val DarkColorScheme = darkColorScheme(
    primary = MateBlueDark,
    onPrimary = MateOnBlueDark,
    primaryContainer = MateBlueContainerDark,
    onPrimaryContainer = MateOnBlueContainerDark,
    secondary = MateTealDark,
    secondaryContainer = MateTealContainerDark,
    background = MateBgDark,
    onBackground = MateTextPrimaryDark,
    surface = MateSurfaceDark,
    onSurface = MateTextPrimaryDark,
    surfaceVariant = MateSurfaceVariantDark,
    onSurfaceVariant = MateTextSecondaryDark,
    surfaceContainerLow = MateSurfaceDark,
    surfaceContainer = MateSurfaceVariantDark
)

val AudioMateShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun AudioMateTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val semanticColors = if (darkTheme) {
        AudioMateSemanticColors(connected = StatusConnectedDark, warning = StatusWarningDark)
    } else {
        AudioMateSemanticColors(connected = StatusConnectedLight, warning = StatusWarningLight)
    }

    CompositionLocalProvider(LocalAudioMateColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = StudioTypography,
            shapes = AudioMateShapes,
            content = content
        )
    }
}
