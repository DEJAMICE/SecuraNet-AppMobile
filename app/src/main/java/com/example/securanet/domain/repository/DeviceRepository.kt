package com.example.securanet.domain.repository

import com.example.securanet.domain.model.Device
import com.example.securanet.domain.model.DiscoveredDevice
import kotlinx.coroutines.flow.Flow

interface DeviceRepository {
    /** One entry per [com.example.securanet.domain.model.DeviceType]; unlinked types are placeholders. */
    fun getDevices(): Flow<List<Device>>
    suspend fun refresh(): Result<Unit>
    suspend fun linkDevice(discovered: DiscoveredDevice): Result<Device>
    suspend fun unlinkDevice(id: String): Result<Unit>
    suspend fun reconnectDevice(id: String): Result<Unit>
    /** Test signal — Bluetooth is still simulated, so nothing is sent to the API. */
    suspend fun testDevice(id: String): Result<Unit>
    fun clear()
}
