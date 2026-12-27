package com.solarmonitor.local.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface EquipmentDao {

    @Query("SELECT * FROM equipment ORDER BY id")
    fun observeAll(): Flow<List<Equipment>>

    @Query("SELECT * FROM equipment WHERE plantId = :plantId ORDER BY id")
    fun observeForPlant(plantId: Long): Flow<List<Equipment>>

    @Query("SELECT * FROM equipment WHERE id = :id")
    fun observe(id: Long): Flow<Equipment?>

    @Query("SELECT serial FROM equipment WHERE plantId = :plantId")
    suspend fun serialsForPlant(plantId: Long): List<String>

    @Query("SELECT DISTINCT serial FROM equipment")
    suspend fun allSerials(): List<String>

    @Insert
    suspend fun insert(equipment: Equipment): Long

    @Query("UPDATE equipment SET serial = :serial, model = :model, alias = :alias WHERE id = :id")
    suspend fun updateDetails(id: Long, serial: String, model: String, alias: String)

    @Query("DELETE FROM equipment WHERE id = :id")
    suspend fun deleteById(id: Long)
}
