package com.example.securanet.presentation.sos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.securanet.common.Constants
import com.example.securanet.domain.model.Contact
import com.example.securanet.domain.model.AlertLocation
import com.example.securanet.domain.model.AlertSource
import com.example.securanet.domain.model.DeviceType
import com.example.securanet.domain.model.toAppError
import com.example.securanet.data.AnalyticsTracker
import com.example.securanet.data.FeatureFlagsRepository
import com.example.securanet.domain.model.CountdownOptions
import com.example.securanet.domain.model.Experiment
import com.example.securanet.domain.repository.AlertRepository
import com.example.securanet.domain.repository.AuthRepository
import com.example.securanet.domain.repository.ContactRepository
import com.example.securanet.domain.repository.DeviceRepository
import com.example.securanet.presentation.common.errorMessageRes
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SosViewModel(
    private val contactRepository: ContactRepository,
    private val deviceRepository: DeviceRepository,
    private val alertRepository: AlertRepository,
    private val authRepository: AuthRepository,
    private val featureFlags: FeatureFlagsRepository,
    private val analytics: AnalyticsTracker,
    private val locationRepository: com.example.securanet.data.location.LocationRepository,
    private val emergencyState: com.example.securanet.common.EmergencyState
) : ViewModel() {

    /** Time the current countdown started (for elapsed_ms in the tracking plan). */
    private var countdownStartedAt = 0L

    private val _state = MutableStateFlow(SosState())
    val state: StateFlow<SosState> = _state.asStateFlow()

    private var holdJob: Job? = null
    private var countdownJob: Job? = null
    private var cancelHoldJob: Job? = null

    init {
        viewModelScope.launch {
            state.collect { s -> emergencyState.isActive.value = s.phase == SosPhase.COUNTDOWN || s.phase == SosPhase.SENT }
        }
        viewModelScope.launch {
            deviceRepository.getDevices().collect { devices ->
                val panicButton = devices.firstOrNull { it.type == DeviceType.PANIC_BUTTON }
                val status = when {
                    panicButton == null || !panicButton.isLinked -> PanicButtonStatus.NOT_LINKED
                    panicButton.isConnected -> PanicButtonStatus.CONNECTED
                    else -> PanicButtonStatus.DISCONNECTED
                }
                _state.update { it.copy(panicButtonStatus = status) }
            }
        }
        // Warm the caches so the SENT screen and the Home chip have real data.
        viewModelScope.launch { contactRepository.refresh() }
        viewModelScope.launch { deviceRepository.refresh() }
    }

    // -------------------------------------------------------------------------
    // SOS button hold (IDLE → HOLDING → COUNTDOWN)
    // -------------------------------------------------------------------------

    /** Called when the user begins pressing the SOS button. */
    fun onSosHoldStart() {
        if (_state.value.phase != SosPhase.IDLE) return
        _state.update { it.copy(phase = SosPhase.HOLDING, holdProgress = 0f) }
        analytics.track("sos_initiated", params = mapOf("trigger" to "screen"))

        holdJob = viewModelScope.launch {
            val steps = 60
            val stepDelayMs = Constants.SOS_HOLD_DURATION_MS / steps
            for (i in 1..steps) {
                delay(stepDelayMs)
                if (_state.value.phase != SosPhase.HOLDING) return@launch
                _state.update { it.copy(holdProgress = i.toFloat() / steps) }
            }
            startCountdown()
        }
    }

    /** Called when the user releases the SOS button before 3 s have elapsed. */
    fun onSosHoldRelease() {
        if (_state.value.phase != SosPhase.HOLDING) return
        holdJob?.cancel()
        _state.update { it.copy(phase = SosPhase.IDLE, holdProgress = 0f) }
    }

    // -------------------------------------------------------------------------
    // Countdown (COUNTDOWN)
    // -------------------------------------------------------------------------

    private fun startCountdown(totalSeconds: Int = Constants.SOS_CANCEL_COUNTDOWN_SEC, isAutoAlert: Boolean = false) {
        countdownStartedAt = System.currentTimeMillis()
        _state.update {
            it.copy(
                phase = SosPhase.COUNTDOWN,
                holdProgress = 0f,
                countdownSeconds = totalSeconds,
                countdownTotal = totalSeconds,
                isAutoAlert = isAutoAlert,
                showFullScreenOkButton = isAutoAlert && featureFlags.flags.value.configurableCountdown
            )
        }
        countdownJob = viewModelScope.launch {
            for (remaining in (totalSeconds - 1) downTo 0) {
                delay(1000L)
                if (_state.value.phase != SosPhase.COUNTDOWN) return@launch
                _state.update { it.copy(countdownSeconds = remaining) }
            }
            // Auto-send when the countdown reaches 0
            confirmSend()
        }
    }

    // -------------------------------------------------------------------------
    // EXP-01 — Automatic alert from the smart sensor (US17 / US18)
    // -------------------------------------------------------------------------

    /**
     * The sensor detected a fall / sudden movement (simulated from the Devices tab).
     * Variant A: fixed 5 s countdown with the regular "Cancel" button.
     * Variant B: the user's 5 / 7 / 10 s setting, intermittent vibration and a
     * full-screen "ESTOY BIEN" button.
     */
    fun triggerAutoAlert() {
        if (_state.value.phase != SosPhase.IDLE) return
        viewModelScope.launch {
            val variantB = featureFlags.flags.value.configurableCountdown
            val seconds = if (variantB) {
                (authRepository.currentUser.first()?.autoAlertCountdownSeconds ?: CountdownOptions.DEFAULT_VARIANT_B_SECONDS)
                    .coerceIn(5, 10)
            } else CountdownOptions.CONTROL_SECONDS
            analytics.exposure(Experiment.EXP01_COUNTDOWN)
            analytics.track(
                "auto_alert_triggered",
                Experiment.EXP01_COUNTDOWN,
                mapOf("countdown_seconds" to seconds, "sensor_type" to "smart_sensor")
            )
            startCountdown(totalSeconds = seconds, isAutoAlert = true)
        }
    }

    /** "Estoy bien" / "I'm okay – Cancel" pressed during the countdown. */
    fun cancelCountdown() {
        val current = _state.value
        countdownJob?.cancel()
        if (current.phase == SosPhase.COUNTDOWN) {
            analytics.track(
                "countdown_cancelled",
                Experiment.EXP01_COUNTDOWN,
                mapOf(
                    "elapsed_ms" to System.currentTimeMillis() - countdownStartedAt,
                    "countdown_seconds" to current.countdownTotal,
                    "source" to if (current.isAutoAlert) "sensor" else "manual"
                )
            )
        }
        _state.update {
            it.copy(
                phase = SosPhase.IDLE,
                holdProgress = 0f,
                countdownSeconds = Constants.SOS_CANCEL_COUNTDOWN_SEC,
                isAutoAlert = false,
                showFullScreenOkButton = false
            )
        }
    }

    /** "Send SOS now" pressed, or countdown expired. */
    fun confirmSend() {
        countdownJob?.cancel()
        if (_state.value.phase == SosPhase.SENT) return
        viewModelScope.launch {
            val all: List<Contact> = contactRepository.getContacts().first()
            val priority = all.filter { it.isPriority }
            // Show the emergency screen immediately; the API call runs behind it.
            _state.update {
                it.copy(
                    phase = SosPhase.SENT,
                    priorityContacts = priority,
                    hasNoContacts = all.isEmpty(),
                    hasContactsButNoPriority = all.isNotEmpty() && priority.isEmpty()
                )
            }
            dispatchAlert()
        }
    }

    /** POST /Alerts. Retries are user-driven from the SENT screen. */
    fun dispatchAlert() {
        if (_state.value.dispatchStatus == DispatchStatus.SENDING) return
        viewModelScope.launch {
            _state.update { it.copy(dispatchStatus = DispatchStatus.SENDING, dispatchError = null) }
            val panicButton = deviceRepository.getDevices().first()
                .firstOrNull { it.type == DeviceType.PANIC_BUTTON && it.isLinked }
            val isAuto = _state.value.isAutoAlert
            val source = if (isAuto) AlertSource.SENSOR else AlertSource.APP_BUTTON
            // Real GPS fix when available; demo point in Lima otherwise
            val fix = locationRepository.refresh()
            val location = AlertLocation(
                latitude = fix.point.lat,
                longitude = fix.point.lng,
                address = if (fix.isSimulated) AlertLocation.SIMULATED.address else "%.5f, %.5f".format(java.util.Locale.US, fix.point.lat, fix.point.lng)
            )
            _state.update { it.copy(alertLocation = fix.point, isLocationSimulated = fix.isSimulated) }
            alertRepository.sendSos(source, location, panicButton)
                .onSuccess { alert ->
                    analytics.track(
                        "alert_dispatched",
                        Experiment.EXP01_COUNTDOWN,
                        mapOf(
                            "source" to if (isAuto) "sensor" else "manual",
                            "elapsed_ms" to System.currentTimeMillis() - countdownStartedAt
                        )
                    )
                    _state.update {
                        it.copy(
                            dispatchStatus = DispatchStatus.SENT,
                            activeAlertId = alert.id,
                            contactsNotifiedCount = alert.contactsNotifiedCount,
                            policeNotified = alert.policeNotified,
                            locationAddress = alert.locationAddress.ifBlank { location.address }
                        )
                    }
                }
                .onFailure { e ->
                    _state.update {
                        it.copy(dispatchStatus = DispatchStatus.FAILED, dispatchError = e.toAppError().errorMessageRes())
                    }
                }
        }
    }

    // -------------------------------------------------------------------------
    // Cancel-alert hold on the SENT screen (hold 2 s → returns to IDLE)
    // -------------------------------------------------------------------------

    /** Called when the user begins holding "I'm safe – Cancel alert". */
    fun onCancelAlertHoldStart() {
        if (_state.value.phase != SosPhase.SENT) return
        _state.update { it.copy(cancelHoldProgress = 0f) }

        val holdMs = 2000L
        val steps = 40
        val stepDelayMs = holdMs / steps

        cancelHoldJob = viewModelScope.launch {
            for (i in 1..steps) {
                delay(stepDelayMs)
                if (_state.value.phase != SosPhase.SENT) return@launch
                val progress = i.toFloat() / steps
                _state.update { it.copy(cancelHoldProgress = progress) }
            }
            // Hold complete – cancel the alert in the backend and return to IDLE
            _state.value.activeAlertId?.let { alertId ->
                viewModelScope.launch { alertRepository.cancel(alertId, "El usuario confirmó que está a salvo") }
            }
            _state.update { SosState(panicButtonStatus = it.panicButtonStatus) }
        }
    }

    /** Called when the user releases the cancel-alert button before 2 s. */
    fun onCancelAlertHoldRelease() {
        cancelHoldJob?.cancel()
        if (_state.value.phase == SosPhase.SENT) {
            _state.update { it.copy(cancelHoldProgress = 0f) }
        }
    }
}
