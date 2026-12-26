package com.fleetpulse.app.ui

import com.fleetpulse.app.data.db.SharedInvitationEntity
import com.fleetpulse.app.data.db.SharedMemberEntity
import com.fleetpulse.app.data.db.SharedMembershipStatus
import com.fleetpulse.app.data.db.SharedRoles

/**
 * UI projection for one shared vehicle. Only display names and roles reach the
 * UI; raw UIDs are used for actions but are never rendered as labels.
 */
data class VehicleSharingUi(
    val vehicleLocalId: String,
    val vehicleSyncId: String,
    val ownerUid: String,
    val ownerDisplayName: String = "",
    val role: String = SharedRoles.VIEWER,
    val status: String = SharedMembershipStatus.ACTIVE,
    val sharingActive: Boolean = true,
    val members: List<SharedMemberEntity> = emptyList(),
    val invitations: List<SharedInvitationEntity> = emptyList(),
    val pendingCount: Int = 0,
    val failedCount: Int = 0,
    val lastError: String? = null,
) {
    val isShared: Boolean get() = status == SharedMembershipStatus.ACTIVE && sharingActive
    val isOwner: Boolean get() = isShared && role == SharedRoles.OWNER
    val canWrite: Boolean get() = isShared && SharedRoles.canWrite(role)
    val isViewer: Boolean get() = isShared && role == SharedRoles.VIEWER
    val isRevoked: Boolean get() = status == SharedMembershipStatus.REVOKED
    val isStopped: Boolean get() = status == SharedMembershipStatus.STOPPED
    val isUnverified: Boolean get() = status == SharedMembershipStatus.UNVERIFIED
    val hasUnsyncedChanges: Boolean get() = pendingCount + failedCount > 0
    val ownerLabel: String get() = ownerDisplayName.trim().ifBlank { "Vehicle owner" }
    val pendingInvitations: List<SharedInvitationEntity>
        get() = invitations.filter { it.status == "pending" }
}

data class RecordAttribution(
    val label: String,
)

data class SharedRecordMeta(
    val sharedVehicleSyncId: String,
    val createdBy: String?,
    val lastModifiedBy: String?,
)

/** Everything the sharing UI reads; built by [MainViewModel] from Room/gateway state. */
data class SharingUiState(
    val configured: Boolean = false,
    val signedInUid: String? = null,
    val syncEnabled: Boolean = false,
    val vehicles: Map<String, VehicleSharingUi> = emptyMap(),
    val vehiclesBySyncId: Map<String, VehicleSharingUi> = emptyMap(),
    val usageAttribution: Map<String, RecordAttribution> = emptyMap(),
    val maintenanceAttribution: Map<String, RecordAttribution> = emptyMap(),
    val recordMeta: Map<String, SharedRecordMeta> = emptyMap(),
    /**
     * True when any account row on this device is actively shared, revoked, or a
     * restored [SharedMembershipStatus.UNVERIFIED] placeholder awaiting sync.
     */
    val hasBlockingSharing: Boolean = false,
)
