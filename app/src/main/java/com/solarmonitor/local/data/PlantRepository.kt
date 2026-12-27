package com.solarmonitor.local.data

import com.solarmonitor.local.data.local.Plant
import com.solarmonitor.local.data.local.PlantDao
import kotlinx.coroutines.flow.Flow

interface PlantRepository {
    fun observeAll(): Flow<List<Plant>>
    fun observe(id: Long): Flow<Plant?>
    suspend fun save(id: Long?, name: String, ratedPowerKw: Double)
    suspend fun delete(id: Long)
}

class RoomPlantRepository(private val dao: PlantDao) : PlantRepository {
    override fun observeAll() = dao.observeAll()
    override fun observe(id: Long) = dao.observe(id)

    override suspend fun save(id: Long?, name: String, ratedPowerKw: Double) {
        if (id == null) {
            dao.insert(Plant(name = name.trim(), ratedPowerKw = ratedPowerKw))
        } else {
            // Preserve location fields that the current form doesn't edit.
            dao.updateDetails(id, name.trim(), ratedPowerKw)
        }
    }

    override suspend fun delete(id: Long) = dao.deleteById(id)
}
