package com.solarmonitor.local.ui.screens.plantedit

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlantFormTest {

    @Test
    fun `plant requires a name`() {
        assertFalse(PlantForm(ratedPowerText = "5").canSave)
    }

    @Test
    fun `plant rejects zero rated power when supplied`() {
        assertFalse(PlantForm(name = "Roof", ratedPowerText = "0").canSave)
    }

    @Test
    fun `plant accepts a name with optional positive rated power`() {
        assertTrue(PlantForm(name = "Roof").canSave)
        assertTrue(PlantForm(name = "Roof", ratedPowerText = "5.2").canSave)
    }
}
