package dev.wledalarm.ui

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.wledalarm.R
import dev.wledalarm.alarm.SamsungAlarmListener
import dev.wledalarm.settings.AppSettings
import dev.wledalarm.settings.MAX_BRIGHTNESS
import dev.wledalarm.settings.MIN_BRIGHTNESS
import dev.wledalarm.settings.SettingsStore
import dev.wledalarm.wled.DeviceAddress
import dev.wledalarm.wled.WledClient
import dev.wledalarm.wled.WledResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val store by lazy { SettingsStore(this) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var current by mutableStateOf(AppSettings())
    private var permissionGranted by mutableStateOf(false)
    private var lastEvent by mutableStateOf("")
    private var lastResult by mutableStateOf("")
    private var isTesting by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refresh()
        setContent {
            MaterialTheme {
                MainScreen(
                    state = ScreenState(current, permissionGranted, lastEvent, lastResult, isTesting),
                    actions = ScreenActions(::save, ::openNotificationAccess, ::testConnection)
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        current = store.read()
        lastEvent = store.lastEvent()
        lastResult = store.lastResult()
        val manager = getSystemService(NotificationManager::class.java)
        val listener = ComponentName(this, SamsungAlarmListener::class.java)
        permissionGranted = manager.isNotificationListenerAccessGranted(listener)
    }

    private fun save(settings: AppSettings) {
        current = settings
        store.save(settings)
    }

    private fun openNotificationAccess() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    private fun testConnection() {
        val address = DeviceAddress.parse(current.address) ?: return
        isTesting = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { WledClient().test(address) }
            lastResult = when (result) {
                WledResult.Success -> getString(R.string.connection_success)
                is WledResult.Failure -> getString(R.string.connection_failed, result.reason)
            }
            store.recordResult(lastResult)
            isTesting = false
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

private data class ScreenState(
    val settings: AppSettings,
    val permissionGranted: Boolean,
    val lastEvent: String,
    val lastResult: String,
    val isTesting: Boolean
)

private data class ScreenActions(
    val onSettingsChange: (AppSettings) -> Unit,
    val onPermissionClick: () -> Unit,
    val onTestClick: () -> Unit
)

@Suppress("FunctionNaming", "ktlint:standard:function-naming")
@Composable
private fun MainScreen(state: ScreenState, actions: ScreenActions) {
    val settings = state.settings
    Scaffold { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.intro))
            OutlinedTextField(
                value = settings.address,
                onValueChange = { actions.onSettingsChange(settings.copy(address = it)) },
                label = { Text(stringResource(R.string.device_address)) },
                supportingText = { Text(stringResource(R.string.address_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text(stringResource(R.string.brightness, settings.brightness))
            Slider(
                value = settings.brightness.toFloat(),
                onValueChange = {
                    actions.onSettingsChange(
                        settings.copy(brightness = it.toInt().coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS))
                    )
                },
                valueRange = MIN_BRIGHTNESS.toFloat()..MAX_BRIGHTNESS.toFloat()
            )
            Button(
                onClick = actions.onTestClick,
                enabled = !state.isTesting && DeviceAddress.parse(settings.address) != null
            ) {
                Text(stringResource(R.string.test_connection))
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.notification_access), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(if (state.permissionGranted) R.string.access_granted else R.string.access_missing))
            Text(stringResource(R.string.access_explanation))
            Button(onClick = actions.onPermissionClick) { Text(stringResource(R.string.open_access_settings)) }
            Text(stringResource(R.string.sync_enabled), style = MaterialTheme.typography.titleMedium)
            Switch(
                checked = settings.isEnabled,
                onCheckedChange = { actions.onSettingsChange(settings.copy(isEnabled = it)) },
                enabled = state.permissionGranted && DeviceAddress.parse(settings.address) != null
            )
            Text(stringResource(R.string.experimental_warning))
            Text(stringResource(R.string.diagnostics), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.last_event, state.lastEvent.ifBlank { stringResource(R.string.none_yet) }))
            Text(stringResource(R.string.last_result, state.lastResult.ifBlank { stringResource(R.string.none_yet) }))
        }
    }
}
