package io.github.beniox.wledalarm.ui

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import io.github.beniox.wledalarm.alarm.NextAlarm
import io.github.beniox.wledalarm.alarm.NextAlarmReader
import io.github.beniox.wledalarm.alarm.SamsungAlarmListener
import io.github.beniox.wledalarm.alarm.SunriseScheduler
import io.github.beniox.wledalarm.platform.AlarmApp
import io.github.beniox.wledalarm.platform.AlarmAppCatalog
import io.github.beniox.wledalarm.platform.SystemSettings
import io.github.beniox.wledalarm.settings.DiagnosticLog
import io.github.beniox.wledalarm.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class MainActivity : ComponentActivity() {
    private companion object {
        const val APPEARANCE_KEY = "appearance"
        const val SELECTED_LIGHT_KEY = "selected_light"
    }

    private val store by lazy { SettingsStore(this) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val systemSettings = SystemSettings(this)
    private var permissionGranted by mutableStateOf(false)
    private var diagnostics by mutableStateOf(DiagnosticLog())
    private var appearance by mutableStateOf(Appearance.SYSTEM)
    private var nextAlarm by mutableStateOf<NextAlarm?>(null)
    private var sunrise by mutableStateOf(SunriseState())
    private var installedAlarmApps by mutableStateOf(emptyList<AlarmApp>())
    private var isBatteryUnrestricted by mutableStateOf(false)
    private val nextAlarmReader by lazy { NextAlarmReader(this) }
    private val sunriseScheduler by lazy { SunriseScheduler(this) }
    private val nextAlarmReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refreshSchedule()
        }
    }
    private val wledSetup: WledSetup by lazy {
        WledSetup(applicationContext, scope, currentDevice = { editor.device }, onNameFound = editor::nameLight)
    }
    private val editor: DeviceEditor by lazy {
        DeviceEditor(store, clearDeviceResults = { wledSetup.clearDeviceResults() }, onSaved = { refreshSchedule() })
    }
    private val diagnosticListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> refreshDiagnostics() }
    private val actions by lazy {
        ScreenActions(
            editor = editor,
            onPermissionClick = systemSettings::openNotificationAccess,
            onExactAlarmClick = systemSettings::openExactAlarmAccess,
            onCheckConnection = wledSetup::testConnection,
            onCheckDevice = wledSetup::checkDevice,
            onDiscover = wledSetup::discover,
            onStopDiscovery = wledSetup::stopDiscovery,
            onLoadPresets = wledSetup::loadPresets,
            onPreview = wledSetup::preview,
            onResolveNames = wledSetup::resolveNames,
            onAppSettings = systemSettings::openAppDetails,
            onAppearanceChange = ::changeAppearance
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val savedAppearance = getPreferences(MODE_PRIVATE).getString(APPEARANCE_KEY, null)
        appearance = Appearance.entries.firstOrNull { it.name == savedAppearance } ?: Appearance.SYSTEM
        enableEdgeToEdge()
        savedInstanceState?.let { editor.select(it.getInt(SELECTED_LIGHT_KEY)) }
        refresh()
        setContent {
            WledTheme(appearance, window) {
                val state = ScreenState(
                    settings = editor.settings,
                    selectedDevice = editor.selected,
                    permissionGranted = permissionGranted,
                    diagnostics = diagnostics,
                    setup = wledSetup.state,
                    appearance = appearance,
                    nextAlarm = nextAlarm,
                    sunrise = sunrise,
                    installedAlarmApps = installedAlarmApps,
                    isBatteryUnrestricted = isBatteryUnrestricted
                )
                MainScreen(state, actions)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(SELECTED_LIGHT_KEY, editor.selected)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onStart() {
        super.onStart()
        store.observe(diagnosticListener)
        refreshDiagnostics()
        // Only needed while visible: the sunrise timer is also re-planned by SunriseReceiver and the listener.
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
        refreshSchedule()
        val manager = getSystemService(NotificationManager::class.java)
        val listener = ComponentName(this, SamsungAlarmListener::class.java)
        permissionGranted = manager.isNotificationListenerAccessGranted(listener)
        // Re-read on every resume, so a clock app installed meanwhile appears in the selection.
        installedAlarmApps = AlarmAppCatalog(this).installed()
        isBatteryUnrestricted = systemSettings.isBatteryUnrestricted()
    }

    /** Re-reads the next alarm and re-plans the sunrise timer, so the screen shows what is really scheduled. */
    private fun refreshSchedule() {
        nextAlarm = nextAlarmReader.read(editor.settings.alarmApps)
        sunrise = SunriseState(plan = sunriseScheduler.update(), canScheduleExact = sunriseScheduler.canScheduleExact())
    }

    private fun refreshDiagnostics() {
        diagnostics = store.diagnostics()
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
