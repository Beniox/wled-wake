package io.github.beniox.wledalarm.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.beniox.wledalarm.R

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
internal fun DiagnosticsDialog(state: ScreenState, actions: ScreenActions, onDismiss: () -> Unit) {
    val empty = stringResource(R.string.none_yet)
    val access = stringResource(if (state.permissionGranted) R.string.access_granted else R.string.access_missing)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.diagnostics)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                DiagnosticEntry(stringResource(R.string.access_row), access)
                DiagnosticEntry(stringResource(R.string.last_event), state.diagnostics.lastEvent.ifBlank { empty })
                val devices = state.settings.devices
                val alarm = state.diagnostics.lastAlarm?.let { describeRun(it, devices) } ?: empty
                val sunrise = state.diagnostics.lastSunrise?.let { describeRun(it, devices) } ?: empty
                DiagnosticEntry(stringResource(R.string.last_alarm), alarm)
                DiagnosticEntry(stringResource(R.string.last_sunrise), sunrise)
                TextButton(onClick = actions.onPermissionClick) { Text(stringResource(R.string.manage_access)) }
                TextButton(onClick = actions.onAppSettings) { Text(stringResource(R.string.open_app_settings)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } }
    )
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun DiagnosticEntry(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
