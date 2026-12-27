package com.solarmonitor.local.data.network

import com.solarmonitor.local.data.protocol.FrameDecoder
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class LocalFrame(
    val channel: String,
    val direction: String,
    val timestamp: Long,
    val bytes: ByteArray,
) {
    val hex: String get() = bytes.joinToString(" ") { "%02X".format(it) }
    val ascii: String get() = buildString {
        bytes.forEach { b ->
            append(if (b.toInt() in 32..126) b.toInt().toChar() else '.')
        }
    }

    override fun equals(other: Any?): Boolean = other is LocalFrame &&
        channel == other.channel &&
        direction == other.direction &&
        timestamp == other.timestamp &&
        bytes.contentEquals(other.bytes)

    override fun hashCode(): Int = 31 * (channel.hashCode() + direction.hashCode() + timestamp.hashCode()) +
        bytes.contentHashCode()
}

/** TCP and UDP transport for a single monitoring session. */
class LocalStreamCapture(
    private val network: WifiNetwork,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : StreamCapture {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val tcp = Socket()
    private var udp: DatagramSocket? = null
    private val _frames = MutableSharedFlow<LocalFrame>(extraBufferCapacity = 1024)
    private val _errors = MutableSharedFlow<StreamError>(extraBufferCapacity = 1)
    override val frames = _frames.asSharedFlow()
    override val errors = _errors.asSharedFlow()

    override fun start(ip: String, tcpPort: Int, udpListen: Boolean) {
        scope.launch { readTcp(ip, tcpPort) }
        if (udpListen) scope.launch { listenUdp() }
    }

    override fun sendCommand(bytes: ByteArray) {
        if (!tcp.isConnected || tcp.isClosed) return
        scope.launch {
            try {
                tcp.getOutputStream().apply {
                    write(bytes)
                    flush()
                }
                _frames.emit(LocalFrame("TCP", "TX", System.currentTimeMillis(), bytes))
            } catch (_: SecurityException) {
                _errors.tryEmit(StreamError.PERMISSION_DENIED)
            } catch (_: IOException) {
                // The TCP reader reports connection loss.
            }
        }
    }

    @Synchronized
    override fun stop() {
        scope.cancel()
        udp?.close()
        try {
            tcp.close()
        } catch (_: IOException) {
        }
    }

    private suspend fun readTcp(ip: String, port: Int) {
        var error = StreamError.DISCONNECTED
        try {
            network.bind(tcp)
            tcp.connect(InetSocketAddress(ip, port), 5000)
            _frames.emit(LocalFrame("TCP", "CONNECT", System.currentTimeMillis(), ByteArray(0)))
            val chunk = ByteArray(4096)
            val decoder = FrameDecoder()
            val input = tcp.getInputStream()
            while (scope.isActive) {
                val count = input.read(chunk)
                if (count < 0) break
                decoder.decode(chunk, count).forEach { frame ->
                    _frames.emit(LocalFrame("TCP", "RX", System.currentTimeMillis(), frame))
                }
                if (decoder.isOverflowed) decoder.clear()
            }
        } catch (_: IOException) {
            // Both EOF and a socket failure terminate this session.
        } catch (_: SecurityException) {
            error = StreamError.PERMISSION_DENIED
        } finally {
            if (scope.isActive) {
                _errors.tryEmit(error)
            }
            stop()
        }
    }

    private suspend fun listenUdp() {
        try {
            DatagramSocket(null).use { listener ->
                synchronized(this) {
                    if (!scope.isActive) return
                    udp = listener
                }
                network.bind(listener)
                listener.reuseAddress = true
                listener.bind(InetSocketAddress(DeviceDiscovery.PORT))
                listener.soTimeout = 500
                val buffer = ByteArray(4096)
                while (scope.isActive) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    try {
                        listener.receive(packet)
                    } catch (_: SocketTimeoutException) {
                        continue
                    }
                    _frames.emit(LocalFrame("UDP", "RX", System.currentTimeMillis(), buffer.copyOf(packet.length)))
                }
            }
        } catch (_: IOException) {
            // Live polling can continue over TCP when UDP is unavailable.
        } catch (_: SecurityException) {
            if (scope.isActive) _errors.tryEmit(StreamError.PERMISSION_DENIED)
        }
    }
}
