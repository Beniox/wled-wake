package io.github.beniox.wledalarm.settings

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import io.github.beniox.wledalarm.wled.WledPreset
import org.json.JSONException

/** The part of [SettingsStore] that edits configuration, so editing logic can be tested without Android. */
interface SettingsStorage {
    fun read(): AppSettings
    fun save(settings: AppSettings)
}

class SettingsStore(context: Context) : SettingsStorage {
    private companion object {
        const val DUPLICATE_WINDOW_MILLIS = 120_000L
    }
    private val preferences = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    override fun read(): AppSettings = AppSettings(
        devices = readDevices(),
        isEnabled = preferences.getBoolean("enabled", false),
        sunriseMinutes = preferences.getInt("sunrise_minutes", 0)
            .takeIf { it in AppSettings.SUNRISE_MINUTE_OPTIONS } ?: 0,
        // getStringSet returns a set owned by SharedPreferences, so it is copied before use.
        alarmApps = preferences.getStringSet("alarm_apps", null)?.toSet() ?: AppSettings.DEFAULT_ALARM_APPS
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

    override fun save(settings: AppSettings) {
        preferences.edit()
            .putString("devices", DeviceSettingsJson.write(settings.devices))
            .remove("address")
            .remove("brightness")
            .remove("preset_id")
            .putBoolean("enabled", settings.isEnabled)
            .putInt("sunrise_minutes", settings.sunriseMinutes)
            .putStringSet("alarm_apps", settings.alarmApps)
            .apply()
    }

    fun diagnostics(): DiagnosticLog = DiagnosticLog(
        lastEvent = preferences.getString("last_event", "").orEmpty(),
        lastAlarm = RunRecordJson.read(preferences.getString("last_alarm", null)),
        lastSunrise = RunRecordJson.read(preferences.getString("last_sunrise_run", null))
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

    fun recordSunrise(record: RunRecord) {
        preferences.edit().putString("last_sunrise_run", RunRecordJson.write(record)).remove("last_sunrise").apply()
    }

    fun recordAlarm(record: RunRecord) {
        preferences.edit().putString("last_alarm", RunRecordJson.write(record)).remove("last_result").apply()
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
