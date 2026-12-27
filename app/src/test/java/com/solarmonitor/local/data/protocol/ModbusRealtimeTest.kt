package com.solarmonitor.local.data.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModbusRealtimeTest {

    // Synthetic 86-byte response from one gateway, with a producing panel and an idle panel.
    private val response = """
        68 00 56 68 10 51
        AB CD 12 34 7F 00 00 00 00 00 00 00 00 00
        0A 00 00 01 7F 84 40 00 19 00 00 00 20 00 20 80 39 80 32 00
        00 00 00 00 00 00 00 00 00 00 00 00
        0A 00 00 02 7F 84 00 00 00 00 00 00 40 00 1E 00 00 00 00 00
        00 00 00 00 00 00 00 00 00 00 00 00
        98 16
    """.trim().split(Regex("\\s+")).map { it.toInt(16).toByte() }.toByteArray()

    @Test
    fun `decodes gateway identity and metrics for producing and idle panels`() {
        val readings = ModbusRealtime.decode(response)

        assertEquals(listOf("0A000001", "0A000002"), readings.map { it.uid })
        assertEquals(listOf(1, 2), readings.map { it.panelIndex })
        assertEquals(listOf("ABCD1234", "ABCD1234"), readings.map { it.gatewayId })
        assertEquals(listOf(100.0, 0.0), readings.map { it.acPower })
        assertEquals(listOf(32.0, 0.0), readings.map { it.dcVoltage })
        assertEquals(listOf(230.0, 0.0), readings.map { it.acVoltage })
        assertEquals(listOf(50.0, 0.0), readings.map { it.frequencyHz })
        assertEquals(listOf(25.0, 20.0), readings.map { it.temperatureC })
        assertEquals(listOf(1.0, 2.0), readings.map { it.totalEnergy })
    }

    @Test
    fun `zero gateway ID and an invalid producing frequency leave the idle panel usable`() {
        response.fill(0, fromIndex = 6, toIndex = 10)
        response[20 + 18] = 70 // first panel's frequency is now 70 Hz
        updateResponseChecksum()

        val reading = ModbusRealtime.decode(response).single()
        assertEquals("0A000002", reading.uid)
        assertEquals(2, reading.panelIndex)
        assertNull(reading.gatewayId)
    }

    @Test
    fun `an unrecognized gateway record leaves its panels available for direct matching`() {
        response[10] = 0
        updateResponseChecksum()

        val readings = ModbusRealtime.decode(response)
        assertEquals(listOf("0A000001", "0A000002"), readings.map { it.uid })
        assertTrue(readings.all { it.gatewayId == null })
    }

    private fun updateResponseChecksum() {
        response[response.lastIndex - 1] = (response.dropLast(2).sumOf { it.toInt() } + 0x55).toByte()
    }

    @Test
    fun `a corrupt response contributes no readings`() {
        response[response.lastIndex - 1] = 0
        assertTrue(ModbusRealtime.decode(response).isEmpty())
    }

    @Test
    fun `poll request has the expected framing and checksum`() {
        val frame = requireNotNull(ModbusRealtime.buildAbcRequest("01020304"))

        assertEquals(0x68, frame.first().toInt() and 0xFF)
        assertEquals(0x16, frame.last().toInt() and 0xFF)
        val expectedChecksum = ((frame.dropLast(2).sumOf { it.toInt() } + 0x55) and 0xFF)
        assertEquals(expectedChecksum, frame[frame.lastIndex - 1].toInt() and 0xFF)
    }

    @Test
    fun `poll request rejects an invalid odd-length id`() {
        assertEquals(null, ModbusRealtime.buildAbcRequest("123"))
    }

    @Test
    fun `checksum uses unsigned bytes for ids with high bytes`() {
        val frame = requireNotNull(ModbusRealtime.buildAbcRequest("AABBCCDD"))

        val expectedChecksum = ((frame.dropLast(2).sumOf { it.toInt() and 0xFF } + 0x55) and 0xFF)
        assertEquals(expectedChecksum, frame[frame.lastIndex - 1].toInt() and 0xFF)
    }
}
