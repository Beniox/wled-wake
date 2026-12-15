package dev.wledalarm.automation

import dev.wledalarm.settings.DeviceSettings
import dev.wledalarm.wled.DeviceAddress
import dev.wledalarm.wled.WledClient
import dev.wledalarm.wled.WledResult

/**
 * Sends the configured alarm look to one light. Shared by real alarms and the in-app preview,
 * so "Try it now" shows exactly what an alarm will do.
 */
suspend fun activateAlarmLight(client: WledClient, address: DeviceAddress, device: DeviceSettings): WledResult {
    val presetId = device.presetId
    return if (presetId == null) {
        client.turnOn(address, device.brightness)
    } else {
        client.applyPreset(address, presetId, device.brightness)
    }
}
