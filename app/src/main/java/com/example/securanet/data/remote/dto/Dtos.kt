package com.example.securanet.data.remote.dto

import com.example.securanet.domain.model.AccessLevel
import com.example.securanet.domain.model.Alert
import com.example.securanet.domain.model.AlertStatus
import com.example.securanet.domain.model.Contact
import com.example.securanet.domain.model.Device
import com.example.securanet.domain.model.DeviceType
import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset

// ── Contacts ────────────────────────────────────────────────────────────────

@Serializable
data class ContactDto(
    val id: String,
    val userId: String? = null,
    val fullName: String? = null,
    val relationship: String? = null,
    val phoneNumber: String? = null,
    val email: String? = null,
    val accessLevel: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
)

/** Body for POST /contacts and PUT /contacts/{id} (same schema). */
@Serializable
data class ContactRequestDto(
    val fullName: String,
    val relationship: String,
    val phoneNumber: String,
    val email: String? = null,
    val accessLevel: String
)

@Serializable
data class AccessLevelRequestDto(val accessLevel: String)

fun ContactDto.toDomain() = Contact(
    id = id,
    name = fullName.orEmpty(),
    relationship = relationship.orEmpty(),
    phone = phoneNumber.orEmpty(),
    email = email.orEmpty(),
    accessLevel = AccessLevel.fromApi(accessLevel)
)

// ── Devices ─────────────────────────────────────────────────────────────────

@Serializable
data class DeviceDto(
    val id: String,
    val userId: String? = null,
    val name: String? = null,
    val deviceCode: String? = null,
    val deviceType: String? = null,
    val macAddress: String? = null,
    val batteryLevel: Int = 100,
    val isConnected: Boolean = false,
    val linkedAt: String? = null,
    val lastSeenAt: String? = null
)

@Serializable
data class RegisterDeviceRequestDto(
    val name: String,
    val deviceCode: String,
    val deviceType: String,
    val macAddress: String
)

@Serializable
data class DeviceStatusRequestDto(
    val batteryLevel: Int,
    val isConnected: Boolean
)

fun DeviceDto.toDomain(): Device = Device(
    id = id,
    type = DeviceType.fromApi(deviceType),
    name = name.orEmpty(),
    isLinked = true,
    isConnected = isConnected,
    batteryPercent = batteryLevel.coerceIn(0, 100),
    lastSeenMinutes = minutesSince(lastSeenAt ?: linkedAt),
    deviceCode = deviceCode.orEmpty()
)

// ── Alerts ──────────────────────────────────────────────────────────────────

@Serializable
data class CreateAlertRequestDto(
    val latitude: Double,
    val longitude: Double,
    val locationAddress: String? = null,
    /** PanicButton | SilentAlert | MedicalEmergency | Harassment | RouteDeviation */
    val type: String,
    /** Low | Medium | High | Critical */
    val severity: String,
    val deviceId: String? = null,
    val deviceName: String? = null,
    val batteryLevel: Int = 0,
    val notes: String? = null
)

@Serializable
data class CancelAlertRequestDto(val reason: String)

@Serializable
data class AlertDto(
    val id: String,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationAddress: String? = null,
    val type: String? = null,
    val status: String? = null,
    val severity: String? = null,
    val contactsNotifiedCount: Int = 0,
    val policeNotified: Boolean = false,
    val createdAt: String? = null,
    val deviceName: String? = null,
    val notes: String? = null,
    val resolutionNotes: String? = null,
    val cancellationReason: String? = null,
    val resolvedAt: String? = null,
    val cancelledAt: String? = null
)

fun AlertDto.toDomain() = Alert(
    id = id,
    status = AlertStatus.fromApi(status),
    type = type.orEmpty(),
    latitude = latitude,
    longitude = longitude,
    locationAddress = locationAddress.orEmpty(),
    contactsNotifiedCount = contactsNotifiedCount,
    policeNotified = policeNotified,
    createdAt = createdAt.orEmpty(),
    severity = severity.orEmpty(),
    deviceName = deviceName.orEmpty(),
    notes = notes.orEmpty(),
    closingNote = (resolutionNotes ?: cancellationReason).orEmpty(),
    closedAt = (resolvedAt ?: cancelledAt).orEmpty()
)

