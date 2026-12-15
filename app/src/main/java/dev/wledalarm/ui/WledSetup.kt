package dev.wledalarm.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.wledalarm.R
import dev.wledalarm.wled.DeviceAddress
import dev.wledalarm.wled.DiscoveredWled
import dev.wledalarm.wled.WledClient
import dev.wledalarm.wled.WledDiscovery
import dev.wledalarm.wled.WledPreset
import dev.wledalarm.wled.WledResult
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class WledSetupState(
    val isTesting: Boolean = false,
    val connection: String? = null,
    val isDiscovering: Boolean = false,
    val devices: List<DiscoveredWled>? = null,
    val discoveryError: String? = null,
    val isLoadingPresets: Boolean = false,
    val presets: List<WledPreset>? = null,
    val presetError: String? = null
)

internal class WledSetup(
    private val context: Context,
    private val scope: CoroutineScope,
    private val currentAddress: () -> String
) {
    var state by mutableStateOf(WledSetupState())
        private set
    private var discoveryJob: Job? = null
    private var presetJob: Job? = null
    private var connectionJob: Job? = null

    fun clearDeviceResults() {
        presetJob?.cancel()
        connectionJob?.cancel()
        state = state.copy(
            isLoadingPresets = false, presets = null, presetError = null, isTesting = false, connection = null
        )
    }

    fun stopDiscovery() {
        discoveryJob?.cancel()
    }

    fun testConnection() {
        val address = DeviceAddress.parse(currentAddress()) ?: return
        state = state.copy(isTesting = true)
        connectionJob = scope.launch {
            val result = withContext(Dispatchers.IO) { WledClient().test(address) }
            val message = when (result) {
                WledResult.Success -> context.getString(R.string.connection_success)
                is WledResult.Failure -> context.getString(R.string.connection_failed, result.reason)
            }
            state = state.copy(isTesting = false, connection = message.takeIf { isCurrent(address) })
        }
    }

    fun loadPresets() {
        if (state.isLoadingPresets) return
        val address = DeviceAddress.parse(currentAddress()) ?: return
        state = state.copy(isLoadingPresets = true, presetError = null)
        presetJob = scope.launch {
            val (result, presets) = withContext(Dispatchers.IO) { WledClient().readPresets(address) }
            state = state.copy(isLoadingPresets = false)
            if (!isCurrent(address)) return@launch
            state = when (result) {
                WledResult.Success -> state.copy(presets = presets)
                is WledResult.Failure -> state.copy(presetError = result.reason)
            }
        }
    }

    private fun isCurrent(address: DeviceAddress): Boolean = DeviceAddress.parse(currentAddress()) == address

    fun discover() {
        state = state.copy(isDiscovering = true, devices = emptyList(), discoveryError = null)
        discoveryJob = scope.launch {
            try {
                WledDiscovery(context).find { device ->
                    state = state.copy(devices = state.devices.orEmpty() + device)
                }
            } catch (error: IOException) {
                state = state.copy(discoveryError = error.message)
            } finally {
                state = state.copy(isDiscovering = false)
            }
        }
    }
}
