package io.github.beniox.wledalarm.automation

import io.github.beniox.wledalarm.settings.DeviceSettings
import io.github.beniox.wledalarm.wled.DeviceAddress
import io.github.beniox.wledalarm.wled.WledClient
import io.github.beniox.wledalarm.wled.WledResult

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
