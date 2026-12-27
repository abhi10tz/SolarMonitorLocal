package com.solarmonitor.local.data.network

import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Created on demand for a diagnostic recording. Callers serialize access. */
internal class CaptureLog(
    private val directory: File,
    private val maxBytes: Int = 1024 * 1024,
) {
    private var output: OutputStream? = null
    private var written = 0
    private val frameTime = DateTimeFormatter.ofPattern("HH:mm:ss.SSS").withZone(ZoneId.systemDefault())

    fun start(ip: String): File {
        stop()
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot create capture directory")
        val previous = directory.listFiles { file ->
            file.isFile && file.name.startsWith("capture_") && file.extension == "txt"
        } ?: throw IOException("Cannot list captures")

        val file = File.createTempFile("capture_", ".txt", directory)
        try {
            val header = "Solar Monitor capture\nIP=$ip time=${Instant.now()}\n".toByteArray()
            val stream = file.outputStream().buffered()
            output = stream
            stream.write(header)
            stream.flush()
            written = header.size
            previous.sortedByDescending { it.lastModified() }.drop(2).forEach {
                if (!it.delete()) throw IOException("Cannot retire old capture")
            }
            return file
        } catch (e: IOException) {
            stop()
            file.delete()
            throw e
        }
    }

    /** Returns false when the next frame would exceed the file size limit. */
    fun append(frame: LocalFrame): Boolean {
        val stream = output ?: return false
        val time = frameTime.format(Instant.ofEpochMilli(frame.timestamp))
        val line = "$time [${frame.channel}] [${frame.direction}] ${frame.hex} | ${frame.ascii}\n".toByteArray()
        if (line.size > maxBytes - written) return false
        stream.write(line)
        stream.flush()
        written += line.size
        return true
    }

    fun stop() {
        try {
            output?.close()
        } catch (_: IOException) {
        } finally {
            output = null
        }
    }
}
