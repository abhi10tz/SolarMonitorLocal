package com.solarmonitor.local.di

import android.content.Context
import com.solarmonitor.local.data.EquipmentRepository
import com.solarmonitor.local.data.PlantRepository
import com.solarmonitor.local.data.RoomEquipmentRepository
import com.solarmonitor.local.data.RoomPlantRepository
import com.solarmonitor.local.data.local.AppDatabase
import com.solarmonitor.local.data.network.ConnectivityMonitor
import com.solarmonitor.local.data.network.DeviceDiscovery
import com.solarmonitor.local.data.network.LocalConnectivityMonitor
import com.solarmonitor.local.data.network.LocalDiscovery
import com.solarmonitor.local.data.network.LocalStreamCapture
import com.solarmonitor.local.data.network.StreamCapture
import com.solarmonitor.local.data.realtime.LocalRealtimeRepository
import com.solarmonitor.local.data.realtime.LocalTelemetry
import com.solarmonitor.local.data.realtime.RealtimeRepository
import com.solarmonitor.local.data.realtime.TelemetryCoordinator
import java.io.File

/**
 * Composition root for the app.
 *
 * Owns every long-lived object and wires them together explicitly, so each
 * dependency is a constructor argument rather than a static reference. That
 * keeps the whole graph constructible in tests, where a fake [StreamCapture]
 * or [DeviceDiscovery] can stand in for real sockets.
 *
 * Live-only app: no energy history is persisted. The Room database keeps
 * plants/equipment only; the power_samples table is unused legacy schema.
 */
class AppContainer(context: Context) {
    private val database = AppDatabase.get(context)

    val plantRepository: PlantRepository = RoomPlantRepository(database.plantDao())
    val equipmentRepository: EquipmentRepository = RoomEquipmentRepository(database.equipmentDao())

    val telemetry = LocalTelemetry()
    val discovery: DeviceDiscovery = LocalDiscovery()
    val connectivityMonitor: ConnectivityMonitor = LocalConnectivityMonitor(context)

    val coordinator = TelemetryCoordinator(
        captureDirectory = File(context.noBackupFilesDir, "capture"),
        discovery = discovery,
        createCapture = { network -> LocalStreamCapture(network) },
        telemetry = telemetry,
        networkMonitor = connectivityMonitor,
    )

    val realtime: RealtimeRepository = LocalRealtimeRepository(equipmentRepository.observeAll(), telemetry.live)
}
