package com.mediaflow.downloader.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = FlowPineBright,
    onPrimary = Color(0xFF062920),
    primaryContainer = Color(0xFF12382F),
    onPrimaryContainer = Color(0xFFB7EDE0),
    secondary = FlowAmberWarm,
    onSecondary = Color(0xFF2B1406),
    secondaryContainer = Color(0xFF42210E),
    onSecondaryContainer = Color(0xFFFFDCC8),
    tertiary = FlowSkyMuted,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF1A2B4C),
    onTertiaryContainer = Color(0xFFD6E4FF),
    error = FlowRoseMuted,
    onError = Color(0xFF3B0808),
    errorContainer = Color(0xFF5C1515),
    onErrorContainer = Color(0xFFFEE2E2),
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceElevated,
    surfaceContainerHighest = DarkSurfaceHighlight,
    outline = DarkBorder,
    outlineVariant = DarkBorderSubtle
)

private val LightColorScheme = lightColorScheme(
    primary = FlowPine,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEFE9),
    onPrimaryContainer = Color(0xFF083D32),
    secondary = FlowTerracotta,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFBE7DC),
    onSecondaryContainer = Color(0xFF5E290D),
    tertiary = FlowCobalt,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0E9FA),
    onTertiaryContainer = Color(0xFF173375),
    error = FlowCrimson,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceElevated,
    surfaceContainerHighest = LightSurfaceHighlight,
    outline = LightBorder,
    outlineVariant = LightBorderSubtle
)

@Composable
fun MediaFlowDownloaderTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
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

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
