package io.github.beniox.wledalarm.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.beniox.wledalarm.settings.AppSettings
import io.github.beniox.wledalarm.settings.DeviceSettings
import io.github.beniox.wledalarm.settings.MAX_WLED_DEVICES
import io.github.beniox.wledalarm.settings.SettingsStorage
import io.github.beniox.wledalarm.wled.DeviceAddress

/**
 * Edits the stored light list. Storage keeps at least one entry, possibly blank; the UI only shows
 * entries with an address, so a blank entry is reused by the next added light.
 */
internal class DeviceEditor(
    private val store: SettingsStorage,
    private val clearDeviceResults: () -> Unit,
    private val onSaved: () -> Unit
) {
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

    /** Adds a light, or selects it if it is already in the list. Returns false when the list is full. */
    fun add(address: DeviceAddress, name: String): Boolean {
        val existing = settings.devices.indexOfFirst { DeviceAddress.parse(it.address) == address }
        val index = existing.takeIf { it >= 0 } ?: insert(DeviceSettings(address = address.host, name = name))
        index?.let(::select)
        return index != null
    }

    /** Reuses a blank stored entry before appending, so the list never exceeds [MAX_WLED_DEVICES]. */
    private fun insert(light: DeviceSettings): Int? {
        val devices = settings.devices.toMutableList()
        val blank = devices.indexOfFirst { it.address.isBlank() }
        val index = when {
            blank >= 0 -> blank.also { devices[it] = light }
            devices.size < MAX_WLED_DEVICES -> devices.size.also { devices.add(light) }
            else -> null
        }
        if (index != null) save(settings.copy(devices = devices))
        return index
    }

    fun remove() {
        val remaining = settings.devices.filterIndexed { index, _ -> index != selected }
        clearDeviceResults()
        selected = minOf(selected, remaining.lastIndex.coerceAtLeast(0))
        save(settings.copy(devices = remaining.ifEmpty { listOf(DeviceSettings()) }))
    }

    fun update(replacement: DeviceSettings) {
        val devices = settings.devices.toMutableList().apply { set(selected, replacement) }
        save(settings.copy(devices = devices))
    }

    /** Names an unnamed light; a name the user already sees is never replaced. */
    fun nameLight(address: DeviceAddress, name: String) {
        val index = settings.devices.indexOfFirst { DeviceAddress.parse(it.address) == address }
        val device = settings.devices.getOrNull(index) ?: return
        if (device.name.isNotBlank()) return
        val devices = settings.devices.toMutableList().apply { set(index, device.copy(name = name)) }
        save(settings.copy(devices = devices))
    }

    fun setAlarmEnabled(enabled: Boolean) {
        save(settings.copy(isEnabled = enabled))
    }

    fun setAlarmApps(packageNames: Set<String>) {
        save(settings.copy(alarmApps = packageNames))
    }

    fun setSunriseMinutes(minutes: Int) {
        if (minutes in AppSettings.SUNRISE_MINUTE_OPTIONS) save(settings.copy(sunriseMinutes = minutes))
    }

    private fun save(updated: AppSettings) {
        settings = updated
        store.save(updated)
        onSaved()
    }
}
