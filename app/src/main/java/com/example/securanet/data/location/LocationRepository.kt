package com.example.securanet.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.securanet.domain.model.LatLng
import com.example.securanet.domain.model.LimaDemoData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** Location used by the app. [isSimulated] = permission denied, no fix, or outside the Lima demo area. */
data class UserLocation(val point: LatLng, val isSimulated: Boolean, val label: String)

/**
 * Device location through the platform LocationManager (no Google Play Services
 * needed). Outside Lima — e.g. the emulator's default position — the app falls
 * back to UPC San Isidro so demos and experiments stay inside the covered area.
 */
class LocationRepository(context: Context) {

    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(LocationManager::class.java)

    private val fallback = UserLocation(LimaDemoData.UPC_SAN_ISIDRO.location, true, LimaDemoData.UPC_SAN_ISIDRO.name)

    private val _location = MutableStateFlow(fallback)
    val location: StateFlow<UserLocation> = _location.asStateFlow()

    private var listener: LocationListener? = null

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** One-shot fix (≤ 5 s), updating [location]. */
    @SuppressLint("MissingPermission")
    suspend fun refresh(): UserLocation {
        if (!hasPermission() || manager == null) return fallback.also { _location.value = it }
        val last = providers().mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        val fresh = withTimeoutOrNull(5_000) { currentLocation() }
        return accept(fresh ?: last)
    }

    /** Continuous updates while a screen (map / active route) needs them. */
    @SuppressLint("MissingPermission")
    fun startUpdates() {
        if (!hasPermission() || manager == null || listener != null) return
        val l = LocationListener { accept(it) }
        listener = l
        providers().forEach { provider ->
            runCatching { manager.requestLocationUpdates(provider, 5_000L, 10f, l, Looper.getMainLooper()) }
        }
    }

    fun stopUpdates() {
        listener?.let { manager?.removeUpdates(it) }
        listener = null
    }

    private fun accept(location: Location?): UserLocation {
        val result = location?.let { LatLng(it.latitude, it.longitude) }
            ?.takeIf { it.distanceTo(LimaDemoData.LIMA_CENTER) <= LimaDemoData.COVERAGE_RADIUS_METERS }
            ?.let { UserLocation(it, isSimulated = false, label = "Tu ubicación") }
            ?: fallback
        _location.value = result
        return result
    }

    private fun providers(): List<String> =
        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { runCatching { manager?.isProviderEnabled(it) == true }.getOrDefault(false) }

    @SuppressLint("MissingPermission")
    private suspend fun currentLocation(): Location? {
        val provider = providers().firstOrNull() ?: return null
        val lm = manager ?: return null
        return suspendCancellableCoroutine { cont ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                lm.getCurrentLocation(provider, null, appContext.mainExecutor) { cont.resume(it) }
            } else {
                @Suppress("DEPRECATION")
                lm.requestSingleUpdate(provider, { cont.resume(it) }, Looper.getMainLooper())
            }
        }
    }
}
