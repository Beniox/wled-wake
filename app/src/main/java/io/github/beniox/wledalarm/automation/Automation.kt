package io.github.beniox.wledalarm.automation

import io.github.beniox.wledalarm.alarm.AlarmClassification
import io.github.beniox.wledalarm.alarm.AlarmClassifier
import io.github.beniox.wledalarm.alarm.AlarmSignal
import io.github.beniox.wledalarm.settings.AppSettings
import io.github.beniox.wledalarm.settings.DeviceSettings
import io.github.beniox.wledalarm.settings.LightOutcome
import io.github.beniox.wledalarm.settings.RunRecord
import io.github.beniox.wledalarm.settings.RunStatus
import io.github.beniox.wledalarm.wled.DeviceAddress
import io.github.beniox.wledalarm.wled.WledResult

interface AutomationPort {
    fun settings(): AppSettings
    fun claim(key: String, nowMillis: Long): Boolean
    suspend fun activate(targets: List<ActivationTarget>): List<DeviceActivation>
}

data class ActivationTarget(val address: DeviceAddress, val settings: DeviceSettings)
data class DeviceActivation(val address: DeviceAddress, val result: WledResult)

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
            AlarmClassifier.classify(signal, settings.alarmApps) != AlarmClassification.RINGING_CANDIDATE ->
                AutomationOutcome.Ignored
            !settings.isEnabled -> AutomationOutcome.Disabled
            targets.isEmpty() -> AutomationOutcome.InvalidAddress
            nowMillis - signal.postedAtMillis > MAX_EVENT_AGE_MILLIS -> AutomationOutcome.Stale
            !port.claim(signal.notificationKey, nowMillis) -> AutomationOutcome.Duplicate
            else -> AutomationOutcome.Executed(port.activate(targets))
        }
    }

    private fun targetsFor(settings: AppSettings): List<ActivationTarget> = settings.devices
        .mapNotNull { device -> DeviceAddress.parse(device.address)?.let { ActivationTarget(it, device) } }
        .distinctBy { it.address }
}

/** The Diagnostics record for an outcome; null for notifications that were not an alarm worth recording. */
fun AutomationOutcome.toRunRecord(atMillis: Long, detail: String): RunRecord? {
    val status = when (this) {
        AutomationOutcome.Ignored, AutomationOutcome.Duplicate -> return null
        AutomationOutcome.Disabled -> RunStatus.SYNC_OFF
        AutomationOutcome.InvalidAddress -> RunStatus.NO_LIGHT
        AutomationOutcome.Stale -> RunStatus.TOO_LATE
        is AutomationOutcome.Executed -> RunStatus.SENT
    }
    val lights = (this as? AutomationOutcome.Executed)?.devices.orEmpty().map { it.address.toOutcome(it.result) }
    return RunRecord(atMillis, status, lights, detail)
}

fun DeviceAddress.toOutcome(result: WledResult): LightOutcome = LightOutcome(
    address = host,
    failure = when (result) {
        WledResult.Success -> null
        is WledResult.Failure -> result.kind
    }
)
