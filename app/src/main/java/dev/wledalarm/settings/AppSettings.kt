package dev.wledalarm.settings

const val MIN_BRIGHTNESS = 1
const val MAX_BRIGHTNESS = 255
const val DEFAULT_BRIGHTNESS = 128
const val MAX_WLED_DEVICES = 4

data class DeviceSettings(
    val address: String = "",
    val brightness: Int = DEFAULT_BRIGHTNESS,
    val presetId: Int? = null,
    /** Name advertised by the light during discovery; blank for manually entered addresses. */
    val name: String = "",
    val presetName: String = ""
)

data class AppSettings(
    val devices: List<DeviceSettings> = listOf(DeviceSettings()),
    val isEnabled: Boolean = false,
    val sunriseMinutes: Int = 0
) {
    companion object {
        /** Sunrise lengths offered to the user; 0 means off. WLED's sunrise effect supports at most 60 minutes. */
        val SUNRISE_MINUTE_OPTIONS = listOf(0, 10, 15, 20, 30, 45, 60)
    }
}

/** Last outcomes, kept locally for the Diagnostics dialog. */
data class DiagnosticLog(val lastEvent: String = "", val lastResult: String = "", val lastSunrise: String = "")
