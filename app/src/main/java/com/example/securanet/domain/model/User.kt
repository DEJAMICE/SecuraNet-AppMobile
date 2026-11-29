package com.example.securanet.domain.model

data class User(
    val id: String,
    val fullName: String,
    val email: String,
    val phoneNumber: String = "",
    val profileType: ProfileType = ProfileType.STANDARD,
    val subscriptionPlan: SubscriptionPlan = SubscriptionPlan.FREE,
    val analyticsConsentGranted: Boolean = false,
    /** null → the user has never answered the privacy notice (US26). */
    val analyticsConsentUpdatedAt: String? = null,
    val autoAlertCountdownSeconds: Int = 5
) {
    /** "Lorena Díaz" → "LD"; used for avatars. */
    val initials: String
        get() = fullName.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifEmpty { email.take(1).uppercase() }
}

/** Usage profile declared at sign-up (API enum `UserProfile`). */
enum class ProfileType(val apiValue: String) {
    STANDARD("Standard"),
    STUDENT("Student"),
    NIGHT_WORKER("NightWorker");

    companion object {
        fun fromApi(value: String?): ProfileType =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: STANDARD
    }
}

/** Subscription plan (API enum `SubscriptionPlan`). */
enum class SubscriptionPlan(val apiValue: String) {
    FREE("Free"),
    PREMIUM("Premium");

    companion object {
        fun fromApi(value: String?): SubscriptionPlan =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: FREE
    }
}

/** Data captured by the sign-up form. */
data class RegistrationData(
    val fullName: String,
    val email: String,
    val phoneNumber: String,
    val password: String,
    val profileType: ProfileType
)
