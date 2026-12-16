package io.github.beniox.wledalarm.platform

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.provider.AlarmClock

/** An installed app that can set alarms, as offered in the alarm app selection. */
data class AlarmApp(val packageName: String, val label: String)

/**
 * Lists installed clock apps: those that accept Android's standard "set an alarm" request. Package visibility
 * is limited to these apps by the <queries> entry in the manifest; no other installed apps are listed or watched.
 */
class AlarmAppCatalog(context: Context) {
    private val context = context.applicationContext

    fun installed(): List<AlarmApp> {
        val packageManager = context.packageManager
        return queryClockActivities(packageManager)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != context.packageName }
            .map { AlarmApp(it.packageName, packageManager.getApplicationLabel(it).toString()) }
            .sortedBy { it.label.lowercase() }
    }

    private fun queryClockActivities(packageManager: PackageManager): List<ResolveInfo> {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }
    }
}
