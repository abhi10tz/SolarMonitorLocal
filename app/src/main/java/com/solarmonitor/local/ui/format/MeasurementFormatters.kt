package com.solarmonitor.local.ui.format

import java.util.Locale
import kotlin.math.roundToInt

fun formatPower(watts: Double): String = when {
    watts < 1_000.0 -> "${watts.roundToInt()} W"
    else -> String.format(Locale.US, "%.2f kW", watts / 1_000.0)
}

fun formatRatedKw(kw: Double): String {
    val text = String.format(Locale.US, "%.2f", kw).trimEnd('0').trimEnd('.')
    return text.ifEmpty { "0" }
}

fun formatTemp(celsius: Double): String = "${(celsius * 10).roundToInt() / 10.0}°C"

fun formatVoltage(v: Double): String = "${(v * 10).roundToInt() / 10.0} V"

fun formatFrequency(hz: Double): String = "${(hz * 10).roundToInt() / 10.0} Hz"
