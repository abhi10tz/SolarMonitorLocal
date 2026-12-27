package com.solarmonitor.local.data.network

import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.Socket
import java.nio.ByteBuffer

/** Keeps discovery and streaming on the same interface without changing process-wide routing. */
interface WifiNetwork {
    val addresses: List<WifiAddress>
    fun bind(socket: Socket)
    fun bind(socket: DatagramSocket)
}

data class WifiAddress(val address: Inet4Address, val prefixLength: Int) {
    fun broadcast(): InetAddress? {
        if (prefixLength !in 1..30) return null // No directed broadcast on point-to-point links.
        val hostMask = -1 ushr prefixLength
        val ip = ByteBuffer.wrap(address.address).int
        return InetAddress.getByAddress(ByteBuffer.allocate(4).putInt(ip or hostMask).array())
    }
}
