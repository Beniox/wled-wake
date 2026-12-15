package dev.wledalarm.wled

import dev.wledalarm.settings.MAX_BRIGHTNESS
import dev.wledalarm.settings.MIN_BRIGHTNESS
import java.io.IOException
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL
import org.json.JSONException
import org.json.JSONObject

sealed interface WledResult {
    data object Success : WledResult
    data class Failure(val reason: String) : WledResult
}

class WledClient(
    private val connectionFactory: (URL) -> HttpURLConnection = {
        it.openConnection(Proxy.NO_PROXY) as HttpURLConnection
    }
) {
    fun test(address: DeviceAddress): WledResult = request(address.infoUri().toURL(), null) { response ->
        response.optString("ver").isNotBlank()
    }

    fun isWledDevice(address: DeviceAddress): Boolean = request(address.infoUri().toURL(), null) { response ->
        response.optString("brand").equals("WLED", ignoreCase = true) && response.optJSONObject("leds") != null
    } == WledResult.Success

    fun readPresets(address: DeviceAddress): Pair<WledResult, List<WledPreset>> {
        var presets = emptyList<WledPreset>()
        val result = request(address.presetsUri().toURL(), null) { response ->
            presets = WledPreset.readCatalog(response)
            true
        }
        return result to presets
    }

    fun turnOn(address: DeviceAddress, brightness: Int): WledResult {
        if (brightness !in MIN_BRIGHTNESS..MAX_BRIGHTNESS) return WledResult.Failure("Invalid brightness")
        return request(address.stateUri().toURL(), buildTurnOnBody(brightness)) { response ->
            response.optBoolean("success", false)
        }
    }

    fun applyPreset(address: DeviceAddress, presetId: Int): WledResult {
        if (presetId !in WledPreset.ID_RANGE) return WledResult.Failure("Invalid preset")
        return request(address.stateUri().toURL(), """{"on":true,"ps":$presetId}""") { response ->
            response.optBoolean("success", false)
        }
    }

    private fun request(url: URL, body: String?, valid: (JSONObject) -> Boolean): WledResult = try {
        execute(url, body, valid)
    } catch (error: IOException) {
        WledResult.Failure(error.javaClass.simpleName)
    } catch (error: JSONException) {
        WledResult.Failure(error.javaClass.simpleName)
    }

    private fun execute(url: URL, body: String?, valid: (JSONObject) -> Boolean): WledResult {
        val connection = openConnection(url, body)
        return try {
            writeBody(connection, body)
            readResponse(connection, valid)
        } finally {
            connection.disconnect()
        }
    }

    private fun writeBody(connection: HttpURLConnection, body: String?) {
        if (body != null) connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
    }

    private fun openConnection(url: URL, body: String?): HttpURLConnection = connectionFactory(url).apply {
        connectTimeout = CONNECT_TIMEOUT_MILLIS
        readTimeout = READ_TIMEOUT_MILLIS
        instanceFollowRedirects = false
        requestMethod = if (body == null) "GET" else "POST"
        setRequestProperty("Accept", "application/json")
        if (body != null) {
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
    }

    private fun readResponse(connection: HttpURLConnection, valid: (JSONObject) -> Boolean): WledResult {
        if (connection.responseCode !in HTTP_OK_MIN..HTTP_OK_MAX) {
            return WledResult.Failure(
                "HTTP ${connection.responseCode}"
            )
        }
        val response = connection.inputStream.bufferedReader().use { it.readText() }
        return if (valid(JSONObject(response))) WledResult.Success else WledResult.Failure("Unexpected WLED response")
    }

    companion object {
        private const val CONNECT_TIMEOUT_MILLIS = 2_000
        private const val READ_TIMEOUT_MILLIS = 3_000
        private const val HTTP_OK_MIN = 200
        private const val HTTP_OK_MAX = 299
        fun buildTurnOnBody(brightness: Int): String = "{\"on\":true,\"bri\":$brightness}"
    }
}
