package com.solarmonitor.local.data.realtime

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Live readings for saved equipment. Devices without fresh readings report zero watts. */
interface RealtimeRepository {

    /** Latest reading for every saved device, keyed by equipment id. */
    fun observeAllLive(): StateFlow<Map<Long, DeviceLive>>

    /** Latest reading for a saved device, or null while the device is absent. */
    fun liveDevice(equipmentId: Long): Flow<DeviceLive?>
}
