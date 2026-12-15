package dev.wledalarm.alarm

import android.app.AlarmManager
import android.content.Context

data class NextAlarm(val triggerAtMillis: Long) {
    companion object {
        /**
         * Android reports only the single next alarm clock of any app. It is shown only when Samsung Clock
         * created it, because alarms from other apps do not turn on the lights. An unknown creator is
         * treated as not Samsung, so the app never displays an alarm it cannot attribute.
         */
        fun fromSystem(triggerAtMillis: Long, creatorPackage: String?): NextAlarm? =
            NextAlarm(triggerAtMillis).takeIf { creatorPackage == SamsungAlarmClassifier.SAMSUNG_CLOCK }
    }
}

/** Reads the next scheduled alarm. This is a schedule, not proof that the alarm will ring or be detected. */
class NextAlarmReader(context: Context) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun read(): NextAlarm? {
        val info = alarmManager.nextAlarmClock ?: return null
        return NextAlarm.fromSystem(info.triggerTime, info.showIntent?.creatorPackage)
    }
}
