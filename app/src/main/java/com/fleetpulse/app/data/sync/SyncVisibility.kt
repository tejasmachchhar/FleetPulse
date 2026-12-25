package com.fleetpulse.app.data.sync

import com.fleetpulse.app.data.db.SyncRecord
import com.fleetpulse.app.data.db.SyncStates

/**
 * Decides which local rows appear in the app while an account is signed in.
 *
 * Room is still one device-local database: signing out never deletes rows.
 * While signed in, rows owned by a different account are hidden from that
 * account's views so account A can never view, edit or back up account B's
 * records. Unowned guest rows (and sample/reference rows without sync
 * metadata) stay visible because they belong to the device until first sync.
 *
 * In guest mode ([activeOwnerUid] == null) the complete local device dataset
 * remains visible and editable, as in Release 1.
 */
object SyncVisibility {
    /**
     * @param visibleSharedVehicleIds shared-vehicle IDs for which the active
     * account has a local membership row (active or revoked/stopped so a
     * removed member can still review/export preserved local data read-only).
     */
    fun isVisible(
        activeOwnerUid: String?,
        metadata: SyncRecord?,
        visibleSharedVehicleIds: Set<String> = emptySet(),
    ): Boolean {
        if (activeOwnerUid == null) return true
        if (metadata == null) return true
        val sharedId = metadata.sharedVehicleId
        if (sharedId != null) {
            if (sharedId !in visibleSharedVehicleIds) return false
            // Shared rows are canonical device-local data for active sharing
            // members. Another account's same-device pending/failed shared edit
            // stays isolated to that account until it syncs.
            return metadata.ownerUid == activeOwnerUid || metadata.syncState == SyncStates.SYNCED
        }
        return metadata.ownerUid == null || metadata.ownerUid == activeOwnerUid
    }
}
