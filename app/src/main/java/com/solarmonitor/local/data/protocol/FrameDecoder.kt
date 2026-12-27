package com.solarmonitor.local.data.protocol

/**
 * Pure reassembler for the inverter's `68 … 16` TCP frames.
 *
 * TCP is a byte stream, not a message transport: a frame can arrive split
 * across several reads, several frames can arrive in one read, and the
 * stream can be preceded or polluted by garbage. This class owns that
 * reassembly state and emits only complete, checksum-valid frames.
 *
 * Frame layout (verified against live captures, e.g. 86B power / 48B heartbeat):
 * `[0]=0x68` `[1]` `[2]=total length` … `[len-2]=checksum` `[len-1]=0x16`
 *
 * Deliberately free of sockets, clocks, dispatchers and logging, so the
 * framing logic — the most intricate code in this app — is unit-testable
 * against synthetic byte streams.
 */
class FrameDecoder(
    private val maxFrameSize: Int = MAX_FRAME_SIZE,
) {

    private val pending = ArrayDeque<Byte>()

    /** Bytes currently buffered awaiting a complete frame. */
    val bufferedSize: Int get() = pending.size

    /**
     * Buffered bytes exceed [MAX_FRAME_SIZE] * 2 — the stream is not
     * resynchronising and the buffer should be dropped.
     *
     * Retained from the original read loop. See `FrameDecoderTest` for why
     * this is unreachable today: the length byte is a u8 (max 255), so the
     * loop below can only ever stall while waiting for a partial frame.
     */
    val isOverflowed: Boolean get() = pending.size > maxFrameSize * 2

    fun clear() = pending.clear()

    /**
     * Consumes [count] bytes from [chunk] and returns every complete,
     * checksum-valid frame found. [count] is passed separately from [chunk]
     * so the caller's read buffer can be reused without copying.
     */
    fun decode(chunk: ByteArray, count: Int = chunk.size): List<ByteArray> {
        val frames = mutableListOf<ByteArray>()
        for (k in 0 until count) pending.addLast(chunk[k])
        while (true) {
            // Scan forward to a plausible start marker.
            while (pending.isNotEmpty() && pending.first() != 0x68.toByte()) {
                pending.removeFirst()
            }
            if (pending.size < MIN_HEADER_BYTES) break
            val len = pending.elementAt(LEN_OFFSET).toInt() and 0xFF
            if (len < MIN_FRAME_SIZE || len > maxFrameSize) {
                // Implausible length: this 0x68 was a payload byte or noise.
                pending.removeFirst()
                continue
            }
            if (pending.size < len) break // wait for more bytes
            val frame = ByteArray(len) { pending.elementAt(it) }
            if (frame[len - 1] != 0x16.toByte() || !checksumOk(frame)) {
                // Payload can contain 0x68 — resync one byte past it.
                pending.removeFirst()
                continue
            }
            repeat(len) { pending.removeFirst() }
            frames += frame
        }
        return frames
    }

    companion object {
        const val MAX_FRAME_SIZE = 512
        private const val LEN_OFFSET = 2
        private const val MIN_HEADER_BYTES = 3
        private const val MIN_FRAME_SIZE = 8
        private const val CHECKSUM_BIAS = 0x55

        /** Sum of all bytes except the trailing checksum + end marker, biased by 0x55. */
        internal fun checksumOk(frame: ByteArray): Boolean {
            if (frame.size < MIN_HEADER_BYTES) return false
            var sum = CHECKSUM_BIAS
            for (i in 0 until frame.size - 2) sum += frame[i].toInt() and 0xFF
            return (sum and 0xFF).toByte() == frame[frame.size - 2]
        }
    }
}
