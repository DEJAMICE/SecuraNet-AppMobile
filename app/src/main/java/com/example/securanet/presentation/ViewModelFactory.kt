package com.example.securanet.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.securanet.common.AppContainer
import com.example.securanet.presentation.app.AppViewModel
import com.example.securanet.presentation.auth.AuthViewModel
import com.example.securanet.presentation.contacts.ContactsViewModel
import com.example.securanet.presentation.devices.DevicesViewModel
import com.example.securanet.presentation.main.MainViewModel
import com.example.securanet.presentation.profile.ProfileViewModel
import com.example.securanet.presentation.route.SafeRouteViewModel
import com.example.securanet.presentation.sos.SosViewModel

class ViewModelFactory(private val appContainer: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(AppViewModel::class.java) ->
            AppViewModel(appContainer.authRepository, appContainer.sessionStore, appContainer.sessionEvents)
        modelClass.isAssignableFrom(AuthViewModel::class.java) ->
            AuthViewModel(appContainer.authRepository)
        modelClass.isAssignableFrom(ProfileViewModel::class.java) ->
            ProfileViewModel(
                appContainer.authRepository, appContainer.userRepository, appContainer.alertRepository,
                appContainer.sessionStore, appContainer.preferencesRepository, appContainer.featureFlags, appContainer.analytics
            )
        modelClass.isAssignableFrom(MainViewModel::class.java) ->
            MainViewModel(
                appContainer.authRepository, appContainer.sessionStore, appContainer.featureFlags,
                appContainer.preferencesRepository, appContainer.analytics, appContainer.notificationRepository
            )
        modelClass.isAssignableFrom(ContactsViewModel::class.java) ->
            ContactsViewModel(appContainer.contactRepository)
        modelClass.isAssignableFrom(SosViewModel::class.java) ->
            SosViewModel(
                appContainer.contactRepository, appContainer.deviceRepository, appContainer.alertRepository,
                appContainer.authRepository, appContainer.featureFlags, appContainer.analytics,
                appContainer.locationRepository, appContainer.emergencyState
            )
        modelClass.isAssignableFrom(DevicesViewModel::class.java) ->
            DevicesViewModel(appContainer.deviceRepository)
        modelClass.isAssignableFrom(SafeRouteViewModel::class.java) ->
            SafeRouteViewModel(
                appContainer.routeRepository, appContainer.networkMonitor, appContainer.analytics, appContainer.featureFlags,
                appContainer.locationRepository, appContainer.routingService, appContainer.emergencyState
            )
        modelClass.isAssignableFrom(com.example.securanet.presentation.map.MapViewModel::class.java) ->
            com.example.securanet.presentation.map.MapViewModel(appContainer.locationRepository, appContainer.reportRepository)
        modelClass.isAssignableFrom(com.example.securanet.presentation.reports.ReportsViewModel::class.java) ->
            com.example.securanet.presentation.reports.ReportsViewModel(
                appContainer.reportRepository, appContainer.locationRepository, appContainer.routingService, appContainer.authRepository
            )
        modelClass.isAssignableFrom(com.example.securanet.presentation.history.AlertHistoryViewModel::class.java) ->
            com.example.securanet.presentation.history.AlertHistoryViewModel(appContainer.alertRepository)
        modelClass.isAssignableFrom(com.example.securanet.presentation.history.NotificationsViewModel::class.java) ->
            com.example.securanet.presentation.history.NotificationsViewModel(appContainer.notificationRepository)
        modelClass.isAssignableFrom(com.example.securanet.presentation.onboarding.TrustOnboardingViewModel::class.java) ->
            com.example.securanet.presentation.onboarding.TrustOnboardingViewModel(
                appContainer.contactRepository, appContainer.sessionStore, appContainer.analytics
            )
        else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    } as T
}
