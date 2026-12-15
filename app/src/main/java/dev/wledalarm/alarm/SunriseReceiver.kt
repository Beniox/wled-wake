package dev.wledalarm.alarm

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import dev.wledalarm.automation.SunrisePlanner
import dev.wledalarm.settings.AppSettings
import dev.wledalarm.settings.SettingsStore
import dev.wledalarm.wled.DeviceAddress
import dev.wledalarm.wled.WledClient
import dev.wledalarm.wled.WledResult
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Starts the sunrise when its timer fires, and re-plans it after events that can move or clear the timer.
 * Not exported: the timer intent is explicit, and the listed broadcasts are sent by the system.
 */
class SunriseReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_START -> start(context, intent.getLongExtra(EXTRA_ALARM_AT, -1))
            in RESCHEDULE_ACTIONS -> SunriseScheduler(context).update()
            else -> Unit
        }
    }

    private fun start(context: Context, plannedAlarmAt: Long) {
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                // Stay inside the broadcast time limit; WLED needs one short request per light.
                withTimeoutOrNull(WORK_TIMEOUT_MILLIS) { runSunrise(appContext, plannedAlarmAt) }
                    ?: SettingsStore(appContext).recordSunrise("${stamp()} Sunrise timed out")
            } finally {
                SunriseScheduler(appContext).update()
                pending.finish()
            }
        }
    }

    private suspend fun runSunrise(context: Context, plannedAlarmAt: Long) {
        val store = SettingsStore(context)
        val settings = store.read()
        val now = System.currentTimeMillis()
        val minutes = SunrisePlanner.minutesAtStart(settings, plannedAlarmAt, NextAlarmReader(context).read(), now)
        if (minutes == null) {
            store.recordSunrise("${stamp()} Sunrise skipped: alarm changed or sync off")
            return
        }
        val power = context.getSystemService(PowerManager::class.java)
        val wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "wledalarm:sunrise")
        wakeLock.acquire(WORK_TIMEOUT_MILLIS)
        try {
            store.recordSunrise("${stamp()} Sunrise $minutes min: ${startAll(settings, minutes)}")
        } finally {
            wakeLock.release()
        }
    }

    private suspend fun startAll(settings: AppSettings, minutes: Int): String = coroutineScope {
        settings.devices
            .mapIndexedNotNull { index, device ->
                DeviceAddress.parse(
                    device.address
                )?.let { Triple(index, it, device) }
            }
            .distinctBy { it.second }
            .map { (index, address, device) ->
                async { index to WledClient().startSunrise(address, device.brightness, minutes) }
            }
            .awaitAll()
            .joinToString("; ") { (index, result) -> "Light ${index + 1}: ${result.describe()}" }
    }

    private fun WledResult.describe(): String = when (this) {
        WledResult.Success -> "started"
        is WledResult.Failure -> "failed ($reason)"
    }

    private fun stamp(): String = DateFormat.getDateTimeInstance().format(Date())

    companion object {
        const val ACTION_START = "dev.wledalarm.action.START_SUNRISE"
        const val EXTRA_ALARM_AT = "dev.wledalarm.extra.ALARM_AT"
        private const val WORK_TIMEOUT_MILLIS = 8_000L
        private val RESCHEDULE_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED,
            // AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED (API 31); older versions never send it.
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
        )
    }
}
