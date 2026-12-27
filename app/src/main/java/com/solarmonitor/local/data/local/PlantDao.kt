package com.solarmonitor.local.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PlantDao {

    @Query("SELECT * FROM plants ORDER BY id")
    fun observeAll(): Flow<List<Plant>>

    @Query("SELECT * FROM plants WHERE id = :id")
    fun observe(id: Long): Flow<Plant?>

    @Insert
    suspend fun insert(plant: Plant): Long

    @Query("UPDATE plants SET name = :name, ratedPowerKw = :ratedPowerKw WHERE id = :id")
    suspend fun updateDetails(id: Long, name: String, ratedPowerKw: Double)

    @Query("DELETE FROM plants WHERE id = :id")
    suspend fun deleteById(id: Long)
}