@Serializable
data class ResolveAlertRequestDto(val resolutionNotes: String)

// ── Notifications ───────────────────────────────────────────────────────────

@Serializable
data class NotificationDto(
    val id: String,
    val title: String? = null,
    val message: String? = null,
    val type: String? = null,
    val isRead: Boolean = false,
    val createdAt: String? = null,
    val actionUrl: String? = null
)

// ── Users ───────────────────────────────────────────────────────────────────

@Serializable
data class UpdateUserRequestDto(
    val fullName: String,
    val phoneNumber: String,
    val profileType: String
)

@Serializable
data class ChangePasswordRequestDto(
    val currentPassword: String,
    val newPassword: String
)

@Serializable
data class UpdateSubscriptionRequestDto(val plan: String)

// ── Helpers ─────────────────────────────────────────────────────────────────

/** Parses ISO-8601 with or without offset (ASP.NET may omit it → UTC). */
fun parseApiInstant(raw: String?): Instant? {
    if (raw.isNullOrBlank()) return null
    return runCatching { OffsetDateTime.parse(raw).toInstant() }.getOrNull()
        ?: runCatching { LocalDateTime.parse(raw).toInstant(ZoneOffset.UTC) }.getOrNull()
}

private fun minutesSince(raw: String?): Int {
    val instant = parseApiInstant(raw) ?: return 0
    return Duration.between(instant, Instant.now()).toMinutes().coerceAtLeast(0).toInt()
}

// ── Experiments (TS01 / TS02 / US17 / US26) ─────────────────────────────────

@Serializable
data class TrackExperimentEventDto(
    /** snake_case, past tense (e.g. countdown_cancelled) — validated by the API. */
    val name: String,
    val experimentId: String? = null,
    /** "A" | "B" */
    val variant: String? = null,
    val platform: String = "android",
    val appVersion: String? = null,
    val clientId: String? = null,
    /** Never personal data: no names, phones, emails or exact coordinates. */
    val params: kotlinx.serialization.json.JsonObject? = null
)

@Serializable
data class UpdatePreferencesRequestDto(
    val analyticsConsentGranted: Boolean? = null,
    /** 5–10 seconds; out of range → 400 Bad Request. */
    val autoAlertCountdownSeconds: Int? = null
)

// ── Safe routes / reports (EXP-02) ──────────────────────────────────────────

@Serializable
data class StartTrackingRequestDto(
    val originAddress: String,
    val destinationAddress: String,
    val estimatedDurationMinutes: Int,
    val shareWithContacts: Boolean
)

@Serializable
data class TrackingPointRequestDto(
    val routeId: String,
    val latitude: Double,
    val longitude: Double,
    val speed: Double,
    val heading: Double
)

@Serializable
data class TrackingRouteDto(
    val id: String,
    val originAddress: String? = null,
    val destinationAddress: String? = null,
    val status: String? = null,
    val estimatedDurationMinutes: Int = 0,
    val shareWithContacts: Boolean = false,
    val startedAt: String? = null,
    val completedAt: String? = null
)

@Serializable
data class ReportDto(
    val id: String,
    val userId: String? = null,
    val userName: String? = null,
    val category: String? = null,
    val secondaryCategory: String? = null,
    val address: String? = null,
    val description: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val confirmedCount: Int = 0,
    val refutedCount: Int = 0,
    val createdAt: String? = null,
    val validatedByMe: Boolean = false
)

@Serializable
data class CreateReportRequestDto(
    val category: String,
    val secondaryCategory: String? = null,
    val address: String,
    val description: String,
    val latitude: Double? = null,
    val longitude: Double? = null
)
