package dev.wledalarm.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.wledalarm.settings.AppSettings
import dev.wledalarm.settings.DeviceSettings
import dev.wledalarm.settings.MAX_WLED_DEVICES
import dev.wledalarm.settings.SettingsStore
import dev.wledalarm.wled.DeviceAddress

internal class DeviceEditor(private val store: SettingsStore, private val clearDeviceResults: () -> Unit) {
    var settings by mutableStateOf(store.read())
        private set
    var selected by mutableIntStateOf(0)
        private set

    val device: DeviceSettings get() = settings.devices[selected]

    fun select(index: Int) {
        if (index == selected || index !in settings.devices.indices) return
        clearDeviceResults()
        selected = index
    }

    fun add() {
        if (settings.devices.size >= MAX_WLED_DEVICES) return
        save(settings.copy(devices = settings.devices + DeviceSettings()))
        select(settings.devices.lastIndex)
    }

    fun remove() {
        val remaining = settings.devices.filterIndexed { index, _ -> index != selected }
        clearDeviceResults()
        selected = minOf(selected, remaining.lastIndex.coerceAtLeast(0))
        save(settings.copy(devices = remaining.ifEmpty { listOf(DeviceSettings()) }))
    }

    fun update(replacement: DeviceSettings) {
        val changedAddress = replacement.address != device.address
        if (changedAddress) clearDeviceResults()
        val updated = if (changedAddress) replacement.copy(presetId = null) else replacement
        val devices = settings.devices.toMutableList().apply { set(selected, updated) }
        save(settings.copy(devices = devices))
    }

    fun chooseDiscovered(address: DeviceAddress) {
        val existing = settings.devices.indexOfFirst { DeviceAddress.parse(it.address) == address }
        if (existing >= 0) select(existing) else update(device.copy(address = address.host))
    }

    fun setAlarmEnabled(enabled: Boolean) {
        save(settings.copy(isEnabled = enabled))
    }

    private fun save(updated: AppSettings) {
        settings = updated
        store.save(updated)
    }
}
