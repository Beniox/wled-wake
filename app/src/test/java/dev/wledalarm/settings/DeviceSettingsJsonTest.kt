package dev.wledalarm.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceSettingsJsonTest {
    @Test fun preservesDeviceOrderAndSeparateActions() {
        val kitchen = DeviceSettings("lamp.local", 64)
        val desk = DeviceSettings("192.168.1.30", presetId = 12, name = "wled-desk", presetName = "Sunrise")
        val devices = listOf(kitchen, desk)

        assertEquals(devices, DeviceSettingsJson.read(DeviceSettingsJson.write(devices)))
    }

    @Test fun handlesMissingPresetAndBrightnessInPreviouslySavedEntry() {
        val devices = DeviceSettingsJson.read("""[{"address":"lamp.local"}]""")

        assertEquals(listOf(DeviceSettings("lamp.local")), devices)
    }
}
