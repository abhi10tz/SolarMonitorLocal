package com.solarmonitor.local.data.network

import java.net.InetAddress
import java.net.ServerSocket
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class LocalStreamCaptureTest {
    @Test
    fun `orderly TCP shutdown reports that the module disconnected`() = runBlocking {
        val loopback = InetAddress.getLoopbackAddress()
        ServerSocket(0, 1, loopback).use { server ->
            server.soTimeout = 5_000
            val network = TestWifiNetwork()
            val stream = LocalStreamCapture(network)
            try {
                withTimeout(5_000) {
                    val connected = async(start = CoroutineStart.UNDISPATCHED) { stream.frames.first() }
                    val disconnected = async(start = CoroutineStart.UNDISPATCHED) { stream.errors.first() }
                    stream.start(checkNotNull(loopback.hostAddress), server.localPort, udpListen = false)
                    server.accept().use {
                        assertEquals("CONNECT", connected.await().direction)
                    }
                    assertEquals(StreamError.DISCONNECTED, disconnected.await())
                    assertNotNull(network.boundTcp)
                }
            } finally {
                stream.stop()
            }
        }
    }
}
