package com.example.securanet.domain.model

/**
 * TB2 experiments (report section 8.2 / guide for Android). Each one is gated by a
 * backend feature flag: flag = true → variant B (new behaviour), false → A (control).
 */
enum class Experiment(val id: String, val flagKey: String) {
    EXP01_COUNTDOWN("EXP-01", "exp01_configurable_countdown"),
    EXP02_SAFE_ROUTE_NAV("EXP-02", "exp02_safe_route_nav"),
    EXP03_TRUST_ONBOARDING("EXP-03", "exp03_trust_onboarding"),
    EXP04_RISK_ZONE_NUDGE("EXP-04", "exp04_risk_zone_nudge"),
    EXP05_STAGED_SIGNUP("EXP-05", "exp05_staged_signup")
}

enum class Variant { A, B }

/** Snapshot of GET /api/v1/features. Unknown or missing flags are treated as false (control). */
data class FeatureFlags(val values: Map<String, Boolean> = emptyMap()) {
    fun isEnabled(experiment: Experiment): Boolean = values[experiment.flagKey] == true
    fun variant(experiment: Experiment): Variant = if (isEnabled(experiment)) Variant.B else Variant.A

    val configurableCountdown: Boolean get() = isEnabled(Experiment.EXP01_COUNTDOWN)
    val safeRouteNav: Boolean get() = isEnabled(Experiment.EXP02_SAFE_ROUTE_NAV)
}

/** Allowed values for the auto-alert countdown (US17; the API validates 5–10). */
object CountdownOptions {
    val choices = listOf(5, 7, 10)
    const val CONTROL_SECONDS = 5
    const val DEFAULT_VARIANT_B_SECONDS = 7
}
