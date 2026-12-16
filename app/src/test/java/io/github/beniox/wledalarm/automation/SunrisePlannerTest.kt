package io.github.beniox.wledalarm.automation

import io.github.beniox.wledalarm.alarm.NextAlarm
import io.github.beniox.wledalarm.settings.AppSettings
import io.github.beniox.wledalarm.settings.DeviceSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SunrisePlannerTest {
    private val minute = 60_000L
    private val alarmAt = 1_000 * minute
    private val alarm = NextAlarm(alarmAt)
    private val settings = AppSettings(
        devices = listOf(DeviceSettings("192.168.1.5")),
        isEnabled = true,
        sunriseMinutes = 20
    )

    @Test
    fun startsTheConfiguredMinutesBeforeTheAlarm() {
        val plan = SunrisePlanner.plan(settings, alarm, nowMillis = 0)

        assertEquals(SunrisePlan(alarmAt, alarmAt - 20 * minute), plan)
    }

    @Test
    fun plansNothingWhenSunriseIsOff() {
        assertNull(SunrisePlanner.plan(settings.copy(sunriseMinutes = 0), alarm, nowMillis = 0))
    }

    @Test
    fun plansNothingWhenSyncIsDisabled() {
        assertNull(SunrisePlanner.plan(settings.copy(isEnabled = false), alarm, nowMillis = 0))
    }

    @Test
    fun plansNothingWithoutAValidLight() {
        val noLight = settings.copy(devices = listOf(DeviceSettings("")))

        assertNull(SunrisePlanner.plan(noLight, alarm, nowMillis = 0))
    }

    @Test
    fun plansNothingWithoutAKnownAlarm() {
        assertNull(SunrisePlanner.plan(settings, alarm = null, nowMillis = 0))
    }

    @Test
    fun plansNothingWhenTheStartTimeHasPassed() {
        assertNull(SunrisePlanner.plan(settings, alarm, nowMillis = alarmAt - 10 * minute))
    }

    @Test
    fun runsTheFullLengthWhenStartedOnTime() {
        val minutes = SunrisePlanner.minutesAtStart(settings, alarmAt, alarm, nowMillis = alarmAt - 20 * minute + 40)

        assertEquals(20, minutes)
    }

    @Test
    fun shortensALateSunriseSoItEndsAtTheAlarm() {
        val minutes = SunrisePlanner.minutesAtStart(settings, alarmAt, alarm, nowMillis = alarmAt - 7 * minute)

        assertEquals(7, minutes)
    }

    @Test
    fun skipsWhenTheAlarmChanged() {
        val moved = NextAlarm(alarmAt + 30 * minute)

        assertNull(SunrisePlanner.minutesAtStart(settings, alarmAt, moved, nowMillis = alarmAt - 20 * minute))
    }

    @Test
    fun skipsWhenSyncWasSwitchedOff() {
        val disabled = settings.copy(isEnabled = false)

        assertNull(SunrisePlanner.minutesAtStart(disabled, alarmAt, alarm, nowMillis = alarmAt - 20 * minute))
    }

    @Test
    fun skipsWhenLessThanAMinuteIsLeft() {
        assertNull(SunrisePlanner.minutesAtStart(settings, alarmAt, alarm, nowMillis = alarmAt - 20_000))
    }
}
