package com.example.securanet.data

import com.example.securanet.domain.model.Experiment
import com.example.securanet.domain.model.FeatureFlags
import com.example.securanet.domain.model.Variant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ExperimentsTest {

    @Test
    fun `flag true means variant B, missing or false means control A`() {
        val flags = FeatureFlags(mapOf("exp01_configurable_countdown" to true, "exp02_safe_route_nav" to false))
        assertEquals(Variant.B, flags.variant(Experiment.EXP01_COUNTDOWN))
        assertEquals(Variant.A, flags.variant(Experiment.EXP02_SAFE_ROUTE_NAV))
        assertEquals(Variant.A, flags.variant(Experiment.EXP04_RISK_ZONE_NUDGE))
        assertTrue(flags.configurableCountdown)
        assertFalse(flags.safeRouteNav)
        // Network failure → empty flags → everyone stays in control
        assertEquals(Variant.A, FeatureFlags().variant(Experiment.EXP01_COUNTDOWN))
    }

    @Test
    fun `experiment ids and flag keys match the backend`() {
        assertEquals(
            listOf("exp01_configurable_countdown", "exp02_safe_route_nav", "exp03_trust_onboarding", "exp04_risk_zone_nudge", "exp05_staged_signup"),
            Experiment.entries.map { it.flagKey }
        )
        assertEquals(listOf("EXP-01", "EXP-02", "EXP-03", "EXP-04", "EXP-05"), Experiment.entries.map { it.id })
    }

    /**
     * Tracking plan 8.2.8 f): every event name must be snake_case (the API also
     * validates ^[a-z][a-z0-9_]*$) so the same metric is computed on every platform.
     */
    @Test
    fun `all tracked event names follow the naming convention`() {
        val sourceRoot = File("src/main/java")
        val callPattern = Regex("""track\(\s*"([^"]+)"""")
        val names = sourceRoot.walkTopDown()
            .filter { it.extension == "kt" }
            .flatMap { file -> callPattern.findAll(file.readText()).map { it.groupValues[1] } }
            .toSet()
        assertTrue("No events found — test is not scanning sources", names.size >= 8)
        val invalid = names.filterNot { it.matches(Regex("^[a-z][a-z0-9_]*$")) }
        assertTrue("Invalid event names: $invalid", invalid.isEmpty())
    }
}
