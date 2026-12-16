package io.github.beniox.wledalarm.alarm

import io.github.beniox.wledalarm.settings.AppSettings
import io.github.beniox.wledalarm.settings.GOOGLE_CLOCK_PACKAGE
import io.github.beniox.wledalarm.settings.SAMSUNG_CLOCK_PACKAGE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NextAlarmTest {
    private val apps = AppSettings.DEFAULT_ALARM_APPS

    @Test
    fun keepsAlarmCreatedByASelectedApp() {
        assertEquals(NextAlarm(1_000L), NextAlarm.fromSystem(1_000L, SAMSUNG_CLOCK_PACKAGE, apps))
        assertEquals(NextAlarm(1_000L), NextAlarm.fromSystem(1_000L, GOOGLE_CLOCK_PACKAGE, apps))
    }

    @Test
    fun ignoresAlarmFromAnAppThatIsNotSelected() {
        assertNull(NextAlarm.fromSystem(1_000L, "com.samsung.android.app.routines", apps))
        assertNull(NextAlarm.fromSystem(1_000L, GOOGLE_CLOCK_PACKAGE, setOf(SAMSUNG_CLOCK_PACKAGE)))
    }

    @Test
    fun ignoresAlarmWithUnknownCreator() {
        assertNull(NextAlarm.fromSystem(1_000L, null, apps))
    }
}
