package dev.wledalarm.automation

import dev.wledalarm.alarm.AlarmSignal
import dev.wledalarm.alarm.SamsungAlarmClassifier
import dev.wledalarm.settings.AppSettings
import dev.wledalarm.settings.DeviceSettings
import dev.wledalarm.wled.WledResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationTest {
    private val signal = AlarmSignal(SamsungAlarmClassifier.SAMSUNG_CLOCK, "alarm-1", "alarm", true, true, 1_000)

    private class FakePort : AutomationPort {
        var current = AppSettings(listOf(DeviceSettings("192.168.1.5")), true)
        var calls = 0
        var activationTargets = emptyList<ActivationTarget>()
        var unavailableDevice: Int? = null
        val claimed = mutableSetOf<String>()
        override fun settings(): AppSettings = current
        override fun claim(key: String, nowMillis: Long): Boolean = claimed.add(key)
        override suspend fun activate(targets: List<ActivationTarget>): List<DeviceActivation> {
            calls++
            activationTargets = targets
            return targets.map {
                val result = if (it.number == unavailableDevice) WledResult.Failure("Offline") else WledResult.Success
                DeviceActivation(it.number, result)
            }
        }
    }

    @Test fun activatesOnceForRepeatedSignal() = runBlocking {
        val port = FakePort()
        val automation = Automation(port)
        val expected = AutomationOutcome.Executed(listOf(DeviceActivation(1, WledResult.Success)))
        assertEquals(expected, automation.handle(signal, 1_000))
        assertEquals(AutomationOutcome.Duplicate, automation.handle(signal, 1_001))
        assertEquals(1, port.calls)
    }

    @Test fun disabledSyncDoesNotClaimOrSend() = runBlocking {
        val port = FakePort().apply { current = current.copy(isEnabled = false) }
        assertEquals(AutomationOutcome.Disabled, Automation(port).handle(signal, 1_000))
        assertTrue(port.claimed.isEmpty())
        assertEquals(0, port.calls)
    }

    @Test fun invalidAddressDoesNotSend() = runBlocking {
        val port = FakePort().apply { current = current.copy(devices = listOf(DeviceSettings("example.com"))) }
        assertEquals(AutomationOutcome.InvalidAddress, Automation(port).handle(signal, 1_000))
        assertEquals(0, port.calls)
    }

    @Test fun staleAlarmDoesNotClaimOrSend() = runBlocking {
        val port = FakePort()
        assertEquals(AutomationOutcome.Stale, Automation(port).handle(signal, 30_000))
        assertTrue(port.claimed.isEmpty())
        assertEquals(0, port.calls)
    }

    @Test fun activatesSeveralDevicesWithTheirOwnSettingsAndReturnsIndividualResults() = runBlocking {
        val first = DeviceSettings("192.168.1.5", brightness = 50)
        val second = DeviceSettings("192.168.1.6", presetId = 7)
        val port = FakePort().apply {
            current = AppSettings(listOf(first, second), isEnabled = true)
            unavailableDevice = 1
        }
        val outcome = Automation(port).handle(signal, 1_000)
        val expected =
            listOf(DeviceActivation(1, WledResult.Failure("Offline")), DeviceActivation(2, WledResult.Success))
        assertEquals(AutomationOutcome.Executed(expected), outcome)
        assertEquals(listOf(first, second), port.activationTargets.map { it.settings })
    }

    @Test fun skipsDuplicateAndUnconfiguredDevices() = runBlocking {
        val port = FakePort().apply {
            current = AppSettings(
                listOf(DeviceSettings("wled.local"), DeviceSettings(), DeviceSettings("http://WLED.local/")),
                isEnabled = true
            )
        }
        Automation(port).handle(signal, 1_000)
        assertEquals(listOf(1), port.activationTargets.map { it.number })
    }
}
