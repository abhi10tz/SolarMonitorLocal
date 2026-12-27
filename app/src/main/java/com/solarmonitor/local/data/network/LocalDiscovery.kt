package com.solarmonitor.local.data.network

import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class DiscoveredDevice(
    val raw: String,
    val ip: String?,
    val id: String?,
    val mac: String?,
)

/**
 * UDP broadcast discovery for inverter modules.
 *
 * Sends the handshake to the static AP-mode host, the subnet broadcast
 * address and `255.255.255.255`, then collects replies for the scan window.
 */
class LocalDiscovery : DeviceDiscovery {

    override suspend fun scan(network: WifiNetwork, timeoutMs: Long): List<DiscoveredDevice> =
        withContext(Dispatchers.IO) {
            val results = LinkedHashMap<String, DiscoveredDevice>()
            try {
                DatagramSocket(null).use { socket ->
                    network.bind(socket)
                    socket.reuseAddress = true
                    socket.bind(java.net.InetSocketAddress(DeviceDiscovery.PORT))
                    socket.broadcast = true
                    socket.soTimeout = 500
                    val targets = buildSet {
                        add(InetAddress.getByName(DeviceDiscovery.MODULE_HOST))
                        add(InetAddress.getByName("255.255.255.255"))
                        network.addresses.mapNotNullTo(this) { it.broadcast() }
                    }
                    val ownIps = network.addresses.map { it.address.hostAddress }.toSet()

                    val collect: (DatagramPacket) -> Unit = { packet ->
                        val senderIp: String? = packet.address?.hostAddress
                        if (senderIp !in ownIps) {
                            val bytes = ByteArray(packet.length)
                            System.arraycopy(packet.data, packet.offset, bytes, 0, packet.length)
                            val text = String(bytes)
                            if (text.isNotBlank()) {
                                val device = parse(text, senderIp)
                                // Key by ip + raw: two modules can send identical
                                // reply strings but live at different IPs.
                                results["${device.ip}|${device.raw}"] = device
                            }
                        }
                    }

                    val deadline = System.currentTimeMillis() + timeoutMs
                    while (System.currentTimeMillis() < deadline) {
                        ensureActive()
                        val payload = DeviceDiscovery.HANDSHAKE.toByteArray(Charsets.UTF_8)
                        for (target in targets) {
                            socket.send(DatagramPacket(payload, payload.size, target, DeviceDiscovery.PORT))
                        }
                        val windowEnd = minOf(deadline, System.currentTimeMillis() + 900)
                        while (System.currentTimeMillis() < windowEnd) {
                            ensureActive()
                            val packet = DatagramPacket(ByteArray(1024), 1024)
                            try {
                                socket.receive(packet)
                                collect(packet)
                            } catch (_: java.net.SocketTimeoutException) {
                                continue
                            }
                        }
                        if (System.currentTimeMillis() < deadline) delay(400)
                    }
                }
            } catch (_: IOException) {
                // A disappearing Wi-Fi route is retried by the coordinator.
            }
            results.values.toList()
        }

    private fun parse(raw: String, fromIp: String?): DiscoveredDevice {
        val fields = raw.split(",", "/", "|", " ").map { it.trim() }.filter { it.isNotBlank() }
        val ip = fields.firstOrNull { Regex("^\\d{1,3}(\\.\\d{1,3}){3}$").matches(it) } ?: fromIp
        val number = fields.firstOrNull { Regex("^\\d{6,}$").matches(it) }
        val mac = fields.firstOrNull { Regex("^([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}$").matches(it) }
        return DiscoveredDevice(raw = raw, ip = ip, id = number, mac = mac)
    }
}
