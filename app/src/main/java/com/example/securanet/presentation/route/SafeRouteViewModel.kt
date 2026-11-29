package com.example.securanet.presentation.route

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.securanet.R
import com.example.securanet.data.ActiveRoute
import com.example.securanet.data.AnalyticsTracker
import com.example.securanet.data.CommunityReport
import com.example.securanet.data.FeatureFlagsRepository
import com.example.securanet.data.NetworkMonitor
import com.example.securanet.data.RouteRepository
import com.example.securanet.data.location.LocationRepository
import com.example.securanet.data.location.RoutingService
import com.example.securanet.data.location.StreetRoute
import com.example.securanet.data.location.TravelProfile
import com.example.securanet.data.location.UserLocation
import com.example.securanet.domain.model.Experiment
import com.example.securanet.domain.model.LatLng
import com.example.securanet.domain.model.LimaDemoData
import com.example.securanet.domain.model.Place
import com.example.securanet.domain.model.RiskZone
import com.example.securanet.domain.model.toAppError
import com.example.securanet.presentation.common.errorMessageRes
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

enum class TransportMode(val apiName: String, val profile: TravelProfile) {
    WALK("walk", TravelProfile.FOOT), BIKE("bike", TravelProfile.BIKE), CAR("car", TravelProfile.CAR)
}

enum class RouteKind { SAFE, FAST }

data class RouteOption(
    val kind: RouteKind,
    val points: List<LatLng>,
    val minutes: Int,
    val km: Double,
    /** 0 = no risk … 1 = very risky (route_risk_score in the tracking plan). */
    val riskScore: Double,
    val zonesCrossed: Int,
    val zonesAvoided: Int
) {
    val safetyPercent: Int get() = ((1 - riskScore) * 100).roundToInt()
}

/** EXP-04 proactive warning shown while a route is active. */
data class RiskNudge(
    val zone: RiskZone,
    val extraMinutes: Int,
    val detour: List<LatLng>,
    val shownAt: Long
)

data class SafeRouteState(
    val origin: UserLocation? = null,
    val query: String = "",
    val searchResults: List<Place> = emptyList(),
    val isSearching: Boolean = false,
    val destination: Place? = null,
    val transportMode: TransportMode = TransportMode.WALK,
    @StringRes val destinationError: Int? = null,
    /** US20 escenario 2: "Sin conexión: no podemos calcular rutas ahora". */
    val isOffline: Boolean = false,
    val isCalculating: Boolean = false,
    @StringRes val routeError: Int? = null,
    val options: List<RouteOption> = emptyList(),
    val selected: RouteKind = RouteKind.SAFE,
    val shareWithContacts: Boolean = true,
    val isStarting: Boolean = false,
    val activeRoute: ActiveRoute? = null,
    val activeRoutePoints: List<LatLng> = emptyList(),
    val isFinishing: Boolean = false,
    /** Changes whenever the map should re-frame (new route / destination). */
    val cameraKey: Int = 0,
    // M06 live trip
    val isSimulating: Boolean = false,
    /** Position of the simulated walk (demo / Wizard of Oz). */
    val simulatedPosition: LatLng? = null,
    val detoursTaken: Int = 0,
    // EXP-04 · variant B
    /** Recently reported zone near the active route (Wizard of Oz). */
    val dynamicZones: List<RiskZone> = emptyList(),
    val nudge: RiskNudge? = null,
    val isTakingDetour: Boolean = false,
    // EXP-02 variant B: community reports layer inside the same tab
    val showReportsLayerToggle: Boolean = false,
    val reportsLayerVisible: Boolean = false,
    val reports: List<CommunityReport> = emptyList(),
    @StringRes val message: Int? = null
)

/**
 * M05/M06: destination search (Nominatim), street routes (OSRM) compared against
 * the Lima risk zones, trip sharing with POST /Tracking/start and "Llegué seguro"
 * with POST /Tracking/{id}/stop.
 */
