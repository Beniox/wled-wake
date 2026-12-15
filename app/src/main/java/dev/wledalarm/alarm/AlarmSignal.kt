package dev.wledalarm.alarm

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

object SamsungAlarmClassifier {
    const val SAMSUNG_CLOCK = "com.sec.android.app.clockpackage"
    const val ALARM_CATEGORY = "alarm"
    private const val FIRING_CHANNEL = "notification_channel_firing_alarm_and_timer_in_dex"
    private const val ALARM_GROUP = "ALARM_GROUP_KEY"

    fun classify(signal: AlarmSignal): AlarmClassification = if (
        signal.packageName == SAMSUNG_CLOCK &&
        signal.category == ALARM_CATEGORY &&
        hasRingingMetadata(signal)
    ) {
        AlarmClassification.RINGING_CANDIDATE
    } else {
        AlarmClassification.OTHER
    }

    private fun hasRingingMetadata(signal: AlarmSignal): Boolean =
        signal.hasFullScreenIntent || matchesFiringAlarm(signal)

    private fun matchesFiringAlarm(signal: AlarmSignal): Boolean =
        signal.isOngoing && signal.channelId == FIRING_CHANNEL && signal.notificationGroup == ALARM_GROUP
}
