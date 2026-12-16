package io.github.beniox.wledalarm.alarm

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.util.Log
import io.github.beniox.wledalarm.automation.SunrisePlanner
import io.github.beniox.wledalarm.automation.toOutcome
import io.github.beniox.wledalarm.settings.AppSettings
import io.github.beniox.wledalarm.settings.LightOutcome
import io.github.beniox.wledalarm.settings.RunRecord
import io.github.beniox.wledalarm.settings.RunStatus
import io.github.beniox.wledalarm.settings.SettingsStore
import io.github.beniox.wledalarm.wled.DeviceAddress
import io.github.beniox.wledalarm.wled.WledClient
import kotlinx.coroutines.CoroutineExceptionHandler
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
        // Records unexpected errors instead of crashing the process. Cancellation never reaches this handler.
        val crashHandler = CoroutineExceptionHandler { _, error ->
            Log.e(LOG_TAG, "Sunrise failed", error)
            SettingsStore(appContext).recordSunrise(record(RunStatus.CRASHED, detail = error.javaClass.simpleName))
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO + crashHandler).launch {
            try {
                // Stay inside the broadcast time limit; WLED needs one short request per light.
                withTimeoutOrNull(WORK_TIMEOUT_MILLIS) { runSunrise(appContext, plannedAlarmAt) }
                    ?: SettingsStore(appContext).recordSunrise(record(RunStatus.TIMED_OUT))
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
        val minutes = SunrisePlanner.minutesAtStart(
            settings,
            plannedAlarmAt,
            NextAlarmReader(context).read(settings.alarmApps),
            now
        )
        if (minutes == null) {
            store.recordSunrise(record(RunStatus.SKIPPED))
            return
        }
        val power = context.getSystemService(PowerManager::class.java)
        val wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "wledalarm:sunrise")
        wakeLock.acquire(WORK_TIMEOUT_MILLIS)
        try {
            store.recordSunrise(record(RunStatus.SENT, startAll(settings, minutes), detail = "$minutes min"))
        } finally {
            wakeLock.release()
        }
    }

    private suspend fun startAll(settings: AppSettings, minutes: Int): List<LightOutcome> = coroutineScope {
        settings.devices
            .mapNotNull { device -> DeviceAddress.parse(device.address)?.let { it to device } }
            .distinctBy { (address, _) -> address }
            .map { (address, device) ->
                async { address.toOutcome(WledClient().startSunrise(address, device.brightness, minutes)) }
            }
            .awaitAll()
    }

    private fun record(status: RunStatus, lights: List<LightOutcome> = emptyList(), detail: String = "") =
        RunRecord(System.currentTimeMillis(), status, lights, detail)

    companion object {
        const val ACTION_START = "io.github.beniox.wledalarm.action.START_SUNRISE"
        const val EXTRA_ALARM_AT = "io.github.beniox.wledalarm.extra.ALARM_AT"
        private const val WORK_TIMEOUT_MILLIS = 8_000L
        private const val LOG_TAG = "WledAlarmSunrise"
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
