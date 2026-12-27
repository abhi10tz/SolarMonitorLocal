package com.solarmonitor.local.data.realtime

import com.solarmonitor.local.data.network.ConnectivityMonitor
import com.solarmonitor.local.data.network.DeviceDiscovery
import com.solarmonitor.local.data.network.DiscoveredDevice
import com.solarmonitor.local.data.network.LocalFrame
import com.solarmonitor.local.data.network.StreamCapture
import com.solarmonitor.local.data.network.StreamError
import com.solarmonitor.local.data.network.TestWifiNetwork
import com.solarmonitor.local.data.network.WifiNetwork
import java.io.File
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.job
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TelemetryCoordinatorTest {
    @get:Rule val temporary = TemporaryFolder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val module = DiscoveredDevice("test module", "192.0.2.1", "12345678", null)
    private val network = TestWifiNetwork()
    private val route = MutableStateFlow<WifiNetwork?>(network)
    private val streams = mutableListOf<FakeStream>()
    private var scans = 0
    private var scanResult: suspend () -> List<DiscoveredDevice> = { listOf(module) }
    private lateinit var coordinator: TelemetryCoordinator
    private lateinit var directory: File

    @Before
    fun setUp() {
        directory = File(temporary.root, "capture")
        coordinator = TelemetryCoordinator(
            captureDirectory = directory,
            discovery = object : DeviceDiscovery {
                override suspend fun scan(network: WifiNetwork, timeoutMs: Long): List<DiscoveredDevice> {
                    assertEquals(route.value, network)
                    scans++
                    return scanResult()
                }
            },
            createCapture = { FakeStream(it).also(streams::add) },
            telemetry = LocalTelemetry(),
            networkMonitor = object : ConnectivityMonitor { override val wifi = route },
            scope = scope,
        )
    }

    @After
    fun tearDown() {
        coordinator.stop()
        scope.cancel()
    }

    @Test
    fun `stop discards a late scan result and holds until the user reconnects`() {
        lateinit var reply: Continuation<List<DiscoveredDevice>>
        scanResult = { suspendCoroutine { reply = it } }
        coordinator.connect(module)
        coordinator.refresh()
        coordinator.refresh()
        assertTrue(coordinator.uiState.value.scanning)
        assertEquals(1, scans)

        coordinator.stop()
        reply.resume(listOf(module))
        route.value = TestWifiNetwork()
        coordinator.autoConnect()
        val stopped = coordinator.uiState.value
        assertFalse(stopped.scanning)
        assertFalse(stopped.streaming)
        assertTrue(stopped.devices.isEmpty())
        assertTrue(streams.single().stopped)
        assertEquals(1, scans)

        scanResult = { listOf(module) }
        coordinator.refresh()
        assertTrue(coordinator.uiState.value.streaming)
        assertEquals(2, streams.size)
    }

    @Test
    fun `stop cancels a scheduled retry and old transport events cannot affect a new connection`() {
        route.value = TestWifiNetwork()
        assertEquals(0, scans)
        coordinator.autoConnect()
        val first = streams.single()
        first.errors.tryEmit(StreamError.DISCONNECTED)
        assertTrue(coordinator.uiState.value.reconnecting)

        coordinator.stop()
        route.value = null
        route.value = TestWifiNetwork()
        assertFalse(coordinator.uiState.value.reconnecting)
        assertEquals(1, scans)
        // Only the app-wide connectivity observer should survive Stop.
        assertEquals(1, scope.coroutineContext.job.children.count { it.isActive })

        coordinator.connect(module)
        first.frames.tryEmit(LocalFrame("UDP", "RX", 0, byteArrayOf(1)))
        first.errors.tryEmit(StreamError.DISCONNECTED)
        val state = coordinator.uiState.value
        assertTrue(state.streaming)
        assertTrue(state.frames.isEmpty())
        assertFalse(state.reconnecting)
    }

    @Test
    fun `monitoring only writes frames between explicit recording actions`() {
        coordinator.autoConnect()
        val stream = streams.single()
        fun receive(byte: Byte) = stream.frames.tryEmit(LocalFrame("TCP", "RX", 0, byteArrayOf(byte)))

        receive(0x41)
        assertEquals(1, coordinator.uiState.value.frames.size)
        assertFalse(directory.exists())

        coordinator.setRecording(true)
        val file = File(coordinator.uiState.value.capturePath)
        assertTrue(coordinator.uiState.value.recording)
        receive(0x42)
        coordinator.setRecording(false)
        receive(0x43)

        val contents = file.readText()
        assertFalse(contents.contains("41 | A"))
        assertTrue(contents.contains("42 | B"))
        assertFalse(contents.contains("43 | C"))
        assertTrue(coordinator.uiState.value.autoPolling)

        coordinator.setRecording(true)
        stream.errors.tryEmit(StreamError.DISCONNECTED)
        assertFalse(coordinator.uiState.value.recording)
        coordinator.connect(module)
        assertFalse(coordinator.uiState.value.recording)
    }

    @Test
    fun `monitoring waits for wifi and reconnects on the replacement route`() {
        route.value = null
        coordinator.autoConnect()
        assertEquals(0, scans)
        assertEquals(MonitoringStatus.WaitingForWifi, coordinator.uiState.value.status)

        route.value = network
        val first = streams.single()
        assertEquals(network, first.network)
        route.value = TestWifiNetwork()
        assertTrue(first.stopped)
        assertEquals(route.value, streams.last().network)
        assertEquals(2, scans)

        route.value = null
        assertTrue(streams.last().stopped)
        assertFalse(coordinator.uiState.value.streaming)
        assertTrue(coordinator.uiState.value.devices.isEmpty())
    }

    @Test
    fun `denied permission stops the session until explicitly granted again`() {
        coordinator.autoConnect()
        val stream = streams.single()
        stream.errors.tryEmit(StreamError.PERMISSION_DENIED)
        assertTrue(stream.stopped)
        assertFalse(coordinator.uiState.value.reconnecting)
        assertEquals(MonitoringStatus.PermissionDenied, coordinator.uiState.value.status)
        route.value = TestWifiNetwork()
        assertEquals(1, scans)
        coordinator.refresh()
        assertEquals(2, scans)
        assertTrue(coordinator.uiState.value.streaming)
    }

    @Test
    fun `permission lost during discovery stops retries`() {
        scanResult = { throw SecurityException() }
        coordinator.autoConnect()
        assertEquals(1, scans)
        assertEquals(MonitoringStatus.PermissionDenied, coordinator.uiState.value.status)
        assertFalse(coordinator.uiState.value.scanning)
    }

    private class FakeStream(val network: WifiNetwork) : StreamCapture {
        override val frames = MutableSharedFlow<LocalFrame>(extraBufferCapacity = 4)
        override val errors = MutableSharedFlow<StreamError>(extraBufferCapacity = 1)
        var stopped = false
        override fun start(ip: String, tcpPort: Int, udpListen: Boolean) {}
        override fun sendCommand(bytes: ByteArray) {}
        override fun stop() { stopped = true }
    }
}
