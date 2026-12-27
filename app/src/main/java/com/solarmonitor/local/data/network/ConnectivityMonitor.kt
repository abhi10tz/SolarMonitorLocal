package com.solarmonitor.local.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.Socket
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

interface ConnectivityMonitor {
    /** A Wi-Fi network with an IPv4 address, even when mobile data is the default. */
    val wifi: Flow<WifiNetwork?>
}

private data class AndroidWifiNetwork(
    private val network: Network,
    override val addresses: List<WifiAddress>,
) : WifiNetwork {
    override fun bind(socket: Socket) = network.bindSocket(socket)
    override fun bind(socket: DatagramSocket) = network.bindSocket(socket)
}

class LocalConnectivityMonitor(context: Context) : ConnectivityMonitor {
    private val manager = checkNotNull(context.getSystemService(ConnectivityManager::class.java))

    override val wifi: Flow<WifiNetwork?> = callbackFlow {
        val networks = linkedMapOf<Network, AndroidWifiNetwork>()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                val addresses = linkProperties.linkAddresses.mapNotNull {
                    val address = it.address as? Inet4Address ?: return@mapNotNull null
                    WifiAddress(address, it.prefixLength)
                }
                if (addresses.isEmpty()) {
                    networks.remove(network)
                } else {
                    networks[network] = AndroidWifiNetwork(network, addresses)
                }
                trySend(networks.values.firstOrNull())
            }

            override fun onLost(network: Network) {
                networks.remove(network)
                trySend(networks.values.firstOrNull())
            }
        }
        // The inverter access point has no internet connection. Don't require validation.
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        manager.registerNetworkCallback(request, callback)
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()
}
