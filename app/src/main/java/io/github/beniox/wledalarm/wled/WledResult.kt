package io.github.beniox.wledalarm.wled

/** Why a WLED request failed, as a category the UI can explain without technical wording. */
enum class WledFailure {
    /** No connection could be made: wrong address, light off, or a different network. */
    UNREACHABLE,

    /** The light accepted the connection but did not answer in time. */
    TIMEOUT,

    /** The device answered, but not like WLED: an HTTP error, invalid JSON or an oversized body. */
    UNEXPECTED_RESPONSE,

    /** The app refused to send an out-of-range value. */
    INVALID_REQUEST,

    /** WLED accepted the preset request but did not report the preset as active. */
    PRESET_NOT_CONFIRMED
}

sealed interface WledResult {
    data object Success : WledResult

    /** [detail] is technical context for Diagnostics only, such as an exception type or HTTP status. */
    data class Failure(val kind: WledFailure, val detail: String = "") : WledResult
}

private const val MAX_LABEL_LENGTH = 64

/**
 * Names come from devices on the network (mDNS, /json/info, presets) and are untrusted. Limiting their
 * length keeps the layout and the stored settings bounded even if a device sends an absurd value.
 */
internal fun String.toDeviceLabel(): String = trim().take(MAX_LABEL_LENGTH)
