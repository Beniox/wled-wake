package io.github.beniox.wledalarm.ui

import android.text.format.DateUtils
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.beniox.wledalarm.R
import io.github.beniox.wledalarm.alarm.NextAlarm
import io.github.beniox.wledalarm.automation.SunrisePlan
import io.github.beniox.wledalarm.platform.AlarmApp
import io.github.beniox.wledalarm.settings.AppSettings
import io.github.beniox.wledalarm.settings.DeviceSettings
import io.github.beniox.wledalarm.settings.DiagnosticLog
import io.github.beniox.wledalarm.wled.DeviceAddress
import kotlinx.coroutines.launch

internal data class ScreenState(
    val settings: AppSettings,
    val selectedDevice: Int,
    val permissionGranted: Boolean,
    val diagnostics: DiagnosticLog,
    val setup: WledSetupState,
    val appearance: Appearance,
    val nextAlarm: NextAlarm?,
    val sunrise: SunriseState,
    /** Installed clock apps offered in the alarm app selection. */
    val installedAlarmApps: List<AlarmApp> = emptyList(),
    val isBatteryUnrestricted: Boolean = false
) {
    val device: DeviceSettings get() = settings.devices[selectedDevice]
    val progress: SetupProgress get() = SetupProgress.of(settings, permissionGranted)
}

internal data class SunriseState(val plan: SunrisePlan? = null, val canScheduleExact: Boolean = true)

internal data class ScreenActions(
    val editor: DeviceEditor,
    val onPermissionClick: () -> Unit,
    val onExactAlarmClick: () -> Unit,
    val onCheckConnection: () -> Unit,
    val onCheckDevice: () -> Unit,
    val onDiscover: () -> Unit,
    val onStopDiscovery: () -> Unit,
    val onLoadPresets: () -> Unit,
    val onPreview: (DeviceSettings) -> Unit,
    val onResolveNames: (List<DeviceAddress>) -> Unit,
    val onAppSettings: () -> Unit,
    val onAppearanceChange: (Appearance) -> Unit
)

private enum class OpenSheet { NONE, ADD_LIGHT, EDIT_LIGHT }

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
internal fun MainScreen(state: ScreenState, actions: ScreenActions) {
    // Saveable, so an open sheet survives rotation; MainActivity restores which light was being edited.
    var sheet by rememberSaveable { mutableStateOf(OpenSheet.NONE) }
    val snackbar = remember { SnackbarHostState() }
    val explainSwitch = rememberSwitchExplanation(state, snackbar, actions) { sheet = OpenSheet.ADD_LIGHT }
    val unnamed = state.settings.devices.filter { it.name.isBlank() }.mapNotNull { DeviceAddress.parse(it.address) }
    LaunchedEffect(unnamed) { if (unnamed.isNotEmpty()) actions.onResolveNames(unnamed) }
    Scaffold(topBar = { TopBar(state, actions) }, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!state.permissionGranted) AccessWarning(actions.onPermissionClick)
            AlarmSwitchCard(state, actions, explainSwitch)
            LightsSection(
                state = state,
                onEdit = { index ->
                    actions.editor.select(index)
                    sheet = OpenSheet.EDIT_LIGHT
                },
                onAdd = { sheet = OpenSheet.ADD_LIGHT }
            )
            SetupSection(state, actions)
            Spacer(Modifier.height(8.dp))
        }
    }
    when (sheet) {
        OpenSheet.NONE -> Unit
        OpenSheet.ADD_LIGHT -> AddLightSheet(
            state = state,
            actions = actions,
            onAdded = { sheet = OpenSheet.EDIT_LIGHT },
            onDismiss = { sheet = OpenSheet.NONE }
        )
        OpenSheet.EDIT_LIGHT -> LightSheet(state, actions) { sheet = OpenSheet.NONE }
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun TopBar(state: ScreenState, actions: ScreenActions) {
    var isMenuOpen by remember { mutableStateOf(false) }
    var isAppearanceOpen by remember { mutableStateOf(false) }
    var isDiagnosticsOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 4.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.weight(1f).semantics { heading() }
        )
        Box {
            IconButton(onClick = { isMenuOpen = true }) {
                Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.more_options))
            }
            DropdownMenu(isMenuOpen, { isMenuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.appearance)) },
                    onClick = {
                        isMenuOpen = false
                        isAppearanceOpen = true
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.diagnostics)) },
                    onClick = {
                        isMenuOpen = false
                        isDiagnosticsOpen = true
                    }
                )
            }
        }
    }
    if (isAppearanceOpen) {
        AppearanceDialog(state.appearance, actions.onAppearanceChange) { isAppearanceOpen = false }
    }
    if (isDiagnosticsOpen) DiagnosticsDialog(state, actions) { isDiagnosticsOpen = false }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun AccessWarning(onAllow: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.access_warning),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = onAllow) { Text(stringResource(R.string.access_allow)) }
        }
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun AlarmSwitchCard(state: ScreenState, actions: ScreenActions, onBlocked: () -> Unit) {
    val isOn = state.settings.isEnabled
    val isActive = isOn && state.progress.isComplete
    val colors = if (isActive) {
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    } else {
        CardDefaults.cardColors()
    }
    val canToggle = isOn || state.progress.isComplete
    Card(modifier = Modifier.fillMaxWidth(), colors = colors) {
        AlarmSwitchRow(state, canToggle) { enabled ->
            if (canToggle) actions.editor.setAlarmEnabled(enabled) else onBlocked()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SunriseRow(state, actions)
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun AlarmSwitchRow(state: ScreenState, canToggle: Boolean, onToggle: (Boolean) -> Unit) {
    val isOn = state.settings.isEnabled
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 80.dp)
            // Always tappable: when it cannot be switched on yet, tapping explains what is missing.
            .toggleable(value = isOn, role = Role.Switch, onValueChange = onToggle)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.sync_switch), style = MaterialTheme.typography.titleLarge)
            state.nextAlarm?.let { alarm ->
                Text(
                    text = stringResource(R.string.next_alarm, formatAlarmTime(alarm.triggerAtMillis)),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        Switch(checked = isOn, onCheckedChange = null, enabled = canToggle)
    }
}

/** Returns an action that tells the user what is missing before Alarm lights can be switched on. */
@Composable
private fun rememberSwitchExplanation(
    state: ScreenState,
    snackbar: SnackbarHostState,
    actions: ScreenActions,
    onAddLight: () -> Unit
): () -> Unit {
    val scope = rememberCoroutineScope()
    val needsAccess = stringResource(R.string.needs_access_first) to stringResource(R.string.access_allow)
    val needsLight = stringResource(R.string.needs_light_first) to stringResource(R.string.add_light)
    return {
        val (text, label) = if (state.permissionGranted) needsLight else needsAccess
        val onAction = if (state.permissionGranted) onAddLight else actions.onPermissionClick
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(text, label, duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) onAction()
        }
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
internal fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp).semantics { heading() }
    )
}

@Composable
internal fun formatAlarmTime(alarmAtMillis: Long): String {
    val context = LocalContext.current
    val flags = DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_WEEKDAY
    return DateUtils.formatDateTime(context, alarmAtMillis, flags)
}
