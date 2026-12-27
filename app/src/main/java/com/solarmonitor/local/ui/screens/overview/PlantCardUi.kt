package com.solarmonitor.local.ui.screens.overview

data class PlantCardUi(
    val id: Long,
    val name: String,
    val ratedPowerKw: Double,
    val powerW: Double,
    val producing: Boolean,
    val real: Boolean = false,
)