package dev.wledalarm.automation

import dev.wledalarm.alarm.AlarmClassification
import dev.wledalarm.alarm.AlarmSignal
import dev.wledalarm.alarm.SamsungAlarmClassifier
import dev.wledalarm.settings.AppSettings
import dev.wledalarm.wled.DeviceAddress
import dev.wledalarm.wled.WledResult

interface AutomationPort {
    fun settings(): AppSettings
    fun claim(key: String, nowMillis: Long): Boolean
    fun activate(address: DeviceAddress, brightness: Int): WledResult
}

sealed interface AutomationOutcome {
    data object Ignored : AutomationOutcome
    data object Disabled : AutomationOutcome
    data object Duplicate : AutomationOutcome
    data object InvalidAddress : AutomationOutcome
    data class Executed(val result: WledResult) : AutomationOutcome
}

class Automation(private val port: AutomationPort) {
    fun handle(signal: AlarmSignal, nowMillis: Long): AutomationOutcome {
        val settings = port.settings()
        val address = DeviceAddress.parse(settings.address)
        return when {
            SamsungAlarmClassifier.classify(signal) != AlarmClassification.RINGING_CANDIDATE ->
                AutomationOutcome.Ignored
            !settings.isEnabled -> AutomationOutcome.Disabled
            address == null -> AutomationOutcome.InvalidAddress
            !port.claim(signal.notificationKey, nowMillis) -> AutomationOutcome.Duplicate
            else -> AutomationOutcome.Executed(port.activate(address, settings.brightness))
        }
    }
}
