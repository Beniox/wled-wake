package dev.wledalarm.ui

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import dev.wledalarm.alarm.NextAlarm
import dev.wledalarm.alarm.NextAlarmReader
import dev.wledalarm.alarm.SamsungAlarmListener
import dev.wledalarm.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class MainActivity : ComponentActivity() {
    private companion object {
        const val APPEARANCE_KEY = "appearance"
    }

    private val store by lazy { SettingsStore(this) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var permissionGranted by mutableStateOf(false)
    private var lastEvent by mutableStateOf("")
    private var lastResult by mutableStateOf("")
    private var appearance by mutableStateOf(Appearance.SYSTEM)
    private var nextAlarm by mutableStateOf<NextAlarm?>(null)
    private val nextAlarmReader by lazy { NextAlarmReader(this) }
    private val nextAlarmReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            nextAlarm = nextAlarmReader.read()
        }
    }
    private val wledSetup: WledSetup by lazy {
        WledSetup(applicationContext, scope, currentDevice = { editor.device }, onNameFound = editor::nameLight)
    }
    private val editor: DeviceEditor by lazy { DeviceEditor(store) { wledSetup.clearDeviceResults() } }
    private val diagnosticListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> refreshDiagnostics() }
    private val actions by lazy {
        ScreenActions(
            editor = editor,
            onPermissionClick = ::openNotificationAccess,
            onTestClick = wledSetup::testConnection,
            onCheckDevice = wledSetup::checkDevice,
            onDiscover = wledSetup::discover,
            onStopDiscovery = wledSetup::stopDiscovery,
            onLoadPresets = wledSetup::loadPresets,
            onPreview = wledSetup::preview,
            onResolveNames = wledSetup::resolveNames,
            onAppSettings = ::openAppSettings,
            onAppearanceChange = ::changeAppearance
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val savedAppearance = getPreferences(MODE_PRIVATE).getString(APPEARANCE_KEY, null)
        appearance = Appearance.entries.firstOrNull { it.name == savedAppearance } ?: Appearance.SYSTEM
        enableEdgeToEdge()
        refresh()
        setContent {
            WledTheme(appearance, window) {
                val state = ScreenState(
                    settings = editor.settings,
                    selectedDevice = editor.selected,
                    permissionGranted = permissionGranted,
                    lastEvent = lastEvent,
                    lastResult = lastResult,
                    setup = wledSetup.state,
                    appearance = appearance,
                    nextAlarm = nextAlarm
                )
                MainScreen(state, actions)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onStart() {
        super.onStart()
        store.observe(diagnosticListener)
        refreshDiagnostics()
        // Only needed while visible; the alarm automation itself does not depend on this schedule.
        val filter = IntentFilter(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
        ContextCompat.registerReceiver(this, nextAlarmReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStop() {
        wledSetup.stopDiscovery()
        store.stopObserving(diagnosticListener)
        unregisterReceiver(nextAlarmReceiver)
        super.onStop()
    }

    private fun refresh() {
        refreshDiagnostics()
        nextAlarm = nextAlarmReader.read()
        val manager = getSystemService(NotificationManager::class.java)
        val listener = ComponentName(this, SamsungAlarmListener::class.java)
        permissionGranted = manager.isNotificationListenerAccessGranted(listener)
    }

    private fun refreshDiagnostics() {
        lastEvent = store.lastEvent()
        lastResult = store.lastResult()
    }

    private fun openNotificationAccess() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    private fun openAppSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
    }

    private fun changeAppearance(selection: Appearance) {
        appearance = selection
        getPreferences(MODE_PRIVATE).edit().putString(APPEARANCE_KEY, selection.name).apply()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
