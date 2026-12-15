package dev.wledalarm.ui

import dev.wledalarm.settings.AppSettings
import dev.wledalarm.settings.DeviceSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class SetupProgressTest {
    @Test
    fun countsOnlyDistinctValidAddresses() {
        val settings = AppSettings(
            devices = listOf(
                DeviceSettings(address = "192.168.1.40"),
                DeviceSettings(address = "192.168.001.040"),
                DeviceSettings(address = "example.com"),
                DeviceSettings(address = "")
            )
        )

        val progress = SetupProgress.of(settings, hasAlarmAccess = true)

        assertEquals(1, progress.configuredLights)
    }

    @Test
    fun incompleteSetupWithSyncOffNeedsSetup() {
        val progress = SetupProgress(hasAlarmAccess = false, configuredLights = 1)

        assertEquals(SyncStatus.NEEDS_SETUP, progress.status(isSyncEnabled = false))
    }

    @Test
    fun completeSetupWithSyncOffIsReady() {
        val progress = SetupProgress(hasAlarmAccess = true, configuredLights = 1)

        assertEquals(SyncStatus.READY_OFF, progress.status(isSyncEnabled = false))
    }

    @Test
    fun completeSetupWithSyncOnIsActive() {
        val progress = SetupProgress(hasAlarmAccess = true, configuredLights = 2)

        assertEquals(SyncStatus.ACTIVE, progress.status(isSyncEnabled = true))
    }

    @Test
    fun revokedAccessWithSyncOnIsPaused() {
        val progress = SetupProgress(hasAlarmAccess = false, configuredLights = 1)

        assertEquals(SyncStatus.PAUSED, progress.status(isSyncEnabled = true))
    }

    @Test
    fun brightnessIsShownAsRoundedPercent() {
        assertEquals(0, brightnessPercent(1))
        assertEquals(50, brightnessPercent(128))
        assertEquals(100, brightnessPercent(255))
    }
}
