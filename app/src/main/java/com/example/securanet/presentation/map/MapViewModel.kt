package com.example.securanet.presentation.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.securanet.data.location.LocationRepository
import com.example.securanet.data.location.UserLocation
import com.example.securanet.domain.model.LimaDemoData
import com.example.securanet.domain.model.RiskZone
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeMapState(
    val hasPermission: Boolean = false,
    /** Increments to move the camera back to the user ("Mi ubicación"). */
    val recenterKey: Int = 0,
    val selectedZone: RiskZone? = null
)

/** Home map: user location (real or demo fallback), permission state and zone details. */
class MapViewModel(
    private val locationRepository: LocationRepository,
    private val reportRepository: com.example.securanet.data.ReportRepository
) : ViewModel() {

    /** Community reports with coordinates, shown as pins on the Home map. */
    val reports = reportRepository.community

    val location: StateFlow<UserLocation> = locationRepository.location

    private val _state = MutableStateFlow(HomeMapState(hasPermission = locationRepository.hasPermission()))
    val state: StateFlow<HomeMapState> = _state.asStateFlow()

    val riskZones = LimaDemoData.riskZones
    val mapPoints = LimaDemoData.mapPoints

    init {
        refreshLocation()
        viewModelScope.launch { reportRepository.refreshCommunity() }
    }

    fun onPermissionResult(granted: Boolean) {
        _state.update { it.copy(hasPermission = granted) }
        if (granted) {
            refreshLocation()
            locationRepository.startUpdates()
        }
    }

    fun onVisible() {
        _state.update { it.copy(hasPermission = locationRepository.hasPermission()) }
        locationRepository.startUpdates()
    }

    fun onHidden() = locationRepository.stopUpdates()

    fun recenter() {
        refreshLocation()
        _state.update { it.copy(recenterKey = it.recenterKey + 1) }
    }

    fun selectZone(zone: RiskZone?) = _state.update { it.copy(selectedZone = zone) }

    private fun refreshLocation() {
        viewModelScope.launch { locationRepository.refresh() }
    }

    override fun onCleared() {
        locationRepository.stopUpdates()
    }
}
