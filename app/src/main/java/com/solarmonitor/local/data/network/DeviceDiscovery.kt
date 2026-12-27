package com.solarmonitor.local.data.network

/**
 * Finds inverter modules on the local network.
 *
 * Extracted as an interface so tests can substitute a fixed device list for
 * a real UDP broadcast scan, which cannot run in a JVM unit test.
 */
interface DeviceDiscovery {

    /**
     * Probes the local network for up to [timeoutMs] and returns whatever
     * modules replied. Empty when none were found.
     */
    suspend fun scan(network: WifiNetwork, timeoutMs: Long = DEFAULT_SCAN_TIMEOUT_MS): List<DiscoveredDevice>

    companion object {
        const val DEFAULT_SCAN_TIMEOUT_MS = 8_000L

        /** Port the module listens on for discovery, and the one it replies from. */
        const val PORT = 48899

        /** Discovery handshake payload expected by the module. */
        const val HANDSHAKE = "www.usr.cn"

        /** Static host the module exposes in AP mode. */
        const val MODULE_HOST = "10.10.100.254"
    }
}
