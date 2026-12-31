package com.fleetpulse.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Stable collection names shared by Room sync metadata, Firestore documents and
 * the security rules. These are the synchronised *user* records only; bundled
 * vehicle-reference assets and app_meta are deliberately excluded.
 */
object SyncEntityTypes {
    const val VEHICLE = "vehicles"
    const val USAGE = "usageEntries"
    const val MAINTENANCE = "maintenanceEntries"
    const val SCHEDULE = "maintenanceSchedules"
    const val PRICE = "priceHistory"
    const val CALIBRATION = "calibrationPoints"
    const val RESERVE = "reserveEvents"
    const val BATTERY_REPLACEMENTS = "batteryReplacements"
    const val SETTINGS = "settings"

    val ALL: List<String> = listOf(
        VEHICLE,
        USAGE,
        MAINTENANCE,
        SCHEDULE,
        PRICE,
        CALIBRATION,
        RESERVE,
        BATTERY_REPLACEMENTS,
        SETTINGS,
    )

    /**
     * Collections that represent user-owned fleet data. The fixed singleton
     * settings document is synchronised too, but it must not be counted as a
     * user record when deciding whether a fresh device/account conflicts.
     */
    val USER_COLLECTIONS: List<String> = ALL.filter { it != SETTINGS }

    /** Vehicles must be resolved before child records; settings has a fixed doc ID. */
    val PULL_ORDER: List<String> = listOf(
        VEHICLE,
        SETTINGS,
        PRICE,
        BATTERY_REPLACEMENTS,
        USAGE,
        MAINTENANCE,
        CALIBRATION,
        RESERVE,
        SCHEDULE,
    )

    val PUSH_ORDER: List<String> = listOf(
        VEHICLE,
        SETTINGS,
        PRICE,
        SCHEDULE,
        BATTERY_REPLACEMENTS,
        USAGE,
        MAINTENANCE,
        CALIBRATION,
        RESERVE,
    )

    val LOG_TYPES: Set<String> = setOf(USAGE, MAINTENANCE, PRICE, CALIBRATION, RESERVE)

    /** Fixed document/sync ID of the singleton settings record. */
    const val SETTINGS_SYNC_ID = "settings"
    const val SETTINGS_LOCAL_ID = "1"

    fun isKnown(type: String): Boolean = type in ALL
}

object SyncStates {
    /** Guest/local record that has never been associated with a cloud account. */
    const val LOCAL = "LOCAL"
    const val PENDING = "PENDING"
    const val SYNCED = "SYNCED"
    const val FAILED = "FAILED"
}

/**
 * Per-record cloud synchronization metadata.
 *
 * The Room entity keeps its existing primary key and relationships. This table
 * maps that local row to a stable, device-independent UUID ([syncId]) used as
 * the Firestore document ID. Tombstones remain here after the local row is
 * deleted until every device has observed the deletion.
 */
@Entity(
    tableName = "sync_records",
    indices = [
        Index(value = ["entityType", "localId"], unique = true),
        Index(value = ["syncState"]),
        Index(value = ["ownerUid"]),
        Index(value = ["sharedVehicleId"]),
    ],
)
data class SyncRecord(
    @PrimaryKey val syncId: String,
    val entityType: String,
    val localId: String,
    val ownerUid: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val createdBy: String? = null,
    val lastModifiedBy: String? = null,
    val syncState: String = SyncStates.LOCAL,
    val deleted: Boolean = false,
    val deletedAt: Long? = null,
    val schemaVersion: Int = 1,
    val remoteRevision: Long = 0L,
    val basePayloadJson: String? = null,
    val payloadHash: String? = null,
    val lastError: String? = null,
    /** Non-null when this record belongs to the canonical shared vehicle [sharedVehicleId]. */
    val sharedVehicleId: String? = null,
)
