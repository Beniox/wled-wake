package dev.wledalarm.alarm

import android.app.Notification
import android.os.PowerManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dev.wledalarm.automation.ActivationTarget
import dev.wledalarm.automation.Automation
import dev.wledalarm.automation.AutomationOutcome
import dev.wledalarm.automation.AutomationPort
import dev.wledalarm.automation.DeviceActivation
import dev.wledalarm.automation.activateAlarmLight
import dev.wledalarm.settings.AppSettings
import dev.wledalarm.settings.SettingsStore
import dev.wledalarm.wled.WledClient
import dev.wledalarm.wled.WledResult
import java.text.DateFormat
import java.util.Date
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

class SamsungAlarmListener : NotificationListenerService() {
    private companion object {
        const val WLED_WAKE_TIMEOUT_MILLIS = 8_000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val eventMutex = Mutex()

    // Android may deliver NEXT_ALARM_CLOCK_CHANGED only to runtime receivers, so Samsung Clock activity
    // seen here also re-plans the sunrise, e.g. after an alarm is dismissed. This only reads local state.
    override fun onListenerConnected() {
        SunriseScheduler(this).update()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName == SamsungAlarmClassifier.SAMSUNG_CLOCK) SunriseScheduler(this).update()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != SamsungAlarmClassifier.SAMSUNG_CLOCK) return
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
        store.recordEvent("$stamp $metadata channel=${signal.channelId} group=${signal.notificationGroup}")
        val power = getSystemService(PowerManager::class.java)
        val powerState = "interactive=${power.isInteractive} idle=${power.isDeviceIdleMode}"
        val port = object : AutomationPort {
            override fun settings(): AppSettings = store.read()
            override fun claim(key: String, nowMillis: Long): Boolean = store.claimEvent(key, nowMillis)
            override suspend fun activate(targets: List<ActivationTarget>): List<DeviceActivation> {
                store.recordResult("$stamp WLED request started ($powerState)")
                return activateWled(power, targets)
            }
        }
        val outcome = Automation(port).handle(signal, System.currentTimeMillis())
        if (outcome != AutomationOutcome.Duplicate && outcome != AutomationOutcome.Ignored) {
            store.recordResult("$stamp ${outcome.description()} ($powerState)")
        }
    }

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
        DeviceActivation(target.number, activateAlarmLight(WledClient(), target.address, target.settings))

    private fun AutomationOutcome.description(): String = when (this) {
        AutomationOutcome.Ignored -> "Ignored notification"
        AutomationOutcome.Disabled -> "Sync disabled"
        AutomationOutcome.Duplicate -> "Duplicate event"
        AutomationOutcome.InvalidAddress -> "No valid WLED device address"
        AutomationOutcome.Stale -> "Alarm arrived too late"
        is AutomationOutcome.Executed -> devices.joinToString(separator = "; ") { device ->
            val status = when (val result = device.result) {
                WledResult.Success -> "WLED activated"
                is WledResult.Failure -> "WLED failed: ${result.reason}"
            }
            "Device ${device.number}: $status"
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
