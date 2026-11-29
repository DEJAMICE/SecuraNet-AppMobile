package com.example.securanet.domain.repository

import com.example.securanet.domain.model.RegistrationData
import com.example.securanet.domain.model.User
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    /** Logged-in user (cached locally), or null when there is no valid session. */
    val currentUser: Flow<User?>

    suspend fun login(email: String, password: String): Result<User>
    suspend fun register(data: RegistrationData): Result<User>

    /** Re-reads GET /users/me and refreshes the cached profile. */
    suspend fun refreshProfile(): Result<User>

    suspend fun logout()
}
