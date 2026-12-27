package com.solarmonitor.local.ui.screens.deviceconfig

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.solarmonitor.local.SolarMonitorApp
import com.solarmonitor.local.data.EquipmentRepository
import com.solarmonitor.local.data.local.Equipment
import com.solarmonitor.local.data.realtime.DeviceLive
import com.solarmonitor.local.data.realtime.RealtimeRepository
import com.solarmonitor.local.ui.screens.DetailState
import com.solarmonitor.local.ui.screens.asDetailState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class DeviceConfigViewModel(
    equipmentId: Long,
    equipmentRepository: EquipmentRepository,
    realtime: RealtimeRepository,
) : ViewModel() {

    val equipment: StateFlow<DetailState<Equipment>> = equipmentRepository
        .observe(equipmentId)
        .asDetailState(viewModelScope)

    val live: StateFlow<DeviceLive?> = realtime
        .liveDevice(equipmentId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        fun factory(equipmentId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SolarMonitorApp
                DeviceConfigViewModel(
                    equipmentId = equipmentId,
                    equipmentRepository = app.container.equipmentRepository,
                    realtime = app.container.realtime,
                )
            }
        }
    }
}
