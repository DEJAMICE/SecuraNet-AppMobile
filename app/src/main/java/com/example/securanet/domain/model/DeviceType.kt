package com.example.securanet.domain.model

/**
 * Device families shown in the app. The backend enum is
 * PanicButton | SmartWatch | TrackerTag; the fall/movement "Sensor inteligente"
 * is stored as TrackerTag (SmartWatch is also read as a sensor).
 */
enum class DeviceType(val apiValue: String, val codePrefix: String) {
    PANIC_BUTTON("PanicButton", "SN-0"),
    SMART_SENSOR("TrackerTag", "SN-1");

    companion object {
        fun fromApi(value: String?): DeviceType =
            if (value.equals(PANIC_BUTTON.apiValue, ignoreCase = true)) PANIC_BUTTON else SMART_SENSOR
    }
}
