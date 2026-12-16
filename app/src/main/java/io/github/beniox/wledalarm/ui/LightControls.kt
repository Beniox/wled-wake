package io.github.beniox.wledalarm.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beniox.wledalarm.R
import io.github.beniox.wledalarm.settings.DeviceSettings
import io.github.beniox.wledalarm.settings.MAX_BRIGHTNESS
import io.github.beniox.wledalarm.settings.MIN_BRIGHTNESS
import io.github.beniox.wledalarm.wled.WledPreset
import kotlin.math.roundToInt

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
internal fun PresetPicker(
    device: DeviceSettings,
    setup: WledSetupState,
    onLoad: () -> Unit,
    onSelect: (WledPreset?) -> Unit
) {
    var isOpen by remember { mutableStateOf(false) }
    val selection = presetLabel(device, setup.presets)
    Box {
        SettingRow(
            label = stringResource(R.string.preset),
            onClick = {
                if (setup.presets == null) onLoad()
                isOpen = true
            }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(2f, fill = false)
            ) {
                Text(
                    selection,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 2,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
            }
        }
        DropdownMenu(isOpen, { isOpen = false }, modifier = Modifier.heightIn(max = 360.dp)) {
            PresetOptions(setup) { selected ->
                isOpen = false
                onSelect(selected)
            }
        }
    }
}

@Composable
internal fun presetLabel(device: DeviceSettings, presets: List<WledPreset>? = null): String {
    val presetId = device.presetId ?: return stringResource(R.string.keep_current_preset)
    return presets?.firstOrNull { it.id == presetId }?.name?.takeIf { it.isNotBlank() }
        ?: device.presetName.ifBlank { stringResource(R.string.preset_number, presetId) }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun PresetOptions(setup: WledSetupState, onSelect: (WledPreset?) -> Unit) {
    DropdownMenuItem(text = { Text(stringResource(R.string.keep_current_preset)) }, onClick = { onSelect(null) })
    val presets = setup.presets.orEmpty()
    val message = when {
        setup.isLoadingPresets -> stringResource(R.string.loading_presets)
        setup.presetError != null -> stringResource(setup.presetError.messageRes())
        presets.isEmpty() -> stringResource(R.string.no_presets)
        else -> null
    }
    if (message != null) {
        DropdownMenuItem(text = { Text(message) }, onClick = {}, enabled = false)
        return
    }
    presets.forEach { preset ->
        DropdownMenuItem(
            text = { Text(preset.name.ifBlank { stringResource(R.string.preset_number, preset.id) }) },
            onClick = { onSelect(preset) }
        )
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
internal fun BrightnessControl(device: DeviceSettings, onChange: (Int) -> Unit) {
    // Keep the thumb responsive and update the draft when the user releases it.
    var position by remember(device.brightness) { mutableFloatStateOf(device.brightness.toFloat()) }
    val percent = stringResource(R.string.brightness_value, brightnessPercent(position.roundToInt()))
    val label = stringResource(R.string.brightness)
    Column {
        SettingRow(label = label, onClick = null) {
            Text(percent, style = MaterialTheme.typography.labelLarge)
        }
        Slider(
            value = position,
            onValueChange = { position = it },
            onValueChangeFinished = { onChange(position.roundToInt()) },
            valueRange = MIN_BRIGHTNESS.toFloat()..MAX_BRIGHTNESS.toFloat(),
            modifier = Modifier.semantics {
                contentDescription = label
                stateDescription = percent
            }
        )
    }
}
