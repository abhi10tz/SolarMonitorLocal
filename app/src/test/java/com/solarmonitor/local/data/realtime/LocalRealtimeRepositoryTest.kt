package com.solarmonitor.local.data.realtime

import com.solarmonitor.local.data.local.Equipment
import com.solarmonitor.local.data.protocol.LiveValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class LocalRealtimeRepositoryTest {
    private val equipment = MutableStateFlow(emptyList<Equipment>())
    private val readings = MutableStateFlow(emptyMap<String, LiveValue>())
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val repository = LocalRealtimeRepository(equipment, readings, scope)
    private val live = repository.observeAllLive()

    private val first = Equipment(id = 1, plantId = 10, serial = " 0a000001 ")
    private val second = Equipment(id = 2, plantId = 20, serial = "0A000002")
    private val gateway = Equipment(id = 3, plantId = 10, serial = "AB000001")
    private val left = LiveValue(
        uid = "0A000001", dcVoltage = 32.0, acPower = 120.0, totalEnergy = 0.0,
        temperatureC = 25.0, acVoltage = 230.0, frequencyHz = 50.0,
        panelIndex = 1, gatewayId = gateway.serial,
    )
    private val right = left.copy(uid = "0A000002", acPower = 80.0, panelIndex = 2)

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun `two saved panels get their own watts across plants`() {
        equipment.value = listOf(first, second)
        val unsaved = left.copy(uid = "0A000003", panelIndex = 3)
        readings.value = listOf(left, right, unsaved).associateBy { it.uid }

        assertEquals(120.0, live.value.getValue(first.id).powerW, 0.0)
        assertEquals(80.0, live.value.getValue(second.id).powerW, 0.0)
        assertEquals(listOf(left.uid), live.value.getValue(first.id).panels.map { it.uid })
        assertEquals(listOf(right.uid), live.value.getValue(second.id).panels.map { it.uid })
        assertEquals(2, live.value.getValue(second.id).panels.single().index)
    }

    @Test
    fun `one saved panel keeps its module total and excludes readings from another gateway`() {
        equipment.value = listOf(first)
        val otherModule = left.copy(uid = "0B000001", gatewayId = "AB000002")
        readings.value = listOf(right, otherModule, left).associateBy { it.uid }

        val device = live.value.getValue(first.id)
        assertEquals(200.0, device.powerW, 0.0)
        assertEquals(listOf(left.uid, right.uid), device.panels.map { it.uid })
    }

    @Test
    fun `a saved module receives panels without their own registration`() {
        readings.value = listOf(left, right).associateBy { it.uid }
        equipment.value = listOf(gateway)
        assertEquals(200.0, live.value.getValue(gateway.id).powerW, 0.0)

        equipment.value = listOf(gateway, first)
        assertEquals(80.0, live.value.getValue(gateway.id).powerW, 0.0)
        assertEquals(120.0, live.value.getValue(first.id).powerW, 0.0)
    }

    @Test
    fun `saved row edits deletions and loss of readings reach all observers`() = runBlocking {
        equipment.value = listOf(first, second)
        val other = right.copy(gatewayId = "AB000002")
        readings.value = listOf(left, other).associateBy { it.uid }
        val device = repository.liveDevice(second.id)
        assertEquals(80.0, requireNotNull(device.first()).powerW, 0.0)

        equipment.value = listOf(second.copy(alias = "East roof"))
        assertNull(repository.liveDevice(first.id).first())
        assertEquals(setOf(second.id), live.value.keys)
        assertEquals("East roof", requireNotNull(device.first()).alias)
        assertEquals(80.0, requireNotNull(device.first()).powerW, 0.0)

        readings.value = emptyMap()
        assertEquals(offline(second.copy(alias = "East roof")), device.first())
    }

    @Test
    fun `duplicate serials count once and deleting the oldest transfers the reading`() {
        val duplicate = first.copy(id = 4, plantId = 20, serial = left.uid)
        equipment.value = listOf(duplicate, first)
        readings.value = mapOf(left.uid to left)
        assertEquals(120.0, live.value.getValue(first.id).powerW, 0.0)
        assertFalse(live.value.getValue(duplicate.id).connected)

        equipment.value = listOf(duplicate)
        assertEquals(120.0, live.value.getValue(duplicate.id).powerW, 0.0)
    }

    @Test
    fun `a missing gateway ID only permits direct panel matches`() {
        equipment.value = listOf(first)
        readings.value = listOf(left, right).map { it.copy(gatewayId = null) }.associateBy { it.uid }

        assertEquals(120.0, live.value.getValue(first.id).powerW, 0.0)
    }
}
