package com.example.securanet

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.securanet.presentation.ViewModelFactory
import com.example.securanet.presentation.app.AppViewModel
import com.example.securanet.presentation.app.SessionStatus
import com.example.securanet.presentation.auth.AuthTab
import com.example.securanet.presentation.auth.AuthViewModel
import com.example.securanet.ui.auth.AuthScreen
import com.example.securanet.ui.auth.SplashScreen
import com.example.securanet.ui.main.MainScreen
import com.example.securanet.ui.navigation.Screen
import com.example.securanet.ui.onboarding.PermissionsScreen
import com.example.securanet.ui.onboarding.WelcomeScreen
import com.example.securanet.ui.theme.SecuraNetTheme
import com.example.securanet.ui.theme.rememberUseDarkTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val viewModelFactory = ViewModelFactory((application as SecuraNetApplication).container)

        setContent {
            val appViewModel: AppViewModel = viewModel(factory = viewModelFactory)
            val themeMode by appViewModel.themeMode.collectAsStateWithLifecycle()

            SecuraNetTheme(darkTheme = rememberUseDarkTheme(themeMode)) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SecuraNetRoot(appViewModel, viewModelFactory)
                }
            }
        }
    }
}

/**
 * Root navigation (wireflow 1 of the report):
 * Splash → Bienvenida (M01) → Crear cuenta / Iniciar sesión (M02) → Permisos (M03, first time) → App.
 * Logging out (or a 401 from the API) returns to Bienvenida / Iniciar sesión.
 */
@Composable
private fun SecuraNetRoot(appViewModel: AppViewModel, viewModelFactory: ViewModelFactory) {
    val status by appViewModel.sessionStatus.collectAsStateWithLifecycle()
    val permissionsDone by appViewModel.permissionsOnboardingDone.collectAsStateWithLifecycle()
    val sessionExpired by appViewModel.sessionExpiredNotice.collectAsStateWithLifecycle()

    if (status == SessionStatus.LOADING || permissionsDone == null) {
        SplashScreen()
        return
    }

    fun targetRoute(): String = when (status) {
        SessionStatus.LOGGED_IN -> if (permissionsDone == true) Screen.Main.route else Screen.Permissions.route
        else -> if (sessionExpired) Screen.Auth.create("login") else Screen.Welcome.route
    }

    val navController = rememberNavController()
    val startDestination = remember { targetRoute() }

    LaunchedEffect(status, permissionsDone) {
        val current = navController.currentDestination?.route ?: return@LaunchedEffect
        val loggedInRoutes = setOf(Screen.Main.route, Screen.Permissions.route)
        val needsMove = when (status) {
            SessionStatus.LOGGED_IN -> current != targetRoute()
            else -> current in loggedInRoutes
        }
        if (needsMove) {
            navController.navigate(targetRoute()) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    NavHost(navController = navController, startDestination = startDestination) {
        composable(Screen.Welcome.route) {
            WelcomeScreen(
                onCreateAccount = { navController.navigate(Screen.Auth.create("register")) },
                onLogin = { navController.navigate(Screen.Auth.create("login")) }
            )
        }
        composable(
            route = Screen.Auth.route,
            arguments = listOf(navArgument("tab") { type = NavType.StringType; defaultValue = "login" })
        ) { entry ->
            val authViewModel: AuthViewModel = viewModel(factory = viewModelFactory)
            AuthScreen(
                viewModel = authViewModel,
                showSessionExpired = sessionExpired,
                onSessionExpiredShown = appViewModel::consumeSessionExpiredNotice,
                initialTab = if (entry.arguments?.getString("tab") == "register") AuthTab.REGISTER else AuthTab.LOGIN
            )
        }
        composable(Screen.Permissions.route) {
            PermissionsScreen(onDone = appViewModel::completePermissionsOnboarding)
        }
        composable(Screen.Main.route) {
            MainScreen(viewModelFactory = viewModelFactory)
        }
    }

}
