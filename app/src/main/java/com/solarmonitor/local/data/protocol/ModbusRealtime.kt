package com.solarmonitor.local.data.protocol

data class LiveValue(
    val uid: String,
    val dcVoltage: Double,
    val acPower: Double,
    val totalEnergy: Double,
    val temperatureC: Double,
    val acVoltage: Double,
    val frequencyHz: Double,
    val panelIndex: Int,
    val gatewayId: String?,
)

object ModbusRealtime {

    const val TCP_PORT = 14889

    // Frame layout (verified against live captures, e.g. 86B frame with 2 panels):
    // [6B header: 68 00 LEN 68 10 51] [14B gateway: moduleId 4B + 7F + 9B]
    // [N x 32B panel records] [CS] [16]
    // Panel record: [uid 4B] [7F] [0x84?] [dcV u16] [acW u16] [total u32]
    //               [temp u16] [acV u16] [freq u16] [12B trailing]
    private const val HEADER_SIZE = 6
    private const val GATEWAY_SIZE = 14
    private const val PANEL_SIZE = 32

    fun decode(frame: ByteArray): List<LiveValue> {
        if (!isPollResponse(frame)) return emptyList()
        val panelsStart = HEADER_SIZE + GATEWAY_SIZE
        val end = frame.size - 2 // exclude CS + END
        if (end - panelsStart < PANEL_SIZE) return emptyList()
        val gatewayId = if (frame[HEADER_SIZE + 4] == 0x7F.toByte()) {
            bytesToHex(frame, HEADER_SIZE, 4).takeUnless { it == "00000000" }
        } else null
        val values = mutableListOf<LiveValue>()
        var i = panelsStart
        while (i + PANEL_SIZE <= end) {
            val uid = bytesToHex(frame, i, 4)
            if (uid != "00000000" && frame.getOrElse(i + 4) { 0 }.toInt() == 0x7F) {
                val dcVoltage = u16(frame, i + 6) * 0x40 / 32768.0
                val acPower = u16(frame, i + 8) * 0x200 / 32768.0
                val totalEnergy = u32(frame, i + 10) * 0x4 / 32768.0
                val temperatureC = u16(frame, i + 14) * 0x100 / 32768.0 - 40.0
                val acVoltage = u16(frame, i + 16) * 0x200 / 32768.0
                val frequencyHz = u16(frame, i + 18) * 0x80 / 32768.0
                // Idle (grid down / night / grid-sync): inverter reports 0W with
                // AC voltage/freq at 0, so relax those gates instead of dropping.
                val idle = acPower < 1.0
                val dcOk = dcVoltage in (if (idle) 0.0 else 5.0)..80.0
                val acOk = acVoltage in (if (idle) 0.0 else 100.0)..280.0
                val freqOk = frequencyHz in (if (idle) 0.0 else 45.0)..65.0
                if (dcOk && acPower in 0.0..2000.0 && totalEnergy in 0.0..1_000_000.0 &&
                    temperatureC in -40.0..150.0 && acOk && freqOk
                ) {
                    values += LiveValue(
                        uid = uid,
                        dcVoltage = dcVoltage,
                        acPower = acPower,
                        totalEnergy = totalEnergy,
                        temperatureC = temperatureC,
                        acVoltage = acVoltage,
                        frequencyHz = frequencyHz,
                        panelIndex = 1 + (i - panelsStart) / PANEL_SIZE,
                        gatewayId = gatewayId,
                    )
                }
            }
            i += PANEL_SIZE
        }
        return values
            .groupBy { it.uid }
            .map { (_, group) -> group.maxBy { it.acPower } }
            .sortedBy { it.panelIndex }
    }

    private fun isPollResponse(frame: ByteArray): Boolean {
        if (frame.size < 8 || frame[0].toInt() != 0x68 || frame[3].toInt() != 0x68 ||
            frame[4].toInt() != 0x10 || frame[5].toInt() != 0x51
        ) return false
        if (frame[frame.size - 1].toInt() != 0x16) return false
        val cs = ((frame.take(frame.size - 2).sumOf { it.toInt() and 0xFF } + 0x55) and 0xFF).toByte()
        return cs == frame[frame.size - 2]
    }

    private fun u16(bytes: ByteArray, offset: Int): Long {
        val b0 = bytes.getOrElse(offset) { 0.toByte() }.toInt() and 0xFF
        val b1 = bytes.getOrElse(offset + 1) { 0.toByte() }.toInt() and 0xFF
        return ((b0 shl 8) or b1).toLong()
    }

    private fun u32(bytes: ByteArray, offset: Int): Long {
        var v = 0L
        for (k in 0 until 4) v = (v shl 8) or (bytes.getOrElse(offset + k) { 0.toByte() }.toInt() and 0xFF).toLong()
        return v
    }

    private fun bytesToHex(bytes: ByteArray, offset: Int, count: Int): String =
        buildString {
            repeat(count) {
                append("%02X".format(bytes.getOrElse(offset + it) { 0.toByte() }.toInt() and 0xFF))
            }
        }

    fun buildAbcRequest(deviceId: String): ByteArray? {
        val idBytes = hexStringToBytes(deviceId) ?: return null
        val prefix = byteArrayOf(0x68, 0x00, 0x10, 0x68, 0x10, 0x77)
        val payload = ByteArray(6 + idBytes.size + 20)
        System.arraycopy(prefix, 0, payload, 0, prefix.size)
        System.arraycopy(idBytes, 0, payload, prefix.size, idBytes.size)
        val cs = checksum(payload)
        val frame = ByteArray(payload.size + 2)
        System.arraycopy(payload, 0, frame, 0, payload.size)
        frame[frame.size - 2] = cs
        frame[frame.size - 1] = 0x16
        return frame
    }

    private fun hexStringToBytes(hex: String): ByteArray? {
        val sanitized = hex.filter { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }
        if (sanitized.isEmpty() || sanitized.length % 2 != 0) return null
        return ByteArray(sanitized.length / 2) { i ->
            sanitized.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    private fun checksum(bytes: ByteArray): Byte =
        ((bytes.sumOf { it.toInt() and 0xFF } + 0x55) and 0xFF).toByte()
}
