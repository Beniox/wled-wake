package io.github.beniox.wledalarm.alarm

import io.github.beniox.wledalarm.settings.SAMSUNG_CLOCK_PACKAGE

data class AlarmSignal(
    val packageName: String,
    val notificationKey: String,
    val category: String?,
    val hasFullScreenIntent: Boolean,
    val isOngoing: Boolean,
    val postedAtMillis: Long,
    val channelId: String? = null,
    val notificationGroup: String? = null
)

enum class AlarmClassification { RINGING_CANDIDATE, OTHER }

/**
 * Decides whether a notification from one of the selected alarm apps is a ringing alarm. Uses metadata only,
 * never notification text.
 */
object AlarmClassifier {
    const val ALARM_CATEGORY = "alarm"

    // Samsung Clock posts the ringing alarm on one of these channels: the "_in_dex" variant was observed on a
    // Galaxy S24, the plain one on a second phone. Timers share the channels but not the alarm group.
    private val SAMSUNG_FIRING_CHANNELS = setOf(
        "notification_channel_firing_alarm_and_timer",
        "notification_channel_firing_alarm_and_timer_in_dex"
    )
    private const val SAMSUNG_ALARM_GROUP = "ALARM_GROUP_KEY"

    /**
     * A ringing alarm is an alarm-category notification that opens full screen. In the AOSP clock this
     * separates it from upcoming and snoozed alarms (event category, not full screen), running timers
     * (alarm category, not full screen) and expired timers (full screen, no category). Samsung Clock may ring
     * without a full-screen intent, so its observed firing channel and group are accepted as well.
     */
    fun classify(signal: AlarmSignal, alarmApps: Set<String>): AlarmClassification = when {
        signal.packageName !in alarmApps || signal.category != ALARM_CATEGORY -> AlarmClassification.OTHER
        signal.hasFullScreenIntent || isSamsungFiringAlarm(signal) -> AlarmClassification.RINGING_CANDIDATE
        else -> AlarmClassification.OTHER
    }

    private fun isSamsungFiringAlarm(signal: AlarmSignal): Boolean = signal.packageName == SAMSUNG_CLOCK_PACKAGE &&
        signal.isOngoing &&
        signal.channelId in SAMSUNG_FIRING_CHANNELS &&
        signal.notificationGroup == SAMSUNG_ALARM_GROUP
}
