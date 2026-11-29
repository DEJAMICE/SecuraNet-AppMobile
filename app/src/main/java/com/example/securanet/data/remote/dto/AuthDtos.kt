package com.example.securanet.data.remote.dto

import com.example.securanet.domain.model.ProfileType
import com.example.securanet.domain.model.SubscriptionPlan
import com.example.securanet.domain.model.User
import kotlinx.serialization.Serializable

// Mirrors the schemas published in the backend Swagger (/swagger/v1/swagger.json).

@Serializable
data class LoginRequestDto(
    val email: String,
    val password: String
)

@Serializable
data class RegisterRequestDto(
    val fullName: String,
    val email: String,
    val phoneNumber: String,
    val password: String,
    /** "Standard" | "Student" | "NightWorker" */
    val profileType: String
)

@Serializable
data class AuthResponseDto(
    val accessToken: String? = null,
    val tokenType: String? = null,
    val expiresAt: String? = null,
    val user: UserDto? = null
)

@Serializable
data class UserDto(
    val id: String,
    val fullName: String? = null,
    val email: String? = null,
    val phoneNumber: String? = null,
    val profileType: String? = null,
    val subscriptionPlan: String? = null,
    val analyticsConsentGranted: Boolean = false,
    val analyticsConsentUpdatedAt: String? = null,
    val autoAlertCountdownSeconds: Int = 5,
    val createdAt: String? = null,
    val updatedAt: String? = null
)

fun UserDto.toDomain(): User = User(
    id = id,
    fullName = fullName.orEmpty(),
    email = email.orEmpty(),
    phoneNumber = phoneNumber.orEmpty(),
    profileType = ProfileType.fromApi(profileType),
    subscriptionPlan = SubscriptionPlan.fromApi(subscriptionPlan),
    analyticsConsentGranted = analyticsConsentGranted,
    analyticsConsentUpdatedAt = analyticsConsentUpdatedAt,
    autoAlertCountdownSeconds = autoAlertCountdownSeconds
)

fun User.toDto(): UserDto = UserDto(
    id = id,
    fullName = fullName,
    email = email,
    phoneNumber = phoneNumber,
    profileType = profileType.apiValue,
    subscriptionPlan = subscriptionPlan.apiValue,
    analyticsConsentGranted = analyticsConsentGranted,
    analyticsConsentUpdatedAt = analyticsConsentUpdatedAt,
    autoAlertCountdownSeconds = autoAlertCountdownSeconds
)
