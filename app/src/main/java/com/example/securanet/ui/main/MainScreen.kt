package com.example.securanet.ui.main

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.securanet.R
import com.example.securanet.presentation.ViewModelFactory
import com.example.securanet.presentation.contacts.ContactsViewModel
import com.example.securanet.presentation.devices.DevicesViewModel
import com.example.securanet.presentation.main.MainViewModel
import com.example.securanet.presentation.profile.ProfileViewModel
import com.example.securanet.presentation.route.SafeRouteViewModel
import com.example.securanet.presentation.sos.SosPhase
import com.example.securanet.presentation.sos.SosViewModel
import com.example.securanet.ui.contacts.ContactsScreen
import com.example.securanet.ui.devices.DevicesScreen
import com.example.securanet.ui.home.HomeScreen
import com.example.securanet.ui.navigation.Screen
import com.example.securanet.ui.profile.ProfileScreen
import com.example.securanet.ui.route.SafeRouteScreen
import com.example.securanet.ui.theme.NavBarIndicator

/**
 * @param labelResId      Full name – used as contentDescription.
 * @param shortLabelResId Short name shown under the icon.
 * @param analyticsName   tab_name sent with nav_tab_selected.
 */
sealed class BottomNavItem(
    val route: String,
    val iconResId: Int,
    val labelResId: Int,
    val shortLabelResId: Int = labelResId,
    val analyticsName: String
) {
    object Home : BottomNavItem(Screen.Home.route, R.drawable.home_24px, R.string.nav_home, analyticsName = "home")
    object SafeRoute : BottomNavItem(
        route = Screen.SafeRoute.route,
        iconResId = R.drawable.map_24px,
        labelResId = R.string.nav_safe_route,
        shortLabelResId = R.string.nav_safe_route_short,
        analyticsName = "safe_route"
    )
    object Devices : BottomNavItem(Screen.Devices.route, R.drawable.devices_24px, R.string.nav_devices, analyticsName = "devices")
    object TrustedNetwork : BottomNavItem(
        route = Screen.TrustedNetwork.route,
        iconResId = R.drawable.group_24px,
        labelResId = R.string.nav_trusted_network,
        shortLabelResId = R.string.nav_trusted_network_short,
        analyticsName = "trusted_network"
    )
    object Profile : BottomNavItem(Screen.Profile.route, R.drawable.account_circle_24px, R.string.nav_profile, analyticsName = "profile")
}

