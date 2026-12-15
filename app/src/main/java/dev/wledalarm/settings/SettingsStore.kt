package dev.wledalarm.settings

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import dev.wledalarm.wled.WledPreset
import org.json.JSONException

class SettingsStore(context: Context) {
    private companion object {
        const val DUPLICATE_WINDOW_MILLIS = 120_000L
    }
    private val preferences = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun read(): AppSettings = AppSettings(
        devices = readDevices(),
        isEnabled = preferences.getBoolean("enabled", false),
        sunriseMinutes = preferences.getInt("sunrise_minutes", 0)
            .takeIf { it in AppSettings.SUNRISE_MINUTE_OPTIONS } ?: 0
    )

    private fun readDevices(): List<DeviceSettings> {
        val saved = preferences.getString("devices", null) ?: return listOf(preferences.readLegacyDevice())
        return try {
            DeviceSettingsJson.read(saved).ifEmpty { listOf(DeviceSettings()) }
        } catch (_: JSONException) {
            Log.w("WledAlarmSettings", "Saved controller list could not be read")
            listOf(DeviceSettings())
        }
    }

    fun save(settings: AppSettings) {
        preferences.edit()
            .putString("devices", DeviceSettingsJson.write(settings.devices))
            .remove("address")
            .remove("brightness")
            .remove("preset_id")
            .putBoolean("enabled", settings.isEnabled)
            .putInt("sunrise_minutes", settings.sunriseMinutes)
            .apply()
    }

    fun diagnostics(): DiagnosticLog = DiagnosticLog(
        lastEvent = preferences.getString("last_event", "").orEmpty(),
        lastResult = preferences.getString("last_result", "").orEmpty(),
        lastSunrise = preferences.getString("last_sunrise", "").orEmpty()
    )

    fun observe(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        preferences.registerOnSharedPreferenceChangeListener(listener)
    }

    fun stopObserving(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        preferences.unregisterOnSharedPreferenceChangeListener(listener)
    }

    fun recordEvent(value: String) {
        preferences.edit().putString("last_event", value).apply()
    }

    fun recordSunrise(value: String) {
        preferences.edit().putString("last_sunrise", value).apply()
    }

    fun recordResult(value: String) {
        preferences.edit().putString("last_result", value).apply()
    }

    @Synchronized
    fun claimEvent(key: String, nowMillis: Long): Boolean {
        val previousKey = preferences.getString("claimed_key", null)
        val previousTime = preferences.getLong("claimed_time", 0)
        if (previousKey == key && nowMillis - previousTime in 0..DUPLICATE_WINDOW_MILLIS) return false
        return preferences.edit().putString("claimed_key", key).putLong("claimed_time", nowMillis).commit()
    }
}

private fun SharedPreferences.readLegacyDevice(): DeviceSettings = DeviceSettings(
    address = getString("address", "").orEmpty(),
    brightness = getInt("brightness", DEFAULT_BRIGHTNESS).coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS),
    presetId = getInt("preset_id", 0).takeIf { it in WledPreset.ID_RANGE }
)
