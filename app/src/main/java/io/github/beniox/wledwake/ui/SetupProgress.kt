package io.github.beniox.wledwake.ui

import io.github.beniox.wledwake.settings.AppSettings
import io.github.beniox.wledwake.settings.MAX_BRIGHTNESS
import io.github.beniox.wledwake.wled.DeviceAddress

internal data class SetupProgress(val hasAlarmAccess: Boolean, val configuredLights: Int) {
    val hasLight: Boolean get() = configuredLights > 0
    val isComplete: Boolean get() = hasAlarmAccess && hasLight

    companion object {
        fun of(settings: AppSettings, hasAlarmAccess: Boolean): SetupProgress = SetupProgress(
            hasAlarmAccess = hasAlarmAccess,
            configuredLights = settings.devices.mapNotNull { DeviceAddress.parse(it.address) }.distinct().size
        )
    }
}

private const val PERCENT = 100

/** WLED brightness (1–255) as a rounded percentage, which is easier to read than a raw byte value. */
internal fun brightnessPercent(brightness: Int): Int = (brightness * PERCENT + MAX_BRIGHTNESS / 2) / MAX_BRIGHTNESS
