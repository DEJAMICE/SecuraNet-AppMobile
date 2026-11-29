package com.example.securanet.data.remote

import com.example.securanet.common.Validators
import com.example.securanet.domain.model.ProfileType
import com.example.securanet.domain.model.SubscriptionPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiErrorParsingTest {

    @Test
    fun `problem details detail wins`() {
        val body = """{"type":"x","title":"Unauthorized","status":401,"detail":"Credenciales inválidas"}"""
        assertEquals("Credenciales inválidas", extractServerMessage(body))
    }

    @Test
    fun `validation problem details returns first field error`() {
        val body = """{"title":"One or more validation errors occurred.","status":400,
            "errors":{"AutoAlertCountdownSeconds":["Debe estar entre 5 y 10."]}}"""
        assertEquals("Debe estar entre 5 y 10.", extractServerMessage(body))
    }

    @Test
    fun `plain message body is supported`() {
        assertEquals("El correo ya existe", extractServerMessage("""{"message":"El correo ya existe"}"""))
    }

    @Test
    fun `empty body gives null`() {
        assertNull(extractServerMessage(""))
    }

    @Test
    fun `enums parse api values tolerantly`() {
        assertEquals(ProfileType.NIGHT_WORKER, ProfileType.fromApi("NightWorker"))
        assertEquals(ProfileType.STUDENT, ProfileType.fromApi("student"))
        assertEquals(ProfileType.STANDARD, ProfileType.fromApi(null))
        assertEquals(SubscriptionPlan.PREMIUM, SubscriptionPlan.fromApi("Premium"))
        assertEquals(SubscriptionPlan.FREE, SubscriptionPlan.fromApi("unknown"))
    }

    @Test
    fun `peru mobile numbers are normalised and validated`() {
        assertEquals("987654321", Validators.normalizePhone("+51 987 654 321"))
        assertTrue(Validators.isValidPeruMobile("987654321"))
        assertFalse(Validators.isValidPeruMobile("187654321"))
        assertFalse(Validators.isValidPeruMobile("98765"))
    }

    @Test
    fun `strong password rule`() {
        assertTrue(Validators.isStrongPassword("Segura2026"))
        assertFalse(Validators.isStrongPassword("segura2026"))
        assertFalse(Validators.isStrongPassword("SeguraSegura"))
        assertFalse(Validators.isStrongPassword("Seg1"))
    }
}
