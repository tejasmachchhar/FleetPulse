package com.fleetpulse.app.data.sync

import com.fleetpulse.app.data.db.SyncRecord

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
    fun isVisible(activeOwnerUid: String?, metadata: SyncRecord?): Boolean {
        if (activeOwnerUid == null) return true
        if (metadata == null) return true
        return metadata.ownerUid == null || metadata.ownerUid == activeOwnerUid
    }
}
