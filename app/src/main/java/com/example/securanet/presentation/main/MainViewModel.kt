package com.example.securanet.presentation.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.securanet.data.AnalyticsTracker
import com.example.securanet.data.FeatureFlagsRepository
import com.example.securanet.data.PreferencesRepository
import com.example.securanet.data.local.SessionStore
import com.example.securanet.domain.model.Experiment
import com.example.securanet.domain.model.FeatureFlags
import com.example.securanet.domain.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Shell of the logged-in app: exposes the feature flags that shape navigation
 * (EXP-02), the first-run privacy notice (US26) and navigation analytics.
 */
class MainViewModel(
    authRepository: AuthRepository,
    private val sessionStore: SessionStore,
    private val featureFlags: FeatureFlagsRepository,
    private val preferences: PreferencesRepository,
    private val analytics: AnalyticsTracker,
    private val notifications: com.example.securanet.data.NotificationRepository
) : ViewModel() {

    private val flagsReady = MutableStateFlow(false)

    /**
     * EXP-03: show the trust-network assistant to a user who just registered and
     * is in variant B. Control users are counted (exposure) and the flag is cleared.
     */
    val showTrustOnboarding: StateFlow<Boolean> = combine(
        authRepository.currentUser,
        sessionStore.trustOnboardingPendingUser,
        featureFlags.flags,
        flagsReady
    ) { user, pending, flags, ready ->
        user != null && ready && pending == user.id && flags.isEnabled(Experiment.EXP03_TRUST_ONBOARDING)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Badge on the bell icon. */
    val unreadNotifications: StateFlow<Int> = notifications.unread

    val flags: StateFlow<FeatureFlags> = featureFlags.flags

    private val dismissedThisSession = MutableStateFlow(false)

    /** Show the privacy notice when the user never answered it (server or this device). */
    val showConsentPrompt: StateFlow<Boolean> = combine(
        authRepository.currentUser,
        sessionStore.consentAnsweredUsers,
        dismissedThisSession
    ) { user, answered, dismissed ->
        user != null && !dismissed && user.analyticsConsentUpdatedAt == null && user.id !in answered
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init {
        // Make sure flags are fresh when the main app opens (e.g. right after login).
        viewModelScope.launch {
            featureFlags.refresh()
            flagsReady.update { true }
            val pending = sessionStore.trustOnboardingPendingUser.first()
            val userId = sessionStore.session.first()?.user?.id
            if (pending != null && pending == userId && !featureFlags.flags.value.isEnabled(Experiment.EXP03_TRUST_ONBOARDING)) {
                // Control (A): the equivalent moment happened without the assistant
                analytics.exposure(Experiment.EXP03_TRUST_ONBOARDING)
                sessionStore.setTrustOnboardingPending(null)
            }
        }
        // Poll the unread count while the main app is alive (no push service yet)
        viewModelScope.launch {
            while (true) {
                notifications.refreshUnreadCount()
                kotlinx.coroutines.delay(60_000)
            }
        }
    }

    fun answerConsent(granted: Boolean) {
        dismissedThisSession.update { true }
        viewModelScope.launch {
            sessionStore.session.filterNotNull().first().user.id.let { sessionStore.markConsentAnswered(it) }
            preferences.update(analyticsConsent = granted)
        }
    }

    // ── Tracking plan (EXP-02 context) ───────────────────────────────────────

    fun onTabSelected(tabName: String) =
        analytics.track("nav_tab_selected", Experiment.EXP02_SAFE_ROUTE_NAV, mapOf("tab_name" to tabName))

    fun onDashboardViewed() {
        analytics.exposure(Experiment.EXP02_SAFE_ROUTE_NAV)
        analytics.track("dashboard_viewed", Experiment.EXP02_SAFE_ROUTE_NAV)
    }
}
