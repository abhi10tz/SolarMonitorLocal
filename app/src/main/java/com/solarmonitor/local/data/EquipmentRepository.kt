package com.solarmonitor.local.data

import com.solarmonitor.local.data.local.Equipment
import com.solarmonitor.local.data.local.EquipmentDao
import kotlinx.coroutines.flow.Flow

interface EquipmentRepository {
    fun observeAll(): Flow<List<Equipment>>
    fun observeForPlant(plantId: Long): Flow<List<Equipment>>
    fun observe(id: Long): Flow<Equipment?>
    suspend fun save(id: Long?, plantId: Long, serial: String, model: String, alias: String)
    suspend fun delete(id: Long)
}

class RoomEquipmentRepository(private val dao: EquipmentDao) : EquipmentRepository {
    override fun observeAll() = dao.observeAll()
    override fun observeForPlant(plantId: Long) = dao.observeForPlant(plantId)
    override fun observe(id: Long) = dao.observe(id)

    override suspend fun save(id: Long?, plantId: Long, serial: String, model: String, alias: String) {
        val normalizedSerial = serial.trim().uppercase()
        if (id == null) {
            dao.insert(
                Equipment(plantId = plantId, serial = normalizedSerial, model = model.trim(), alias = alias.trim()),
            )
        } else {
            dao.updateDetails(id, normalizedSerial, model.trim(), alias.trim())
        }
    }

    override suspend fun delete(id: Long) = dao.deleteById(id)
}
