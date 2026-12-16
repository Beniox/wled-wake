package io.github.beniox.wledalarm.wled

import io.github.beniox.wledalarm.settings.MAX_BRIGHTNESS
import io.github.beniox.wledalarm.settings.MIN_BRIGHTNESS
import kotlinx.coroutines.delay
import org.json.JSONObject

internal class PresetActivation(private val stateRequest: (String?, (JSONObject) -> Boolean) -> WledResult) {
    suspend fun apply(presetId: Int, brightness: Int): WledResult {
        val inputError = when {
            presetId !in WledPreset.ID_RANGE -> "preset $presetId"
            brightness !in MIN_BRIGHTNESS..MAX_BRIGHTNESS -> "brightness $brightness"
            else -> null
        }
        if (inputError != null) return WledResult.Failure(WledFailure.INVALID_REQUEST, inputError)
        val (status, currentPreset) = readActivePreset()
        val preset = when {
            status is WledResult.Failure || currentPreset == presetId -> status
            else -> selectPreset(presetId)
        }
        return when (preset) {
            WledResult.Success -> stateRequest(WledClient.buildTurnOnBody(brightness), ::accepted)
            is WledResult.Failure -> preset
        }
    }

    private suspend fun selectPreset(presetId: Int): WledResult {
        val request = stateRequest("""{"ps":$presetId}""", ::accepted)
        if (request is WledResult.Failure) return request
        return awaitPreset(presetId)
    }

    private suspend fun awaitPreset(presetId: Int): WledResult {
        repeat(PRESET_STATUS_CHECKS) { attempt ->
            if (attempt > 0) delay(PRESET_STATUS_INTERVAL_MILLIS)
            val (status, currentPreset) = readActivePreset()
            if (status is WledResult.Failure || currentPreset == presetId) return status
        }
        return WledResult.Failure(WledFailure.PRESET_NOT_CONFIRMED, "preset $presetId")
    }

    private fun readActivePreset(): Pair<WledResult, Int?> {
        var presetId: Int? = null
        val result = stateRequest(null) { response ->
            presetId = (response.opt("ps") as? Number)?.toInt()
            presetId != null
        }
        return result to presetId
    }

    private fun accepted(response: JSONObject): Boolean = response.optBoolean("success", false)

    private companion object {
        const val PRESET_STATUS_CHECKS = 3
        const val PRESET_STATUS_INTERVAL_MILLIS = 150L
    }
}
