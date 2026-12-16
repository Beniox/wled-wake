package io.github.beniox.wledwake.automation

import io.github.beniox.wledwake.settings.DeviceSettings
import io.github.beniox.wledwake.wled.DeviceAddress
import io.github.beniox.wledwake.wled.WledClient
import io.github.beniox.wledwake.wled.WledResult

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
