package dev.wledalarm.ui

import dev.wledalarm.settings.AppSettings
import dev.wledalarm.settings.MAX_BRIGHTNESS
import dev.wledalarm.wled.DeviceAddress

internal enum class SyncStatus {
    /** Sync is off and setup is incomplete, so it cannot be switched on yet. */
    NEEDS_SETUP,

    /** Setup is complete, sync is switched off. */
    READY_OFF,

    /** Sync is on and will react to alarms. */
    ACTIVE,

    /** Sync is on, but a requirement went missing, for example revoked notification access. */
    PAUSED
}

internal data class SetupProgress(val hasAlarmAccess: Boolean, val configuredLights: Int) {
    val hasLight: Boolean get() = configuredLights > 0
    val isComplete: Boolean get() = hasAlarmAccess && hasLight

    fun status(isSyncEnabled: Boolean): SyncStatus = when {
        isSyncEnabled && isComplete -> SyncStatus.ACTIVE
        isSyncEnabled -> SyncStatus.PAUSED
        isComplete -> SyncStatus.READY_OFF
        else -> SyncStatus.NEEDS_SETUP
    }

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
