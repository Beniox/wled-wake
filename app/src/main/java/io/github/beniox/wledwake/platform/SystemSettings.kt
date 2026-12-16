package io.github.beniox.wledwake.platform

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import io.github.beniox.wledwake.alarm.AlarmNotificationListener

/** Opens the Android settings screens this app needs the user to visit. */
class SystemSettings(private val activity: Activity) {
    private val listener get() = ComponentName(activity, AlarmNotificationListener::class.java).flattenToString()

    /**
     * Opens this app's own notification access switch (Android 11+). Older versions, and devices without
     * that page, get the list of all apps, where the app's row is highlighted if the Settings app supports it.
     * The list "may not exist" per the Settings docs, so App info is the last resort.
     */
    fun openNotificationAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listener)
            if (tryStart(detail)) return
        }
        if (!tryStart(notificationAccessList())) openAppDetails()
    }

    /** The highlight extras are an AOSP Settings convention, not public API; Settings apps may ignore them. */
    private fun notificationAccessList(): Intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        .putExtra(FRAGMENT_ARGS_KEY, listener)
        .putExtra(SHOW_FRAGMENT_ARGS, Bundle().apply { putString(FRAGMENT_ARGS_KEY, listener) })

    fun openAppDetails() {
        activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri()))
    }

    /** "Alarms & reminders" access; it only exists, and is only needed, on Android 12 and newer. */
    fun openExactAlarmAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            activity.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri()))
        }
    }

    /** True when the user set the app's battery use to Unrestricted, which exempts it from battery optimization. */
    fun isBatteryUnrestricted(): Boolean =
        activity.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(activity.packageName)

    private fun tryStart(intent: Intent): Boolean = try {
        activity.startActivity(intent)
        true
    } catch (error: ActivityNotFoundException) {
        Log.w("SystemSettings", "Settings page not available", error)
        false
    }

    private fun packageUri(): Uri = Uri.fromParts("package", activity.packageName, null)

    private companion object {
        const val FRAGMENT_ARGS_KEY = ":settings:fragment_args_key"
        const val SHOW_FRAGMENT_ARGS = ":settings:show_fragment_args"
    }
}
