package com.solarmonitor.local.ui.screens.localconnect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.solarmonitor.local.SolarMonitorApp
import com.solarmonitor.local.data.network.DiscoveredDevice
import com.solarmonitor.local.data.protocol.ModbusRealtime
import com.solarmonitor.local.data.realtime.TelemetryCoordinator

class LocalConnectViewModel(private val coordinator: TelemetryCoordinator) : ViewModel() {

    val state = coordinator.uiState

    fun scan() = coordinator.refresh()

    fun start(device: DiscoveredDevice) {
        coordinator.connect(device)
    }

    fun stop() = coordinator.stop()

    fun setRecording(enabled: Boolean) = coordinator.setRecording(enabled)

    fun localNetworkPermissionDenied() = coordinator.localNetworkPermissionDenied()

    fun sendCommand(bytes: ByteArray) {
        coordinator.sendCommand(bytes)
    }

    fun pollLive(device: DiscoveredDevice) {
        val id = device.id ?: return
        ModbusRealtime.buildAbcRequest(id)?.let(coordinator::sendCommand)
    }

    fun toggleAutoPoll(device: DiscoveredDevice) = coordinator.toggleAutoPoll(device)

    companion object {
        fun factory(): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SolarMonitorApp
                LocalConnectViewModel(app.container.coordinator)
            }
        }
    }
}
