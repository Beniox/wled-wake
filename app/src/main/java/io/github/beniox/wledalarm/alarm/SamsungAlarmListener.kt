package io.github.beniox.wledalarm.alarm

import android.app.Notification
import android.os.PowerManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import io.github.beniox.wledalarm.automation.ActivationTarget
import io.github.beniox.wledalarm.automation.Automation
import io.github.beniox.wledalarm.automation.AutomationPort
import io.github.beniox.wledalarm.automation.DeviceActivation
import io.github.beniox.wledalarm.automation.activateAlarmLight
import io.github.beniox.wledalarm.automation.toRunRecord
import io.github.beniox.wledalarm.settings.AppSettings
import io.github.beniox.wledalarm.settings.RunRecord
import io.github.beniox.wledalarm.settings.RunStatus
import io.github.beniox.wledalarm.settings.SettingsStore
import io.github.beniox.wledalarm.wled.WledClient
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Watches the notifications of the alarm apps the user selected; everything else is dropped unread.
 * The class keeps its original name because Android grants notification access to this exact component:
 * renaming it would silently revoke the user's access.
 */
class SamsungAlarmListener : NotificationListenerService() {
    private companion object {
        const val WLED_WAKE_TIMEOUT_MILLIS = 8_000L
        const val LOG_TAG = "WledAlarmListener"
    }

    // An unexpected error must not crash the listener process; it is recorded so Diagnostics can show it.
    // Cancellation never reaches this handler.
    private val crashHandler = CoroutineExceptionHandler { _, error ->
        Log.e(LOG_TAG, "Alarm handling failed", error)
        val record = RunRecord(System.currentTimeMillis(), RunStatus.CRASHED, detail = error.javaClass.simpleName)
        SettingsStore(applicationContext).recordAlarm(record)
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + crashHandler)
    private val eventMutex = Mutex()

    // Android may deliver NEXT_ALARM_CLOCK_CHANGED only to runtime receivers, so alarm app activity
    // seen here also re-plans the sunrise, e.g. after an alarm is dismissed. This only reads local state.
    override fun onListenerConnected() {
        SunriseScheduler(this).update()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (isSelectedAlarmApp(sbn)) SunriseScheduler(this).update()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!isSelectedAlarmApp(sbn)) return
        val notification = sbn.notification
        val signal = AlarmSignal(
            packageName = sbn.packageName,
            notificationKey = sbn.key,
            category = notification.category,
            hasFullScreenIntent = notification.fullScreenIntent != null,
            isOngoing = notification.flags and Notification.FLAG_ONGOING_EVENT != 0,
            postedAtMillis = sbn.postTime,
            channelId = notification.channelId,
            notificationGroup = notification.group
        )
        scope.launch { eventMutex.withLock { process(signal) } }
    }

    private suspend fun process(signal: AlarmSignal) {
        val store = SettingsStore(applicationContext)
        val stamp = DateFormat.getDateTimeInstance().format(Date(signal.postedAtMillis))
        val category = signal.category ?: "none"
        val metadata = "category=$category fullScreen=${signal.hasFullScreenIntent} ongoing=${signal.isOngoing}"
        val source = "app=${signal.packageName} channel=${signal.channelId} group=${signal.notificationGroup}"
        store.recordEvent("$stamp $metadata $source")
        val power = getSystemService(PowerManager::class.java)
        val powerState = "interactive=${power.isInteractive} idle=${power.isDeviceIdleMode}"
        val port = object : AutomationPort {
            override fun settings(): AppSettings = store.read()
            override fun claim(key: String, nowMillis: Long): Boolean = store.claimEvent(key, nowMillis)
            override suspend fun activate(targets: List<ActivationTarget>): List<DeviceActivation> {
                store.recordAlarm(RunRecord(signal.postedAtMillis, RunStatus.SENDING, detail = powerState))
                return activateWled(power, targets)
            }
        }
        val outcome = Automation(port).handle(signal, System.currentTimeMillis())
        outcome.toRunRecord(signal.postedAtMillis, powerState)?.let(store::recordAlarm)
    }

    private fun isSelectedAlarmApp(sbn: StatusBarNotification): Boolean =
        sbn.packageName in SettingsStore(applicationContext).read().alarmApps

    private suspend fun activateWled(power: PowerManager, targets: List<ActivationTarget>): List<DeviceActivation> {
        val wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "wledalarm:activate")
        wakeLock.acquire(WLED_WAKE_TIMEOUT_MILLIS)
        return try {
            coroutineScope { targets.map { target -> async { sendCommand(target) } }.awaitAll() }
        } finally {
            wakeLock.release()
        }
    }

    private suspend fun sendCommand(target: ActivationTarget): DeviceActivation =
        DeviceActivation(target.address, activateAlarmLight(WledClient(), target.address, target.settings))

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
