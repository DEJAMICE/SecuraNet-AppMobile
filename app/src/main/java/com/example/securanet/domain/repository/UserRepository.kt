package com.example.securanet.domain.repository

import com.example.securanet.domain.model.ProfileType
import com.example.securanet.domain.model.SubscriptionPlan
import com.example.securanet.domain.model.User

/** Profile editing (`/api/v1/users/me`). The session cache is updated on success. */
interface UserRepository {
    suspend fun updateProfile(fullName: String, phone: String, profileType: ProfileType): Result<User>
    suspend fun changePassword(current: String, new: String): Result<Unit>
    suspend fun updatePlan(plan: SubscriptionPlan): Result<User>
}
