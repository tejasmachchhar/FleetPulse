package com.fleetpulse.app.data.db

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MaintenanceCategoryTest {

    @Test
    fun `oil change ships in the default category list`() {
        val categories = SettingsEntity().categoryList()
        assertEquals("Oil Change", categories.first())
        assertTrue(categories.any { it == "Routine service" })
    }

    @Test
    fun `legacy settings gain oil change without losing their own order`() {
        val legacy = SettingsEntity(maintenanceCategories = "Routine service\nRepair\nMy custom job")
        val categories = legacy.categoryList()
        assertEquals(listOf("Oil Change", "Routine service", "Repair", "My custom job"), categories)
    }

    @Test
    fun `case variants and blank lines are normalised without duplicates`() {
        val legacy = SettingsEntity(
            maintenanceCategories = "oil change\n\nOil Change\nRoutine service\nRoutine service\n",
        )
        val categories = legacy.categoryList()
        assertEquals(listOf("oil change", "Routine service"), categories)
    }

    @Test
    fun `an existing oil change entry keeps its position`() {
        val legacy = SettingsEntity(maintenanceCategories = "Routine service\nOil Change\nRepair")
        assertEquals(
            listOf("Routine service", "Oil Change", "Repair"),
            legacy.categoryList(),
        )
    }
}
