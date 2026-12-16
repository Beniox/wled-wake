package io.github.beniox.wledalarm.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.beniox.wledalarm.R
import io.github.beniox.wledalarm.settings.AppSettings

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
internal fun SunriseRow(state: ScreenState, actions: ScreenActions) {
    var isOpen by remember { mutableStateOf(false) }
    val minutes = state.settings.sunriseMinutes
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        Box {
            SettingRow(label = stringResource(R.string.sunrise), onClick = { isOpen = true }) {
                Text(sunriseLabel(minutes), style = MaterialTheme.typography.labelLarge)
            }
            DropdownMenu(isOpen, { isOpen = false }) {
                AppSettings.SUNRISE_MINUTE_OPTIONS.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(sunriseLabel(option)) },
                        onClick = {
                            isOpen = false
                            actions.editor.setSunriseMinutes(option)
                            if (option > 0 && !state.sunrise.canScheduleExact) actions.onExactAlarmClick()
                        }
                    )
                }
            }
        }
        when {
            minutes == 0 -> Unit
            state.settings.isEnabled -> SunriseStatus(state.sunrise, actions.onExactAlarmClick)
            else -> StatusText(stringResource(R.string.sunrise_paused))
        }
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun SunriseStatus(sunrise: SunriseState, onAllow: () -> Unit) {
    val plan = sunrise.plan
    when {
        !sunrise.canScheduleExact -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.sunrise_needs_access),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = onAllow) { Text(stringResource(R.string.access_allow)) }
        }
        plan != null -> StatusText(stringResource(R.string.sunrise_starts, formatAlarmTime(plan.startAtMillis)))
        else -> StatusText(stringResource(R.string.sunrise_no_alarm))
    }
}

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun StatusText(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
}

@Composable
private fun sunriseLabel(minutes: Int): String =
    if (minutes == 0) stringResource(R.string.sunrise_off) else stringResource(R.string.sunrise_minutes, minutes)
