package com.solarmonitor.local.data.realtime

import com.solarmonitor.local.data.network.CaptureLog
import com.solarmonitor.local.data.network.ConnectivityMonitor
import com.solarmonitor.local.data.network.DeviceDiscovery
import com.solarmonitor.local.data.network.DiscoveredDevice
import com.solarmonitor.local.data.network.LocalFrame
import com.solarmonitor.local.data.network.StreamCapture
import com.solarmonitor.local.data.network.StreamError
import com.solarmonitor.local.data.network.WifiNetwork
import com.solarmonitor.local.data.protocol.LiveValue
import com.solarmonitor.local.data.protocol.ModbusRealtime
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class LocalConnectUiState(
    val scanning: Boolean = false,
    val reconnecting: Boolean = false,
    val status: MonitoringStatus = MonitoringStatus.Idle,
    val devices: List<DiscoveredDevice> = emptyList(),
    val connectedIp: String? = null,
    val frames: List<LocalFrame> = emptyList(),
    val capturePath: String = "",
    val recording: Boolean = false,
    val latestLive: List<LiveValue> = emptyList(),
    val autoPolling: Boolean = false,
) {
    val streaming: Boolean get() = connectedIp != null
}

/** Owns the scan, transport and polling jobs for one local monitoring session. */
class TelemetryCoordinator(
    captureDirectory: File,
    private val discovery: DeviceDiscovery,
    private val createCapture: (WifiNetwork) -> StreamCapture,
    private val telemetry: LocalTelemetry,
    networkMonitor: ConnectivityMonitor,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private enum class Monitoring { READY, ACTIVE, STOPPED }

    private val log = CaptureLog(captureDirectory)
    private val _uiState = MutableStateFlow(LocalConnectUiState())
    val uiState: StateFlow<LocalConnectUiState> = _uiState.asStateFlow()

    private var wifi: WifiNetwork? = null
    private var monitoring = Monitoring.READY
    private var scanJob: Job? = null
    private var streamJob: Job? = null
    private var pollJob: Job? = null
    private var reconnectJob: Job? = null
    private var reconnectAttempts = 0
    private var capture: StreamCapture? = null

    init {
        scope.launch { networkMonitor.wifi.collect(::onWifiChanged) }
    }

    @Synchronized
    private fun onWifiChanged(network: WifiNetwork?) {
        if (network == wifi) return
        wifi = network
        _uiState.update { it.copy(devices = emptyList()) }
        if (monitoring != Monitoring.ACTIVE) return
        endMonitoring(MonitoringStatus.WaitingForWifi)
        if (network != null) startScan()
    }

    @Synchronized
    fun autoConnect() {
        if (monitoring == Monitoring.STOPPED) return
        monitoring = Monitoring.ACTIVE
        scanIfDisconnected()
    }

    private fun scanIfDisconnected() {
        if (capture == null && !_uiState.value.reconnecting) startScan()
    }

    @Synchronized
    fun refresh() {
        monitoring = Monitoring.ACTIVE
        cancelReconnect()
        startScan()
    }

    private fun startScan() {
        if (_uiState.value.scanning) return
        val network = wifi
        if (network == null) {
            _uiState.update { it.copy(status = MonitoringStatus.WaitingForWifi) }
            return
        }
        _uiState.update { it.copy(scanning = true, status = MonitoringStatus.Scanning) }
        scanJob = scope.launch {
            val found = try {
                scanForModule(network)
            } catch (_: SecurityException) {
                synchronized(this@TelemetryCoordinator) {
                    if (isActive) localNetworkPermissionDenied()
                }
                return@launch
            }
            synchronized(this@TelemetryCoordinator) {
                if (!isActive) return@launch
                _uiState.update { it.copy(scanning = false, devices = found) }
                val module = found.firstOrNull { it.ip == DeviceDiscovery.MODULE_HOST }
                    ?: found.firstOrNull { it.ip != null }
                if (module == null) {
                    _uiState.update { it.copy(status = MonitoringStatus.NoModule) }
                } else {
                    openModule(module, network)
                }
            }
        }
    }

    private suspend fun scanForModule(network: WifiNetwork): List<DiscoveredDevice> {
        val context = currentCoroutineContext()
        repeat(MAX_SCAN_ATTEMPTS) { attempt ->
            val found = discovery.scan(network)
            context.ensureActive()
            if (found.isNotEmpty()) return found
            if (attempt + 1 < MAX_SCAN_ATTEMPTS) {
                val waitMillis = SCAN_BACKOFF_MILLIS shl attempt
                _uiState.update {
                    if (context.isActive) it.copy(status = MonitoringStatus.Retrying(waitMillis / 1000)) else it
                }
                delay(waitMillis)
            }
        }
        return emptyList()
    }

    @Synchronized
    fun connect(device: DiscoveredDevice) {
        if (device.ip == null) {
            _uiState.update { it.copy(status = MonitoringStatus.MissingAddress) }
            return
        }
        monitoring = Monitoring.ACTIVE
        cancelReconnect()
        scanJob?.cancel()
        _uiState.update { it.copy(scanning = false) }
        val network = wifi
        if (network == null) {
            _uiState.update { it.copy(status = MonitoringStatus.WaitingForWifi) }
            return
        }
        openModule(device, network)
    }

    private fun openModule(device: DiscoveredDevice, network: WifiNetwork) {
        val ip = device.ip ?: return
        if (_uiState.value.connectedIp != ip) {
            closeStream()
            val stream = createCapture(network)
            capture = stream
            _uiState.update { it.copy(connectedIp = ip, frames = emptyList(), status = MonitoringStatus.Connected(ip)) }
            // Subscribe before opening the socket so even an immediate connection failure is observed.
            streamJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                launch(start = CoroutineStart.UNDISPATCHED) {
                    stream.frames.collect { frame ->
                        synchronized(this@TelemetryCoordinator) {
                            if (capture === stream) acceptFrame(frame)
                        }
                    }
                }
                launch(start = CoroutineStart.UNDISPATCHED) {
                    stream.errors.collect { error ->
                        synchronized(this@TelemetryCoordinator) {
                            if (capture !== stream) return@collect
                            when (error) {
                                StreamError.PERMISSION_DENIED -> localNetworkPermissionDenied()
                                StreamError.DISCONNECTED -> {
                                    closeStream()
                                    _uiState.update { it.copy(status = MonitoringStatus.Disconnected) }
                                    scheduleReconnect()
                                }
                            }
                        }
                    }
                }
            }
            stream.start(ip, ModbusRealtime.TCP_PORT, udpListen = true)
            if (capture !== stream) return
        }
        startPolling(device)
    }

    private fun acceptFrame(frame: LocalFrame) {
        if (_uiState.value.recording) {
            try {
                if (!log.append(frame)) stopRecording(MonitoringStatus.RecordingFull)
            } catch (_: IOException) {
                stopRecording(MonitoringStatus.WriteFailed)
            }
        }
        val live = if (frame.direction == "RX") ModbusRealtime.decode(frame.bytes) else emptyList()
        if (live.isNotEmpty()) {
            reconnectAttempts = 0
            telemetry.update(live)
        }
        _uiState.update {
            it.copy(frames = (it.frames + frame).takeLast(300), latestLive = live.ifEmpty { it.latestLive })
        }
    }

    @Synchronized
    fun setRecording(enabled: Boolean) {
        val stream = capture ?: return
        scope.launch {
            synchronized(this@TelemetryCoordinator) {
                val state = _uiState.value
                if (capture !== stream || state.recording == enabled) return@launch
                if (enabled) {
                    val ip = state.connectedIp ?: return@launch
                    try {
                        val file = log.start(ip)
                        _uiState.update { it.copy(recording = true, capturePath = file.absolutePath) }
                    } catch (_: IOException) {
                        _uiState.update { it.copy(status = MonitoringStatus.RecordingFailed) }
                    }
                } else {
                    stopRecording(MonitoringStatus.RecordingSaved)
                }
            }
        }
    }

    private fun stopRecording(status: MonitoringStatus) {
        log.stop()
        _uiState.update { it.copy(recording = false, status = status) }
    }

    private fun scheduleReconnect() {
        if (_uiState.value.scanning || reconnectAttempts >= MAX_RECONNECT_ATTEMPTS) return
        val waitMillis = RECONNECT_BACKOFF_MILLIS shl reconnectAttempts
        reconnectAttempts++
        _uiState.update { it.copy(reconnecting = true, status = MonitoringStatus.Reconnecting(waitMillis / 1000)) }
        reconnectJob = scope.launch {
            delay(waitMillis)
            synchronized(this@TelemetryCoordinator) {
                if (!isActive || monitoring != Monitoring.ACTIVE) return@launch
                _uiState.update { it.copy(reconnecting = false) }
                scanIfDisconnected()
            }
        }
    }

    private fun cancelReconnect() {
        reconnectJob?.cancel()
        reconnectAttempts = 0
        _uiState.update { it.copy(reconnecting = false) }
    }

    private fun startPolling(device: DiscoveredDevice) {
        val stream = capture ?: return
        val request = device.id?.let(ModbusRealtime::buildAbcRequest)
        stopPolling()
        if (request == null) {
            _uiState.update { it.copy(status = MonitoringStatus.MissingId) }
            return
        }
        pollJob = scope.launch {
            while (isActive) {
                stream.sendCommand(request)
                delay(POLL_INTERVAL_MILLIS)
            }
        }
        _uiState.update {
            it.copy(autoPolling = true, status = MonitoringStatus.Polling(device.id, POLL_INTERVAL_MILLIS / 1000))
        }
    }

    private fun stopPolling() {
        pollJob?.cancel()
        pollJob = null
        _uiState.update { it.copy(autoPolling = false) }
    }

    @Synchronized
    fun toggleAutoPoll(device: DiscoveredDevice) {
        if (_uiState.value.autoPolling) stopPolling() else startPolling(device)
    }

    @Synchronized
    fun sendCommand(bytes: ByteArray) {
        capture?.sendCommand(bytes)
    }

    private fun closeStream() {
        val previous = capture
        capture = null
        streamJob?.cancel()
        stopPolling()
        previous?.stop()
        log.stop()
        telemetry.clear()
        _uiState.update { it.copy(connectedIp = null, recording = false, latestLive = emptyList()) }
    }

    private fun endMonitoring(status: MonitoringStatus) {
        scanJob?.cancel()
        cancelReconnect()
        closeStream()
        _uiState.update { it.copy(scanning = false, status = status) }
    }

    @Synchronized
    fun stop() {
        monitoring = Monitoring.STOPPED
        endMonitoring(MonitoringStatus.Stopped)
    }

    @Synchronized
    fun localNetworkPermissionDenied() {
        if (monitoring != Monitoring.STOPPED) monitoring = Monitoring.READY
        endMonitoring(MonitoringStatus.PermissionDenied)
    }

    private companion object {
        const val POLL_INTERVAL_MILLIS = 5_000L
        const val MAX_SCAN_ATTEMPTS = 3
        const val SCAN_BACKOFF_MILLIS = 2_000L
        const val MAX_RECONNECT_ATTEMPTS = 4
        const val RECONNECT_BACKOFF_MILLIS = 3_000L
    }
}
