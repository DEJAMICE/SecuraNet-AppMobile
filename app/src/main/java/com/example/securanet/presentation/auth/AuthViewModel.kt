package com.example.securanet.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.securanet.R
import com.example.securanet.common.Validators
import com.example.securanet.domain.model.AppError
import com.example.securanet.domain.model.ProfileType
import com.example.securanet.domain.model.RegistrationData
import com.example.securanet.domain.model.toAppError
import com.example.securanet.domain.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Login + sign-up. On success the session is persisted by the repository and
 * the root navigation (AppViewModel) moves to the main app automatically.
 */
class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(AuthState())
    val state: StateFlow<AuthState> = _state.asStateFlow()

    fun selectTab(tab: AuthTab) = _state.update {
        it.copy(
            tab = tab,
            emailError = null, passwordError = null, fullNameError = null, phoneError = null,
            errorMessage = null, errorDetail = null, isPasswordVisible = false
        )
    }

    // ── Field changes ────────────────────────────────────────────────────────
    fun onLoginEmailChange(v: String) = _state.update { it.copy(loginEmail = v, emailError = null, errorMessage = null) }
    fun onLoginPasswordChange(v: String) = _state.update { it.copy(loginPassword = v, passwordError = null, errorMessage = null) }
    fun onFullNameChange(v: String) = _state.update { it.copy(fullName = v, fullNameError = null, errorMessage = null) }
    fun onPhoneChange(v: String) = _state.update {
        val digits = v.filter { c -> c.isDigit() }.take(9)
        if (digits == it.phone) it
        else it.copy(phone = digits, phoneError = null, errorMessage = null)
    }
    fun onRegisterEmailChange(v: String) = _state.update { it.copy(registerEmail = v, emailError = null, errorMessage = null) }
    fun onRegisterPasswordChange(v: String) = _state.update { it.copy(registerPassword = v, passwordError = null, errorMessage = null) }
    fun onProfileTypeChange(v: ProfileType) = _state.update { it.copy(profileType = v) }
    fun togglePasswordVisibility() = _state.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }

    // ── Inline validation on focus loss ──────────────────────────────────────
    fun validateEmailField() = _state.update { s ->
        val email = if (s.tab == AuthTab.LOGIN) s.loginEmail else s.registerEmail
        s.copy(emailError = if (email.isBlank() || Validators.isValidEmail(email)) null else R.string.invalid_email)
    }

    fun validatePhoneField() = _state.update { s ->
        s.copy(phoneError = if (s.phone.isBlank() || Validators.isValidPeruMobile(s.phone)) null else R.string.invalid_phone)
    }

    // ── Actions ──────────────────────────────────────────────────────────────
    fun login() {
        val s = _state.value
        if (s.isLoading) return
        val emailOk = Validators.isValidEmail(s.loginEmail)
        val passwordOk = s.loginPassword.isNotEmpty()
        _state.update {
            it.copy(
                emailError = if (emailOk) null else R.string.invalid_email,
                passwordError = if (passwordOk) null else R.string.password_required
            )
        }
        if (!emailOk || !passwordOk) return

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null, errorDetail = null) }
            authRepository.login(s.loginEmail, s.loginPassword)
                .onSuccess { _state.update { it.copy(isLoading = false, loginPassword = "") } }
                .onFailure { e -> showError(e.toAppError(), isLogin = true) }
        }
    }

    fun register() {
        val s = _state.value
        if (s.isLoading) return
        val nameOk = Validators.isValidFullName(s.fullName)
        val phoneOk = Validators.isValidPeruMobile(s.phone)
        val emailOk = Validators.isValidEmail(s.registerEmail)
        val passwordOk = Validators.isStrongPassword(s.registerPassword)
        _state.update {
            it.copy(
                fullNameError = if (nameOk) null else R.string.invalid_full_name,
                phoneError = if (phoneOk) null else R.string.invalid_phone,
                emailError = if (emailOk) null else R.string.invalid_email,
                passwordError = if (passwordOk) null else R.string.invalid_password_strong
            )
        }
        if (!nameOk || !phoneOk || !emailOk || !passwordOk) return

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null, errorDetail = null) }
            authRepository.register(
                RegistrationData(
                    fullName = s.fullName,
                    email = s.registerEmail,
                    phoneNumber = Validators.normalizePhone(s.phone),
                    password = s.registerPassword,
                    profileType = s.profileType
                )
            )
                .onSuccess { _state.update { it.copy(isLoading = false, registerPassword = "") } }
                .onFailure { e -> showError(e.toAppError(), isLogin = false) }
        }
    }

    fun dismissError() = _state.update { it.copy(errorMessage = null, errorDetail = null) }

    private fun showError(error: AppError, isLogin: Boolean) {
        val (message, detail) = when (error) {
            AppError.Network -> R.string.error_network to null
            AppError.Timeout -> R.string.error_timeout to null
            is AppError.Unauthorized ->
                (if (isLogin) R.string.error_invalid_credentials else R.string.error_generic) to null
            is AppError.Conflict -> R.string.error_email_in_use to null
            is AppError.Validation ->
                (if (isLogin) R.string.error_invalid_credentials else R.string.error_validation) to error.detail
            is AppError.NotFound ->
                (if (isLogin) R.string.error_invalid_credentials else R.string.error_generic) to null
            is AppError.Server -> R.string.error_server to null
            is AppError.Unknown -> R.string.error_generic to error.detail
        }
        _state.update { it.copy(isLoading = false, errorMessage = message, errorDetail = detail) }
    }
}
