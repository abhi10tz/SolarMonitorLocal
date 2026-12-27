package com.solarmonitor.local.ui.screens.plantdetail

import com.solarmonitor.local.data.local.Equipment
import com.solarmonitor.local.data.local.Plant
import com.solarmonitor.local.data.realtime.DeviceLive

data class PlantDetailUi(
    val plant: Plant,
    val devices: List<DeviceRowUi>,
    val powerW: Double,
    val producing: Boolean,
    val real: Boolean = false,
)

data class DeviceRowUi(
    val equipment: Equipment,
    val live: DeviceLive,
)