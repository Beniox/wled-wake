package io.github.beniox.wledalarm.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.beniox.wledalarm.R
import io.github.beniox.wledalarm.wled.DeviceAddress
import io.github.beniox.wledalarm.wled.DiscoveredWled

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
internal fun AddLightSheet(state: ScreenState, actions: ScreenActions, onAdded: () -> Unit, onDismiss: () -> Unit) {
    // Searching starts on open: picking a found light is the easiest path, typing an address is the fallback.
    LaunchedEffect(Unit) { actions.onDiscover() }
    DisposableEffect(Unit) { onDispose { actions.onStopDiscovery() } }
    val add: (DeviceAddress, String) -> Unit = { address, name ->
        if (actions.editor.add(address, name)) onAdded()
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true)) {
        Column(
            modifier = Modifier
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.add_light), style = MaterialTheme.typography.titleLarge)
            FoundLights(state, add, actions.onDiscover)
            HorizontalDivider()
            ManualAddress(add)
        }
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun FoundLights(state: ScreenState, onAdd: (DeviceAddress, String) -> Unit, onSearch: () -> Unit) {
    val setup = state.setup
    setup.devices.orEmpty().forEach { light ->
        val isAdded = state.settings.devices.any { DeviceAddress.parse(it.address) == light.address }
        FoundLightRow(light, isAdded) { onAdd(light.address, light.name) }
    }
    if (setup.isDiscovering) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Text(stringResource(R.string.searching), style = MaterialTheme.typography.bodyMedium)
        }
        return
    }
    val message = when {
        setup.isDiscoveryFailed -> stringResource(R.string.discovery_failed)
        setup.devices.isNullOrEmpty() -> stringResource(R.string.no_devices)
        else -> null
    }
    if (message != null) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
    }
    TextButton(onClick = onSearch) { Text(stringResource(R.string.search_again)) }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun FoundLightRow(light: DiscoveredWled, isAdded: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(light.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = light.address.host,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (isAdded) {
            Text(
                text = stringResource(R.string.already_added),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(
                text = stringResource(R.string.add),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun ManualAddress(onAdd: (DeviceAddress, String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val address = DeviceAddress.parse(text)
    val isInvalid = text.isNotBlank() && address == null
    val submit = { if (address != null) onAdd(address, "") }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(stringResource(R.string.manual_address)) },
            placeholder = { Text(stringResource(R.string.address_placeholder)) },
            supportingText = if (isInvalid) {
                { Text(stringResource(R.string.address_invalid)) }
            } else {
                null
            },
            isError = isInvalid,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.weight(1f)
        )
        Button(onClick = submit, enabled = address != null) { Text(stringResource(R.string.add)) }
    }
}
