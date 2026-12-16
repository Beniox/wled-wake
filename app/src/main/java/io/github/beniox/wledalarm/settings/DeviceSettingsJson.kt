package io.github.beniox.wledalarm.settings

import io.github.beniox.wledalarm.wled.WledPreset
import io.github.beniox.wledalarm.wled.toDeviceLabel
import org.json.JSONArray
import org.json.JSONObject

internal object DeviceSettingsJson {
    fun read(serialized: String): List<DeviceSettings> {
        val array = JSONArray(serialized)
        return (0 until minOf(array.length(), MAX_WLED_DEVICES)).mapNotNull { index ->
            array.optJSONObject(index)?.let { entry ->
                DeviceSettings(
                    address = entry.optString("address"),
                    brightness = entry.optInt(
                        "brightness",
                        DEFAULT_BRIGHTNESS
                    ).coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS),
                    presetId = entry.optInt("preset_id").takeIf { it in WledPreset.ID_RANGE },
                    name = entry.optString("name").toDeviceLabel(),
                    presetName = entry.optString("preset_name").toDeviceLabel()
                )
            }
        }
    }

    fun write(devices: List<DeviceSettings>): String = JSONArray().apply {
        devices.forEach { device ->
            put(
                JSONObject().apply {
                    put("address", device.address)
                    put("brightness", device.brightness)
                    put("preset_id", device.presetId ?: 0)
                    put("name", device.name)
                    put("preset_name", device.presetName)
                }
            )
        }
    }.toString()
}