class SafeRouteViewModel(
    private val routeRepository: RouteRepository,
    private val networkMonitor: NetworkMonitor,
    private val analytics: AnalyticsTracker,
    featureFlags: FeatureFlagsRepository,
    private val locationRepository: LocationRepository,
    private val routingService: RoutingService,
    private val emergencyState: com.example.securanet.common.EmergencyState
) : ViewModel() {

    private val nudgeEnabled = featureFlags.flags.value.isEnabled(Experiment.EXP04_RISK_ZONE_NUDGE)
    private var tripJob: Job? = null
    private var simulationJob: Job? = null
    private val nudgedZoneIds = mutableSetOf<String>()

    private val variantB = featureFlags.flags.value.safeRouteNav
    private val _state = MutableStateFlow(SafeRouteState(showReportsLayerToggle = variantB))
    val state: StateFlow<SafeRouteState> = _state.asStateFlow()

    val riskZones: List<RiskZone> = LimaDemoData.riskZones
    val quickDestinations: List<Place> = LimaDemoData.quickDestinations
    val liveLocation: StateFlow<UserLocation> = locationRepository.location

    private var opened = false
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            val origin = locationRepository.refresh()
            _state.update { it.copy(origin = origin) }
        }
    }

    /** Called once when the screen opens; [entryPoint] = tab | dashboard_card | map_chip. */
    fun onOpened(entryPoint: String) {
        if (opened) return
        opened = true
        analytics.exposure(Experiment.EXP02_SAFE_ROUTE_NAV)
        analytics.track("route_search_started", Experiment.EXP02_SAFE_ROUTE_NAV, mapOf("entry_point" to entryPoint))
        if (!networkMonitor.isOnline()) _state.update { it.copy(isOffline = true) }
        if (variantB) {
            viewModelScope.launch {
                routeRepository.reports().onSuccess { list -> _state.update { it.copy(reports = list) } }
            }
        }
    }

    // ── Destination ──────────────────────────────────────────────────────────

    fun onQueryChange(text: String) {
        _state.update { it.copy(query = text, destinationError = null) }
        searchJob?.cancel()
        if (text.trim().length < 3) {
            _state.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(450) // debounce: Nominatim asks for ≤ 1 request/second
            _state.update { it.copy(isSearching = true) }
            val results = routingService.search(text)
            _state.update { it.copy(searchResults = results, isSearching = false) }
        }
    }

    fun selectDestination(place: Place) {
        searchJob?.cancel()
        _state.update {
            it.copy(
                destination = place,
                query = place.name,
                searchResults = emptyList(),
                destinationError = null,
                options = emptyList(),
                routeError = null,
                cameraKey = it.cameraKey + 1
            )
        }
    }

    /** Tap on the map → destination there (only while planning). */
    fun onMapTap(point: LatLng) {
        if (_state.value.activeRoute != null) return
        selectDestination(Place("%.4f, %.4f".format(java.util.Locale.US, point.lat, point.lng), point))
    }

    fun onTransportChange(mode: TransportMode) {
        val hadOptions = _state.value.options.isNotEmpty()
        _state.update { it.copy(transportMode = mode) }
        if (hadOptions) calculate()
    }

    fun onRouteSelected(kind: RouteKind) = _state.update { it.copy(selected = kind) }
    fun onShareChange(share: Boolean) = _state.update { it.copy(shareWithContacts = share) }

    fun toggleReportsLayer() {
        val visible = !_state.value.reportsLayerVisible
        _state.update { it.copy(reportsLayerVisible = visible) }
        if (visible) {
            analytics.track(
                "report_layer_viewed",
                Experiment.EXP02_SAFE_ROUTE_NAV,
                mapOf("report_count" to _state.value.reports.size)
            )
        }
    }

    // ── Routing ──────────────────────────────────────────────────────────────

    /** "Trazar ruta segura". */
    fun calculate() {
        val s = _state.value
        val destination = s.destination
        if (destination == null) {
            _state.update { it.copy(destinationError = R.string.route_destination_required) }
            return
        }
        if (!networkMonitor.isOnline()) {
            _state.update { it.copy(isOffline = true, options = emptyList()) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isOffline = false, isCalculating = true, routeError = null) }
            val origin = s.origin ?: locationRepository.refresh()
            val direct = routingService.routes(origin.point, destination.location, s.transportMode.profile)
            val routes = direct + detoursAround(direct, origin.point, destination.location, s.transportMode)
            if (routes.isEmpty()) {
                _state.update { it.copy(isCalculating = false, routeError = R.string.route_unavailable) }
                return@launch
            }
            val options = buildOptions(routes)
            _state.update {
                it.copy(
                    origin = origin,
                    isCalculating = false,
                    options = options,
                    selected = RouteKind.SAFE,
                    cameraKey = it.cameraKey + 1
                )
            }
        }
    }

    /**
     * When the best direct route crosses a risk zone, asks OSRM for two detours
     * through points just outside that zone (left and right of the trip axis).
     */
    private suspend fun detoursAround(
        direct: List<StreetRoute>,
        origin: LatLng,
        destination: LatLng,
        mode: TransportMode
    ): List<StreetRoute> = coroutineScope {
        val best = direct.minByOrNull { r -> riskZones.count { z -> r.points.any(z::contains) } } ?: return@coroutineScope emptyList()
        val zone = riskZones.firstOrNull { z -> best.points.any(z::contains) } ?: return@coroutineScope emptyList()
        // Unit vector perpendicular to origin → destination (in degrees, good enough at city scale)
        val dLat = destination.lat - origin.lat
        val dLng = destination.lng - origin.lng
        val len = sqrt(dLat * dLat + dLng * dLng).takeIf { it > 0 } ?: return@coroutineScope emptyList()
        val perpLat = -dLng / len
        val perpLng = dLat / len
        // Two sides × two distances: streets do not always allow passing close to the edge
        val candidates = listOf(1.0, -1.0).flatMap { side -> listOf(250.0, 500.0).map { extra -> side to extra } }
        candidates.map { (side, extra) ->
            async {
                val offsetDeg = (zone.radiusMeters + extra) / 111_000.0
                val via = LatLng(zone.center.lat + perpLat * offsetDeg * side, zone.center.lng + perpLng * offsetDeg * side)
                routingService.routeVia(origin, via, destination, mode.profile)
            }
        }.awaitAll().filterNotNull()
    }

    /**
     * Picks the route that crosses the fewest risk zones as "Ruta segura" and the
     * quickest one as "Ruta rápida" (when OSRM returns a different alternative).
     */
    private fun buildOptions(routes: List<StreetRoute>): List<RouteOption> {
        fun crossed(r: StreetRoute) = riskZones.count { zone -> r.points.any(zone::contains) }
        fun insideFraction(r: StreetRoute) =
            r.points.count { p -> riskZones.any { it.contains(p) } }.toDouble() / r.points.size.coerceAtLeast(1)

        val safe = routes.minWith(compareBy<StreetRoute>({ crossed(it) }, { insideFraction(it) }, { it.durationSeconds }))
        val fast = routes.minBy { it.durationSeconds }
        val maxCrossed = routes.maxOf { crossed(it) }

        fun option(kind: RouteKind, r: StreetRoute): RouteOption {
            val zones = crossed(r)
            val risk = (0.12 + zones * 0.25 + insideFraction(r) * 0.6).coerceIn(0.05, 0.95)
            return RouteOption(
                kind = kind,
                points = r.points,
                minutes = (r.durationSeconds / 60).roundToInt().coerceAtLeast(1),
                km = (r.distanceMeters / 100).roundToInt() / 10.0,
                riskScore = (risk * 100).roundToInt() / 100.0,
                zonesCrossed = zones,
                zonesAvoided = (maxCrossed - zones).coerceAtLeast(0)
            )
        }
        return if (safe === fast) listOf(option(RouteKind.SAFE, safe))
        else listOf(option(RouteKind.SAFE, safe), option(RouteKind.FAST, fast))
    }

    // ── Trip ─────────────────────────────────────────────────────────────────

    fun startRoute() {
        val s = _state.value
        val option = s.options.firstOrNull { it.kind == s.selected } ?: return
        val destination = s.destination ?: return
        if (s.isStarting) return
        viewModelScope.launch {
            _state.update { it.copy(isStarting = true) }
            val originLabel = s.origin?.label ?: LimaDemoData.UPC_SAN_ISIDRO.name
            routeRepository.startRoute(originLabel, destination.name, option.minutes, s.shareWithContacts)
                .onSuccess { route ->
                    analytics.track(
                        "safe_route_started",
                        Experiment.EXP02_SAFE_ROUTE_NAV,
                        mapOf(
                            "transport_mode" to s.transportMode.apiName,
                            "route_risk_score" to option.riskScore,
                            "route_kind" to option.kind.name.lowercase(),
                            "shared" to s.shareWithContacts
                        )
                    )
                    locationRepository.startUpdates()
                    analytics.exposure(Experiment.EXP04_RISK_ZONE_NUDGE)
                    nudgedZoneIds.clear()
                    _state.update {
                        it.copy(
                            isStarting = false,
                            activeRoute = route,
                            activeRoutePoints = option.points,
                            detoursTaken = 0,
                            dynamicZones = if (nudgeEnabled) listOfNotNull(reportedZoneNear(option.points)) else emptyList()
                        )
                    }
                    startTripLoop(route.id)
                }
                .onFailure { e ->
                    _state.update { it.copy(isStarting = false, message = e.toAppError().errorMessageRes()) }
                }
        }
    }

    /** "Llegué seguro" (arrived = true) or "Detener seguimiento" (arrived = false). */
    fun finishRoute(arrived: Boolean) {
        val route = _state.value.activeRoute ?: return
        if (_state.value.isFinishing) return
        viewModelScope.launch {
            _state.update { it.copy(isFinishing = true) }
            routeRepository.stopRoute(route.id)
                .onSuccess {
                    analytics.track(
                        if (arrived) "route_completed" else "route_abandoned",
                        Experiment.EXP02_SAFE_ROUTE_NAV,
                        mapOf("duration_min" to route.estimatedMinutes, "detours_taken" to _state.value.detoursTaken)
                    )
                    stopTrip()
                    locationRepository.stopUpdates()
                    _state.update {
                        it.copy(
                            isFinishing = false,
                            activeRoute = null,
                            activeRoutePoints = emptyList(),
                            dynamicZones = emptyList(),
                            nudge = null,
                            simulatedPosition = null,
                            options = emptyList(),
                            destination = null,
                            query = "",
                            message = if (arrived) R.string.route_arrived_message else R.string.route_stopped_message
                        )
                    }
                }
                .onFailure { e -> _state.update { it.copy(isFinishing = false, message = e.toAppError().errorMessageRes()) } }
        }
    }

    // ── M06: live trip (real GPS or simulated walk) ──────────────────────────

    /** Current trip position: simulated walk when active, otherwise the device location. */
    private fun currentPosition(): LatLng = _state.value.simulatedPosition ?: locationRepository.location.value.point

    private fun startTripLoop(routeId: String) {
        tripJob?.cancel()
        tripJob = viewModelScope.launch {
            var last: LatLng? = null
            while (true) {
                val pos = currentPosition()
                val heading = last?.let { bearing(it, pos) } ?: 0.0
                val speed = last?.let { it.distanceTo(pos) / TRIP_TICK_SECONDS } ?: 0.0
                routeRepository.sendPoint(routeId, pos, speed, heading)
                last = pos
                checkRiskZones(pos)
                delay(TRIP_TICK_SECONDS * 1000L)
            }
        }
    }

    private fun stopTrip() {
        tripJob?.cancel(); tripJob = null
        simulationJob?.cancel(); simulationJob = null
    }

    /** Demo: walks the active route so EXP-04 can be shown without moving (Wizard of Oz). */
    fun toggleSimulation() {
        if (_state.value.isSimulating) {
            simulationJob?.cancel()
            _state.update { it.copy(isSimulating = false) }
            return
        }
        val points = _state.value.activeRoutePoints
        if (points.size < 2) return
        simulationJob = viewModelScope.launch {
            _state.update { it.copy(isSimulating = true) }
            var index = points.indexOfFirst { it == _state.value.simulatedPosition }.coerceAtLeast(0)
            while (true) {
                val route = _state.value.activeRoutePoints
                if (index >= route.size) break
                // Pause while the warning is on screen (the user is deciding)
                if (_state.value.nudge != null || _state.value.isTakingDetour) { delay(300); continue }
                _state.update { it.copy(simulatedPosition = route[index]) }
                checkRiskZones(route[index])
                index++
                delay(SIMULATION_STEP_MS)
            }
            _state.update { it.copy(isSimulating = false) }
        }
    }

    // ── EXP-04: proactive risk-zone warning (US23) ───────────────────────────

    private suspend fun checkRiskZones(position: LatLng) {
        val s = _state.value
        if (!nudgeEnabled || s.activeRoute == null || s.nudge != null || s.isTakingDetour) return
        // Never compete with an emergency (US23 escenario 02)
        if (emergencyState.isActive.value) return
        val zone = (riskZones + s.dynamicZones).firstOrNull { z ->
            z.id !in nudgedZoneIds && z.center.distanceTo(position) - z.radiusMeters < NUDGE_DISTANCE_METERS
        } ?: return
        nudgedZoneIds += zone.id
        val destination = s.destination?.location ?: return
        val detour = buildDetour(position, zone, destination, s.transportMode) ?: return
        val direct = routingService.routes(position, destination, s.transportMode.profile).firstOrNull()
        val extra = direct?.let { ((detour.durationSeconds - it.durationSeconds) / 60).roundToInt() } ?: 3
        _state.update { it.copy(nudge = RiskNudge(zone, extra.coerceIn(1, 15), detour.points, System.currentTimeMillis())) }
        analytics.track(
            "risk_nudge_shown",
            Experiment.EXP04_RISK_ZONE_NUDGE,
            mapOf("zone_id" to zone.id, "reason_type" to zone.level.name.lowercase(), "extra_minutes" to extra.coerceIn(1, 15))
        )
    }

    private suspend fun buildDetour(from: LatLng, zone: RiskZone, to: LatLng, mode: TransportMode): StreetRoute? = coroutineScope {
        val dLat = to.lat - from.lat
        val dLng = to.lng - from.lng
        val len = sqrt(dLat * dLat + dLng * dLng).takeIf { it > 0 } ?: return@coroutineScope null
        val perpLat = -dLng / len
        val perpLng = dLat / len
        listOf(1.0, -1.0).map { side ->
            async {
                val offset = (zone.radiusMeters + 250.0) / 111_000.0
                routingService.routeVia(from, LatLng(zone.center.lat + perpLat * offset * side, zone.center.lng + perpLng * offset * side), to, mode.profile)
            }
        }.awaitAll().filterNotNull()
            .minWithOrNull(compareBy<StreetRoute>({ r -> r.points.count(zone::contains) }, { it.durationSeconds }))
    }

    /** "Tomar desvío seguro". */
    fun acceptDetour() {
        val nudge = _state.value.nudge ?: return
        analytics.track(
            "detour_accepted",
            Experiment.EXP04_RISK_ZONE_NUDGE,
            mapOf("zone_id" to nudge.zone.id, "response_ms" to System.currentTimeMillis() - nudge.shownAt)
        )
        _state.update {
            it.copy(
                nudge = null,
                activeRoutePoints = nudge.detour,
                simulatedPosition = if (it.simulatedPosition != null) nudge.detour.first() else null,
                detoursTaken = it.detoursTaken + 1,
                cameraKey = it.cameraKey + 1,
                message = R.string.nudge_detour_taken
            )
        }
        if (_state.value.isSimulating) {
            simulationJob?.cancel()
            _state.update { it.copy(isSimulating = false) }
            toggleSimulation()
        }
    }

    /** "Seguir por mi ruta" / closing the warning. */
    fun dismissNudge() {
        val nudge = _state.value.nudge ?: return
        analytics.track(
            "detour_dismissed",
            Experiment.EXP04_RISK_ZONE_NUDGE,
            mapOf("zone_id" to nudge.zone.id, "response_ms" to System.currentTimeMillis() - nudge.shownAt)
        )
        _state.update { it.copy(nudge = null) }
    }

    /**
     * Wizard of Oz: a "recent community report" placed next to the middle of the
     * chosen route, so the warning can be tested on any trip in Lima.
     */
    private fun reportedZoneNear(points: List<LatLng>): RiskZone? {
        if (points.size < 6) return null
        val p = points[(points.size * 0.55).toInt()]
        return RiskZone(
            id = "reported_recent",
            name = "Reporte comunitario reciente",
            level = com.example.securanet.domain.model.RiskLevel.HIGH,
            center = LatLng(p.lat + 0.0009, p.lng + 0.0004),
            radiusMeters = 120.0,
            description = "Vecinos reportaron un arrebato hace 20 min cerca de esta cuadra.",
            incidents = 3
        )
    }

    private fun bearing(a: LatLng, b: LatLng): Double {
        val dLng = Math.toRadians(b.lng - a.lng)
        val y = kotlin.math.sin(dLng) * kotlin.math.cos(Math.toRadians(b.lat))
        val x = kotlin.math.cos(Math.toRadians(a.lat)) * kotlin.math.sin(Math.toRadians(b.lat)) -
            kotlin.math.sin(Math.toRadians(a.lat)) * kotlin.math.cos(Math.toRadians(b.lat)) * kotlin.math.cos(dLng)
        return (Math.toDegrees(kotlin.math.atan2(y, x)) + 360) % 360
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    override fun onCleared() {
        stopTrip()
        if (_state.value.activeRoute == null) locationRepository.stopUpdates()
    }

    private companion object {
        const val NUDGE_DISTANCE_METERS = 200.0
        const val TRIP_TICK_SECONDS = 5
        const val SIMULATION_STEP_MS = 650L
    }
}
