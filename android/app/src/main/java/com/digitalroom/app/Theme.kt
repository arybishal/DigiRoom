package com.digitalroom.app

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color

// =====================================================================
// v0.9.1 theme: Light / Dark / System (Workspace → Appearance).
// App colour tokens (Ink/Paper/Card/Soft/Hairline/Muted/Accent…) are
// getters over [AppDarkState], so every screen/tool using the tokens
// re-themes live. Document/template/PDF/CV/design renders use their own
// paper colours and stay as designed in both themes.
// =====================================================================

/** Current resolved dark state; set by DigitalRoomApp from themeMode. */
val AppDarkState = mutableStateOf(false)

/** Resolve a saved mode against the system setting. Pure/tested. */
fun resolveThemeDark(themeMode: String, systemDark: Boolean): Boolean = when (themeMode) {
    "Dark" -> true
    "Light" -> false
    else -> systemDark // "System" and anything unknown
}

/**
 * Migration: before v0.9.1 the app was always light and themeMode was
 * stored but ignored ("System" default). Existing users (onboarding
 * done, not yet migrated) keep the Light look they know; new installs
 * (onboarding not done) default to System. Pure/tested.
 */
fun migrateThemeMode(stored: String, onboardingDone: Boolean,
                     themeMigrated: Boolean): String = when {
    themeMigrated -> stored.ifBlank { "System" }
    onboardingDone -> "Light"
    else -> stored.ifBlank { "System" }
}

val THEME_MODES = listOf("Light", "Dark", "System")

// Light palette (unchanged v5 minimal white/black)
internal val LightInk = Color(0xFF111111)
internal val LightPaper = Color.White
internal val LightCard = Color.White
internal val LightSoft = Color(0xFFF7F7F8)
internal val LightHairline = Color(0xFFE5E7EB)
internal val LightMuted = Color(0xFF6B7280)
internal val LightAccentSoft = Color(0xFFF3F4F6)

// Dark palette (near-black surfaces, warm off-white text, lime kept as
// the brand accent only where it already was — not an invert).
internal val DarkInk = Color(0xFFF4F4F5)
internal val DarkPaper = Color(0xFF0B0B0C)
internal val DarkCard = Color(0xFF17181B)
internal val DarkSoft = Color(0xFF212226)
internal val DarkHairline = Color(0xFF2E3036)
internal val DarkMuted = Color(0xFFA6A8B0)
internal val DarkAccentSoft = Color(0xFF26282E)

fun appColorScheme(dark: Boolean): ColorScheme = if (!dark) lightColorScheme(
    primary = LightInk, onPrimary = Color.White,
    primaryContainer = LightAccentSoft, onPrimaryContainer = LightInk,
    secondary = LightInk, onSecondary = Color.White,
    secondaryContainer = LightSoft, onSecondaryContainer = LightInk,
    background = LightPaper, onBackground = LightInk,
    surface = LightCard, onSurface = LightInk,
    surfaceVariant = LightSoft, onSurfaceVariant = LightMuted,
    outline = LightHairline, outlineVariant = LightHairline,
    inverseSurface = LightInk, inverseOnSurface = Color.White,
    inversePrimary = LightInk,
    error = Color(0xFFB3261E), onError = Color.White
) else darkColorScheme(
    primary = DarkInk, onPrimary = Color(0xFF111111),
    primaryContainer = DarkAccentSoft, onPrimaryContainer = DarkInk,
    secondary = DarkInk, onSecondary = Color(0xFF111111),
    secondaryContainer = DarkSoft, onSecondaryContainer = DarkInk,
    background = DarkPaper, onBackground = DarkInk,
    surface = DarkCard, onSurface = DarkInk,
    surfaceVariant = DarkSoft, onSurfaceVariant = DarkMuted,
    outline = DarkHairline, outlineVariant = DarkHairline,
    inverseSurface = DarkInk, inverseOnSurface = Color(0xFF111111),
    inversePrimary = Color(0xFF111111),
    error = Color(0xFFF2B8B5), onError = Color(0xFF601410)
)
