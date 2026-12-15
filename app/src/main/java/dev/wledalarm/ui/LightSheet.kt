package dev.wledalarm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.wledalarm.R
import dev.wledalarm.settings.DeviceSettings

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
internal fun LightSheet(state: ScreenState, actions: ScreenActions, onDismiss: () -> Unit) {
    val device = state.device
    var presetId by rememberSaveable(device.address) { mutableStateOf(device.presetId) }
    var brightness by rememberSaveable(device.address) { mutableIntStateOf(device.brightness) }
    val presetName = state.setup.presets?.firstOrNull { it.id == presetId }?.name?.trim()
        ?: device.presetName.takeIf { device.presetId == presetId }.orEmpty()
    val draft = device.copy(presetId = presetId, presetName = presetName, brightness = brightness)
    LaunchedEffect(device.address) { actions.onCheckDevice() }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true)) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            LightHeader(state, actions, onDismiss)
            Column(
                modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PresetPicker(draft, state.setup, actions.onLoadPresets) { presetId = it?.id }
                BrightnessControl(draft) { brightness = it }
            }
            HorizontalDivider()
            LightSheetFooter(
                status = state.setup.preview,
                onPreview = { actions.onPreview(draft) },
                onSave = {
                    val current = actions.editor.device
                    actions.editor.update(
                        current.copy(presetId = presetId, presetName = presetName, brightness = brightness)
                    )
                    onDismiss()
                }
            )
        }
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun LightHeader(state: ScreenState, actions: ScreenActions, onDismiss: () -> Unit) {
    val device = state.device
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(device.displayName(), style = MaterialTheme.typography.titleLarge)
            ConnectionState(state.setup.connection)
        }
        LightOptions(
            device,
            onConnection = actions.onTestClick,
            onRemove = {
                onDismiss()
                actions.editor.remove()
            }
        )
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun ConnectionState(status: RequestStatus) {
    val colors = MaterialTheme.colorScheme
    val (dot, label) = when (status) {
        RequestStatus.Idle, RequestStatus.Running -> colors.outline to stringResource(R.string.connection_checking)
        RequestStatus.Succeeded -> colors.primary to stringResource(R.string.connection_online)
        is RequestStatus.Failed -> colors.error to stringResource(R.string.connection_offline)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Box(Modifier.size(10.dp).background(dot, CircleShape))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun LightSheetFooter(status: RequestStatus, onPreview: () -> Unit, onSave: () -> Unit) {
    val message = when (status) {
        RequestStatus.Idle -> null
        RequestStatus.Running -> stringResource(R.string.test_light_running)
        RequestStatus.Succeeded -> stringResource(R.string.test_light_success)
        is RequestStatus.Failed -> stringResource(R.string.test_light_failed, status.reason)
    }
    Column(Modifier.padding(top = 12.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (message != null) {
            val colors = MaterialTheme.colorScheme
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = if (status is RequestStatus.Failed) colors.error else colors.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = onPreview,
                enabled = status != RequestStatus.Running,
                modifier = Modifier.weight(1f)
            ) {
                Text(stringResource(R.string.test_light))
            }
            Button(onClick = onSave) { Text(stringResource(R.string.save)) }
        }
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun LightOptions(device: DeviceSettings, onConnection: () -> Unit, onRemove: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    var connectionOpen by remember { mutableStateOf(false) }
    var isConfirming by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menuOpen = true }) {
            Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.light_options))
        }
        DropdownMenu(menuOpen, { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.light_connection)) },
                onClick = {
                    menuOpen = false
                    connectionOpen = true
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.remove_light), color = MaterialTheme.colorScheme.error) },
                onClick = {
                    menuOpen = false
                    isConfirming = true
                }
            )
        }
    }
    if (connectionOpen) {
        AlertDialog(
            onDismissRequest = { connectionOpen = false },
            title = { Text(stringResource(R.string.light_connection)) },
            text = { Text(stringResource(R.string.light_connection_address, device.address)) },
            confirmButton = {
                TextButton(onClick = {
                    connectionOpen = false
                    onConnection()
                }) { Text(stringResource(R.string.check_connection)) }
            },
            dismissButton = {
                TextButton(onClick = { connectionOpen = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
    if (isConfirming) {
        AlertDialog(
            onDismissRequest = { isConfirming = false },
            title = { Text(stringResource(R.string.remove_light_title, device.displayName())) },
            confirmButton = { TextButton(onClick = onRemove) { Text(stringResource(R.string.remove)) } },
            dismissButton = { TextButton(onClick = { isConfirming = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
internal fun SettingRow(label: String, onClick: (() -> Unit)?, value: @Composable RowScope.() -> Unit) {
    val base = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    Row(
        modifier = if (onClick == null) base else base.clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        value()
    }
}
