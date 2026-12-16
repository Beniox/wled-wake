package io.github.beniox.wledalarm.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.beniox.wledalarm.R
import io.github.beniox.wledalarm.platform.AlarmApp

/** Names of the selected apps that are installed, for the Setup row; null when none would ring. */
internal fun selectedAlarmAppNames(installed: List<AlarmApp>, selected: Set<String>): String? =
    installed.filter { it.packageName in selected }.joinToString(", ") { it.label }.ifBlank { null }

/** Each change is saved at once, like the light sheet, so closing the dialog never loses a selection. */
@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
internal fun AlarmAppsDialog(
    installed: List<AlarmApp>,
    selected: Set<String>,
    onChange: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.alarm_apps)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (installed.isEmpty()) Text(stringResource(R.string.alarm_apps_empty))
                installed.forEach { app ->
                    val isSelected = app.packageName in selected
                    AlarmAppRow(app, isSelected) {
                        onChange(if (isSelected) selected - app.packageName else selected + app.packageName)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) } }
    )
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun AlarmAppRow(app: AlarmApp, isSelected: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = isSelected, role = Role.Checkbox, onValueChange = { onToggle() }),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Checkbox(checked = isSelected, onCheckedChange = null)
        Text(app.label, style = MaterialTheme.typography.bodyLarge)
    }
}
