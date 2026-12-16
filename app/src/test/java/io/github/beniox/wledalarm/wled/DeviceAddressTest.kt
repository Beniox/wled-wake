package io.github.beniox.wledalarm.wled

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceAddressTest {
    @Test fun acceptsPrivateAddressAndLocalHostname() {
        assertEquals("192.168.1.50", DeviceAddress.parse("http://192.168.1.50/")?.host)
        assertEquals("wled.local", DeviceAddress.parse("wled.local")?.host)
    }

    @Test fun rejectsPublicAndMalformedAddresses() {
        listOf("8.8.8.8", "localhost", "192.168.1.999", "192.168.1.1:8080", "example.com", "10.0.0.1/x")
            .forEach { assertNull(DeviceAddress.parse(it)) }
    }

    @Test fun constructsWledEndpointAndDesiredState() {
        assertEquals("http://10.0.0.5/json/state", DeviceAddress.parse("10.0.0.5")?.stateUri().toString())
        assertEquals("{\"on\":true,\"bri\":128}", WledClient.buildTurnOnBody(128))
    }

    @Test fun rejectsInvalidBrightness() {
        val address = requireNotNull(DeviceAddress.parse("10.0.0.5"))
        assertTrue(WledClient().turnOn(address, 0) is WledResult.Failure)
    }
}
