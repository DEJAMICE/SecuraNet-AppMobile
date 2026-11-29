package com.example.securanet.common

import android.util.Patterns

object Validators {

    fun isValidEmail(email: String): Boolean {
        val trimmed = email.trim()
        return trimmed.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()
    }

    /** Minimum rule used at login (don't block accounts created with older rules). */
    fun isValidPassword(password: String): Boolean =
        password.length >= Constants.MIN_PASSWORD_LENGTH

    /** Sign-up rule shown in the mock-up: 8+ characters, one uppercase and one number. */
    fun isStrongPassword(password: String): Boolean =
        password.length >= Constants.MIN_PASSWORD_LENGTH &&
            password.any { it.isUpperCase() } &&
            password.any { it.isDigit() }

    fun isValidFullName(name: String): Boolean = name.trim().length >= 3

    /** Peruvian mobile number: 9 digits starting with 9 (spaces / +51 prefix are ignored). */
    fun isValidPeruMobile(phone: String): Boolean = normalizePhone(phone).matches(Regex("^9\\d{8}$"))

    fun normalizePhone(phone: String): String =
        phone.filter { it.isDigit() }.removePrefix("51").let { if (it.length > 9) it.takeLast(9) else it }
}
