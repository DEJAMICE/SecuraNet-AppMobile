package com.example.securanet.domain.model

data class Contact(
    val id: String,
    val name: String,
    val relationship: String,
    val phone: String = "",
    val email: String = "",
    val accessLevel: AccessLevel = AccessLevel.SECONDARY
) {
    /** Priority contacts (accessLevel = Primary) receive SOS alerts first. */
    val isPriority: Boolean get() = accessLevel == AccessLevel.PRIMARY

    val initials: String
        get() = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            .take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
}

/** API enum `AccessLevel`. */
enum class AccessLevel(val apiValue: String) {
    PRIMARY("Primary"),
    SECONDARY("Secondary"),
    EMERGENCY_ONLY("EmergencyOnly");

    companion object {
        fun fromApi(value: String?): AccessLevel =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: SECONDARY
    }
}

/** Data captured by the add / edit contact form. */
data class ContactInput(
    val name: String,
    val relationship: String,
    val phone: String,
    val email: String = "",
    val isPriority: Boolean = false
)
