package com.solarmonitor.local.data.network

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CaptureLogTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun `a frame that would exceed the byte limit is left out in full`() {
        val log = CaptureLog(temporary.root, maxBytes = 150)
        val file = log.start("test")
        val frame = LocalFrame("TCP", "RX", 0, byteArrayOf(0x41))
        assertTrue(log.append(frame))
        val before = file.readText()

        assertFalse(log.append(frame.copy(bytes = ByteArray(40))))
        log.stop()
        assertEquals(before, file.readText())
        assertTrue(before.contains("41 | A"))
        assertTrue(file.length() <= 150)
    }

    @Test
    fun `a new recording keeps the previous two captures and unrelated files`() {
        val old = (1..3).map { index ->
            File(temporary.root, "capture_$index.txt").apply {
                writeText("previous")
                assertTrue(setLastModified(index * 1_000L))
            }
        }
        val unrelated = temporary.newFile("notes.txt")

        val log = CaptureLog(temporary.root)
        val current = log.start("test")
        log.stop()

        assertEquals(setOf(old[1], old[2], current, unrelated), temporary.root.listFiles()!!.toSet())
    }
}
