package io.github.beniox.wledalarm.settings

import io.github.beniox.wledalarm.wled.WledFailure
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** How an alarm or sunrise run ended. Stored as data so the UI can describe it in the user's language. */
enum class RunStatus {
    /** Requests were sent; [RunRecord.lights] holds the result per light. */
    SENT,

    /** Alarm only: requests are in flight. Replaced by the final record when they finish. */
    SENDING,
    SYNC_OFF,
    NO_LIGHT,

    /** Alarm only: the notification arrived too long after the alarm started ringing. */
    TOO_LATE,

    /** Sunrise only: the alarm moved or was turned off after the sunrise was planned. */
    SKIPPED,
    TIMED_OUT,

    /** An unexpected error stopped the run; [RunRecord.detail] names it. */
    CRASHED
}

/** Result for one light; [failure] is null when the light accepted the command. */
data class LightOutcome(val address: String, val failure: WledFailure?)

data class RunRecord(
    val atMillis: Long,
    val status: RunStatus,
    val lights: List<LightOutcome> = emptyList(),
    /** Technical context such as the power state or an exception type. Never notification text. */
    val detail: String = ""
)

/** Last outcomes, kept locally for the Diagnostics dialog. */
data class DiagnosticLog(
    /** Technical metadata of the last notification from a selected alarm app (category, flags), never its text. */
    val lastEvent: String = "",
    val lastAlarm: RunRecord? = null,
    val lastSunrise: RunRecord? = null
)

internal object RunRecordJson {
    fun write(record: RunRecord): String = JSONObject()
        .put("at", record.atMillis)
        .put("status", record.status.name)
        .put("detail", record.detail)
        .put("lights", JSONArray(record.lights.map(::writeLight)))
        .toString()

    /** Returns null for missing, older or damaged records instead of showing something misleading. */
    fun read(json: String?): RunRecord? {
        if (json.isNullOrBlank()) return null
        return try {
            val root = JSONObject(json)
            val lights = root.getJSONArray("lights")
            RunRecord(
                atMillis = root.getLong("at"),
                status = RunStatus.valueOf(root.getString("status")),
                lights = List(lights.length()) { readLight(lights.getJSONObject(it)) },
                detail = root.optString("detail")
            )
        } catch (_: JSONException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun writeLight(light: LightOutcome): JSONObject = JSONObject()
        .put("address", light.address)
        .put("failure", light.failure?.name ?: JSONObject.NULL)

    private fun readLight(json: JSONObject): LightOutcome = LightOutcome(
        address = json.getString("address"),
        failure = if (json.isNull("failure")) null else WledFailure.valueOf(json.getString("failure"))
    )
}
