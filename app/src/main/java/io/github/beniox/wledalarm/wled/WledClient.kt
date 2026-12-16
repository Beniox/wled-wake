package io.github.beniox.wledalarm.wled

import io.github.beniox.wledalarm.settings.MAX_BRIGHTNESS
import io.github.beniox.wledalarm.settings.MIN_BRIGHTNESS
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.SocketTimeoutException
import java.net.URL
import org.json.JSONException
import org.json.JSONObject

class WledClient(
    private val connectionFactory: (URL) -> HttpURLConnection = {
        it.openConnection(Proxy.NO_PROXY) as HttpURLConnection
    }
) {
    /** Checks that the light answers like WLED and returns the name configured on it, which may be blank. */
    fun readName(address: DeviceAddress): Pair<WledResult, String> {
        var name = ""
        val result = request(address.infoUri().toURL(), null) { response ->
            name = response.optString("name").toDeviceLabel()
            response.optString("ver").isNotBlank()
        }
        return result to name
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
        if (brightness !in MIN_BRIGHTNESS..MAX_BRIGHTNESS) {
            return WledResult.Failure(WledFailure.INVALID_REQUEST, "brightness $brightness")
        }
        return request(address.stateUri().toURL(), buildTurnOnBody(brightness)) { response ->
            response.optBoolean("success", false)
        }
    }

    /**
     * Starts WLED's built-in sunrise (nightlight mode 3). WLED runs a sunset instead when the light is on,
     * so the same request switches it off first; "bri" is parsed before "on", which stores the brightness
     * the sunrise ends at (WLED's briLast). WLED caps the sunrise effect at [MAX_SUNRISE_MINUTES].
     */
    fun startSunrise(address: DeviceAddress, brightness: Int, minutes: Int): WledResult {
        val error = when {
            brightness !in MIN_BRIGHTNESS..MAX_BRIGHTNESS -> "Invalid brightness"
            minutes !in 1..MAX_SUNRISE_MINUTES -> "Invalid sunrise duration"
            else -> null
        }
        if (error != null) return WledResult.Failure(WledFailure.INVALID_REQUEST, error)
        return request(address.stateUri().toURL(), buildSunriseBody(brightness, minutes)) { response ->
            response.optBoolean("success", false)
        }
    }

    suspend fun applyPreset(address: DeviceAddress, presetId: Int, brightness: Int): WledResult {
        val url = address.stateUri().toURL()
        return PresetActivation { body, valid ->
            request(url, body, PRESET_REQUEST_TIMEOUTS, valid)
        }.apply(presetId, brightness)
    }

    private fun request(
        url: URL,
        body: String?,
        timeouts: RequestTimeouts = DEFAULT_TIMEOUTS,
        valid: (JSONObject) -> Boolean
    ): WledResult = try {
        execute(url, body, timeouts, valid)
    } catch (error: SocketTimeoutException) {
        WledResult.Failure(WledFailure.TIMEOUT, error.javaClass.simpleName)
    } catch (error: ResponseTooLargeException) {
        WledResult.Failure(WledFailure.UNEXPECTED_RESPONSE, error.javaClass.simpleName)
    } catch (error: IOException) {
        WledResult.Failure(WledFailure.UNREACHABLE, error.javaClass.simpleName)
    } catch (error: JSONException) {
        WledResult.Failure(WledFailure.UNEXPECTED_RESPONSE, error.javaClass.simpleName)
    }

    private fun execute(
        url: URL,
        body: String?,
        timeouts: RequestTimeouts,
        valid: (JSONObject) -> Boolean
    ): WledResult {
        val connection = openConnection(url, body, timeouts)
        return try {
            if (body != null) connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            readResponse(connection, valid)
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(url: URL, body: String?, timeouts: RequestTimeouts): HttpURLConnection =
        connectionFactory(url).apply {
            connectTimeout = timeouts.connectMillis
            readTimeout = timeouts.readMillis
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
            return WledResult.Failure(WledFailure.UNEXPECTED_RESPONSE, "HTTP ${connection.responseCode}")
        }
        val response = connection.inputStream.use(::readLimited)
        return if (valid(JSONObject(response))) {
            WledResult.Success
        } else {
            WledResult.Failure(WledFailure.UNEXPECTED_RESPONSE, "Unexpected JSON")
        }
    }

    companion object {
        private val DEFAULT_TIMEOUTS = RequestTimeouts(2_000, 3_000)
        private val PRESET_REQUEST_TIMEOUTS = RequestTimeouts(550, 700)
        private const val HTTP_OK_MIN = 200
        private const val HTTP_OK_MAX = 299
        const val MAX_SUNRISE_MINUTES = 60
        private const val NIGHTLIGHT_SUNRISE_MODE = 3

        fun buildTurnOnBody(brightness: Int): String = "{\"on\":true,\"bri\":$brightness}"

        fun buildSunriseBody(brightness: Int, minutes: Int): String =
            """{"on":false,"bri":$brightness,"nl":{"on":true,"dur":$minutes,"mode":$NIGHTLIGHT_SUNRISE_MODE}}"""
    }
}

private data class RequestTimeouts(val connectMillis: Int, val readMillis: Int)

/** Large enough for a full WLED presets.json, small enough that a hostile device cannot exhaust memory. */
private const val MAX_RESPONSE_BYTES = 256 * 1024
private const val READ_CHUNK_BYTES = 8 * 1024

private class ResponseTooLargeException : IOException("Response exceeds $MAX_RESPONSE_BYTES bytes")

private fun readLimited(input: InputStream): String {
    val body = ByteArrayOutputStream()
    val chunk = ByteArray(READ_CHUNK_BYTES)
    var count = input.read(chunk)
    while (count >= 0) {
        body.write(chunk, 0, count)
        if (body.size() > MAX_RESPONSE_BYTES) throw ResponseTooLargeException()
        count = input.read(chunk)
    }
    return body.toString(Charsets.UTF_8.name())
}
