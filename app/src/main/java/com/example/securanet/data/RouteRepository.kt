package com.example.securanet.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.securanet.data.remote.api.RoutesApi
import com.example.securanet.data.remote.apiCall
import com.example.securanet.data.remote.dto.StartTrackingRequestDto

/** Active safe-route session started with POST /Tracking/start. */
data class ActiveRoute(
    val id: String,
    val origin: String,
    val destination: String,
    val estimatedMinutes: Int,
    val sharedWithContacts: Boolean
)

/** Community report as shown on the map layer (EXP-02). */
data class CommunityReport(
    val id: String,
    val category: String,
    val address: String,
    val confirmations: Int,
    val location: com.example.securanet.domain.model.LatLng? = null
)

class RouteRepository(private val api: RoutesApi) {

    suspend fun startRoute(origin: String, destination: String, minutes: Int, share: Boolean): Result<ActiveRoute> =
        apiCall {
            api.startTracking(StartTrackingRequestDto(origin, destination, minutes.coerceIn(1, 600), share))
        }.map { ActiveRoute(it.id, origin, destination, minutes, share) }

    /** POST /Tracking/points — live position while the trip is shared (M06). */
    suspend fun sendPoint(routeId: String, point: com.example.securanet.domain.model.LatLng, speed: Double, heading: Double): Result<Unit> =
        apiCall {
            api.addPoint(
                com.example.securanet.data.remote.dto.TrackingPointRequestDto(routeId, point.lat, point.lng, speed, heading)
            ).let { if (!it.isSuccessful) throw retrofit2.HttpException(it) }
        }

    suspend fun stopRoute(routeId: String): Result<Unit> =
        apiCall { api.stopTracking(routeId) }.map { }

    suspend fun reports(): Result<List<CommunityReport>> =
        apiCall { api.getReports() }.map { list ->
            list.map { dto ->
                CommunityReport(
                    id = dto.id,
                    category = dto.category.orEmpty(),
                    address = dto.address.orEmpty(),
                    confirmations = dto.confirmedCount,
                    location = if (dto.latitude != null && dto.longitude != null)
                        com.example.securanet.domain.model.LatLng(dto.latitude, dto.longitude) else null
                )
            }
        }
}

/** Simple online check used to show "Sin conexión" before calling the API (US20 – escenario 2). */
class NetworkMonitor(context: Context) {
    private val connectivity = context.applicationContext.getSystemService(ConnectivityManager::class.java)

    fun isOnline(): Boolean {
        val caps = connectivity?.getNetworkCapabilities(connectivity.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}
