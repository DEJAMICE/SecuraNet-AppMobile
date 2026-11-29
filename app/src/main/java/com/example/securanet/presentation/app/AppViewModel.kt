package com.example.securanet.presentation.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.securanet.common.SessionEvent
import com.example.securanet.data.local.SessionStore
import com.example.securanet.domain.model.ThemeMode
import com.example.securanet.domain.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the root navigation should show. */
enum class SessionStatus { LOADING, LOGGED_OUT, LOGGED_IN }

/**
 * Root-level state: whether there is a session (decides Auth vs Main),
 * the theme preference, and one-off "session expired" notices.
 */
class AppViewModel(
    authRepository: AuthRepository,
    private val sessionStore: SessionStore,
    sessionEvents: SharedFlow<SessionEvent>
) : ViewModel() {

    val sessionStatus: StateFlow<SessionStatus> = authRepository.currentUser
        .map { user -> if (user != null) SessionStatus.LOGGED_IN else SessionStatus.LOGGED_OUT }
        .stateIn(viewModelScope, SharingStarted.Eagerly, SessionStatus.LOADING)

    val themeMode: StateFlow<ThemeMode> = sessionStore.themeMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.AUTO_NIGHT)

    /** null while loading; true once the M03 permissions screen was completed or skipped. */
    val permissionsOnboardingDone: StateFlow<Boolean?> = sessionStore.permissionsOnboardingDone
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun completePermissionsOnboarding() {
        viewModelScope.launch { sessionStore.setPermissionsOnboardingDone() }
    }

    private val _sessionExpiredNotice = MutableStateFlow(false)
    val sessionExpiredNotice: StateFlow<Boolean> = _sessionExpiredNotice.asStateFlow()

    init {
        viewModelScope.launch {
            sessionEvents.collect { event ->
                if (event is SessionEvent.Expired) _sessionExpiredNotice.update { true }
            }
        }
        // Make sure the install id exists before the first anonymous request.
        viewModelScope.launch { sessionStore.clientId() }
    }

    fun consumeSessionExpiredNotice() = _sessionExpiredNotice.update { false }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { sessionStore.setThemeMode(mode) }
    }
}
