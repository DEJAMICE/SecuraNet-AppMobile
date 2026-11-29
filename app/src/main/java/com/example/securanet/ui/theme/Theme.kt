package com.example.securanet.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.securanet.domain.model.ThemeMode
import kotlinx.coroutines.delay
import java.time.LocalTime

// ── Light scheme (day) — mirrors the web app ─────────────────────────────────
private val SecuraNetLightColors = lightColorScheme(
    primary = Teal800,
    onPrimary = Color.White,
    primaryContainer = Teal50,
    onPrimaryContainer = Teal800,
    inversePrimary = Teal300,

    secondary = Teal400,
    onSecondary = Color.White,
    secondaryContainer = Teal50,
    onSecondaryContainer = Teal500,

    tertiary = Teal700,
    onTertiary = Color.White,
    tertiaryContainer = Teal100,
    onTertiaryContainer = Teal900,

    error = SosRed,
    onError = Color.White,
    errorContainer = Color(0xFFFDECEC),
    onErrorContainer = SosRedDark,

    background = Slate50,
    onBackground = Slate800,
    surface = Color.White,
    onSurface = Slate800,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate500,
    surfaceTint = Teal800,
    inverseSurface = Slate800,
    inverseOnSurface = Slate50,
    outline = Slate300,
    outlineVariant = Slate200,
    scrim = Color.Black,

    surfaceBright = Color.White,
    surfaceDim = Slate200,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Slate50,
    surfaceContainer = Slate100,
    surfaceContainerHigh = Slate100,
    surfaceContainerHighest = Slate200
)

// ── Dark scheme (night) — mirrors the Figma mock-ups ─────────────────────────
private val SecuraNetDarkColors = darkColorScheme(
    primary = Teal600,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF103B37),
    onPrimaryContainer = Teal300,
    inversePrimary = Teal800,

    secondary = Teal300,
    onSecondary = Color(0xFF00201C),
    secondaryContainer = Color(0xFF103B37),
    onSecondaryContainer = Teal300,

    tertiary = Color(0xFF7FD3C8),
    onTertiary = Color(0xFF00201C),
    tertiaryContainer = Teal700,
    onTertiaryContainer = Teal50,

    error = Color(0xFFEF5350),
    onError = Color.White,
    errorContainer = Color(0xFF3A1416),
    onErrorContainer = Color(0xFFFCA5A5),

    background = Night950,
    onBackground = NightText,
    surface = Night900,
    onSurface = NightText,
    surfaceVariant = Night800,
    onSurfaceVariant = NightTextMuted,
    surfaceTint = Teal300,
    inverseSurface = NightText,
    inverseOnSurface = Night900,
    outline = Night600,
    outlineVariant = Night700,
    scrim = Color.Black,

    surfaceBright = Night700,
    surfaceDim = Night950,
    surfaceContainerLowest = Night950,
    surfaceContainerLow = Night900,
    surfaceContainer = Night850,
    surfaceContainerHigh = Night800,
    surfaceContainerHighest = Night700
)

/** Night window used by [ThemeMode.AUTO_NIGHT] (style guide 4.1.3.2: 6 p.m. – 6 a.m.). */
private const val NIGHT_START_HOUR = 18
private const val NIGHT_END_HOUR = 6

fun isNightHour(hour: Int): Boolean = hour >= NIGHT_START_HOUR || hour < NIGHT_END_HOUR

/**
 * Resolves whether the dark scheme should be used for the given [mode].
 * AUTO_NIGHT re-evaluates every minute so the theme flips at 18:00 / 06:00.
 */
@Composable
fun rememberUseDarkTheme(mode: ThemeMode): Boolean {
    val systemDark = isSystemInDarkTheme()
    var hour by remember { mutableIntStateOf(LocalTime.now().hour) }
    if (mode == ThemeMode.AUTO_NIGHT) {
        LaunchedEffect(Unit) {
            while (true) {
                delay(60_000)
                hour = LocalTime.now().hour
            }
        }
    }
    return when (mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.AUTO_NIGHT -> systemDark || isNightHour(hour)
    }
}

@Composable
fun SecuraNetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) SecuraNetDarkColors else SecuraNetLightColors
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    // Status/navigation bar icons readable against the background
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = SecuraNetShapes,
            content = content
        )
    }
}
