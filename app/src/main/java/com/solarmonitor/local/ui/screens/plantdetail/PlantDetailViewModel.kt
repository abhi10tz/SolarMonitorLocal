package com.solarmonitor.local.ui.screens.plantdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.solarmonitor.local.SolarMonitorApp
import com.solarmonitor.local.data.EquipmentRepository
import com.solarmonitor.local.data.PlantRepository
import com.solarmonitor.local.data.local.Equipment
import com.solarmonitor.local.data.realtime.HistoryPoint
import com.solarmonitor.local.data.realtime.RealtimeRepository
import com.solarmonitor.local.data.realtime.TelemetryCoordinator
import com.solarmonitor.local.data.realtime.offline
import com.solarmonitor.local.ui.screens.DetailState
import com.solarmonitor.local.ui.screens.asDetailState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PlantDetailViewModel(
    plantId: Long,
    plantRepository: PlantRepository,
    private val equipmentRepository: EquipmentRepository,
    realtime: RealtimeRepository,
    private val coordinator: TelemetryCoordinator,
) : ViewModel() {

    val uiState: StateFlow<DetailState<PlantDetailUi>> = combine(
        plantRepository.observe(plantId),
        equipmentRepository.observeForPlant(plantId),
        realtime.observeAllLive(),
    ) { plant, equipments, live ->
        if (plant == null) return@combine null
        val devices = equipments.map { DeviceRowUi(it, live[it.id] ?: offline(it)) }
        PlantDetailUi(
            plant = plant,
            devices = devices,
            powerW = devices.sumOf { it.live.powerW },
            producing = devices.any { it.live.producing },
            real = devices.any { it.live.fromRealModule },
        )
    }.asDetailState(viewModelScope)

    private val _history = MutableStateFlow<List<HistoryPoint>>(emptyList())
    val history: StateFlow<List<HistoryPoint>> = _history.asStateFlow()

    val refreshing: StateFlow<Boolean> = coordinator.uiState
        .map { it.scanning }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    init {
        // Live-only session chart: append each live emission, keep the last
        // 10 minutes in memory. Nothing is persisted — when the screen is
        // gone, the chart starts over.
        viewModelScope.launch {
            uiState.collect { state ->
                val ui = state.item
                if (ui != null) {
                    val now = System.currentTimeMillis()
                    val windowStart = now - HISTORY_WINDOW_MILLIS
                    _history.value = (_history.value + HistoryPoint(now, ui.powerW))
                        .filter { it.timeMillis >= windowStart }.takeLast(600)
                }
            }
        }
    }

    fun refresh() {
        coordinator.refresh()
    }

    fun localNetworkPermissionDenied() = coordinator.localNetworkPermissionDenied()

    fun deleteEquipment(equipment: Equipment) {
        viewModelScope.launch {
            equipmentRepository.delete(equipment.id)
        }
    }

    companion object {
        private const val HISTORY_WINDOW_MILLIS = 10 * 60_000L

        fun factory(plantId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SolarMonitorApp
                PlantDetailViewModel(
                    plantId = plantId,
                    plantRepository = app.container.plantRepository,
                    equipmentRepository = app.container.equipmentRepository,
                    realtime = app.container.realtime,
                    coordinator = app.container.coordinator,
                )
            }
        }
    }
}
