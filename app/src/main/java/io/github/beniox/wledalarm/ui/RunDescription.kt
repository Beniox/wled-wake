package io.github.beniox.wledalarm.ui

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.beniox.wledalarm.R
import io.github.beniox.wledalarm.settings.DeviceSettings
import io.github.beniox.wledalarm.settings.LightOutcome
import io.github.beniox.wledalarm.settings.RunRecord
import io.github.beniox.wledalarm.settings.RunStatus
import io.github.beniox.wledalarm.wled.DeviceAddress
import io.github.beniox.wledalarm.wled.WledFailure

/** A plain-language explanation of a failed request, without technical terms. */
@StringRes
internal fun WledFailure.messageRes(): Int = when (this) {
    WledFailure.UNREACHABLE -> R.string.failure_unreachable
    WledFailure.TIMEOUT -> R.string.failure_timeout
    WledFailure.UNEXPECTED_RESPONSE -> R.string.failure_unexpected
    WledFailure.INVALID_REQUEST -> R.string.failure_invalid
    WledFailure.PRESET_NOT_CONFIRMED -> R.string.failure_preset
}

@StringRes
private fun RunStatus.messageRes(): Int = when (this) {
    RunStatus.SENT -> R.string.run_sent
    RunStatus.SENDING -> R.string.run_sending
    RunStatus.SYNC_OFF -> R.string.run_sync_off
    RunStatus.NO_LIGHT -> R.string.run_no_light
    RunStatus.TOO_LATE -> R.string.run_too_late
    RunStatus.SKIPPED -> R.string.run_skipped
    RunStatus.TIMED_OUT -> R.string.run_timed_out
    RunStatus.CRASHED -> R.string.run_crashed
}

/** One line for the run, one per light, and the technical detail last, so the outcome reads first. */
@Composable
internal fun describeRun(record: RunRecord, devices: List<DeviceSettings>): String {
    val flags = DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH
    val time = DateUtils.formatDateTime(LocalContext.current, record.atMillis, flags)
    val lines = listOf(stringResource(R.string.run_line, time, stringResource(record.status.messageRes()))) +
        record.lights.map { describeLight(it, devices) } +
        listOfNotNull(record.detail.ifBlank { null })
    return lines.joinToString("\n")
}

@Composable
private fun describeLight(light: LightOutcome, devices: List<DeviceSettings>): String {
    val name = devices.firstOrNull { DeviceAddress.parse(it.address)?.host == light.address }?.displayName()
        ?: light.address
    val result = light.failure?.let { stringResource(it.messageRes()) } ?: stringResource(R.string.light_ok)
    return stringResource(R.string.light_result, name, result)
}
