package dev.wledalarm.settings

const val MIN_BRIGHTNESS = 1
const val MAX_BRIGHTNESS = 255

data class AppSettings(
    val address: String = "",
    val brightness: Int = 128,
    val isEnabled: Boolean = false,
    val presetId: Int? = null
)
