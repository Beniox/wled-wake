package io.github.beniox.wledalarm.automation

import io.github.beniox.wledalarm.alarm.AlarmSignal
import io.github.beniox.wledalarm.settings.AppSettings
import io.github.beniox.wledalarm.settings.DeviceSettings
import io.github.beniox.wledalarm.settings.LightOutcome
import io.github.beniox.wledalarm.settings.RunRecord
import io.github.beniox.wledalarm.settings.RunStatus
import io.github.beniox.wledalarm.settings.SAMSUNG_CLOCK_PACKAGE
import io.github.beniox.wledalarm.wled.DeviceAddress
import io.github.beniox.wledalarm.wled.WledFailure
import io.github.beniox.wledalarm.wled.WledResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationTest {
    private val first = address("192.168.1.5")
    private val second = address("192.168.1.6")
    private val signal = AlarmSignal(SAMSUNG_CLOCK_PACKAGE, "alarm-1", "alarm", true, true, 1_000)

    private class FakePort : AutomationPort {
        var current = AppSettings(listOf(DeviceSettings("192.168.1.5")), true)
        var calls = 0
        var activationTargets = emptyList<ActivationTarget>()
        var unavailableDevice: DeviceAddress? = null
        val claimed = mutableSetOf<String>()
        override fun settings(): AppSettings = current
        override fun claim(key: String, nowMillis: Long): Boolean = claimed.add(key)
        override suspend fun activate(targets: List<ActivationTarget>): List<DeviceActivation> {
            calls++
            activationTargets = targets
            return targets.map {
                val result = if (it.address == unavailableDevice) OFFLINE else WledResult.Success
                DeviceActivation(it.address, result)
            }
        }
    }

    @Test fun activatesOnceForRepeatedSignal() = runBlocking {
        val port = FakePort()
        val automation = Automation(port)
        val expected = AutomationOutcome.Executed(listOf(DeviceActivation(first, WledResult.Success)))
        assertEquals(expected, automation.handle(signal, 1_000))
        assertEquals(AutomationOutcome.Duplicate, automation.handle(signal, 1_001))
        assertEquals(1, port.calls)
    }

    @Test fun alarmFromAnUnselectedAppIsIgnored() = runBlocking {
        val port = FakePort().apply { current = current.copy(alarmApps = setOf("com.example.alarm")) }
        assertEquals(AutomationOutcome.Ignored, Automation(port).handle(signal, 1_000))
        assertEquals(0, port.calls)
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
        val firstSettings = DeviceSettings(first.host, brightness = 50)
        val secondSettings = DeviceSettings(second.host, presetId = 7)
        val port = FakePort().apply {
            current = AppSettings(listOf(firstSettings, secondSettings), isEnabled = true)
            unavailableDevice = first
        }
        val outcome = Automation(port).handle(signal, 1_000)
        val expected = listOf(DeviceActivation(first, OFFLINE), DeviceActivation(second, WledResult.Success))
        assertEquals(AutomationOutcome.Executed(expected), outcome)
        assertEquals(listOf(firstSettings, secondSettings), port.activationTargets.map { it.settings })
    }

    @Test fun skipsDuplicateAndUnconfiguredDevices() = runBlocking {
        val port = FakePort().apply {
            current = AppSettings(
                listOf(DeviceSettings("wled.local"), DeviceSettings(), DeviceSettings("http://WLED.local/")),
                isEnabled = true
            )
        }
        Automation(port).handle(signal, 1_000)
        assertEquals(listOf("wled.local"), port.activationTargets.map { it.address.host })
    }

    @Test fun executedOutcomeRecordsEachLightWithItsFailureKind() {
        val outcome = AutomationOutcome.Executed(
            listOf(DeviceActivation(first, OFFLINE), DeviceActivation(second, WledResult.Success))
        )
        val expected = RunRecord(
            atMillis = 5,
            status = RunStatus.SENT,
            lights = listOf(LightOutcome(first.host, WledFailure.UNREACHABLE), LightOutcome(second.host, null)),
            detail = "idle=false"
        )
        assertEquals(expected, outcome.toRunRecord(5, "idle=false"))
    }

    @Test fun ignoredAndDuplicateOutcomesAreNotRecorded() {
        assertNull(AutomationOutcome.Ignored.toRunRecord(5, ""))
        assertNull(AutomationOutcome.Duplicate.toRunRecord(5, ""))
    }

    @Test fun disabledSyncIsRecordedWithoutLights() {
        assertEquals(RunRecord(5, RunStatus.SYNC_OFF), AutomationOutcome.Disabled.toRunRecord(5, ""))
    }

    private fun address(host: String): DeviceAddress = requireNotNull(DeviceAddress.parse(host))

    private companion object {
        val OFFLINE = WledResult.Failure(WledFailure.UNREACHABLE)
    }
}
