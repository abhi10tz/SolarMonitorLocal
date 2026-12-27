package com.solarmonitor.local.data.realtime

import com.solarmonitor.local.data.local.Equipment

data class DeviceLive(
    val equipmentId: Long,
    val serial: String,
    val alias: String,
    val connected: Boolean,
    val producing: Boolean,
    val powerW: Double,
    val frequencyHz: Double,
    val temperatureC: Double = 0.0,
    val panels: List<PanelReading> = emptyList(),
    val fromRealModule: Boolean = false,
)

data class PanelReading(
    val uid: String,
    val index: Int,
    val powerW: Double,
    val dcVoltage: Double,
    val temperatureC: Double,
    val acVoltage: Double,
    val frequencyHz: Double,
)

data class HistoryPoint(
    val timeMillis: Long,
    val powerW: Double,
)

fun offline(equipment: Equipment): DeviceLive = DeviceLive(
    equipmentId = equipment.id,
    serial = equipment.serial,
    alias = equipment.alias,
    connected = false,
    producing = false,
    powerW = 0.0,
    frequencyHz = 0.0,
)