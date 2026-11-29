package com.example.securanet.presentation.profile

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.securanet.R
import com.example.securanet.common.Validators
import com.example.securanet.data.AnalyticsTracker
import com.example.securanet.data.FeatureFlagsRepository
import com.example.securanet.data.PreferencesRepository
import com.example.securanet.data.local.SessionStore
import com.example.securanet.domain.model.CountdownOptions
import com.example.securanet.domain.model.Experiment
import com.example.securanet.domain.model.FeatureFlags
import com.example.securanet.domain.model.Alert
import com.example.securanet.domain.model.AppError
import com.example.securanet.domain.model.ProfileType
import com.example.securanet.domain.model.SubscriptionPlan
import com.example.securanet.domain.model.ThemeMode
import com.example.securanet.domain.model.User
import com.example.securanet.domain.model.toAppError
import com.example.securanet.domain.repository.AlertRepository
import com.example.securanet.domain.repository.AuthRepository
import com.example.securanet.domain.repository.UserRepository
import com.example.securanet.presentation.common.errorMessageRes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditProfileForm(
    val fullName: String,
    val phone: String,
    val profileType: ProfileType,
    @StringRes val nameError: Int? = null,
    @StringRes val phoneError: Int? = null,
    val isSaving: Boolean = false,
    @StringRes val saveError: Int? = null,
    val saveErrorDetail: String? = null
)

data class PasswordForm(
    val current: String = "",
    val new: String = "",
    val confirm: String = "",
    val isVisible: Boolean = false,
    @StringRes val currentError: Int? = null,
    @StringRes val newError: Int? = null,
    @StringRes val confirmError: Int? = null,
    val isSaving: Boolean = false,
    @StringRes val saveError: Int? = null
)

data class ProfileUiState(
    val isRefreshing: Boolean = false,
    val editForm: EditProfileForm? = null,
    val passwordForm: PasswordForm? = null,
    /** Plan the user picked and must confirm. */
    val pendingPlan: SubscriptionPlan? = null,
    val isUpdatingPlan: Boolean = false,
    val isLogoutDialogOpen: Boolean = false,
    val recentAlerts: List<Alert> = emptyList(),
    val isLoadingAlerts: Boolean = true,
    val isSavingConsent: Boolean = false,
    /** Countdown option being saved (EXP-01). */
    val savingCountdown: Int? = null,
    @StringRes val message: Int? = null
)

/**
 * M12 — Perfil: account data (GET/PUT /users/me), password, subscription plan,
 * recent alert history, theme and logout.
 */
class ProfileViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val alertRepository: AlertRepository,
    private val sessionStore: SessionStore,
    private val preferences: PreferencesRepository,
    featureFlags: FeatureFlagsRepository,
    private val analytics: AnalyticsTracker
) : ViewModel() {

    /** EXP-01 variant B shows "Alertas automáticas" (5 / 7 / 10 s). */
    val flags: StateFlow<FeatureFlags> = featureFlags.flags

    private val flagsRepository = featureFlags
    val qaForceVariantB: StateFlow<Boolean> = featureFlags.qaForceVariantB

    /** Debug builds only (QA tools card). */
    fun setQaForceVariantB(enabled: Boolean) = flagsRepository.setQaForceVariantB(enabled)

    val user: StateFlow<User?> = authRepository.currentUser
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val themeMode: StateFlow<ThemeMode> = sessionStore.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.AUTO_NIGHT)

    private val _ui = MutableStateFlow(ProfileUiState())
    val ui: StateFlow<ProfileUiState> = _ui.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        if (_ui.value.isRefreshing) return
        viewModelScope.launch {
            _ui.update { it.copy(isRefreshing = true) }
            authRepository.refreshProfile() // on failure the cached profile stays visible
            _ui.update { it.copy(isRefreshing = false) }
        }
        viewModelScope.launch {
            alertRepository.history()
                .onSuccess { list ->
                    _ui.update { s -> s.copy(recentAlerts = list.sortedByDescending { it.createdAt }.take(3), isLoadingAlerts = false) }
                }
                .onFailure { _ui.update { it.copy(isLoadingAlerts = false) } }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { sessionStore.setThemeMode(mode) }
    }

    // ── Edit profile ─────────────────────────────────────────────────────────

    fun openEditProfile() {
        val u = user.value ?: return
        _ui.update {
            it.copy(editForm = EditProfileForm(u.fullName, Validators.normalizePhone(u.phoneNumber), u.profileType))
        }
    }

    fun closeEditProfile() = _ui.update { if (it.editForm?.isSaving == true) it else it.copy(editForm = null) }

    private fun updateEdit(block: (EditProfileForm) -> EditProfileForm) =
        _ui.update { s -> s.editForm?.let { s.copy(editForm = block(it)) } ?: s }

    fun onEditName(v: String) = updateEdit { it.copy(fullName = v, nameError = null, saveError = null) }
    fun onEditPhone(v: String) = updateEdit { it.copy(phone = v.filter(Char::isDigit).take(9), phoneError = null, saveError = null) }
    fun onEditProfileType(v: ProfileType) = updateEdit { it.copy(profileType = v) }

    fun saveProfile() {
        val form = _ui.value.editForm ?: return
        if (form.isSaving) return
        val nameOk = Validators.isValidFullName(form.fullName)
        val phoneOk = Validators.isValidPeruMobile(form.phone)
        updateEdit {
            it.copy(
                nameError = if (nameOk) null else R.string.invalid_full_name,
                phoneError = if (phoneOk) null else R.string.invalid_phone
            )
        }
        if (!nameOk || !phoneOk) return
        viewModelScope.launch {
            updateEdit { it.copy(isSaving = true, saveError = null) }
            userRepository.updateProfile(form.fullName, form.phone, form.profileType)
                .onSuccess { _ui.update { it.copy(editForm = null, message = R.string.profile_updated) } }
                .onFailure { e ->
                    val error = e.toAppError()
                    updateEdit { it.copy(isSaving = false, saveError = error.errorMessageRes(), saveErrorDetail = error.detail) }
                }
        }
    }

    // ── Change password ──────────────────────────────────────────────────────

    fun openChangePassword() = _ui.update { it.copy(passwordForm = PasswordForm()) }
    fun closeChangePassword() = _ui.update { if (it.passwordForm?.isSaving == true) it else it.copy(passwordForm = null) }

    private fun updatePassword(block: (PasswordForm) -> PasswordForm) =
        _ui.update { s -> s.passwordForm?.let { s.copy(passwordForm = block(it)) } ?: s }

    fun onCurrentPassword(v: String) = updatePassword { it.copy(current = v, currentError = null, saveError = null) }
    fun onNewPassword(v: String) = updatePassword { it.copy(new = v, newError = null, saveError = null) }
    fun onConfirmPassword(v: String) = updatePassword { it.copy(confirm = v, confirmError = null, saveError = null) }
    fun togglePasswordVisibility() = updatePassword { it.copy(isVisible = !it.isVisible) }

    fun savePassword() {
        val form = _ui.value.passwordForm ?: return
        if (form.isSaving) return
        val currentOk = form.current.isNotEmpty()
        val newOk = Validators.isStrongPassword(form.new)
        val confirmOk = form.new == form.confirm
        updatePassword {
            it.copy(
                currentError = if (currentOk) null else R.string.password_required,
                newError = if (newOk) null else R.string.invalid_password_strong,
                confirmError = if (confirmOk) null else R.string.passwords_do_not_match
            )
        }
        if (!currentOk || !newOk || !confirmOk) return
        viewModelScope.launch {
            updatePassword { it.copy(isSaving = true, saveError = null) }
            userRepository.changePassword(form.current, form.new)
                .onSuccess { _ui.update { it.copy(passwordForm = null, message = R.string.password_updated) } }
                .onFailure { e ->
                    val error = e.toAppError()
                    // A 400/401 here almost always means the current password is wrong.
                    val wrongCurrent = error is AppError.Validation || error is AppError.Unauthorized
                    updatePassword {
                        it.copy(
                            isSaving = false,
                            currentError = if (wrongCurrent) R.string.current_password_wrong else null,
                            saveError = if (wrongCurrent) null else error.errorMessageRes()
                        )
                    }
                }
        }
    }

    // ── Subscription plan ────────────────────────────────────────────────────

    fun selectPlan(plan: SubscriptionPlan) {
        if (plan == user.value?.subscriptionPlan) return
        _ui.update { it.copy(pendingPlan = plan) }
    }

    fun dismissPlanChange() = _ui.update { it.copy(pendingPlan = null) }

    fun confirmPlanChange() {
        val plan = _ui.value.pendingPlan ?: return
        viewModelScope.launch {
            _ui.update { it.copy(pendingPlan = null, isUpdatingPlan = true) }
            userRepository.updatePlan(plan)
                .onSuccess { _ui.update { it.copy(isUpdatingPlan = false, message = R.string.plan_updated) } }
                .onFailure { e -> _ui.update { it.copy(isUpdatingPlan = false, message = e.toAppError().errorMessageRes()) } }
        }
    }

    // ── Privacy (US26) ───────────────────────────────────────────────────────

    fun setAnalyticsConsent(granted: Boolean) {
        if (_ui.value.isSavingConsent) return
        viewModelScope.launch {
            _ui.update { it.copy(isSavingConsent = true) }
            user.value?.id?.let { sessionStore.markConsentAnswered(it) }
            preferences.update(analyticsConsent = granted)
                .onSuccess {
                    _ui.update {
                        it.copy(
                            isSavingConsent = false,
                            message = if (granted) R.string.consent_saved_on else R.string.consent_saved_off
                        )
                    }
                }
                .onFailure { e -> _ui.update { it.copy(isSavingConsent = false, message = e.toAppError().errorMessageRes()) } }
        }
    }

    // ── Automatic alerts countdown (EXP-01 / US17) ───────────────────────────

    fun onAutoAlertSettingsViewed() = analytics.exposure(Experiment.EXP01_COUNTDOWN)

    fun setCountdownSeconds(seconds: Int) {
        if (seconds !in CountdownOptions.choices || _ui.value.savingCountdown != null) return
        if (seconds == user.value?.autoAlertCountdownSeconds) return
        viewModelScope.launch {
            _ui.update { it.copy(savingCountdown = seconds) }
            preferences.update(countdownSeconds = seconds)
                .onSuccess {
                    analytics.track(
                        "countdown_setting_changed",
                        Experiment.EXP01_COUNTDOWN,
                        mapOf("countdown_seconds" to seconds, "value_seconds" to seconds)
                    )
                    _ui.update { it.copy(savingCountdown = null, message = R.string.countdown_saved) }
                }
                .onFailure { e -> _ui.update { it.copy(savingCountdown = null, message = e.toAppError().errorMessageRes()) } }
        }
    }

    // ── Logout ───────────────────────────────────────────────────────────────

    fun requestLogout() = _ui.update { it.copy(isLogoutDialogOpen = true) }
    fun dismissLogout() = _ui.update { it.copy(isLogoutDialogOpen = false) }

    fun confirmLogout() {
        _ui.update { it.copy(isLogoutDialogOpen = false) }
        viewModelScope.launch { authRepository.logout() }
    }

    fun consumeMessage() = _ui.update { it.copy(message = null) }
}
