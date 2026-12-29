package com.fleetpulse.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import com.fleetpulse.app.data.repo.VehicleReferenceCatalogEntry
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The wizard tab strip enables a tab only when its prerequisites exist. These
 * tests pin that contract so a tweak to the reachability rule cannot strand the
 * user on a step with no way forward or backward.
 */
class WizardStepNavigationTest {

    private fun reachable(
        target: SetupStep,
        manual: Boolean = false,
        category: Boolean = true,
        manufacturer: Boolean = true,
        model: Boolean = true,
    ): Boolean = wizardStepReachable(
        target = target.index,
        isManual = manual,
        hasCategory = category,
        hasManufacturer = manufacturer,
        hasModel = model,
    )

    @Test
    fun `steps keep their order and labels`() {
        assertEquals(listOf(0, 1, 2, 3), SetupStep.entries.map { it.index })
        assertEquals(
            listOf("Find", "Brand", "Model", "Details"),
            SetupStep.entries.map { it.shortLabel },
        )
        assertTrue(SetupStep.entries.all { it.label.isNotBlank() })
    }

    @Test
    fun `find is always reachable`() {
        assertTrue(reachable(SetupStep.Find, category = false, manufacturer = false, model = false))
        assertTrue(reachable(SetupStep.Find, manual = true, category = false))
    }

    @Test
    fun `later steps require a category`() {
        assertFalse(reachable(SetupStep.Manufacturer, category = false))
        assertFalse(reachable(SetupStep.Model, category = false))
        assertFalse(reachable(SetupStep.Details, category = false))
        assertFalse(reachable(SetupStep.Details, manual = true, category = false))
    }

    @Test
    fun `model requires a manufacturer`() {
        assertTrue(reachable(SetupStep.Manufacturer, manufacturer = false, model = false))
        assertFalse(reachable(SetupStep.Model, manufacturer = false, model = false))
        assertTrue(reachable(SetupStep.Model))
    }

    @Test
    fun `details requires a loaded model record`() {
        assertFalse(reachable(SetupStep.Details, model = false))
        assertTrue(reachable(SetupStep.Details))
    }

    @Test
    fun `manual entry only exposes find and details`() {
        assertTrue(reachable(SetupStep.Details, manual = true))
        assertFalse(reachable(SetupStep.Manufacturer, manual = true))
        assertFalse(reachable(SetupStep.Model, manual = true))
    }

    @Test
    fun `unknown targets are not reachable`() {
        assertFalse(wizardStepReachable(99, false, true, true, true))
        // A target below Find is coerced to Find, which is always open.
        assertTrue(wizardStepReachable(-5, false, false, false, false))
    }

    private fun entry(
        model: String,
        variant: String,
        brand: String = "Test",
    ) = VehicleReferenceCatalogEntry(
        id = "test-id",
        manufacturer = "Test",
        brand = brand,
        model = model,
        variant = variant,
        year = 2025,
        category = "two_wheeler",
        subcategory = "scooter",
        propulsion = "bev",
        fuelType = "electric",
        aliases = emptyList(),
        recordPath = "records/test.json",
    )

    @Test
    fun `reference bar keeps each selected option as a separate untruncated chip`() {
        val items = wizardReferenceItems(
            categoryName = "Two Wheeler",
            manufacturerName = "A very long manufacturer display name",
            entry = entry(
                model = "Long Model Name",
                variant = "Long Variant Configuration With Many Labels",
            ),
        )
        assertEquals(
            listOf(
                "Two Wheeler",
                "A very long manufacturer display name",
                "Long Model Name Long Variant Configuration With Many Labels",
            ),
            items,
        )
        assertTrue(items.none { it.contains("·") })
        assertTrue(items.none { it.endsWith("…") })
    }

    @Test
    fun `reference bar skips blank selections and model-only variants`() {
        assertEquals(
            listOf("Two Wheeler", "Brand Only"),
            wizardReferenceItems(
                categoryName = "Two Wheeler",
                manufacturerName = "  ",
                entry = entry(model = "Brand Only", variant = " "),
            ),
        )
        assertEquals(
            listOf("Two Wheeler"),
            wizardReferenceItems(
                categoryName = "Two Wheeler",
                manufacturerName = null,
                entry = null,
            ),
        )
        assertTrue(wizardReferenceItems(null, null, null).isEmpty())
    }
}
