package dev.wledalarm.automation

import dev.wledalarm.alarm.AlarmSignal
import dev.wledalarm.alarm.SamsungAlarmClassifier
import dev.wledalarm.settings.AppSettings
import dev.wledalarm.wled.DeviceAddress
import dev.wledalarm.wled.WledResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationTest {
    private val signal = AlarmSignal(SamsungAlarmClassifier.SAMSUNG_CLOCK, "alarm-1", "alarm", true, true, 1_000)

    private class FakePort : AutomationPort {
        var current = AppSettings("192.168.1.5", 128, true)
        var calls = 0
        val claimed = mutableSetOf<String>()
        override fun settings(): AppSettings = current
        override fun claim(key: String, nowMillis: Long): Boolean = claimed.add(key)
        override fun activate(address: DeviceAddress, brightness: Int): WledResult {
            calls++
            return WledResult.Success
        }
    }

    @Test fun activatesOnceForRepeatedSignal() {
        val port = FakePort()
        val automation = Automation(port)
        assertEquals(AutomationOutcome.Executed(WledResult.Success), automation.handle(signal, 1_000))
        assertEquals(AutomationOutcome.Duplicate, automation.handle(signal, 1_001))
        assertEquals(1, port.calls)
    }

    @Test fun disabledSyncDoesNotClaimOrSend() {
        val port = FakePort().apply { current = current.copy(isEnabled = false) }
        assertEquals(AutomationOutcome.Disabled, Automation(port).handle(signal, 1_000))
        assertTrue(port.claimed.isEmpty())
        assertEquals(0, port.calls)
    }

    @Test fun invalidAddressDoesNotSend() {
        val port = FakePort().apply { current = current.copy(address = "example.com") }
        assertEquals(AutomationOutcome.InvalidAddress, Automation(port).handle(signal, 1_000))
        assertEquals(0, port.calls)
    }
}
