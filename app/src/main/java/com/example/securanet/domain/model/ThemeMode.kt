package com.example.securanet.domain.model

/**
 * How the app picks light/dark colours.
 * AUTO_NIGHT (default) follows the style guide: dark between 6 p.m. and 6 a.m.
 * (or whenever the system is already in dark mode).
 */
enum class ThemeMode {
    AUTO_NIGHT,
    SYSTEM,
    LIGHT,
    DARK
}
