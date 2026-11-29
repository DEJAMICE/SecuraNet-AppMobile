package com.example.securanet.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ─────────────────────────────────────────────────────────────────────────────
// SecuraNet brand palette — aligned with the web app (Frontend-web) and the
// Figma mobile mock-ups: deep teal + bright teal accent + SecuraNet red for SOS.
// ─────────────────────────────────────────────────────────────────────────────

// Teal scale
val Teal900 = Color(0xFF0B3640)
val Teal800 = Color(0xFF0E444E)   // Web primary (sidebar, filled buttons)
val Teal700 = Color(0xFF155A66)
val Teal600 = Color(0xFF1F6F73)   // Dark-theme filled buttons (Figma)
val Teal500 = Color(0xFF007A6C)
val Teal400 = Color(0xFF00A896)   // Accent (active states, toggles, success)
val Teal300 = Color(0xFF3CCFBD)
val Teal100 = Color(0xFFD7E4E6)
val Teal50  = Color(0xFFE6F7F5)

// Slate (neutral) scale — same as the web
val Slate900 = Color(0xFF0F172A)
val Slate800 = Color(0xFF1E293B)
val Slate700 = Color(0xFF334155)
val Slate600 = Color(0xFF475569)
val Slate500 = Color(0xFF64748B)
val Slate400 = Color(0xFF94A3B8)
val Slate300 = Color(0xFFCBD5E1)
val Slate200 = Color(0xFFE2E8F0)
val Slate100 = Color(0xFFF1F5F9)
val Slate50  = Color(0xFFF8FAFC)

// Dark surfaces (Figma: near-black with a teal hint; style guide: #121212 base)
val Night950 = Color(0xFF0B1214)
val Night900 = Color(0xFF101A1C)
val Night850 = Color(0xFF152225)
val Night800 = Color(0xFF1A2A2E)
val Night700 = Color(0xFF233539)
val Night600 = Color(0xFF2E4448)
val NightText = Color(0xFFE3ECEE)
val NightTextMuted = Color(0xFF9DB1B5)

/** SecuraNet red — reserved for SOS, emergency and risk-zone elements (both themes). */
val SosRed = Color(0xFFD32F2F)
val SosRedDark = Color(0xFFB71C1C)
/** Amber used for "priority" stars and warnings. */
val Amber500 = Color(0xFFF59E0B)

// ─────────────────────────────────────────────────────────────────────────────
// Extended semantic colours (things Material's ColorScheme has no slot for).
// Read them through the composable getters below so they follow light/dark.
// ─────────────────────────────────────────────────────────────────────────────

@Immutable
data class ExtendedColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val neutralBadgeBackground: Color,
    val neutralBadgeText: Color,
    val secondaryButtonBackground: Color,
    val secondaryButtonText: Color,
    val attentionBackground: Color,
    val attentionText: Color,
    val droppedBackground: Color,
    val droppedText: Color,
    val sosContainer: Color,
    val onSosContainer: Color,
    val sosHalo: Color,
    val cardBorder: Color,
    val navIndicator: Color,
    val warning: Color,
    val mapBackground: Color,
    val mapGrid: Color,
    val riskZoneFill: Color,
    val riskZoneBorder: Color,
    val scrimOnMap: Color
)

val LightExtendedColors = ExtendedColors(
    success = Teal400,
    successContainer = Teal50,
    onSuccessContainer = Teal500,
    neutralBadgeBackground = Slate100,
    neutralBadgeText = Slate500,
    secondaryButtonBackground = Slate100,
    secondaryButtonText = Slate800,
    attentionBackground = Color(0xFFFEF2F2),
    attentionText = Color(0xFF991B1B),
    droppedBackground = Slate50,
    droppedText = Slate700,
    sosContainer = Color(0xFFFDECEC),
    onSosContainer = SosRedDark,
    sosHalo = SosRed.copy(alpha = 0.18f),
    cardBorder = Slate200,
    navIndicator = Teal50,
    warning = Amber500,
    mapBackground = Color(0xFFE9EFF1),
    mapGrid = Color(0xFFD5DEE1),
    riskZoneFill = SosRed.copy(alpha = 0.22f),
    riskZoneBorder = SosRed,
    scrimOnMap = Color.White.copy(alpha = 0.92f)
)

