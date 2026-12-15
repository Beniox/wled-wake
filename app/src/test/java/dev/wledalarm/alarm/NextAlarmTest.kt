package dev.wledalarm.alarm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NextAlarmTest {
    @Test
    fun keepsAlarmCreatedBySamsungClock() {
        val alarm = NextAlarm.fromSystem(1_000L, SamsungAlarmClassifier.SAMSUNG_CLOCK)

        assertEquals(NextAlarm(1_000L), alarm)
    }

    @Test
    fun ignoresAlarmFromAnotherApp() {
        assertNull(NextAlarm.fromSystem(1_000L, "com.google.android.deskclock"))
    }

    @Test
    fun ignoresAlarmWithUnknownCreator() {
        assertNull(NextAlarm.fromSystem(1_000L, null))
    }
}
