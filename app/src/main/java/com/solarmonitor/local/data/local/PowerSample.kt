package com.solarmonitor.local.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// Index matches the history queries (serial IN (...) AND timeMillis >= ...)
// so they seek instead of full-scanning. Rows older than the TTL are pruned
// (see PowerSampleDao.pruneOlderThan) — this app is realtime-first, history
// beyond 2 days has no value.
@Entity(
    tableName = "power_samples",
    indices = [Index(value = ["serial", "timeMillis"])],
)
data class PowerSample(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val serial: String,
    val timeMillis: Long,
    val powerW: Double,
)