package io.github.beniox.wledalarm.wled

import org.json.JSONObject

data class WledPreset(val id: Int, val name: String) {
    companion object {
        val ID_RANGE = 1..250

        fun readCatalog(json: JSONObject): List<WledPreset> = ID_RANGE.mapNotNull { id ->
            json.optJSONObject(id.toString())?.let { preset ->
                WledPreset(id, preset.optString("n").toDeviceLabel())
            }
        }
    }
}
