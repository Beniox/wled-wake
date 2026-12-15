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
    val name: String = ""
)

data class AppSettings(
    val devices: List<DeviceSettings> = listOf(DeviceSettings()),
    val isEnabled: Boolean = false
)
