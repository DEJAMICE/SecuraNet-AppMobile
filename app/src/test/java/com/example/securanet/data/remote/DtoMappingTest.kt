package com.example.securanet.data.remote

import com.example.securanet.data.remote.dto.ContactDto
import com.example.securanet.data.remote.dto.DeviceDto
import com.example.securanet.data.remote.dto.parseApiInstant
import com.example.securanet.data.remote.dto.toDomain
import com.example.securanet.domain.model.AccessLevel
import com.example.securanet.domain.model.AlertStatus
import com.example.securanet.domain.model.DeviceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DtoMappingTest {

    @Test
    fun `primary access level means priority contact`() {
        val dto = ContactDto(id = "1", fullName = "María Fernández", phoneNumber = "987654321", accessLevel = "Primary")
        val contact = dto.toDomain()
        assertTrue(contact.isPriority)
        assertEquals("MF", contact.initials)
        assertFalse(ContactDto(id = "2", accessLevel = "EmergencyOnly").toDomain().isPriority)
        assertEquals(AccessLevel.SECONDARY, AccessLevel.fromApi(null))
    }

    @Test
    fun `device types map to app families`() {
        assertEquals(DeviceType.PANIC_BUTTON, DeviceType.fromApi("PanicButton"))
        assertEquals(DeviceType.SMART_SENSOR, DeviceType.fromApi("TrackerTag"))
        assertEquals(DeviceType.SMART_SENSOR, DeviceType.fromApi("SmartWatch"))
        val device = DeviceDto(id = "d1", deviceType = "PanicButton", batteryLevel = 140, isConnected = true, deviceCode = "SN-001").toDomain()
        assertTrue(device.isLinked)
        assertEquals(100, device.batteryPercent)
        assertEquals("SN-001", device.deviceCode)
    }

    @Test
    fun `api dates parse with and without offset`() {
        assertNotNull(parseApiInstant("2026-11-27T10:15:30Z"))
        assertNotNull(parseApiInstant("2026-11-27T10:15:30.1234567"))
        assertNull(parseApiInstant("not a date"))
        assertNull(parseApiInstant(null))
    }

    @Test
    fun `alert status parsing is tolerant`() {
        assertEquals(AlertStatus.ACTIVE, AlertStatus.fromApi("Active"))
        assertEquals(AlertStatus.CANCELLED, AlertStatus.fromApi("CANCELLED"))
        assertEquals(AlertStatus.UNKNOWN, AlertStatus.fromApi("whatever"))
    }
}
