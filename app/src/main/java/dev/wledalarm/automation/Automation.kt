package dev.wledalarm.automation

import dev.wledalarm.alarm.AlarmClassification
import dev.wledalarm.alarm.AlarmSignal
import dev.wledalarm.alarm.SamsungAlarmClassifier
import dev.wledalarm.settings.AppSettings
import dev.wledalarm.settings.DeviceSettings
import dev.wledalarm.wled.DeviceAddress
import dev.wledalarm.wled.WledResult

interface AutomationPort {
    fun settings(): AppSettings
    fun claim(key: String, nowMillis: Long): Boolean
    suspend fun activate(targets: List<ActivationTarget>): List<DeviceActivation>
}

data class ActivationTarget(val number: Int, val address: DeviceAddress, val settings: DeviceSettings)
data class DeviceActivation(val number: Int, val result: WledResult)

sealed interface AutomationOutcome {
    data object Ignored : AutomationOutcome
    data object Disabled : AutomationOutcome
    data object Duplicate : AutomationOutcome
    data object InvalidAddress : AutomationOutcome
    data object Stale : AutomationOutcome
    data class Executed(val devices: List<DeviceActivation>) : AutomationOutcome
}

class Automation(private val port: AutomationPort) {
    private companion object {
        const val MAX_EVENT_AGE_MILLIS = 15_000L
    }

    suspend fun handle(signal: AlarmSignal, nowMillis: Long): AutomationOutcome {
        val settings = port.settings()
        val targets = targetsFor(settings)
        return when {
            SamsungAlarmClassifier.classify(signal) != AlarmClassification.RINGING_CANDIDATE ->
                AutomationOutcome.Ignored
            !settings.isEnabled -> AutomationOutcome.Disabled
            targets.isEmpty() -> AutomationOutcome.InvalidAddress
            nowMillis - signal.postedAtMillis > MAX_EVENT_AGE_MILLIS -> AutomationOutcome.Stale
            !port.claim(signal.notificationKey, nowMillis) -> AutomationOutcome.Duplicate
            else -> AutomationOutcome.Executed(port.activate(targets))
        }
    }

    private fun targetsFor(settings: AppSettings): List<ActivationTarget> = settings.devices
        .mapIndexedNotNull { index, device ->
            DeviceAddress.parse(device.address)?.let { address -> ActivationTarget(index + 1, address, device) }
        }
        .distinctBy { it.address }
}