val DarkExtendedColors = ExtendedColors(
    success = Teal300,
    successContainer = Color(0xFF103B37),
    onSuccessContainer = Teal300,
    neutralBadgeBackground = Night700,
    neutralBadgeText = NightTextMuted,
    secondaryButtonBackground = Night700,
    secondaryButtonText = NightText,
    attentionBackground = Color(0xFF3A1416),
    attentionText = Color(0xFFFCA5A5),
    droppedBackground = Night800,
    droppedText = NightText,
    sosContainer = Color(0xFF3A1416),
    onSosContainer = Color(0xFFFCA5A5),
    sosHalo = SosRed.copy(alpha = 0.28f),
    cardBorder = Night700,
    navIndicator = Color(0xFF103B37),
    warning = Color(0xFFFBBF24),
    mapBackground = Color(0xFF142023),
    mapGrid = Color(0xFF1F3034),
    riskZoneFill = SosRed.copy(alpha = 0.28f),
    riskZoneBorder = Color(0xFFEF5350),
    scrimOnMap = Night850.copy(alpha = 0.94f)
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }

// ─────────────────────────────────────────────────────────────────────────────
// Theme-aware tokens used across the UI. They are @Composable getters so any
// screen reading them automatically follows the current light/dark scheme.
// ─────────────────────────────────────────────────────────────────────────────

private val ext: ExtendedColors
    @Composable @ReadOnlyComposable get() = LocalExtendedColors.current

/** Brand primary (filled buttons, selected states). */
val BrandPrimary: Color @Composable @ReadOnlyComposable get() = androidx.compose.material3.MaterialTheme.colorScheme.primary
val OnBrandPrimary: Color @Composable @ReadOnlyComposable get() = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary
/** Bright teal accent. */
val BrandAccent: Color @Composable @ReadOnlyComposable get() = androidx.compose.material3.MaterialTheme.colorScheme.secondary
val CardSurface: Color @Composable @ReadOnlyComposable get() = androidx.compose.material3.MaterialTheme.colorScheme.surface
val PageBackground: Color @Composable @ReadOnlyComposable get() = androidx.compose.material3.MaterialTheme.colorScheme.background

val SosRedLight: Color @Composable @ReadOnlyComposable get() = ext.sosContainer
val OnSosContainer: Color @Composable @ReadOnlyComposable get() = ext.onSosContainer
val SosHalo: Color @Composable @ReadOnlyComposable get() = ext.sosHalo
val NavBarIndicator: Color @Composable @ReadOnlyComposable get() = ext.navIndicator
val CardBorder: Color @Composable @ReadOnlyComposable get() = ext.cardBorder
val WarningColor: Color @Composable @ReadOnlyComposable get() = ext.warning
val SuccessColor: Color @Composable @ReadOnlyComposable get() = ext.success

val ActiveBadgeBackground: Color @Composable @ReadOnlyComposable get() = ext.successContainer
val ActiveBadgeText: Color @Composable @ReadOnlyComposable get() = ext.onSuccessContainer
val NeutralBadgeBackground: Color @Composable @ReadOnlyComposable get() = ext.neutralBadgeBackground
val NeutralBadgeText: Color @Composable @ReadOnlyComposable get() = ext.neutralBadgeText
val SecondaryButtonBackground: Color @Composable @ReadOnlyComposable get() = ext.secondaryButtonBackground
val SecondaryButtonText: Color @Composable @ReadOnlyComposable get() = ext.secondaryButtonText
val BannerAttentionBackground: Color @Composable @ReadOnlyComposable get() = ext.attentionBackground
val BannerAttentionText: Color @Composable @ReadOnlyComposable get() = ext.attentionText
val BannerDroppedBackground: Color @Composable @ReadOnlyComposable get() = ext.droppedBackground
val BannerDroppedText: Color @Composable @ReadOnlyComposable get() = ext.droppedText

val MapBackground: Color @Composable @ReadOnlyComposable get() = ext.mapBackground
val MapGrid: Color @Composable @ReadOnlyComposable get() = ext.mapGrid
val RiskZoneFill: Color @Composable @ReadOnlyComposable get() = ext.riskZoneFill
val RiskZoneBorder: Color @Composable @ReadOnlyComposable get() = ext.riskZoneBorder
val MapOverlaySurface: Color @Composable @ReadOnlyComposable get() = ext.scrimOnMap
