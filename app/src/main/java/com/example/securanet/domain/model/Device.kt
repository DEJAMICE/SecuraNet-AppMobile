package com.example.securanet.domain.model

/**
 * IoT device shown in the Devices tab. Types the user has not linked yet are
 * represented by a placeholder with [isLinked] = false so the UI can offer
 * "Vincular".
 */
data class Device(
    val id: String,
    val type: DeviceType,
    val name: String,
    val isLinked: Boolean,
    val isConnected: Boolean,
    val batteryPercent: Int,
    val lastSeenMinutes: Int = 0,
    val deviceCode: String = ""
)
