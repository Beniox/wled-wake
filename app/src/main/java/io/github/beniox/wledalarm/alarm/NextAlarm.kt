package io.github.beniox.wledalarm.alarm

import android.app.AlarmManager
import android.content.Context

data class NextAlarm(val triggerAtMillis: Long) {
    companion object {
        /**
         * Android reports only the single next alarm clock of any app. It is used only when one of the
         * selected alarm apps created it, because other alarms do not turn on the lights. An unknown creator
         * is never attributed to a selected app.
         */
        fun fromSystem(triggerAtMillis: Long, creatorPackage: String?, alarmApps: Set<String>): NextAlarm? =
            NextAlarm(triggerAtMillis).takeIf { creatorPackage != null && creatorPackage in alarmApps }
    }
}

/** Reads the next scheduled alarm. This is a schedule, not proof that the alarm will ring or be detected. */
class NextAlarmReader(context: Context) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun read(alarmApps: Set<String>): NextAlarm? {
        val info = alarmManager.nextAlarmClock ?: return null
        return NextAlarm.fromSystem(info.triggerTime, info.showIntent?.creatorPackage, alarmApps)
    }
}
