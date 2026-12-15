package dev.wledalarm.settings

import android.content.Context
import android.content.SharedPreferences
import dev.wledalarm.wled.WledPreset

class SettingsStore(context: Context) {
    private companion object {
        const val DEFAULT_BRIGHTNESS = 128
        const val DUPLICATE_WINDOW_MILLIS = 120_000L
    }
    private val preferences = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun read(): AppSettings = AppSettings(
        address = preferences.getString("address", "").orEmpty(),
        brightness = preferences.getInt("brightness", DEFAULT_BRIGHTNESS),
        isEnabled = preferences.getBoolean("enabled", false),
        presetId = preferences.getInt("preset_id", 0).takeIf { it in WledPreset.ID_RANGE }
    )

    fun save(settings: AppSettings) {
        preferences.edit()
            .putString("address", settings.address)
            .putInt("brightness", settings.brightness)
            .putBoolean("enabled", settings.isEnabled)
            .putInt("preset_id", settings.presetId ?: 0)
            .apply()
    }

    fun lastEvent(): String = preferences.getString("last_event", "").orEmpty()

    fun lastResult(): String = preferences.getString("last_result", "").orEmpty()

    fun observe(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        preferences.registerOnSharedPreferenceChangeListener(listener)
    }

    fun stopObserving(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        preferences.unregisterOnSharedPreferenceChangeListener(listener)
    }

    fun recordEvent(value: String) {
        preferences.edit().putString("last_event", value).apply()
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
