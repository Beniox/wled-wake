package io.github.beniox.wledalarm.settings

const val MIN_BRIGHTNESS = 1
const val MAX_BRIGHTNESS = 255
const val DEFAULT_BRIGHTNESS = 128
const val MAX_WLED_DEVICES = 4
const val SAMSUNG_CLOCK_PACKAGE = "com.sec.android.app.clockpackage"
const val GOOGLE_CLOCK_PACKAGE = "com.google.android.deskclock"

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
    val sunriseMinutes: Int = 0,
    /** Package names of the alarm apps whose alarms turn on the lights. Notifications of others are ignored. */
    val alarmApps: Set<String> = DEFAULT_ALARM_APPS
) {
    companion object {
        /** On until the user changes the selection; listing an app that is not installed has no effect. */
        val DEFAULT_ALARM_APPS = setOf(SAMSUNG_CLOCK_PACKAGE, GOOGLE_CLOCK_PACKAGE)

        /** Sunrise lengths offered to the user; 0 means off. WLED's sunrise effect supports at most 60 minutes. */
        val SUNRISE_MINUTE_OPTIONS = listOf(0, 5, 10, 15, 20, 30, 45, 60)
    }
}
