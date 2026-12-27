package com.solarmonitor.local.ui.screens.localconnect

import androidx.compose.foundation.lazy.LazyListScope

// Release builds support telemetry polling only.
@Suppress("UNUSED_PARAMETER")
internal fun LazyListScope.manualCommands(onSend: (ByteArray) -> Unit) = Unit
