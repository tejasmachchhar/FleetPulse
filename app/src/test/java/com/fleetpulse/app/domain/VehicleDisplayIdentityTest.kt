package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.Vehicle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleDisplayIdentityTest {

    private fun vehicle(id: String, name: String = "Street Bike") = Vehicle(
        id = id,
        name = name,
        type = "Motorcycle",
        energySource = "Petrol",
    )

    @Test
    fun `owner and shared member see the same canonical reference`() {
        val ownerVehicle = vehicle(id = "Vh1")
        val memberVehicle = vehicle(id = "veh-share-1")
        val sharedSyncId = "veh-share-1"

        val ownerRef = VehicleDisplayIdentity.reference(ownerVehicle, sharedSyncId)
        val memberRef = VehicleDisplayIdentity.reference(memberVehicle, sharedSyncId)

        assertEquals(ownerRef, memberRef)
        assertTrue(ownerRef.matches(Regex("VEH-[0-9A-F]{6}")))
        assertEquals("Street Bike · $ownerRef", VehicleDisplayIdentity.label(ownerVehicle, sharedSyncId))
        // IDs themselves are never mutated by presentation.
        assertEquals("Vh1", ownerVehicle.id)
        assertEquals("veh-share-1", memberVehicle.id)
    }

    @Test
    fun `reference prefers stable sync id and falls back to local id`() {
        val local = vehicle(id = "Vh1")
        val synced = VehicleDisplayIdentity.reference(local, "sync-123")
        val fallback = VehicleDisplayIdentity.reference(local, null)
        val blankSync = VehicleDisplayIdentity.reference(local, "   ")

        assertEquals(synced, VehicleDisplayIdentity.reference(local, "sync-123"))
        assertEquals(fallback, blankSync)
        assertNotEquals(synced, fallback)
        assertNotEquals(
            VehicleDisplayIdentity.reference(local, "sync-123"),
            VehicleDisplayIdentity.reference(local, "sync-456"),
        )
    }

    @Test
    fun `unnamed vehicle falls back to its reference and unknown rows stay stable`() {
        val unnamed = vehicle(id = "Vh9", name = "   ")
        val ref = VehicleDisplayIdentity.reference(unnamed)
        assertEquals(ref, VehicleDisplayIdentity.label(unnamed))
        assertEquals(
            VehicleDisplayIdentity.referenceForId("deleted-vehicle", "sync-9"),
            VehicleDisplayIdentity.referenceForId("deleted-vehicle", "sync-9"),
        )
    }
}
