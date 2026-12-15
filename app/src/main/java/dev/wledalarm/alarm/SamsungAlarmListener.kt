package dev.wledalarm.alarm

import android.app.Notification
import android.os.PowerManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dev.wledalarm.automation.Automation
import dev.wledalarm.automation.AutomationOutcome
import dev.wledalarm.automation.AutomationPort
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
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SamsungAlarmListener : NotificationListenerService() {
    private companion object {
        const val WLED_WAKE_TIMEOUT_MILLIS = 8_000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val eventMutex = Mutex()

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

    private fun process(signal: AlarmSignal) {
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
            override fun activate(address: DeviceAddress, settings: AppSettings): WledResult {
                store.recordResult("$stamp WLED request started ($powerState)")
                return activateWled(power, address, settings)
            }
        }
        val outcome = Automation(port).handle(signal, System.currentTimeMillis())
        if (outcome != AutomationOutcome.Duplicate && outcome != AutomationOutcome.Ignored) {
            store.recordResult("$stamp ${outcome.description()} ($powerState)")
        }
    }

    private fun activateWled(power: PowerManager, address: DeviceAddress, settings: AppSettings): WledResult {
        val wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "wledalarm:activate")
        wakeLock.acquire(WLED_WAKE_TIMEOUT_MILLIS)
        return try {
            val client = WledClient()
            val presetId = settings.presetId
            if (presetId == null) client.turnOn(address, settings.brightness) else client.applyPreset(address, presetId)
        } finally {
            wakeLock.release()
        }
    }

    private fun AutomationOutcome.description(): String = when (this) {
        AutomationOutcome.Ignored -> "Ignored notification"
        AutomationOutcome.Disabled -> "Sync disabled"
        AutomationOutcome.Duplicate -> "Duplicate event"
        AutomationOutcome.InvalidAddress -> "Invalid device address"
        AutomationOutcome.Stale -> "Alarm arrived too late"
        is AutomationOutcome.Executed -> when (val execution = result) {
            WledResult.Success -> "WLED activated"
            is WledResult.Failure -> "WLED failed: ${execution.reason}"
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
