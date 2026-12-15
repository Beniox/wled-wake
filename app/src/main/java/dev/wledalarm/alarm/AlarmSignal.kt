package dev.wledalarm.alarm

data class AlarmSignal(
    val packageName: String,
    val notificationKey: String,
    val category: String?,
    val hasFullScreenIntent: Boolean,
    val isOngoing: Boolean,
    val postedAtMillis: Long
)

enum class AlarmClassification { RINGING_CANDIDATE, OTHER }

object SamsungAlarmClassifier {
    const val SAMSUNG_CLOCK = "com.sec.android.app.clockpackage"
    const val ALARM_CATEGORY = "alarm"

    fun classify(signal: AlarmSignal): AlarmClassification = if (
        signal.packageName == SAMSUNG_CLOCK &&
        signal.category == ALARM_CATEGORY &&
        signal.hasFullScreenIntent
    ) {
        AlarmClassification.RINGING_CANDIDATE
    } else {
        AlarmClassification.OTHER
    }
}
