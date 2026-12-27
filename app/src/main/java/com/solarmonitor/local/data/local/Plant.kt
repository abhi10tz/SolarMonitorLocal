package com.solarmonitor.local.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "plants")
data class Plant(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val country: String = "",
    val region: String = "",
    val address: String = "",
    val ratedPowerKw: Double = 0.0,
)