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
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import dev.wledalarm.settings.DeviceSettings
import dev.wledalarm.settings.MAX_BRIGHTNESS
import dev.wledalarm.settings.MAX_WLED_DEVICES
import dev.wledalarm.settings.MIN_BRIGHTNESS
import dev.wledalarm.settings.SettingsStore
import dev.wledalarm.wled.DeviceAddress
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
    private val wledSetup: WledSetup by lazy { WledSetup(applicationContext, scope) { editor.device.address } }
    private val editor: DeviceEditor by lazy { DeviceEditor(store) { wledSetup.clearDeviceResults() } }
    private val diagnosticListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> refreshDiagnostics() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val savedAppearance = getPreferences(MODE_PRIVATE).getString(APPEARANCE_KEY, null)
        appearance = Appearance.entries.firstOrNull { it.name == savedAppearance } ?: Appearance.SYSTEM
        enableEdgeToEdge()
        refresh()
        setContent {
            WledTheme(appearance, window) {
                MainScreen(
                    state = ScreenState(
                        editor.settings,
                        editor.selected,
                        permissionGranted,
                        lastEvent,
                        lastResult,
                        wledSetup.state,
                        appearance
                    ),
                    actions = ScreenActions(
                        editor,
                        ::openNotificationAccess,
                        wledSetup::testConnection,
                        wledSetup::discover,
                        wledSetup::loadPresets,
                        ::openAppSettings,
                        ::changeAppearance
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
        refreshDiagnostics()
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

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun DeviceControls(state: ScreenState, actions: ScreenActions) {
    val device = state.device
    val address = DeviceAddress.parse(device.address)
    val duplicate = address != null && state.settings.devices.withIndex().any {
        it.index != state.selectedDevice && DeviceAddress.parse(it.value.address) == address
    }
    DevicePicker(state, actions.editor)
    OutlinedTextField(
        value = device.address,
        onValueChange = { actions.editor.update(device.copy(address = it)) },
        label = { Text(stringResource(R.string.device_address)) },
        supportingText = {
            Text(stringResource(if (duplicate) R.string.duplicate_address else R.string.address_hint))
        },
        isError = duplicate || (device.address.isNotBlank() && address == null),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    DiscoveryControls(state, actions)
    PresetControls(state, actions)
    if (state.settings.devices.size > 1 || device.address.isNotBlank()) {
        TextButton(onClick = actions.editor::remove) { Text(stringResource(R.string.remove_device)) }
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun DevicePicker(state: ScreenState, editor: DeviceEditor) {
    var expanded by remember { mutableStateOf(false) }
    val devices = state.settings.devices
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            val label = stringResource(R.string.device_number, state.selectedDevice + 1)
            if (devices.size == 1) {
                Text(label, style = MaterialTheme.typography.titleMedium)
            } else {
                TextButton(onClick = { expanded = true }) { Text(stringResource(R.string.edit_device, label)) }
            }
            DropdownMenu(expanded, { expanded = false }) {
                devices.forEachIndexed { index, device ->
                    val name = stringResource(R.string.device_number, index + 1)
                    val detail = device.address.ifBlank { stringResource(R.string.unconfigured_device) }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.device_picker_entry, name, detail)) },
                        onClick = {
                            expanded = false
                            editor.select(index)
                        }
                    )
                }
            }
        }
        TextButton(onClick = editor::add, enabled = devices.size < MAX_WLED_DEVICES) {
            Text(stringResource(R.string.add_device))
        }
    }
}

private data class ScreenState(
    val settings: AppSettings,
    val selectedDevice: Int,
    val permissionGranted: Boolean,
    val lastEvent: String,
    val lastResult: String,
    val setup: WledSetupState,
    val appearance: Appearance
) {
    val device: DeviceSettings get() = settings.devices[selectedDevice]
}

private data class ScreenActions(
    val editor: DeviceEditor,
    val onPermissionClick: () -> Unit,
    val onTestClick: () -> Unit,
    val onDiscover: () -> Unit,
    val onLoadPresets: () -> Unit,
    val onAppSettings: () -> Unit,
    val onAppearanceChange: (Appearance) -> Unit
)

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun MainScreen(state: ScreenState, actions: ScreenActions) {
    val settings = state.settings
    val canEnableSync = state.permissionGranted && settings.devices.any { DeviceAddress.parse(it.address) != null }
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
                    onValueChange = actions.editor::setAlarmEnabled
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
            if (!state.permissionGranted) {
                Text(stringResource(R.string.access_explanation))
                TextButton(onClick = actions.onPermissionClick) {
                    Text(stringResource(R.string.open_access_settings))
                }
            }
            DeviceControls(state, actions)
            AppearancePicker(state.appearance, actions.onAppearanceChange)
            DiagnosticsButton(state, actions)
        }
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun DiagnosticsButton(state: ScreenState, actions: ScreenActions) {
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
                    val access = if (state.permissionGranted) R.string.access_granted else R.string.access_missing
                    Text(stringResource(R.string.notification_access_status, stringResource(access)))
                    TextButton(onClick = actions.onPermissionClick) { Text(stringResource(R.string.manage_access)) }
                    TextButton(onClick = actions.onAppSettings) { Text(stringResource(R.string.open_app_settings)) }
                }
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
        TextButton(onClick = { actions.editor.chooseDiscovered(device.address) }) {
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
        enabled = !setup.isTesting && DeviceAddress.parse(state.device.address) != null
    ) {
        Text(stringResource(if (setup.isTesting) R.string.testing_connection else R.string.test_connection))
    }
    setup.connection?.let { Text(it) }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun PresetControls(state: ScreenState, actions: ScreenActions) {
    val settings = state.device
    PresetMenu(state, actions)
    Text(stringResource(R.string.brightness, settings.brightness))
    Slider(
        value = settings.brightness.toFloat(),
        onValueChange = { actions.editor.update(settings.copy(brightness = it.toInt())) },
        valueRange = MIN_BRIGHTNESS.toFloat()..MAX_BRIGHTNESS.toFloat()
    )
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun PresetMenu(state: ScreenState, actions: ScreenActions) {
    val setup = state.setup
    val presets = setup.presets.orEmpty()
    val settings = state.device
    val selectedId = settings.presetId
    var expanded by remember(state.selectedDevice, settings.address) { mutableStateOf(false) }
    val selection = if (selectedId == null) {
        stringResource(R.string.keep_current_preset)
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
                text = { Text(stringResource(R.string.keep_current_preset)) },
                onClick = {
                    expanded = false
                    actions.editor.update(settings.copy(presetId = null))
                }
            )
            PresetOptions(setup) { presetId ->
                expanded = false
                actions.editor.update(settings.copy(presetId = presetId))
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
