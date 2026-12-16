package io.github.beniox.wledalarm.automation

import io.github.beniox.wledalarm.alarm.NextAlarm
import io.github.beniox.wledalarm.settings.AppSettings
import io.github.beniox.wledalarm.wled.DeviceAddress

data class SunrisePlan(val alarmAtMillis: Long, val startAtMillis: Long)

object SunrisePlanner {
    private const val MINUTE_MILLIS = 60_000L

    /**
     * Plans the sunrise for the next alarm of a selected alarm app. A start time already in the past is not planned, so
     * enabling a sunrise shortly before an alarm, or a snooze, never starts the light unexpectedly.
     */
    fun plan(settings: AppSettings, alarm: NextAlarm?, nowMillis: Long): SunrisePlan? {
        val hasLight = settings.devices.any { DeviceAddress.parse(it.address) != null }
        val startAt = alarm?.let { it.triggerAtMillis - settings.sunriseMinutes * MINUTE_MILLIS }
        return when {
            !settings.isEnabled || settings.sunriseMinutes <= 0 || !hasLight -> null
            alarm == null || startAt == null || startAt <= nowMillis -> null
            else -> SunrisePlan(alarm.triggerAtMillis, startAt)
        }
    }

    /**
     * Minutes the sunrise should run when its timer fires, or null when it must not start: the alarm moved,
     * was removed, sync was switched off, or less than a minute is left. A late timer gets a shorter
     * sunrise so the light still reaches full brightness when the alarm rings, never after it.
     */
    fun minutesAtStart(settings: AppSettings, plannedAlarmAt: Long, alarm: NextAlarm?, nowMillis: Long): Int? {
        val remaining = ((plannedAlarmAt - nowMillis + MINUTE_MILLIS / 2) / MINUTE_MILLIS).toInt()
        val isStillValid = settings.isEnabled && settings.sunriseMinutes > 0 && alarm?.triggerAtMillis == plannedAlarmAt
        return remaining.coerceAtMost(settings.sunriseMinutes).takeIf { isStillValid && it >= 1 }
    }
}
