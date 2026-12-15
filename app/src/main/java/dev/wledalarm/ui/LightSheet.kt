package dev.wledalarm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.wledalarm.R

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
internal fun LightSheet(state: ScreenState, actions: ScreenActions, onDismiss: () -> Unit) {
    val device = state.device
    LaunchedEffect(state.selectedDevice, device.address) { actions.onCheckDevice() }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true)) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            LightHeader(state, actions.onTestClick)
            EffectPicker(state, actions)
            BrightnessControl(device) { actions.editor.update(device.copy(brightness = it)) }
            TestControl(state.setup.preview, actions.onPreview)
            LightSheetButtons(
                lightName = device.displayName(),
                onRemove = {
                    onDismiss()
                    actions.editor.remove()
                },
                onDone = onDismiss
            )
        }
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun LightHeader(state: ScreenState, onRetry: () -> Unit) {
    val device = state.device
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(device.displayName(), style = MaterialTheme.typography.titleLarge)
            if (device.name.isNotBlank()) {
                Text(
                    text = device.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        ConnectionState(state.setup.connection, onRetry)
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun ConnectionState(status: RequestStatus, onRetry: () -> Unit) {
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
        if (status is RequestStatus.Failed) {
            TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
        }
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun TestControl(status: RequestStatus, onTest: () -> Unit) {
    val message = when (status) {
        RequestStatus.Idle -> null
        RequestStatus.Running -> stringResource(R.string.test_light_running)
        RequestStatus.Succeeded -> stringResource(R.string.test_light_success)
        is RequestStatus.Failed -> stringResource(R.string.test_light_failed, status.reason)
    }
    val colors = MaterialTheme.colorScheme
    val messageColor = if (status is RequestStatus.Failed) colors.error else colors.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Button(onClick = onTest, enabled = status != RequestStatus.Running) {
            Text(stringResource(R.string.test_light))
        }
        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = messageColor,
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun LightSheetButtons(lightName: String, onRemove: () -> Unit, onDone: () -> Unit) {
    var isConfirming by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton(
            onClick = { isConfirming = true },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
        ) {
            Text(stringResource(R.string.remove))
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onDone) { Text(stringResource(R.string.done)) }
    }
    if (isConfirming) {
        AlertDialog(
            onDismissRequest = { isConfirming = false },
            title = { Text(stringResource(R.string.remove_light_title, lightName)) },
            confirmButton = { TextButton(onClick = onRemove) { Text(stringResource(R.string.remove)) } },
            dismissButton = { TextButton(onClick = { isConfirming = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
internal fun SettingRow(label: String, onClick: (() -> Unit)?, value: @Composable () -> Unit) {
    val base = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    Row(
        modifier = if (onClick == null) base else base.clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        value()
    }
}
