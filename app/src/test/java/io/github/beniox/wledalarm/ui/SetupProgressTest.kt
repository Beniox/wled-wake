package io.github.beniox.wledalarm.ui

import io.github.beniox.wledalarm.settings.AppSettings
import io.github.beniox.wledalarm.settings.DeviceSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
    fun setupIsCompleteWithAccessAndALight() {
        assertTrue(SetupProgress(hasAlarmAccess = true, configuredLights = 1).isComplete)
    }

    @Test
    fun setupIsIncompleteWithoutAccess() {
        assertFalse(SetupProgress(hasAlarmAccess = false, configuredLights = 2).isComplete)
    }

    @Test
    fun setupIsIncompleteWithoutALight() {
        assertFalse(SetupProgress(hasAlarmAccess = true, configuredLights = 0).isComplete)
    }

    @Test
    fun brightnessIsShownAsRoundedPercent() {
        assertEquals(0, brightnessPercent(1))
        assertEquals(50, brightnessPercent(128))
        assertEquals(100, brightnessPercent(255))
    }
}
