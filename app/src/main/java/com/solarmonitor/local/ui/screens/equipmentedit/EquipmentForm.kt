package com.solarmonitor.local.ui.screens.equipmentedit

data class EquipmentForm(
    val serial: String = "",
    val alias: String = "",
    val model: String = "",
) {
    val canSave: Boolean get() = serial.isNotBlank()
}