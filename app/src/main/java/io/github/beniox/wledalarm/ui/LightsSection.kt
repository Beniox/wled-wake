package io.github.beniox.wledalarm.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.beniox.wledalarm.R
import io.github.beniox.wledalarm.settings.DeviceSettings
import io.github.beniox.wledalarm.settings.MAX_WLED_DEVICES

/** The friendliest label for a light: its advertised name, or its address when entered manually. */
internal fun DeviceSettings.displayName(): String = name.ifBlank { address }

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
internal fun LightsSection(state: ScreenState, onEdit: (Int) -> Unit, onAdd: () -> Unit) {
    val lights = state.settings.devices.withIndex().filter { it.value.address.isNotBlank() }
    SectionTitle(stringResource(R.string.lights))
    if (lights.isEmpty()) {
        EmptyLights(onAdd)
        return
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        lights.forEachIndexed { position, light ->
            if (position > 0) HorizontalDivider()
            LightRow(light.value) { onEdit(light.index) }
        }
    }
    val canAdd = state.settings.devices.any { it.address.isBlank() } || state.settings.devices.size < MAX_WLED_DEVICES
    if (canAdd) {
        OutlinedButton(onClick = onAdd) { Text(stringResource(R.string.add_light)) }
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun EmptyLights(onAdd: () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.no_lights),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onAdd) { Text(stringResource(R.string.add_light)) }
        }
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun LightRow(light: DeviceSettings, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(light.displayName()) },
        supportingContent = {
            val brightness = stringResource(R.string.brightness_value, brightnessPercent(light.brightness))
            Column {
                Text(stringResource(R.string.light_summary, presetLabel(light), brightness))
                // A named light still shows its address, so two similar names can be told apart.
                if (light.name.isNotBlank()) Text(light.address, style = MaterialTheme.typography.bodySmall)
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.edit_light), onClick = onClick)
    )
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
internal fun SetupSection(state: ScreenState, actions: ScreenActions) {
    var isChoosingApps by rememberSaveable { mutableStateOf(false) }
    SectionTitle(stringResource(R.string.status_section))
    OutlinedCard(Modifier.fillMaxWidth()) {
        ListItem(
            headlineContent = { Text(stringResource(R.string.access_row)) },
            trailingContent = { AccessState(state.permissionGranted) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.manage_access), onClick = actions.onPermissionClick)
        )
        HorizontalDivider()
        AlarmAppsRow(state) { isChoosingApps = true }
        HorizontalDivider()
        ListItem(
            headlineContent = { Text(stringResource(R.string.battery_row)) },
            supportingContent = {
                Text(stringResource(if (state.isBatteryUnrestricted) R.string.battery_ok else R.string.battery_hint))
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.open_app_settings), onClick = actions.onAppSettings)
        )
    }
    if (isChoosingApps) {
        AlarmAppsDialog(
            installed = state.installedAlarmApps,
            selected = state.settings.alarmApps,
            onChange = actions.editor::setAlarmApps,
            onDismiss = { isChoosingApps = false }
        )
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun AlarmAppsRow(state: ScreenState, onClick: () -> Unit) {
    val names = selectedAlarmAppNames(state.installedAlarmApps, state.settings.alarmApps)
    ListItem(
        headlineContent = { Text(stringResource(R.string.alarm_apps)) },
        supportingContent = {
            Text(
                text = names ?: stringResource(R.string.alarm_apps_none),
                color = if (names == null) MaterialTheme.colorScheme.error else Color.Unspecified
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = stringResource(R.string.change), onClick = onClick)
    )
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun AccessState(isGranted: Boolean) {
    Text(
        text = stringResource(if (isGranted) R.string.access_granted else R.string.access_missing),
        color = if (isGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.labelLarge
    )
}
