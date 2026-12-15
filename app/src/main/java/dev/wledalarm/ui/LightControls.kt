package dev.wledalarm.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import dev.wledalarm.R
import dev.wledalarm.settings.DeviceSettings
import dev.wledalarm.settings.MAX_BRIGHTNESS
import dev.wledalarm.settings.MIN_BRIGHTNESS
import dev.wledalarm.wled.WledPreset
import kotlin.math.roundToInt

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
internal fun EffectPicker(state: ScreenState, actions: ScreenActions) {
    val device = state.device
    var isOpen by remember(state.selectedDevice) { mutableStateOf(false) }
    val presetId = device.presetId
    val selection = presetId?.let { presetName(state.setup.presets, it) }
        ?: stringResource(R.string.keep_current_preset)
    Box {
        SettingRow(
            label = stringResource(R.string.effect),
            onClick = {
                if (state.setup.presets == null) actions.onLoadPresets()
                isOpen = true
            }
        ) {
            Text(selection, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        DropdownMenu(isOpen, { isOpen = false }, modifier = Modifier.heightIn(max = 360.dp)) {
            EffectOptions(state.setup) { selected ->
                isOpen = false
                actions.editor.update(device.copy(presetId = selected))
            }
        }
    }
}

@Composable
private fun presetName(presets: List<WledPreset>?, presetId: Int): String =
    presets?.firstOrNull { it.id == presetId }?.name?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.preset_number, presetId)

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun EffectOptions(setup: WledSetupState, onSelect: (Int?) -> Unit) {
    DropdownMenuItem(text = { Text(stringResource(R.string.keep_current_preset)) }, onClick = { onSelect(null) })
    val presets = setup.presets.orEmpty()
    val message = when {
        setup.isLoadingPresets -> stringResource(R.string.loading_presets)
        setup.presetError != null -> stringResource(R.string.presets_failed)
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
            onClick = { onSelect(preset.id) }
        )
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
internal fun BrightnessControl(device: DeviceSettings, onChange: (Int) -> Unit) {
    // Kept locally while dragging and saved once on release, instead of writing settings on every frame.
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
