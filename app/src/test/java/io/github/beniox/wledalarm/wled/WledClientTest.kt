package io.github.beniox.wledalarm.wled

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WledClientTest {
    private val address = requireNotNull(DeviceAddress.parse("192.168.1.5"))

    private class FakeConnection(
        private val status: Int = 200,
        private val response: String = "{\"success\":true}",
        private val failure: IOException? = null
    ) : HttpURLConnection(URL("http://192.168.1.5")) {
        val sent = ByteArrayOutputStream()
        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun usingProxy(): Boolean = false
        override fun getOutputStream() = sent
        override fun getResponseCode(): Int {
            failure?.let { throw it }
            return status
        }
        override fun getInputStream() = ByteArrayInputStream(response.toByteArray())
    }

    @Test fun sendsDesiredStateToWled() {
        val connection = FakeConnection()
        val client = WledClient { connection }
        assertEquals(WledResult.Success, client.turnOn(address, 128))
        assertEquals("{\"on\":true,\"bri\":128}", connection.sent.toString())
    }

    @Test fun reportsUnreachableLight() {
        val client = WledClient { FakeConnection(failure = IOException("unreachable")) }
        assertEquals(WledFailure.UNREACHABLE, client.turnOn(address, 128).failureKind())
    }

    @Test fun reportsTimeoutSeparatelyFromUnreachable() {
        val client = WledClient { FakeConnection(failure = SocketTimeoutException()) }
        assertEquals(WledFailure.TIMEOUT, client.turnOn(address, 128).failureKind())
    }

    @Test fun rejectsUnexpectedResponseAndHttpError() {
        val unexpected = WledClient { FakeConnection(response = "{}") }.turnOn(address, 128)
        val httpError = WledClient { FakeConnection(status = 503) }.turnOn(address, 128)
        assertEquals(WledFailure.UNEXPECTED_RESPONSE, unexpected.failureKind())
        assertEquals(WledResult.Failure(WledFailure.UNEXPECTED_RESPONSE, "HTTP 503"), httpError)
    }

    @Test fun rejectsOversizedResponseWithoutReadingItAll() {
        val oversized = "{\"success\":true,\"pad\":\"" + "x".repeat(300 * 1024) + "\"}"
        val result = WledClient { FakeConnection(response = oversized) }.turnOn(address, 128)
        assertEquals(WledFailure.UNEXPECTED_RESPONSE, result.failureKind())
    }

    @Test fun shortensOverlongDeviceName() {
        val name = "a".repeat(500)
        val client = WledClient { FakeConnection(response = """{"ver":"0.15.0","name":"$name"}""") }
        assertEquals(64, client.readName(address).second.length)
    }

    @Test fun verifiesDeviceInfoWithoutChangingLight() {
        val connection = FakeConnection(response = "{\"ver\":\"0.15.0\"}")
        assertEquals(WledResult.Success, WledClient { connection }.readName(address).first)
        assertEquals("GET", connection.requestMethod)
    }

    @Test fun startsSunriseFromOffWithTargetBrightness() {
        val connection = FakeConnection()

        assertEquals(WledResult.Success, WledClient { connection }.startSunrise(address, 200, 20))
        assertEquals(
            """{"on":false,"bri":200,"nl":{"on":true,"dur":20,"mode":3}}""",
            connection.sent.toString()
        )
    }

    @Test fun rejectsSunriseLongerThanWledSupports() {
        val connection = FakeConnection()

        assertEquals(
            WledFailure.INVALID_REQUEST,
            WledClient { connection }.startSunrise(address, 200, 61).failureKind()
        )
        assertEquals("", connection.sent.toString())
    }

    @Test fun readsConfiguredNameFromDeviceInfo() {
        val client = WledClient { FakeConnection(response = """{"ver":"0.15.0","name":" Bedroom "}""") }

        assertEquals(WledResult.Success to "Bedroom", client.readName(address))
    }

    @Test fun loadsOnlyValidPresetSlotsInNumericOrder() {
        val response = """{"10":{"n":"Morning"},"0":{},"3":{"n":"Warm"},"251":{},"9":false}"""
        val client = WledClient { url ->
            assertEquals("/presets.json", url.path)
            FakeConnection(response = response)
        }
        val (result, presets) = client.readPresets(address)
        assertEquals(WledResult.Success, result)
        assertEquals(listOf(WledPreset(3, "Warm"), WledPreset(10, "Morning")), presets)
    }

    @Test fun appliesBrightnessOnlyAfterWledConfirmsPreset() = runBlocking {
        val initialState = FakeConnection(response = """{"ps":3}""")
        val preset = FakeConnection()
        val pendingState = FakeConnection(response = """{"ps":3}""")
        val appliedState = FakeConnection(response = """{"ps":7,"bri":220}""")
        val brightness = FakeConnection()
        val requests = ArrayDeque(listOf(initialState, preset, pendingState, appliedState, brightness))
        val client = WledClient { url ->
            assertEquals("/json/state", url.path)
            requests.removeFirst()
        }
        assertEquals(WledResult.Success, client.applyPreset(address, 7, 42))
        assertEquals("""{"ps":7}""", preset.sent.toString())
        assertEquals("GET", pendingState.requestMethod)
        assertEquals("GET", appliedState.requestMethod)
        assertEquals("""{"on":true,"bri":42}""", brightness.sent.toString())
        assertFalse(brightness.instanceFollowRedirects)
        assertTrue(requests.isEmpty())
    }

    @Test fun adjustsBrightnessWithoutRestartingAnAlreadyActivePreset() = runBlocking {
        val brightness = FakeConnection()
        val requests = ArrayDeque(listOf(FakeConnection(response = """{"ps":7}"""), brightness))
        val client = WledClient { requests.removeFirst() }

        assertEquals(WledResult.Success, client.applyPreset(address, 7, 42))
        assertEquals("""{"on":true,"bri":42}""", brightness.sent.toString())
        assertTrue(requests.isEmpty())
    }

    @Test fun neverSendsBrightnessWhenPresetDoesNotTakeEffect() = runBlocking {
        val preset = FakeConnection()
        val states = List(3) { FakeConnection(response = """{"ps":3}""") }
        val requests = ArrayDeque(listOf(FakeConnection(response = """{"ps":3}"""), preset) + states)
        val client = WledClient { requests.removeFirst() }

        assertEquals(WledFailure.PRESET_NOT_CONFIRMED, client.applyPreset(address, 7, 42).failureKind())
        assertTrue(states.all { it.requestMethod == "GET" })
        assertTrue(requests.isEmpty())
    }

    @Test fun discoveryRequiresWledIdentity() {
        val otherDevice = WledClient { FakeConnection(response = """{"ver":"1.0"}""") }
        val wled = WledClient { FakeConnection(response = """{"brand":"WLED","leds":{"count":12}}""") }
        assertFalse(otherDevice.isWledDevice(address))
        assertTrue(wled.isWledDevice(address))
    }

    private fun WledResult.failureKind(): WledFailure? = (this as? WledResult.Failure)?.kind
}
