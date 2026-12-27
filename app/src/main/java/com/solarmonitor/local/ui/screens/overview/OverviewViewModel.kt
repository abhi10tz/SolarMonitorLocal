package com.solarmonitor.local.ui.screens.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.solarmonitor.local.SolarMonitorApp
import com.solarmonitor.local.data.EquipmentRepository
import com.solarmonitor.local.data.PlantRepository
import com.solarmonitor.local.data.realtime.DeviceLive
import com.solarmonitor.local.data.realtime.MonitoringStatus
import com.solarmonitor.local.data.realtime.RealtimeRepository
import com.solarmonitor.local.data.realtime.TelemetryCoordinator
import com.solarmonitor.local.data.realtime.offline
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class OverviewViewModel(
    plantRepository: PlantRepository,
    equipmentRepository: EquipmentRepository,
    realtime: RealtimeRepository,
    private val coordinator: TelemetryCoordinator,
) : ViewModel() {

    // Nullable: null = still loading from Room. An emptyList() initial
    // value would flash the "no plants" empty state on every cold start.
    val uiState: StateFlow<List<PlantCardUi>?> = combine(
        plantRepository.observeAll(),
        equipmentRepository.observeAll(),
        realtime.observeAllLive(),
    ) { plants, equipments, live ->
        val byPlant = equipments.groupBy { it.plantId }
        plants.map { plant ->
            val devices = byPlant[plant.id].orEmpty()
            val lives = devices.map { live[it.id] ?: offline(it) }
            PlantCardUi(
                id = plant.id,
                name = plant.name,
                ratedPowerKw = plant.ratedPowerKw,
                powerW = lives.sumOf { it.powerW },
                producing = lives.any { it.producing },
                real = lives.any { it.fromRealModule },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val refreshing: StateFlow<Boolean> = coordinator.uiState
        .map { it.scanning }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val moduleStatus: StateFlow<MonitoringStatus> = coordinator.uiState
        .map { it.status }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonitoringStatus.Idle)

    val connected: StateFlow<Boolean> = coordinator.uiState
        .map { it.streaming && it.autoPolling }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun refresh() {
        coordinator.refresh()
    }

    fun autoConnect() {
        coordinator.autoConnect()
    }

    fun localNetworkPermissionDenied() = coordinator.localNetworkPermissionDenied()

    companion object {
        fun factory(): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SolarMonitorApp
                OverviewViewModel(
                    plantRepository = app.container.plantRepository,
                    equipmentRepository = app.container.equipmentRepository,
                    realtime = app.container.realtime,
                    coordinator = app.container.coordinator,
                )
            }
        }
    }
}
