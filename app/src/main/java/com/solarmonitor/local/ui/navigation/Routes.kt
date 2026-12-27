package com.solarmonitor.local.ui.navigation

import kotlinx.serialization.Serializable

const val NEW_ID = -1L

@Serializable
data object Overview

@Serializable
data object Settings

@Serializable
data object LocalView

@Serializable
data class PlantDetail(val plantId: Long)

@Serializable
data class PlantEdit(val plantId: Long = NEW_ID)

@Serializable
data class EquipmentEdit(
    val equipmentId: Long = NEW_ID,
    val plantId: Long = NEW_ID,
)

@Serializable
data class DeviceConfig(val equipmentId: Long)
