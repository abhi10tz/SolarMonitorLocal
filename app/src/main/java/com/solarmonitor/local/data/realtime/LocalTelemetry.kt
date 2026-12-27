package com.solarmonitor.local.data.realtime

import com.solarmonitor.local.data.protocol.LiveValue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Latest decoded live values, keyed by panel UID, with a freshness window.
 *
 * A value stops being reported once [FRESH_WINDOW_MILLIS] elapses with no
 * update for its UID, so a module that goes silent falls back to "offline"
 * rather than displaying a stale reading forever.
 *
 * A plain class rather than a singleton so tests can construct a fresh,
 * isolated instance and drive expiry with a virtual-time dispatcher.
 */
class LocalTelemetry(
    ioDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {

    private val _live = MutableStateFlow<Map<String, LiveValue>>(emptyMap())
    val live: StateFlow<Map<String, LiveValue>> = _live.asStateFlow()

    private val seenAt = mutableMapOf<String, Long>()
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private var expiryJob: Job? = null

    @Synchronized
    fun update(values: List<LiveValue>) {
        if (values.isEmpty()) return
        val now = System.currentTimeMillis()
        values.forEach { seenAt[it.uid] = now }
        pruneExpired(now)
        _live.value = _live.value + values.associateBy { it.uid }
        scheduleExpiry()
    }

    /** Clears values immediately when capture is stopped or disconnected. */
    @Synchronized
    fun clear() {
        expiryJob?.cancel()
        expiryJob = null
        seenAt.clear()
        _live.value = emptyMap()
    }

    @Synchronized
    private fun scheduleExpiry() {
        expiryJob?.cancel()
        val nextExpiry = seenAt.values.minOrNull()?.plus(FRESH_WINDOW_MILLIS) ?: return
        expiryJob = scope.launch {
            delay((nextExpiry - System.currentTimeMillis()).coerceAtLeast(0L))
            synchronized(this@LocalTelemetry) {
                pruneExpired(System.currentTimeMillis())
                if (seenAt.isNotEmpty()) scheduleExpiry()
            }
        }
    }

    private fun pruneExpired(now: Long) {
        seenAt.keys.removeAll { uid -> now - (seenAt[uid] ?: 0L) > FRESH_WINDOW_MILLIS }
        _live.value = _live.value.filterKeys { it in seenAt }
    }

    private companion object {
        const val FRESH_WINDOW_MILLIS = 15_000L
    }
}
