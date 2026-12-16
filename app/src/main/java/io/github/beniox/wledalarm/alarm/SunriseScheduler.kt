package io.github.beniox.wledalarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import io.github.beniox.wledalarm.automation.SunrisePlan
import io.github.beniox.wledalarm.automation.SunrisePlanner
import io.github.beniox.wledalarm.settings.SettingsStore

/**
 * Keeps exactly one exact timer for the next sunrise. Every call re-plans from the stored settings and
 * the current next alarm, so calling it after any change (settings, alarm, reboot, time zone) is safe.
 */
class SunriseScheduler(context: Context) {
    private val context = context.applicationContext
    private val alarmManager = this.context.getSystemService(AlarmManager::class.java)

    /** Exact timing needs the user-granted "Alarms & reminders" access on Android 12 and newer. */
    fun canScheduleExact(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        alarmManager.canScheduleExactAlarms()

    /** Schedules or cancels the sunrise timer and returns the plan that is now active, if any. */
    fun update(): SunrisePlan? {
        val now = System.currentTimeMillis()
        val settings = SettingsStore(context).read()
        val plan = SunrisePlanner.plan(settings, NextAlarmReader(context).read(settings.alarmApps), now)
            ?.takeIf { canScheduleExact() }
        if (plan == null) {
            alarmManager.cancel(startIntent(alarmAtMillis = 0))
        } else {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                plan.startAtMillis,
                startIntent(plan.alarmAtMillis)
            )
        }
        return plan
    }

    // Extras do not affect PendingIntent identity, so one request code always replaces the previous timer.
    private fun startIntent(alarmAtMillis: Long): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, SunriseReceiver::class.java)
            .setAction(SunriseReceiver.ACTION_START)
            .putExtra(SunriseReceiver.EXTRA_ALARM_AT, alarmAtMillis),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private companion object {
        const val REQUEST_CODE = 1
    }
}
