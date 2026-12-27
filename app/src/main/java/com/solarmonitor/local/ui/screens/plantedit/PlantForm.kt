package com.solarmonitor.local.ui.screens.plantedit

data class PlantForm(
    val name: String = "",
    val ratedPowerText: String = "",
) {
    val ratedPowerKw: Double get() = ratedPowerText.toDoubleOrNull() ?: 0.0
    val canSave: Boolean get() = name.isNotBlank() && (ratedPowerText.isBlank() || ratedPowerKw > 0)
}