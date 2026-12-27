package com.solarmonitor.local.data.realtime

import com.solarmonitor.local.data.local.Equipment
import com.solarmonitor.local.data.protocol.LiveValue
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class LocalRealtimeRepository(
    equipment: Flow<List<Equipment>>,
    readings: Flow<Map<String, LiveValue>>,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : RealtimeRepository {

    private val allLive = combine(equipment, readings, ::overlay)
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    override fun observeAllLive(): StateFlow<Map<Long, DeviceLive>> = allLive

    override fun liveDevice(equipmentId: Long): Flow<DeviceLive?> =
        allLive.map { it[equipmentId] }.distinctUntilChanged()

    private fun overlay(equipment: List<Equipment>, readings: Map<String, LiveValue>): Map<Long, DeviceLive> {
        // Duplicate saved serials refer to the same hardware. Credit the oldest registration.
        val bySerial = equipment.groupBy { it.serial.trim().uppercase() }
            .mapValues { (_, registrations) -> registrations.minBy { it.id } }
        val byDevice = mutableMapOf<Long, MutableList<LiveValue>>()
        for ((gatewayId, panels) in readings.values.groupBy { it.gatewayId }) {
            // A single matching panel serial can stand in for its multi-panel module.
            val moduleOwner = gatewayId?.let { id ->
                bySerial[id] ?: panels.mapNotNull { bySerial[it.uid] }.singleOrNull()
            }
            for (panel in panels) {
                val owner = bySerial[panel.uid] ?: moduleOwner ?: continue
                byDevice.getOrPut(owner.id) { mutableListOf() }.add(panel)
            }
        }
        return equipment.associate { device ->
            val panels = byDevice[device.id]
            device.id to if (panels == null) offline(device) else liveOf(device, panels)
        }
    }

    private fun panels(values: List<LiveValue>): List<PanelReading> =
        values.sortedBy { it.panelIndex }.map { v ->
            PanelReading(
                uid = v.uid,
                index = v.panelIndex,
                powerW = round1(v.acPower),
                dcVoltage = round1(v.dcVoltage),
                temperatureC = round1(v.temperatureC),
                acVoltage = round1(v.acVoltage),
                frequencyHz = round1(v.frequencyHz),
            )
        }

    private fun liveOf(equipment: Equipment, values: List<LiveValue>): DeviceLive {
        val watts = values.sumOf { it.acPower }
        val primary = values.maxBy { it.acPower }
        return DeviceLive(
            equipmentId = equipment.id,
            serial = equipment.serial,
            alias = equipment.alias,
            connected = true,
            producing = watts >= 10.0,
            powerW = round1(watts),
            frequencyHz = round1(primary.frequencyHz),
            temperatureC = round1(primary.temperatureC),
            panels = panels(values),
            fromRealModule = true,
        )
    }

    private companion object {
        fun round1(value: Double): Double = (value * 10.0).roundToInt() / 10.0
    }
}
