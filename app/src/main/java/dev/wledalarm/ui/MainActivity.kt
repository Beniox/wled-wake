package dev.wledalarm.ui

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.wledalarm.R
import dev.wledalarm.alarm.SamsungAlarmListener
import dev.wledalarm.settings.AppSettings
import dev.wledalarm.settings.MAX_BRIGHTNESS
import dev.wledalarm.settings.MIN_BRIGHTNESS
import dev.wledalarm.settings.SettingsStore
import dev.wledalarm.wled.DeviceAddress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class MainActivity : ComponentActivity() {
    private val store by lazy { SettingsStore(this) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var current by mutableStateOf(AppSettings())
    private var permissionGranted by mutableStateOf(false)
    private var lastEvent by mutableStateOf("")
    private var lastResult by mutableStateOf("")
    private val wledSetup by lazy { WledSetup(applicationContext, scope) { current.address } }
    private val diagnosticListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> refreshDiagnostics() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refresh()
        setContent {
            MaterialTheme {
                MainScreen(
                    state = ScreenState(current, permissionGranted, lastEvent, lastResult, wledSetup.state),
                    actions = ScreenActions(
                        ::save,
                        ::openNotificationAccess,
                        wledSetup::testConnection,
                        wledSetup::discover,
                        wledSetup::loadPresets,
                        ::openAppSettings
                    )
                )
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
    }

    override fun onStop() {
        wledSetup.stopDiscovery()
        store.stopObserving(diagnosticListener)
        super.onStop()
    }

    private fun refresh() {
        current = store.read()
        refreshDiagnostics()
        val manager = getSystemService(NotificationManager::class.java)
        val listener = ComponentName(this, SamsungAlarmListener::class.java)
        permissionGranted = manager.isNotificationListenerAccessGranted(listener)
    }

    private fun refreshDiagnostics() {
        lastEvent = store.lastEvent()
        lastResult = store.lastResult()
    }

    private fun save(settings: AppSettings) {
        val changedDevice = settings.address != current.address
        if (changedDevice) wledSetup.clearDeviceResults()
        current = if (changedDevice) settings.copy(presetId = null) else settings
        store.save(current)
    }

    private fun openNotificationAccess() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    private fun openAppSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

private data class ScreenState(
    val settings: AppSettings,
    val permissionGranted: Boolean,
    val lastEvent: String,
    val lastResult: String,
    val setup: WledSetupState
)

private data class ScreenActions(
    val onSettingsChange: (AppSettings) -> Unit,
    val onPermissionClick: () -> Unit,
    val onTestClick: () -> Unit,
    val onDiscover: () -> Unit,
    val onLoadPresets: () -> Unit,
    val onAppSettings: () -> Unit
)

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun MainScreen(state: ScreenState, actions: ScreenActions) {
    val settings = state.settings
    val canEnableSync = state.permissionGranted && DeviceAddress.parse(settings.address) != null
    Scaffold { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
            Row(
                modifier = Modifier.fillMaxWidth().toggleable(
                    value = settings.isEnabled,
                    enabled = settings.isEnabled || canEnableSync,
                    role = Role.Switch,
                    onValueChange = { actions.onSettingsChange(settings.copy(isEnabled = it)) }
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.alarm_activation),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium
                )
                Switch(
                    checked = settings.isEnabled,
                    onCheckedChange = null,
                    enabled = settings.isEnabled || canEnableSync,
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
            OutlinedTextField(
                value = settings.address,
                onValueChange = { actions.onSettingsChange(settings.copy(address = it)) },
                label = { Text(stringResource(R.string.device_address)) },
                supportingText = { Text(stringResource(R.string.address_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            DiscoveryControls(state, actions)
            PresetControls(state, actions)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.notification_access), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(if (state.permissionGranted) R.string.access_granted else R.string.access_missing))
            Text(stringResource(R.string.access_explanation))
            TextButton(onClick = actions.onPermissionClick) {
                val label = if (state.permissionGranted) R.string.manage_access else R.string.open_access_settings
                Text(stringResource(label))
            }
            Text(stringResource(R.string.experimental_warning))
            DiagnosticsButton(state, actions.onAppSettings)
        }
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun DiagnosticsButton(state: ScreenState, onAppSettings: () -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    TextButton(onClick = { isOpen = true }) { Text(stringResource(R.string.diagnostics)) }
    if (isOpen) {
        AlertDialog(
            onDismissRequest = { isOpen = false },
            title = { Text(stringResource(R.string.diagnostics)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val empty = stringResource(R.string.none_yet)
                    Text(stringResource(R.string.last_event, state.lastEvent.ifBlank { empty }))
                    Text(stringResource(R.string.last_result, state.lastResult.ifBlank { empty }))
                    Text(stringResource(R.string.battery_guidance))
                }
            },
            dismissButton = {
                TextButton(onClick = onAppSettings) { Text(stringResource(R.string.open_app_settings)) }
            },
            confirmButton = {
                TextButton(onClick = { isOpen = false }) { Text(stringResource(R.string.close)) }
            }
        )
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun DiscoveryControls(state: ScreenState, actions: ScreenActions) {
    val setup = state.setup
    Button(onClick = actions.onDiscover, enabled = !setup.isDiscovering) {
        Text(stringResource(if (setup.isDiscovering) R.string.scanning else R.string.find_devices))
    }
    setup.devices.orEmpty().forEach { device ->
        TextButton(onClick = { actions.onSettingsChange(state.settings.copy(address = device.address.host)) }) {
            Text(stringResource(R.string.discovered_device, device.name, device.address.host))
        }
    }
    val discoveryError = setup.discoveryError
    if (discoveryError != null) {
        Text(stringResource(R.string.discovery_failed, discoveryError))
    } else if (!setup.isDiscovering && setup.devices?.isEmpty() == true) {
        Text(stringResource(R.string.no_devices))
    }
    Button(
        onClick = actions.onTestClick,
        enabled = !setup.isTesting && DeviceAddress.parse(state.settings.address) != null
    ) {
        Text(stringResource(if (setup.isTesting) R.string.testing_connection else R.string.test_connection))
    }
    setup.connection?.let { Text(it) }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun PresetControls(state: ScreenState, actions: ScreenActions) {
    val settings = state.settings
    PresetMenu(state, actions)
    if (settings.presetId == null) {
        Text(stringResource(R.string.brightness, settings.brightness))
        Slider(
            value = settings.brightness.toFloat(),
            onValueChange = { actions.onSettingsChange(settings.copy(brightness = it.toInt())) },
            valueRange = MIN_BRIGHTNESS.toFloat()..MAX_BRIGHTNESS.toFloat()
        )
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun PresetMenu(state: ScreenState, actions: ScreenActions) {
    val setup = state.setup
    val presets = setup.presets.orEmpty()
    val settings = state.settings
    val selectedId = settings.presetId
    var expanded by remember(settings.address) { mutableStateOf(false) }
    val selection = if (selectedId == null) {
        stringResource(R.string.use_brightness)
    } else {
        presets.firstOrNull { it.id == selectedId }?.name?.takeIf { it.isNotBlank() }
            ?: stringResource(R.string.preset_number, selectedId)
    }
    Box {
        TextButton(
            onClick = {
                actions.onLoadPresets()
                expanded = true
            },
            enabled = DeviceAddress.parse(settings.address) != null
        ) {
            Text(stringResource(R.string.alarm_action, selection))
        }
        DropdownMenu(expanded, { expanded = false }, modifier = Modifier.heightIn(max = 320.dp)) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.use_brightness)) },
                onClick = {
                    expanded = false
                    actions.onSettingsChange(settings.copy(presetId = null))
                }
            )
            PresetOptions(setup) { presetId ->
                expanded = false
                actions.onSettingsChange(settings.copy(presetId = presetId))
            }
        }
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun PresetOptions(setup: WledSetupState, onSelect: (Int) -> Unit) {
    val error = setup.presetError
    val presets = setup.presets.orEmpty()
    val message = when {
        setup.isLoadingPresets -> stringResource(R.string.loading_presets)
        error != null -> stringResource(R.string.presets_failed, error)
        presets.isEmpty() -> stringResource(R.string.no_presets)
        else -> null
    }
    if (message != null) {
        DropdownMenuItem(text = { Text(message) }, onClick = {}, enabled = false)
    } else {
        presets.forEach { preset ->
            DropdownMenuItem(
                text = { Text(preset.name.ifBlank { stringResource(R.string.preset_number, preset.id) }) },
                onClick = { onSelect(preset.id) }
            )
        }
    }
}
