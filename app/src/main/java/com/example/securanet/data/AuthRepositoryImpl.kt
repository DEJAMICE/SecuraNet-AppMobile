package com.example.securanet.data

import com.example.securanet.data.local.SessionStore
import com.example.securanet.data.remote.api.AuthApi
import com.example.securanet.data.remote.apiCall
import com.example.securanet.data.remote.dto.AuthResponseDto
import com.example.securanet.data.remote.dto.LoginRequestDto
import com.example.securanet.data.remote.dto.RegisterRequestDto
import com.example.securanet.data.remote.dto.toDomain
import com.example.securanet.domain.model.AppError
import com.example.securanet.domain.model.AppException
import com.example.securanet.domain.model.RegistrationData
import com.example.securanet.domain.model.User
import com.example.securanet.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException

class AuthRepositoryImpl(
    private val api: AuthApi,
    private val sessionStore: SessionStore
) : AuthRepository {

    override val currentUser: Flow<User?> = sessionStore.session.map { session ->
        session?.takeUnless { it.isExpired() }?.user
    }

    override suspend fun login(email: String, password: String): Result<User> =
        apiCall { api.login(LoginRequestDto(email = email.trim(), password = password)) }
            .mapCatching { persist(it) }

    override suspend fun register(data: RegistrationData): Result<User> =
        apiCall {
            api.register(
                RegisterRequestDto(
                    fullName = data.fullName.trim(),
                    email = data.email.trim(),
                    phoneNumber = data.phoneNumber,
                    password = data.password,
                    profileType = data.profileType.apiValue
                )
            )
        }.mapCatching { persist(it) }
            // EXP-03: the trust-network onboarding is offered right after sign-up
            .onSuccess { sessionStore.setTrustOnboardingPending(it.id) }

    override suspend fun refreshProfile(): Result<User> =
        apiCall { api.me() }
            .map { it.toDomain() }
            .onSuccess { sessionStore.updateUser(it) }

    override suspend fun logout() {
        sessionStore.clearSession()
    }

    private suspend fun persist(response: AuthResponseDto): User {
        val token = response.accessToken?.takeIf { it.isNotBlank() }
            ?: throw AppException(AppError.Unknown("Respuesta sin token"))
        val user = response.user?.toDomain()
            ?: throw AppException(AppError.Unknown("Respuesta sin usuario"))
        sessionStore.saveSession(token, parseExpiry(response.expiresAt), user)
        return user
    }

    private fun parseExpiry(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        return try {
            OffsetDateTime.parse(raw).toInstant().toEpochMilli()
        } catch (_: DateTimeParseException) {
            // ASP.NET may omit the offset ("2026-11-28T10:00:00") → treat as UTC
            runCatching { java.time.LocalDateTime.parse(raw).toInstant(java.time.ZoneOffset.UTC).toEpochMilli() }
                .getOrDefault(0L)
        }
    }
}
