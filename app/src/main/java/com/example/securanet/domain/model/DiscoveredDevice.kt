package com.example.securanet.domain.model

/** Device found by the (simulated) Bluetooth scan, ready to be registered in the API. */
data class DiscoveredDevice(
    val id: String,
    val name: String,
    val type: DeviceType,
    val deviceCode: String = "",
    val macAddress: String = ""
)
