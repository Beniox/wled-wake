package io.github.beniox.wledalarm.ui

import io.github.beniox.wledalarm.settings.AppSettings
import io.github.beniox.wledalarm.settings.DeviceSettings
import io.github.beniox.wledalarm.settings.MAX_WLED_DEVICES
import io.github.beniox.wledalarm.settings.SettingsStorage
import io.github.beniox.wledalarm.wled.DeviceAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceEditorTest {
    private class FakeStorage(var saved: AppSettings = AppSettings()) : SettingsStorage {
        override fun read(): AppSettings = saved
        override fun save(settings: AppSettings) {
            saved = settings
        }
    }

    private fun editor(storage: FakeStorage) = DeviceEditor(storage, clearDeviceResults = {}, onSaved = {})

    private fun address(host: String): DeviceAddress = requireNotNull(DeviceAddress.parse(host))

    @Test fun firstLightReusesTheBlankEntry() {
        val storage = FakeStorage()

        assertTrue(editor(storage).add(address("10.0.0.5"), "Desk"))

        assertEquals(listOf(DeviceSettings("10.0.0.5", name = "Desk")), storage.saved.devices)
    }

    @Test fun addingAKnownAddressSelectsItInsteadOfDuplicating() {
        val storage = FakeStorage(AppSettings(listOf(DeviceSettings("10.0.0.5"), DeviceSettings("10.0.0.6"))))
        val editor = editor(storage)

        assertTrue(editor.add(address("10.0.0.6"), "Other"))

        assertEquals(2, storage.saved.devices.size)
        assertEquals(1, editor.selected)
    }

    @Test fun refusesMoreThanTheMaximumNumberOfLights() {
        val full = List(MAX_WLED_DEVICES) { DeviceSettings("10.0.0.${it + 1}") }
        val storage = FakeStorage(AppSettings(full))

        assertFalse(editor(storage).add(address("10.0.0.99"), ""))

        assertEquals(full, storage.saved.devices)
    }

    @Test fun removingTheLastLightLeavesABlankEntry() {
        val storage = FakeStorage(AppSettings(listOf(DeviceSettings("10.0.0.5"))))

        editor(storage).remove()

        assertEquals(listOf(DeviceSettings()), storage.saved.devices)
    }

    @Test fun discoveredNameNeverReplacesAnExistingName() {
        val storage = FakeStorage(AppSettings(listOf(DeviceSettings("10.0.0.5", name = "Bedroom"))))

        editor(storage).nameLight(address("10.0.0.5"), "WLED-1234")

        assertEquals("Bedroom", storage.saved.devices.single().name)
    }

    @Test fun unnamedLightGetsTheDiscoveredName() {
        val storage = FakeStorage(AppSettings(listOf(DeviceSettings("10.0.0.5"))))

        editor(storage).nameLight(address("10.0.0.5"), "WLED-1234")

        assertEquals("WLED-1234", storage.saved.devices.single().name)
    }

    @Test fun newSettingsListenToSamsungAndGoogleClock() {
        assertEquals(AppSettings.DEFAULT_ALARM_APPS, FakeStorage().saved.alarmApps)
    }

    @Test fun savesTheSelectedAlarmApps() {
        val storage = FakeStorage()

        editor(storage).setAlarmApps(setOf("com.example.alarm"))

        assertEquals(setOf("com.example.alarm"), storage.saved.alarmApps)
    }

    @Test fun ignoresSunriseLengthsThatAreNotOffered() {
        val storage = FakeStorage()
        val editor = editor(storage)

        editor.setSunriseMinutes(7)
        assertEquals(0, storage.saved.sunriseMinutes)

        editor.setSunriseMinutes(30)
        assertEquals(30, storage.saved.sunriseMinutes)
    }

    @Test fun offersAFiveMinuteSunrise() {
        val storage = FakeStorage()

        editor(storage).setSunriseMinutes(5)

        assertEquals(5, storage.saved.sunriseMinutes)
    }
}
