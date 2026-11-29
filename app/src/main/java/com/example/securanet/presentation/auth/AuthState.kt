package com.example.securanet.presentation.auth

import androidx.annotation.StringRes
import com.example.securanet.domain.model.ProfileType

enum class AuthTab { LOGIN, REGISTER }

data class AuthState(
    val tab: AuthTab = AuthTab.LOGIN,

    // Login form
    val loginEmail: String = "",
    val loginPassword: String = "",

    // Register form
    val fullName: String = "",
    val phone: String = "",
    val registerEmail: String = "",
    val registerPassword: String = "",
    val profileType: ProfileType = ProfileType.STUDENT,

    /** Field-level validation errors (string resources). */
    @StringRes val emailError: Int? = null,
    @StringRes val passwordError: Int? = null,
    @StringRes val fullNameError: Int? = null,
    @StringRes val phoneError: Int? = null,

    val isPasswordVisible: Boolean = false,
    val isLoading: Boolean = false,

    /** Form-level error: a string resource plus an optional server detail. */
    @StringRes val errorMessage: Int? = null,
    val errorDetail: String? = null
)
