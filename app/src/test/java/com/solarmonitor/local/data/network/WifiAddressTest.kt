package com.solarmonitor.local.data.network

import java.net.Inet4Address
import java.net.InetAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WifiAddressTest {
    private val ip = InetAddress.getByName("192.168.25.22") as Inet4Address

    @Test
    fun `broadcast uses the wifi prefix instead of assuming a slash 24`() {
        assertEquals("192.168.25.255", WifiAddress(ip, 24).broadcast()?.hostAddress)
        assertEquals("192.168.31.255", WifiAddress(ip, 20).broadcast()?.hostAddress)
        assertEquals("192.168.25.31", WifiAddress(ip, 28).broadcast()?.hostAddress)
    }

    @Test
    fun `no broadcast on point to point or host routes`() {
        assertNull(WifiAddress(ip, 31).broadcast())
        assertNull(WifiAddress(ip, 32).broadcast())
    }
}
