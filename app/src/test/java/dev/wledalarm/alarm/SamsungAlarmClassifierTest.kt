package dev.wledalarm.alarm

import org.junit.Assert.assertEquals
import org.junit.Test

class SamsungAlarmClassifierTest {
    private val ringing = AlarmSignal(
        SamsungAlarmClassifier.SAMSUNG_CLOCK,
        "key",
        SamsungAlarmClassifier.ALARM_CATEGORY,
        true,
        true,
        1_000
    )

    @Test fun acceptsSamsungAlarmWithFullScreenIntent() {
        assertEquals(AlarmClassification.RINGING_CANDIDATE, SamsungAlarmClassifier.classify(ringing))
    }

    @Test fun rejectsUpcomingAlarmWithoutFullScreenIntent() {
        val upcoming = ringing.copy(hasFullScreenIntent = false)
        assertEquals(AlarmClassification.OTHER, SamsungAlarmClassifier.classify(upcoming))
    }

    @Test fun rejectsTimerAndOtherPackages() {
        assertEquals(AlarmClassification.OTHER, SamsungAlarmClassifier.classify(ringing.copy(category = "timer")))
        assertEquals(AlarmClassification.OTHER, SamsungAlarmClassifier.classify(ringing.copy(packageName = "other")))
    }
}
