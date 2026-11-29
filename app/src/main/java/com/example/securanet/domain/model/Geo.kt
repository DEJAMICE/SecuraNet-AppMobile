package com.example.securanet.domain.model

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class LatLng(val lat: Double, val lng: Double) {
    /** Great-circle distance in metres. */
    fun distanceTo(other: LatLng): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(other.lat - lat)
        val dLng = Math.toRadians(other.lng - lng)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat)) * cos(Math.toRadians(other.lat)) * sin(dLng / 2) * sin(dLng / 2)
        return r * 2 * atan2(sqrt(a), sqrt(1 - a))
    }
}

data class Place(val name: String, val location: LatLng)

enum class RiskLevel { HIGH, MEDIUM, LOW_LIGHT }

/** Area flagged as dangerous (shown as a low-opacity red polygon, style guide 4.1.3). */
data class RiskZone(
    val id: String,
    val name: String,
    val level: RiskLevel,
    val center: LatLng,
    val radiusMeters: Double,
    val description: String,
    val incidents: Int
) {
    fun contains(point: LatLng) = center.distanceTo(point) <= radiusMeters
}

/** Camera, Serenazgo module or recent incident shown on the map. */
data class MapPoint(val id: String, val title: String, val subtitle: String, val location: LatLng, val isSafe: Boolean)

/**
 * Demo geography for Lima, identical to the web app (SafeRouteMap.vue) so both
 * platforms show the same zones in the experiments (Wizard of Oz data).
 */
object LimaDemoData {
    val UPC_SAN_ISIDRO = Place("UPC Campus San Isidro", LatLng(-12.0864, -77.0321))
    val LIMA_CENTER = LatLng(-12.0464, -77.0428)

    /** Locations farther than this from Lima (e.g. the emulator's default in California) use the demo origin. */
    const val COVERAGE_RADIUS_METERS = 60_000.0

    val riskZones = listOf(
        RiskZone("zone_brasil", "Zona crítica: Av. Brasil / Jr. Bolognesi", RiskLevel.HIGH, LatLng(-12.0915, -77.0435), 280.0,
            "Punto crítico por arranches y arrebatos nocturnos.", 14),
        RiskZone("zone_jp_pershing", "Zona de alerta: Javier Prado / Pershing", RiskLevel.MEDIUM, LatLng(-12.0880, -77.0510), 250.0,
            "Congestión vehicular y escasa visibilidad nocturna.", 8),
        RiskZone("zone_puno", "Zona oscura: Jr. Puno / Magdalena", RiskLevel.LOW_LIGHT, LatLng(-12.0965, -77.0390), 220.0,
            "Falla recurrente en luminarias públicas.", 5)
    )

    val mapPoints = listOf(
        MapPoint("inc_1", "Arrebato de pertenencias", "Hace 15 min", LatLng(-12.0905, -77.0420), isSafe = false),
        MapPoint("cam_1", "Cámara de Serenazgo activa", "Vigilancia 24/7", LatLng(-12.0850, -77.0360), isSafe = true),
        MapPoint("mod_1", "Módulo de Seguridad Ciudadana", "Punto de auxilio rápido", LatLng(-12.0935, -77.0465), isSafe = true)
    )

    val quickDestinations = listOf(
        Place("Av. Salaverry cdra. 24", LatLng(-12.0945, -77.0480)),
        Place("Av. Javier Prado Este", LatLng(-12.0905, -77.0223)),
        Place("Larcomar, Miraflores", LatLng(-12.1325, -77.0305))
    )
}
