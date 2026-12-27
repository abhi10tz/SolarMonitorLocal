package com.solarmonitor.local.ui.screens.plantedit

import com.solarmonitor.local.data.PlantRepository
import com.solarmonitor.local.data.local.Plant
import com.solarmonitor.local.ui.navigation.NEW_ID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlantEditViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = FakePlants()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `new plants require valid form data and finish after the write`() = runTest {
        val model = PlantEditViewModel(NEW_ID, repository)
        var saved = false
        model.save { saved = true }
        runCurrent()
        assertFalse(saved)
        assertNull(repository.saved)

        model.setName("Roof")
        model.setRatedPower("1.5")
        model.save { saved = true }
        assertFalse(saved)
        runCurrent()
        assertTrue(saved)
        assertEquals(Plant(name = "Roof", ratedPowerKw = 1.5), repository.saved)
    }

    @Test
    fun `editing loads and updates the same plant`() = runTest {
        val model = PlantEditViewModel(5L, repository)
        runCurrent()
        assertEquals("Roof", model.form.value.name)
        model.setName("Garden")
        model.save {}
        runCurrent()
        assertEquals(Plant(id = 5L, name = "Garden", ratedPowerKw = 2.0), repository.saved)
    }

    private class FakePlants : PlantRepository {
        private val plant = Plant(id = 5L, name = "Roof", ratedPowerKw = 2.0)
        var saved: Plant? = null
        override fun observeAll() = flowOf(listOf(plant))
        override fun observe(id: Long) = flowOf(plant.takeIf { it.id == id })
        override suspend fun save(id: Long?, name: String, ratedPowerKw: Double) {
            saved = Plant(id = id ?: 0L, name = name, ratedPowerKw = ratedPowerKw)
        }
        override suspend fun delete(id: Long) = error("Unexpected deletion")
    }
}
