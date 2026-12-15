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

    @Test fun acceptsObservedGalaxyS24AlarmWithoutFullScreenIntent() {
        assertEquals(AlarmClassification.RINGING_CANDIDATE, SamsungAlarmClassifier.classify(galaxyS24Alarm))
    }

    @Test fun sharedFiringChannelAloneDoesNotIdentifyAnAlarm() {
        val other = galaxyS24Alarm.copy(notificationGroup = null)
        assertEquals(AlarmClassification.OTHER, SamsungAlarmClassifier.classify(other))
    }

    @Test fun alarmGroupOnOtherChannelsDoesNotIdentifyRinging() {
        val other = galaxyS24Alarm.copy(channelId = "upcoming")
        assertEquals(AlarmClassification.OTHER, SamsungAlarmClassifier.classify(other))
    }

    @Test fun rejectsTimerAndOtherPackages() {
        assertEquals(AlarmClassification.OTHER, SamsungAlarmClassifier.classify(ringing.copy(category = "timer")))
        assertEquals(AlarmClassification.OTHER, SamsungAlarmClassifier.classify(ringing.copy(packageName = "other")))
    }

    private val galaxyS24Alarm = ringing.copy(
        hasFullScreenIntent = false,
        channelId = "notification_channel_firing_alarm_and_timer_in_dex",
        notificationGroup = "ALARM_GROUP_KEY"
    )
}
