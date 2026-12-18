package com.mediaflow.downloader.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = StudioPineBright,
    onPrimary = Color(0xFF06261E),
    primaryContainer = Color(0xFF14352D),
    onPrimaryContainer = Color(0xFFB7EDE0),
    secondary = StudioAmberWarm,
    onSecondary = Color(0xFF2B1406),
    secondaryContainer = Color(0xFF3E2212),
    onSecondaryContainer = Color(0xFFFFDCC8),
    tertiary = StudioSkyMuted,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF1B2B49),
    onTertiaryContainer = Color(0xFFD6E4FF),
    error = StudioRoseMuted,
    onError = Color(0xFF3B0808),
    errorContainer = Color(0xFF531818),
    onErrorContainer = Color(0xFFFEE2E2),
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceElevated,
    surfaceContainerHighest = DarkSurfaceHighlight,
    outline = DarkBorder,
    outlineVariant = DarkBorderSubtle
)

private val LightColorScheme = lightColorScheme(
    primary = StudioPine,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0EFEA),
    onPrimaryContainer = Color(0xFF0D4438),
    secondary = StudioTerracotta,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFAE8DF),
    onSecondaryContainer = Color(0xFF6B3216),
    tertiary = StudioCobalt,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE2EAFB),
    onTertiaryContainer = Color(0xFF193678),
    error = StudioCrimson,
    onError = Color.White,
    errorContainer = Color(0xFFFDE8E8),
    onErrorContainer = Color(0xFF7F1D1D),
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceElevated,
    surfaceContainerHigh = LightSurfaceElevated,
    surfaceContainerHighest = LightSurfaceHighlight,
    outline = LightBorder,
    outlineVariant = LightBorderSubtle
)

@Composable
fun PocketStudioTheme(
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

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
