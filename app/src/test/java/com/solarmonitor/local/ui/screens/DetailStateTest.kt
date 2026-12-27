package com.solarmonitor.local.ui.screens

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class DetailStateTest {
    @Test
    fun `only an emitted null row is shown as missing`() = runBlocking {
        val rows = MutableSharedFlow<String?>()
        val scope = CoroutineScope(Dispatchers.Unconfined)
        try {
            val state = rows.asDetailState(scope)
            val observed = mutableListOf<DetailState<String>>()
            scope.launch { state.toList(observed) }

            assertEquals(listOf(DetailState.Loading), observed)
            rows.emit("Roof")
            rows.emit(null)
            assertEquals(listOf(DetailState.Loading, DetailState.Found("Roof"), DetailState.Missing), observed)
        } finally {
            scope.cancel()
        }
    }
}