@Composable
fun MainScreen(viewModelFactory: ViewModelFactory) {
    val navController = rememberNavController()
    val mainViewModel: MainViewModel = viewModel(factory = viewModelFactory)
    val flags by mainViewModel.flags.collectAsStateWithLifecycle()
    val showConsentPrompt by mainViewModel.showConsentPrompt.collectAsStateWithLifecycle()
    val unreadNotifications by mainViewModel.unreadNotifications.collectAsStateWithLifecycle()
    val showTrustOnboarding by mainViewModel.showTrustOnboarding.collectAsStateWithLifecycle()

    // EXP-03 · B: full-screen assistant after sign-up (after the privacy notice, so its events count)
    if (showTrustOnboarding && !showConsentPrompt) {
        val trustViewModel: com.example.securanet.presentation.onboarding.TrustOnboardingViewModel = viewModel(factory = viewModelFactory)
        com.example.securanet.ui.onboarding.TrustOnboardingScreen(trustViewModel, onFinished = {})
        return
    }

    // EXP-02 · variant B adds the unified "Ruta segura" tab (map + community reports).
    val items = buildList {
        add(BottomNavItem.Home)
        if (flags.safeRouteNav) add(BottomNavItem.SafeRoute)
        add(BottomNavItem.Devices)
        add(BottomNavItem.TrustedNetwork)
        add(BottomNavItem.Profile)
    }

    // SosViewModel is hoisted so the bar hides during emergencies and other tabs can trigger alerts.
    val sosViewModel: SosViewModel = viewModel(factory = viewModelFactory)
    val sosState by sosViewModel.state.collectAsStateWithLifecycle()
    val mapViewModel: com.example.securanet.presentation.map.MapViewModel = viewModel(factory = viewModelFactory)
    val showBottomBar = sosState.phase == SosPhase.IDLE || sosState.phase == SosPhase.HOLDING

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                        val navBackStackEntry by navController.currentBackStackEntryAsState()
                        val currentDestination = navBackStackEntry?.destination
                        items.forEach { item ->
                            val isSelected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            NavigationBarItem(
                                icon = {
                                    Icon(
                                        painter = painterResource(id = item.iconResId),
                                        contentDescription = stringResource(id = item.labelResId)
                                    )
                                },
                                label = {
                                    Text(
                                        stringResource(id = item.shortLabelResId),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                selected = isSelected,
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = NavBarIndicator,
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                onClick = {
                                    if (!isSelected) mainViewModel.onTabSelected(item.analyticsName)
                                    val target = if (item == BottomNavItem.SafeRoute) Screen.SafeRoute.create("tab") else item.route
                                    navController.navigateToTab(target)
                                }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Home.route) {
                HomeScreen(
                    viewModel = sosViewModel,
                    mapViewModel = mapViewModel,
                    reportsViewModel = viewModel(factory = viewModelFactory),
                    onOpenReports = { navController.navigate(Screen.Reports.route) { launchSingleTop = true } },
                    unreadNotifications = unreadNotifications,
                    onOpenNotifications = { navController.navigate(Screen.Notifications.route) { launchSingleTop = true } },
                    showWhereToCard = flags.safeRouteNav,
                    onHomeViewed = mainViewModel::onDashboardViewed,
                    onOpenSafeRoute = { entry -> navController.navigateToTab(Screen.SafeRoute.create(entry)) },
                    onNavigateToTrustedNetwork = { navController.navigateToTab(Screen.TrustedNetwork.route) },
                    onNavigateToDevices = { navController.navigateToTab(Screen.Devices.route) }
                )
            }
            composable(
                route = Screen.SafeRoute.route,
                arguments = listOf(navArgument("entry") { type = NavType.StringType; defaultValue = "tab" })
            ) { entry ->
                val routeViewModel: SafeRouteViewModel = viewModel(factory = viewModelFactory)
                SafeRouteScreen(
                    viewModel = routeViewModel,
                    entryPoint = entry.arguments?.getString("entry") ?: "tab",
                    onOpenReports = { navController.navigate(Screen.Reports.route) { launchSingleTop = true } }
                )
            }
            composable(Screen.AlertHistory.route) {
                val historyViewModel: com.example.securanet.presentation.history.AlertHistoryViewModel = viewModel(factory = viewModelFactory)
                com.example.securanet.ui.history.AlertHistoryScreen(historyViewModel, onBack = { navController.popBackStack() })
            }
            composable(Screen.Notifications.route) {
                val notificationsViewModel: com.example.securanet.presentation.history.NotificationsViewModel = viewModel(factory = viewModelFactory)
                com.example.securanet.ui.history.NotificationsScreen(notificationsViewModel, onBack = { navController.popBackStack() })
            }
            composable(Screen.Reports.route) {
                val reportsViewModel: com.example.securanet.presentation.reports.ReportsViewModel = viewModel(factory = viewModelFactory)
                com.example.securanet.ui.reports.ReportsScreen(viewModel = reportsViewModel, onBack = { navController.popBackStack() })
            }
            composable(Screen.Devices.route) {
                val devicesViewModel: DevicesViewModel = viewModel(factory = viewModelFactory)
                DevicesScreen(
                    viewModel = devicesViewModel,
                    onSimulateFall = {
                        // EXP-01: the countdown screens live in Home (emergency overlay)
                        navController.navigateToTab(Screen.Home.route)
                        sosViewModel.triggerAutoAlert()
                    }
                )
            }
            composable(Screen.TrustedNetwork.route) {
                val contactsViewModel: ContactsViewModel = viewModel(factory = viewModelFactory)
                ContactsScreen(viewModel = contactsViewModel)
            }
            composable(Screen.Profile.route) {
                val profileViewModel: ProfileViewModel = viewModel(factory = viewModelFactory)
                ProfileScreen(
                    viewModel = profileViewModel,
                    onOpenHistory = { navController.navigate(Screen.AlertHistory.route) { launchSingleTop = true } }
                )
            }
        }
    }

    if (showConsentPrompt) {
        ConsentSheet(
            onAccept = { mainViewModel.answerConsent(true) },
            onDecline = { mainViewModel.answerConsent(false) }
        )
    }
}

private fun NavController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
