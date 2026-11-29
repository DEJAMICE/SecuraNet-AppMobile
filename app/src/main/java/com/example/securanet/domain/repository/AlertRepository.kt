package com.example.securanet.domain.repository

import com.example.securanet.domain.model.Alert
import com.example.securanet.domain.model.AlertLocation
import com.example.securanet.domain.model.AlertSource
import com.example.securanet.domain.model.Device

interface AlertRepository {
    /** POST /Alerts — dispatches the SOS to the trusted network. */
    suspend fun sendSos(source: AlertSource, location: AlertLocation, device: Device? = null): Result<Alert>
    /** PUT /Alerts/{id}/cancel — "Estoy a salvo". */
    suspend fun cancel(alertId: String, reason: String): Result<Alert>
    suspend fun history(): Result<List<Alert>>
    /** PUT /Alerts/{id}/resolve — closes an active alert (real emergency or false alarm). */
    suspend fun resolve(alertId: String, notes: String): Result<Alert>
}
