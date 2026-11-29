package com.example.securanet.data

import android.util.Log
import com.example.securanet.BuildConfig
import com.example.securanet.data.local.SessionStore
import com.example.securanet.data.remote.api.ExperimentsApi
import com.example.securanet.data.remote.apiCall
import com.example.securanet.data.remote.dto.TrackExperimentEventDto
import com.example.securanet.data.remote.dto.UpdatePreferencesRequestDto
import com.example.securanet.data.remote.dto.toDomain
import com.example.securanet.domain.model.Experiment
import com.example.securanet.domain.model.FeatureFlags
import com.example.securanet.domain.model.User
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonObject
import java.util.Collections

// ─────────────────────────────────────────────────────────────────────────────
// TS01 — Feature flags
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Holds the flags returned by GET /api/v1/features (in memory). Refreshed at
 * app start and whenever the session changes. If the request fails every flag
 * is treated as false, so the user stays in the control variant (A).
 */
class FeatureFlagsRepository(private val api: ExperimentsApi) {

    private val _flags = MutableStateFlow(FeatureFlags())
    val flags: StateFlow<FeatureFlags> = _flags.asStateFlow()

    /** True once at least one GET /features finished (successfully or not). */
    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    /** Server flags as received (the QA override never touches them). */
    private var serverFlags = FeatureFlags()

    /**
     * Debug builds only: forces every experiment to variant B for local QA.
     * While it is on, AnalyticsTracker sends nothing so experiment data stays clean.
     */
    private val _qaForceVariantB = MutableStateFlow(false)
    val qaForceVariantB: StateFlow<Boolean> = _qaForceVariantB.asStateFlow()

    fun setQaForceVariantB(enabled: Boolean) {
        if (!BuildConfig.DEBUG) return
        _qaForceVariantB.value = enabled
        _flags.value = effective()
    }

    private fun effective(): FeatureFlags =
        if (_qaForceVariantB.value) FeatureFlags(Experiment.entries.associate { it.flagKey to true }) else serverFlags

    suspend fun refresh(): Result<FeatureFlags> =
        apiCall { api.getFeatures() }
            .map { FeatureFlags(it) }
            .onSuccess { serverFlags = it; _flags.value = effective(); Log.d(TAG, "flags = ${it.values}") }
            .onFailure { e -> serverFlags = FeatureFlags(); _flags.value = effective(); Log.w(TAG, "flags unavailable → control (A)", e) }
            .also { _loaded.value = true }

    fun clear() {
        serverFlags = FeatureFlags()
        _flags.value = effective()
    }

    private companion object { const val TAG = "SecuraNetFlags" }
}

// ─────────────────────────────────────────────────────────────────────────────
// US17 / US26 — Experiment preferences
// ─────────────────────────────────────────────────────────────────────────────

class PreferencesRepository(
    private val api: ExperimentsApi,
    private val sessionStore: SessionStore
) {
    /** PATCH /users/me/preferences — only the non-null fields are changed. */
    suspend fun update(analyticsConsent: Boolean? = null, countdownSeconds: Int? = null): Result<User> =
        apiCall {
            api.updatePreferences(
                UpdatePreferencesRequestDto(
                    analyticsConsentGranted = analyticsConsent,
                    autoAlertCountdownSeconds = countdownSeconds
                )
            )
        }.map { it.toDomain() }.onSuccess { sessionStore.updateUser(it) }
}

// ─────────────────────────────────────────────────────────────────────────────
// TS04 — AnalyticsTracker (Android)
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Records tracking-plan events. Privacy rule (Ley N.° 29733 / US26): nothing is
 * sent unless the logged-in user granted "Participar en mejoras del producto".
 *
 * Every event goes to POST /api/v1/experiments/events with experimentId,
 * variant (B when the experiment's flag is on, A otherwise), platform=android
 * and appVersion. Params must never contain names, phones, emails or exact
 * coordinates. When Firebase Analytics is added (google-services.json), log the
 * same name/params in [sendToFirebase].
 */
class AnalyticsTracker(
    private val api: ExperimentsApi,
    private val flagsRepository: FeatureFlagsRepository,
    private val sessionStore: SessionStore,
    private val scope: CoroutineScope
) {
    /** exp_exposure is sent once per experiment per process (denominator / SRM). */
    private val exposed = Collections.synchronizedSet(mutableSetOf<String>())

    fun track(name: String, experiment: Experiment? = null, params: Map<String, Any?> = emptyMap()) {
        scope.launch {
            val user = sessionStore.session.first()?.user
            if (user == null || !user.analyticsConsentGranted) {
                Log.d(TAG, "skip '$name' (no analytics consent)")
                return@launch
            }
            if (flagsRepository.qaForceVariantB.value) {
                Log.d(TAG, "QA override on — not sent: $name ${experiment?.id ?: ""} $params")
                return@launch
            }
            val variant = experiment?.let { flagsRepository.flags.value.variant(it).name }
            val body = TrackExperimentEventDto(
                name = name,
                experimentId = experiment?.id,
                variant = variant,
                platform = "android",
                appVersion = BuildConfig.VERSION_NAME,
                clientId = sessionStore.clientId(),
                params = params.toJson()
            )
            sendToFirebase(body)
            apiCall { api.trackEvent(body) }
                .onSuccess { Log.d(TAG, "sent $name ${experiment?.id ?: ""} $variant ${body.params}") }
                .onFailure { Log.w(TAG, "failed to send $name", it) }
        }
    }

    /** Counted only once consent exists, so the exposure is not "spent" while events are blocked. */
    fun exposure(experiment: Experiment) {
        scope.launch {
            val consent = sessionStore.session.first()?.user?.analyticsConsentGranted == true
            if (consent && exposed.add(experiment.id)) track("exp_exposure", experiment)
        }
    }

    fun resetExposures() = exposed.clear()

    @Suppress("UNUSED_PARAMETER")
    private fun sendToFirebase(event: TrackExperimentEventDto) {
        // Firebase Analytics is not linked yet (no google-services.json in the project).
        // Once added: Firebase.analytics.logEvent(event.name) { param("experiment_id", ...); ... }
    }

    private fun Map<String, Any?>.toJson(): JsonObject? {
        if (isEmpty()) return null
        return JsonObject(
            mapNotNull { (key, value) ->
                when (value) {
                    null -> null
                    is Number -> key to JsonPrimitive(value)
                    is Boolean -> key to JsonPrimitive(value)
                    else -> key to JsonPrimitive(value.toString())
                }
            }.toMap()
        )
    }

    private companion object { const val TAG = "SecuraNetAnalytics" }
}
