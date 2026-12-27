package com.solarmonitor.local.data.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameDecoderTest {

    private val decoder = FrameDecoder()

    /**
     * Builds a frame the decoder will accept. The decoder inspects only the
     * length byte at index 2, the `0x16` end marker and the checksum, so the
     * payload content is free-form.
     */
    private fun frame(payload: ByteArray): ByteArray {
        val len = payload.size + 5 // 0x68 + LEN + payload + checksum + 0x16
        val body = byteArrayOf(0x68, 0x00, len.toByte()) + payload
        val checksum = ((body.sumOf { it.toInt() and 0xFF } + 0x55) and 0xFF).toByte()
        return body + byteArrayOf(checksum, 0x16)
    }

    @Test
    fun `decodes a frame delivered in a single read`() {
        val f = frame(byteArrayOf(0x0A, 0x0B, 0x0C))

        val out = decoder.decode(f)

        assertEquals(1, out.size)
        assertArrayEquals(f, out[0])
    }

    @Test
    fun `decodes a frame split across three reads`() {
        // 85 bytes, matching the real 86-byte power frame closely enough to
        // exercise the same path.
        val f = frame(ByteArray(80) { it.toByte() })

        val first = decoder.decode(f.copyOfRange(0, 1))
        val second = decoder.decode(f.copyOfRange(1, 41))
        val third = decoder.decode(f.copyOfRange(41, f.size))

        assertTrue(first.isEmpty())
        assertTrue(second.isEmpty())
        assertEquals(1, third.size)
        assertArrayEquals(f, third[0])
    }

    @Test
    fun `handles a read boundary that splits the length byte`() {
        val f = frame(ByteArray(50) { it.toByte() })

        val first = decoder.decode(f.copyOfRange(0, 2))
        val second = decoder.decode(f.copyOfRange(2, f.size))

        assertTrue(first.isEmpty())
        assertEquals(1, second.size)
        assertArrayEquals(f, second[0])
    }

    @Test
    fun `decodes several frames merged into one read`() {
        val a = frame(byteArrayOf(0x01, 0x02, 0x03))
        val b = frame(ByteArray(64) { it.toByte() })

        val out = decoder.decode(a + b)

        assertEquals(2, out.size)
        assertArrayEquals(a, out[0])
        assertArrayEquals(b, out[1])
    }

    @Test
    fun `skips leading noise before the first frame`() {
        val f = frame(byteArrayOf(0x01, 0x02, 0x03))
        val noise = byteArrayOf(0x00, 0x11, 0x22, 0x33, 0x44)

        val out = decoder.decode(noise + f)

        assertEquals(1, out.size)
        assertArrayEquals(f, out[0])
    }

    @Test
    fun `resyncs past a payload byte that mimics the start marker`() {
        // Starts with 0x68, carries a plausible length and the 0x16 end
        // marker, but has the wrong checksum (the valid one is 0xCB).
        // Without the checksum gate this would desync everything after it.
        val decoy = byteArrayOf(0x68, 0x00, 0x08, 0x01, 0x02, 0x03, 0xAA.toByte(), 0x16)
        val real = frame(byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x05))

        val out = decoder.decode(decoy + real)

        assertEquals(1, out.size)
        assertArrayEquals(real, out[0])
    }

    @Test
    fun `discards a length byte below the minimum`() {
        // 0x03 is too short to be a real frame; the 0x68 must be dropped
        // rather than emitted or awaited forever.
        val bogus = byteArrayOf(0x68, 0x00, 0x03)
        val f = frame(byteArrayOf(0x01, 0x02, 0x03))

        val out = decoder.decode(bogus + f)

        assertEquals(1, out.size)
        assertArrayEquals(f, out[0])
    }

    @Test
    fun `holds an incomplete frame without emitting a partial`() {
        val f = frame(ByteArray(64) { it.toByte() })

        val out = decoder.decode(f.copyOfRange(0, f.size - 1))

        assertTrue(out.isEmpty())
        assertEquals(f.size - 1, decoder.bufferedSize)
    }

    @Test
    fun `treats high payload bytes as unsigned when checksumming`() {
        // 0xFF / 0xAA / 0x80 are negative as signed ints, so a signed sum
        // produces a different checksum than the module's unsigned one.
        val f = frame(byteArrayOf(0xFF.toByte(), 0xAA.toByte(), 0x80.toByte()))

        val out = decoder.decode(f)

        assertEquals(1, out.size)
        assertArrayEquals(f, out[0])
    }

    @Test
    fun `checksumOk accepts a valid frame and rejects a corrupted one`() {
        val f = frame(ByteArray(40) { it.toByte() })
        assertTrue(FrameDecoder.checksumOk(f))

        val corrupted = f.copyOf()
        corrupted[corrupted.size - 2] = (corrupted[corrupted.size - 2].toInt() + 1).toByte()
        assertFalse(FrameDecoder.checksumOk(corrupted))
    }

    @Test
    fun `checksumOk rejects a frame too short to contain one`() {
        assertFalse(FrameDecoder.checksumOk(byteArrayOf()))
        assertFalse(FrameDecoder.checksumOk(byteArrayOf(0x68, 0x00)))
    }

    @Test
    fun `buffer never grows past one partial frame`() {
        // The length byte is a u8, so len <= 255 and the loop can only ever
        // stall while waiting for a partial frame. That is what makes
        // FrameDecoder.isOverflowed (maxFrameSize * 2 = 1024) unreachable —
        // worth pinning down so a future change to MAX_FRAME_SIZE can't
        // silently make it reachable.
        decoder.decode(ByteArray(4096) { 0x68.toByte() })

        assertTrue(decoder.bufferedSize <= 255)
    }

    @Test
    fun `clear drops buffered bytes`() {
        decoder.decode(frame(ByteArray(64) { it.toByte() }).copyOfRange(0, 10))
        assertTrue(decoder.bufferedSize > 0)

        decoder.clear()

        assertEquals(0, decoder.bufferedSize)
    }
}
