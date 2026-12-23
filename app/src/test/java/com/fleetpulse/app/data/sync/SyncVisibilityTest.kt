package com.fleetpulse.app.data.sync

import com.fleetpulse.app.data.db.SyncEntityTypes
import com.fleetpulse.app.data.db.SyncRecord
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncVisibilityTest {

    private fun meta(ownerUid: String?) = SyncRecord(
        syncId = "s1",
        entityType = SyncEntityTypes.VEHICLE,
        localId = "Vh1",
        ownerUid = ownerUid,
    )

    @Test
    fun `guest mode sees the whole local device dataset`() {
        assertTrue(SyncVisibility.isVisible(null, meta("uid-a")))
        assertTrue(SyncVisibility.isVisible(null, meta(null)))
        assertTrue(SyncVisibility.isVisible(null, null))
    }

    @Test
    fun `signed in account sees its own and unowned rows but not another account`() {
        assertTrue(SyncVisibility.isVisible("uid-a", meta("uid-a")))
        assertTrue(SyncVisibility.isVisible("uid-a", meta(null)))
        assertTrue(SyncVisibility.isVisible("uid-a", null))
        assertFalse(SyncVisibility.isVisible("uid-a", meta("uid-b")))
    }
}
