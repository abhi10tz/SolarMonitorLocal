package com.solarmonitor.local.ui.screens.equipmentedit

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EquipmentFormTest {

    @Test
    fun `device requires a serial`() {
        assertFalse(EquipmentForm().canSave)
        assertTrue(EquipmentForm(serial = "INV001").canSave)
    }
}
