package io.github.beniox.wledalarm.ui

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.beniox.wledalarm.automation.activateAlarmLight
import io.github.beniox.wledalarm.settings.DeviceSettings
import io.github.beniox.wledalarm.wled.DeviceAddress
import io.github.beniox.wledalarm.wled.DiscoveredWled
import io.github.beniox.wledalarm.wled.WledClient
import io.github.beniox.wledalarm.wled.WledDiscovery
import io.github.beniox.wledalarm.wled.WledFailure
import io.github.beniox.wledalarm.wled.WledPreset
import io.github.beniox.wledalarm.wled.WledResult
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal sealed interface RequestStatus {
    data object Idle : RequestStatus
    data object Running : RequestStatus
    data object Succeeded : RequestStatus
    data class Failed(val failure: WledFailure) : RequestStatus
}

private fun WledResult.toStatus(): RequestStatus = when (this) {
    WledResult.Success -> RequestStatus.Succeeded
    is WledResult.Failure -> RequestStatus.Failed(kind)
}

internal data class WledSetupState(
    val connection: RequestStatus = RequestStatus.Idle,
    val preview: RequestStatus = RequestStatus.Idle,
    val isDiscovering: Boolean = false,
    val devices: List<DiscoveredWled>? = null,
    val isDiscoveryFailed: Boolean = false,
    val isLoadingPresets: Boolean = false,
    val presets: List<WledPreset>? = null,
    val presetError: WledFailure? = null
)

/** Holds the transient, non-persisted results of talking to the light that is currently being edited. */
internal class WledSetup(
    private val context: Context,
    private val scope: CoroutineScope,
    private val currentDevice: () -> DeviceSettings,
    private val onNameFound: (DeviceAddress, String) -> Unit
) {
    var state by mutableStateOf(WledSetupState())
        private set
    private var discoveryJob: Job? = null
    private var presetJob: Job? = null
    private var connectionJob: Job? = null
    private var previewJob: Job? = null

    fun clearDeviceResults() {
        presetJob?.cancel()
        connectionJob?.cancel()
        previewJob?.cancel()
        state = state.copy(
            isLoadingPresets = false,
            presets = null,
            presetError = null,
            connection = RequestStatus.Idle,
            preview = RequestStatus.Idle
        )
    }

    fun stopDiscovery() {
        discoveryJob?.cancel()
    }

    /** Checks reachability and loads presets, so the user sees the light's state without pressing anything. */
    fun checkDevice() {
        testConnection()
        loadPresets()
    }

    fun testConnection() {
        val address = currentAddress() ?: return
        connectionJob?.cancel()
        state = state.copy(connection = RequestStatus.Running)
        connectionJob = scope.launch {
            val (result, name) = withContext(Dispatchers.IO) { WledClient().readName(address) }
            if (name.isNotBlank()) onNameFound(address, name)
            state = state.copy(connection = if (isCurrent(address)) result.toStatus() else RequestStatus.Idle)
        }
    }

    /** Fetches names for lights added by address, so the list can show a name instead of only an IP. */
    fun resolveNames(addresses: List<DeviceAddress>) {
        addresses.forEach { address ->
            scope.launch {
                val (_, name) = withContext(Dispatchers.IO) { WledClient().readName(address) }
                if (name.isNotBlank()) onNameFound(address, name)
            }
        }
    }

    fun preview(device: DeviceSettings) {
        val address = DeviceAddress.parse(device.address) ?: return
        previewJob?.cancel()
        state = state.copy(preview = RequestStatus.Running)
        previewJob = scope.launch {
            val result = withContext(Dispatchers.IO) { activateAlarmLight(WledClient(), address, device) }
            state = state.copy(preview = if (isCurrent(address)) result.toStatus() else RequestStatus.Idle)
        }
    }

    fun loadPresets() {
        if (state.isLoadingPresets) return
        val address = currentAddress() ?: return
        state = state.copy(isLoadingPresets = true, presetError = null)
        presetJob = scope.launch {
            val (result, presets) = withContext(Dispatchers.IO) { WledClient().readPresets(address) }
            state = state.copy(isLoadingPresets = false)
            if (!isCurrent(address)) return@launch
            state = when (result) {
                WledResult.Success -> state.copy(presets = presets)
                is WledResult.Failure -> state.copy(presetError = result.kind)
            }
        }
    }

    fun discover() {
        discoveryJob?.cancel()
        state = state.copy(isDiscovering = true, devices = emptyList(), isDiscoveryFailed = false)
        discoveryJob = scope.launch {
            try {
                WledDiscovery(context).find { device ->
                    state = state.copy(devices = state.devices.orEmpty() + device)
                }
            } catch (error: IOException) {
                Log.w("WledDiscovery", "Discovery failed", error)
                state = state.copy(isDiscoveryFailed = true)
            } finally {
                state = state.copy(isDiscovering = false)
            }
        }
    }

    private fun currentAddress(): DeviceAddress? = DeviceAddress.parse(currentDevice().address)

    private fun isCurrent(address: DeviceAddress): Boolean = currentAddress() == address
}
