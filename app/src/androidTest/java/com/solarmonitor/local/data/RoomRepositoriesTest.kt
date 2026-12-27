package com.solarmonitor.local.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.solarmonitor.local.data.local.AppDatabase
import com.solarmonitor.local.data.local.Plant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomRepositoriesTest {
    @Test
    fun editingPreservesLocationAndDeletingAPlantRemovesEquipment() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val plants = RoomPlantRepository(db.plantDao())
            val devices = RoomEquipmentRepository(db.equipmentDao())
            val original = Plant(name = "Roof", country = "IN", region = "Goa", address = "West")
            val id = db.plantDao().insert(original)
            plants.save(id, "  Garden ", 2.5)
            assertEquals(original.copy(id = id, name = "Garden", ratedPowerKw = 2.5), plants.observe(id).first())

            devices.save(null, id, " ab12 ", " EVT1000 ", " Roof ")
            val device = devices.observeForPlant(id).first().single()
            assertEquals("AB12", device.serial)
            assertEquals("EVT1000", device.model)
            assertEquals("Roof", device.alias)
            devices.save(device.id, id, "ab34", "EVT1000", "West")
            assertEquals(device.copy(serial = "AB34", alias = "West"), devices.observeAll().first().single())

            plants.delete(id)
            assertNull(devices.observe(device.id).first())
        } finally {
            db.close()
        }
    }
}
