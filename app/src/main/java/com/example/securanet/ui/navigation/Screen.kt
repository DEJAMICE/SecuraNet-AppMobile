package com.example.securanet.ui.navigation

sealed class Screen(val route: String) {
    // Root graph
    object Welcome : Screen("welcome")
    object Auth : Screen("auth?tab={tab}") {
        fun create(tab: String) = "auth?tab=$tab"
    }
    object Permissions : Screen("permissions")
    object Main : Screen("main")

    // Bottom-navigation tabs (inside Main)
    object Home : Screen("home")
    object Devices : Screen("devices")
    object TrustedNetwork : Screen("trusted_network")
    object Profile : Screen("profile")

    object AlertHistory : Screen("alert_history")
    object Notifications : Screen("notifications")

    /** Community reports list (M11 companion). */
    object Reports : Screen("reports")

    /** EXP-02 safe-route screen; entry = tab | dashboard_card | map_chip (tracking plan). */
    object SafeRoute : Screen("safe_route?entry={entry}") {
        fun create(entry: String) = "safe_route?entry=$entry"
    }
}
