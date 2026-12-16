package io.github.beniox.wledalarm.alarm

import io.github.beniox.wledalarm.settings.AppSettings
import io.github.beniox.wledalarm.settings.GOOGLE_CLOCK_PACKAGE
import io.github.beniox.wledalarm.settings.SAMSUNG_CLOCK_PACKAGE
import org.junit.Assert.assertEquals
import org.junit.Test

class AlarmClassifierTest {
    private val apps = AppSettings.DEFAULT_ALARM_APPS

    private val ringing = AlarmSignal(
        SAMSUNG_CLOCK_PACKAGE,
        "key",
        AlarmClassifier.ALARM_CATEGORY,
        hasFullScreenIntent = true,
        isOngoing = true,
        postedAtMillis = 1_000
    )

    private val galaxyS24Alarm = ringing.copy(
        hasFullScreenIntent = false,
        channelId = "notification_channel_firing_alarm_and_timer_in_dex",
        notificationGroup = "ALARM_GROUP_KEY"
    )

    private fun classify(signal: AlarmSignal, alarmApps: Set<String> = apps) =
        AlarmClassifier.classify(signal, alarmApps)

    @Test fun acceptsSamsungAlarmWithFullScreenIntent() {
        assertEquals(AlarmClassification.RINGING_CANDIDATE, classify(ringing))
    }

    @Test fun rejectsUpcomingAlarmWithoutFullScreenIntent() {
        assertEquals(AlarmClassification.OTHER, classify(ringing.copy(hasFullScreenIntent = false)))
    }

    @Test fun acceptsObservedGalaxyS24AlarmWithoutFullScreenIntent() {
        assertEquals(AlarmClassification.RINGING_CANDIDATE, classify(galaxyS24Alarm))
    }

    @Test fun acceptsAlarmOnTheFiringChannelWithoutDexSuffix() {
        val alarm = galaxyS24Alarm.copy(channelId = "notification_channel_firing_alarm_and_timer")
        assertEquals(AlarmClassification.RINGING_CANDIDATE, classify(alarm))
    }

    @Test fun sharedFiringChannelAloneDoesNotIdentifyAnAlarm() {
        assertEquals(AlarmClassification.OTHER, classify(galaxyS24Alarm.copy(notificationGroup = null)))
    }

    @Test fun alarmGroupOnOtherChannelsDoesNotIdentifyRinging() {
        assertEquals(AlarmClassification.OTHER, classify(galaxyS24Alarm.copy(channelId = "upcoming")))
    }

    @Test fun rejectsTimerCategory() {
        assertEquals(AlarmClassification.OTHER, classify(ringing.copy(category = "timer")))
    }

    @Test fun acceptsRingingAlarmOfAnotherSelectedApp() {
        val google = ringing.copy(packageName = GOOGLE_CLOCK_PACKAGE)
        assertEquals(AlarmClassification.RINGING_CANDIDATE, classify(google))
    }

    @Test fun samsungChannelRuleDoesNotApplyToOtherApps() {
        val lookalike = galaxyS24Alarm.copy(packageName = GOOGLE_CLOCK_PACKAGE)
        assertEquals(AlarmClassification.OTHER, classify(lookalike))
    }

    @Test fun aospRunningAndExpiredTimersAreNotAlarms() {
        val running = ringing.copy(packageName = GOOGLE_CLOCK_PACKAGE, hasFullScreenIntent = false)
        val expired = ringing.copy(packageName = GOOGLE_CLOCK_PACKAGE, category = null)
        assertEquals(AlarmClassification.OTHER, classify(running))
        assertEquals(AlarmClassification.OTHER, classify(expired))
    }

    @Test fun ignoresAppsThatAreNotSelected() {
        assertEquals(AlarmClassification.OTHER, classify(ringing.copy(packageName = "com.example.alarm")))
        assertEquals(AlarmClassification.OTHER, classify(ringing, alarmApps = setOf(GOOGLE_CLOCK_PACKAGE)))
    }

    @Test fun acceptsThirdPartyAppOnceSelected() {
        val thirdParty = ringing.copy(packageName = "com.example.alarm")
        assertEquals(AlarmClassification.RINGING_CANDIDATE, classify(thirdParty, apps + "com.example.alarm"))
    }
}
