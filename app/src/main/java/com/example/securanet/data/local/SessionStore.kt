package com.example.securanet.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.securanet.data.remote.dto.UserDto
import com.example.securanet.data.remote.dto.toDomain
import com.example.securanet.data.remote.dto.toDto
import com.example.securanet.domain.model.ThemeMode
import com.example.securanet.domain.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.io.IOException
import java.util.UUID

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "securanet_session")

/** Authenticated session persisted on the device. */
data class StoredSession(
    val accessToken: String,
    /** Epoch millis; 0 when the server did not send an expiry. */
    val expiresAtMillis: Long,
    val user: User
) {
    fun isExpired(now: Long = System.currentTimeMillis()): Boolean =
        expiresAtMillis in 1..now
}

/**
 * Local persistence for the JWT, the cached profile, the anonymous install id
 * (sent as `X-Client-Id` before login) and UI preferences such as the theme.
 */
class SessionStore(
    private val context: Context,
    private val json: Json
) {
    private object Keys {
        val TOKEN = stringPreferencesKey("access_token")
        val EXPIRES_AT = longPreferencesKey("expires_at")
        val USER = stringPreferencesKey("user_json")
        val CLIENT_ID = stringPreferencesKey("client_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CONSENT_ANSWERED = stringSetPreferencesKey("consent_prompt_answered_users")
        val PERMISSIONS_ONBOARDING_DONE = booleanPreferencesKey("permissions_onboarding_done")
        val TRUST_ONBOARDING_PENDING = stringPreferencesKey("trust_onboarding_pending_user")
    }

    private val data: Flow<Preferences> = context.sessionDataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }

    val session: Flow<StoredSession?> = data.map { prefs ->
        val token = prefs[Keys.TOKEN] ?: return@map null
        val user = prefs[Keys.USER]?.let { raw ->
            runCatching { json.decodeFromString<UserDto>(raw).toDomain() }.getOrNull()
        } ?: return@map null
        StoredSession(token, prefs[Keys.EXPIRES_AT] ?: 0L, user)
    }.distinctUntilChanged()

    val themeMode: Flow<ThemeMode> = data.map { prefs ->
        prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.AUTO_NIGHT
    }.distinctUntilChanged()

    suspend fun currentToken(): String? = data.first()[Keys.TOKEN]

    suspend fun saveSession(token: String, expiresAtMillis: Long, user: User) {
        context.sessionDataStore.edit { prefs ->
            prefs[Keys.TOKEN] = token
            prefs[Keys.EXPIRES_AT] = expiresAtMillis
            prefs[Keys.USER] = json.encodeToString(UserDto.serializer(), user.toDto())
        }
    }

    suspend fun updateUser(user: User) {
        context.sessionDataStore.edit { prefs ->
            if (prefs[Keys.TOKEN] != null) {
                prefs[Keys.USER] = json.encodeToString(UserDto.serializer(), user.toDto())
            }
        }
    }

    suspend fun clearSession() {
        context.sessionDataStore.edit { prefs ->
            prefs.remove(Keys.TOKEN)
            prefs.remove(Keys.EXPIRES_AT)
            prefs.remove(Keys.USER)
        }
    }

    /** Stable pseudo-anonymous id for this installation (generated once). */
    suspend fun clientId(): String {
        data.first()[Keys.CLIENT_ID]?.let { return it }
        val generated = UUID.randomUUID().toString()
        context.sessionDataStore.edit { prefs ->
            if (prefs[Keys.CLIENT_ID] == null) prefs[Keys.CLIENT_ID] = generated
        }
        return data.first()[Keys.CLIENT_ID] ?: generated
    }

    /** Users (by id) that already answered the privacy notice on this device. */
    val consentAnsweredUsers: Flow<Set<String>> = data.map { it[Keys.CONSENT_ANSWERED].orEmpty() }.distinctUntilChanged()

    suspend fun markConsentAnswered(userId: String) {
        context.sessionDataStore.edit { it[Keys.CONSENT_ANSWERED] = it[Keys.CONSENT_ANSWERED].orEmpty() + userId }
    }

    /** M03 — the permissions explanation screen was completed or skipped on this device. */
    val permissionsOnboardingDone: Flow<Boolean> = data.map { it[Keys.PERMISSIONS_ONBOARDING_DONE] == true }.distinctUntilChanged()

    suspend fun setPermissionsOnboardingDone() {
        context.sessionDataStore.edit { it[Keys.PERMISSIONS_ONBOARDING_DONE] = true }
    }

    /** EXP-03: id of the user who just registered and has not seen the trust-network step yet. */
    val trustOnboardingPendingUser: Flow<String?> = data.map { it[Keys.TRUST_ONBOARDING_PENDING] }.distinctUntilChanged()

    suspend fun setTrustOnboardingPending(userId: String?) {
        context.sessionDataStore.edit { prefs ->
            if (userId == null) prefs.remove(Keys.TRUST_ONBOARDING_PENDING) else prefs[Keys.TRUST_ONBOARDING_PENDING] = userId
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.sessionDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }
}
