package com.solarmonitor.local.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "equipment",
    foreignKeys = [
        ForeignKey(
            entity = Plant::class,
            parentColumns = ["id"],
            childColumns = ["plantId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("plantId")],
)
data class Equipment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val plantId: Long,
    val serial: String,
    val model: String = "",
    val alias: String = "",
)