package com.solarmonitor.local.data.network

import java.net.DatagramSocket
import java.net.Socket

/** A JVM loopback connection needs no Android network binding. */
class TestWifiNetwork : WifiNetwork {
    override val addresses = emptyList<WifiAddress>()
    var boundTcp: Socket? = null
        private set

    override fun bind(socket: Socket) {
        check(!socket.isConnected)
        boundTcp = socket
    }

    override fun bind(socket: DatagramSocket) = Unit
}
