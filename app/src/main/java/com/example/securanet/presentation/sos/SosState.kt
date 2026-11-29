package com.example.securanet.presentation.sos

import com.example.securanet.domain.model.Contact

/** Phase of the SOS flow. */
enum class SosPhase {
    /** Normal Home screen – SOS button is idle. */
    IDLE,

    /** User is holding the SOS button (progress 0 → 1 over 3 s). */
    HOLDING,

    /** Hold completed – 5-second cancel countdown is running. */
    COUNTDOWN,

    /** Alert was confirmed (countdown expired OR "Send now" tapped). */
    SENT
}

/** Status of the Panic Button hardware device. */
enum class PanicButtonStatus {
    NOT_LINKED,
    CONNECTED,
    DISCONNECTED
}

data class SosState(
    val phase: SosPhase = SosPhase.IDLE,

    /** 0.0 → 1.0 fill during the HOLDING phase. Also used for the 2-s cancel-alert hold. */
    val holdProgress: Float = 0f,

    /** Remaining seconds during COUNTDOWN (counts down total → 0). */
    val countdownSeconds: Int = 5,

    /** Length of the current countdown (5 manual; 5/7/10 for automatic alerts). */
    val countdownTotal: Int = 5,

    /** The countdown was started by the smart sensor (EXP-01), not the SOS button. */
    val isAutoAlert: Boolean = false,

    /** EXP-01 variant B: giant full-screen "ESTOY BIEN" button. */
    val showFullScreenOkButton: Boolean = false,

    /** Priority contacts that exist in the repository (populated at SENT entry). */
    val priorityContacts: List<Contact> = emptyList(),

    /** True when the repository is completely empty. */
    val hasNoContacts: Boolean = false,

    /** True when contacts exist but none is marked as priority. */
    val hasContactsButNoPriority: Boolean = false,

    /** Progress of the "cancel alert" 2-s hold on the SENT screen (0 → 1). */
    val cancelHoldProgress: Float = 0f,

    /** Status of the Panic Button device for displaying the Home chip. */
    val panicButtonStatus: PanicButtonStatus = PanicButtonStatus.NOT_LINKED,

    // ── Backend dispatch (POST /Alerts) ──────────────────────────────────────
    val dispatchStatus: DispatchStatus = DispatchStatus.IDLE,
    @androidx.annotation.StringRes val dispatchError: Int? = null,
    val activeAlertId: String? = null,
    val contactsNotifiedCount: Int = 0,
    val policeNotified: Boolean = false,
    val locationAddress: String = "",
    val alertLocation: com.example.securanet.domain.model.LatLng? = null,
    val isLocationSimulated: Boolean = true
)

/** State of the request that registers the alert in the backend. */
enum class DispatchStatus { IDLE, SENDING, SENT, FAILED }
