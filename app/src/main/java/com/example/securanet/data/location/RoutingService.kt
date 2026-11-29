package com.example.securanet.data.location

import com.example.securanet.data.remote.AppJson
import com.example.securanet.domain.model.LatLng
import com.example.securanet.domain.model.Place
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

enum class TravelProfile(val osmdePath: String, val osrmProfile: String) {
    FOOT("routed-foot", "foot"), BIKE("routed-bike", "bike"), CAR("routed-car", "driving")
}

/** Street route returned by OSRM: polyline + distance (m) + duration (s). */
data class StreetRoute(val points: List<LatLng>, val distanceMeters: Double, val durationSeconds: Double)

/**
 * Street routing with OSRM (same public servers as the web app) and address
 * search with Nominatim, both on OpenStreetMap data. No API key required; the
 * public services ask for an identifying User-Agent and moderate usage.
 */
class RoutingService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(chain.request().newBuilder().header("User-Agent", USER_AGENT).build())
        }
        .build()

    /** Up to two alternatives (OSRM `alternatives=true`). Empty list when both servers fail. */
    suspend fun routes(origin: LatLng, destination: LatLng, profile: TravelProfile): List<StreetRoute> =
        route(listOf(origin, destination), profile, alternatives = true)

    /** Route forced through [via] (used to build detours around risk zones). */
    suspend fun routeVia(origin: LatLng, via: LatLng, destination: LatLng, profile: TravelProfile): StreetRoute? =
        route(listOf(origin, via, destination), profile, alternatives = false).firstOrNull()

    private suspend fun route(points: List<LatLng>, profile: TravelProfile, alternatives: Boolean): List<StreetRoute> =
        withContext(Dispatchers.IO) {
            val coords = points.joinToString(";") { "${it.lng},${it.lat}" }
            val query = "?overview=full&geometries=geojson&alternatives=$alternatives"
            val urls = listOf(
                "https://routing.openstreetmap.de/${profile.osmdePath}/route/v1/driving/$coords$query",
                "https://router.project-osrm.org/route/v1/${profile.osrmProfile}/$coords$query"
            )
            for (url in urls) {
                val parsed = runCatching { fetch(url)?.let(::parseRoutes) }.getOrNull()
                if (!parsed.isNullOrEmpty()) return@withContext parsed
            }
            emptyList()
        }

    /** Address search limited to Lima / Peru. */
    suspend fun search(query: String): List<Place> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val url = "https://nominatim.openstreetmap.org/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("format", "jsonv2")
            .addQueryParameter("countrycodes", "pe")
            .addQueryParameter("viewbox", "-77.20,-11.90,-76.80,-12.30")
            .addQueryParameter("bounded", "1")
            .addQueryParameter("limit", "5")
            .build().toString()
        val body = runCatching { fetch(url) }.getOrNull() ?: return@withContext emptyList()
        runCatching {
            AppJson.parseToJsonElement(body).jsonArray.mapNotNull { item ->
                val obj = item.jsonObject
                val lat = obj["lat"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: return@mapNotNull null
                val lon = obj["lon"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: return@mapNotNull null
                val name = obj["display_name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    .split(",").take(3).joinToString(",").trim()
                Place(name, LatLng(lat, lon))
            }
        }.getOrDefault(emptyList())
    }

    /** Street address for a point ("Av. Arequipa 2450, Lince"), or null. */
    suspend fun reverse(point: LatLng): String? = withContext(Dispatchers.IO) {
        val url = "https://nominatim.openstreetmap.org/reverse".toHttpUrl().newBuilder()
            .addQueryParameter("lat", point.lat.toString())
            .addQueryParameter("lon", point.lng.toString())
            .addQueryParameter("format", "jsonv2")
            .addQueryParameter("zoom", "18")
            .addQueryParameter("addressdetails", "1")
            .build().toString()
        val body = runCatching { fetch(url) }.getOrNull() ?: return@withContext null
        runCatching {
            val obj = AppJson.parseToJsonElement(body).jsonObject
            val address = obj["address"]?.jsonObject
            fun part(key: String) = address?.get(key)?.jsonPrimitive?.contentOrNull
            val street = listOfNotNull(part("road"), part("house_number")).joinToString(" ")
            val district = part("suburb") ?: part("city_district") ?: part("neighbourhood")
            listOf(street, district).filter { !it.isNullOrBlank() }.joinToString(", ").ifBlank {
                obj["display_name"]?.jsonPrimitive?.contentOrNull?.split(",")?.take(2)?.joinToString(",")
            }
        }.getOrNull()
    }

    private fun fetch(url: String): String? =
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (response.isSuccessful) response.body?.string() else null
        }

    private fun parseRoutes(body: String): List<StreetRoute> {
        val root = AppJson.parseToJsonElement(body).jsonObject
        val routes = root["routes"] as? JsonArray ?: return emptyList()
        return routes.mapNotNull { r ->
            val route = r as? JsonObject ?: return@mapNotNull null
            val coordinates = route["geometry"]?.jsonObject?.get("coordinates")?.jsonArray ?: return@mapNotNull null
            val points = coordinates.map { c ->
                val pair = c.jsonArray
                LatLng(lat = pair[1].jsonPrimitive.double, lng = pair[0].jsonPrimitive.double)
            }
            StreetRoute(
                points = points,
                distanceMeters = route["distance"]?.jsonPrimitive?.double ?: 0.0,
                durationSeconds = route["duration"]?.jsonPrimitive?.double ?: 0.0
            )
        }
    }

    private companion object {
        const val USER_AGENT = "SecuraNet-Android/1.0 (UPC student project)"
    }
}
