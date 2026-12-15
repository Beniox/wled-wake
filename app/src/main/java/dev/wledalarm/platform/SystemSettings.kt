package dev.wledalarm.platform

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/** Opens the Android settings screens this app needs the user to visit. */
class SystemSettings(private val activity: Activity) {
    fun openNotificationAccess() {
        activity.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    fun openAppDetails() {
        activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri()))
    }

    /** "Alarms & reminders" access; it only exists, and is only needed, on Android 12 and newer. */
    fun openExactAlarmAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            activity.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri()))
        }
    }

    private fun packageUri(): Uri = Uri.fromParts("package", activity.packageName, null)
}
