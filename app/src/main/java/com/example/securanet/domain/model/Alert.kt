package com.example.securanet.domain.model

/** Emergency alert registered in the backend (`/api/v1/Alerts`). */
data class Alert(
    val id: String,
    val status: AlertStatus,
    val type: String,
    val latitude: Double,
    val longitude: Double,
    val locationAddress: String,
    val contactsNotifiedCount: Int,
    val policeNotified: Boolean,
    val createdAt: String,
    val severity: String = "",
    val deviceName: String = "",
    val notes: String = "",
    /** resolutionNotes or cancellationReason. */
    val closingNote: String = "",
    /** resolvedAt or cancelledAt. */
    val closedAt: String = ""
)

/** In-app notification (`/api/v1/notifications`). */
data class AppNotification(
    val id: String,
    val title: String,
    val message: String,
    val type: String,
    val isRead: Boolean,
    val createdAt: String
)

enum class AlertStatus {
    ACTIVE, RESOLVED, CANCELLED, UNKNOWN;

    companion object {
        fun fromApi(value: String?): AlertStatus =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: UNKNOWN
    }
}

/** What triggered the SOS (API enum `AlertType` + device data). */
enum class AlertSource { APP_BUTTON, PANIC_BUTTON, SENSOR }

/**
 * Location attached to an alert. Until location permission arrives (Phase 3)
 * the app sends a fixed demo point: UPC campus San Isidro, Lima.
 */
data class AlertLocation(
    val latitude: Double,
    val longitude: Double,
    val address: String
) {
    companion object {
        val SIMULATED = AlertLocation(
            LimaDemoData.UPC_SAN_ISIDRO.location.lat,
            LimaDemoData.UPC_SAN_ISIDRO.location.lng,
            "UPC San Isidro, Lima (ubicación simulada)"
        )
    }
}
