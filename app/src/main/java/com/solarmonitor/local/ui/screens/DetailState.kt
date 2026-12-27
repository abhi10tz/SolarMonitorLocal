package com.solarmonitor.local.ui.screens

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface DetailState<out T : Any> {
    val item: T? get() = null

    data object Loading : DetailState<Nothing>
    data object Missing : DetailState<Nothing>
    data class Found<T : Any>(override val item: T) : DetailState<T>
}

internal fun <T : Any> Flow<T?>.asDetailState(scope: CoroutineScope): StateFlow<DetailState<T>> =
    map { item -> if (item == null) DetailState.Missing else DetailState.Found(item) }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0), DetailState.Loading)
