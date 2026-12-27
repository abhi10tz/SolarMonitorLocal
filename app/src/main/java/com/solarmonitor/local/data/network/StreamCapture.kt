package com.solarmonitor.local.data.network

import kotlinx.coroutines.flow.SharedFlow

enum class StreamError { DISCONNECTED, PERMISSION_DENIED }

/** One connection to a module. Each session has its own frame and error streams. */
interface StreamCapture {
    val frames: SharedFlow<LocalFrame>
    val errors: SharedFlow<StreamError>

    fun start(ip: String, tcpPort: Int, udpListen: Boolean)
    fun sendCommand(bytes: ByteArray)
    fun stop()
}
