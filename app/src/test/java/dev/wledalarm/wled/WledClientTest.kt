package dev.wledalarm.wled

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import org.junit.Assert.assertEquals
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

    @Test fun reportsNetworkFailure() {
        val client = WledClient { FakeConnection(failure = IOException("unreachable")) }
        assertTrue(client.turnOn(address, 128) is WledResult.Failure)
    }

    @Test fun rejectsUnexpectedResponseAndHttpError() {
        assertTrue(WledClient { FakeConnection(response = "{}") }.turnOn(address, 128) is WledResult.Failure)
        assertEquals(WledResult.Failure("HTTP 503"), WledClient { FakeConnection(status = 503) }.turnOn(address, 128))
    }

    @Test fun verifiesDeviceInfoWithoutChangingLight() {
        val connection = FakeConnection(response = "{\"ver\":\"0.15.0\"}")
        assertEquals(WledResult.Success, WledClient { connection }.test(address))
        assertEquals("GET", connection.requestMethod)
    }
}
