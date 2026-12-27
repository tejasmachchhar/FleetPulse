package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.Vehicle
import java.security.MessageDigest

/**
 * Canonical, human-readable vehicle reference for UI surfaces.
 *
 * The stored local [Vehicle.id] is deliberately left untouched (it is a
 * primary key and may differ between an owner and a shared member). When a
 * stable sync ID is known, the short reference is derived from that ID so the
 * owner and every member see the same reference for the same vehicle, before
 * and after sharing. Without sync metadata the local ID is used as a
 * deterministic fallback. Full IDs remain available for diagnostics and
 * editing; this helper only gives people a readable, stable label.
 */
object VehicleDisplayIdentity {

    private const val PREFIX = "VEH-"

    /** Short reference such as `VEH-7F3A2C`, derived from the canonical sync identity. */
    fun reference(vehicle: Vehicle, canonicalSyncId: String? = null): String =
        referenceForId(vehicle.id, canonicalSyncId)

    /**
     * Reference for a record whose local ID may not map to a live vehicle row
     * (for example a kept history row whose vehicle was removed).
     */
    fun referenceForId(localId: String, canonicalSyncId: String? = null): String {
        val stableId = canonicalSyncId?.trim()?.takeIf { it.isNotEmpty() }
            ?: localId.trim().takeIf { it.isNotEmpty() }
            ?: "unknown"
        return PREFIX + shortHash(stableId)
    }

    /** Readable label: name plus canonical reference, falling back safely. */
    fun label(vehicle: Vehicle, canonicalSyncId: String? = null): String {
        val name = vehicle.name.trim()
        val ref = reference(vehicle, canonicalSyncId)
        return if (name.isEmpty()) ref else "$name · $ref"
    }

    private fun shortHash(seed: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
        val hex = "0123456789ABCDEF"
        return buildString(6) {
            for (i in 0 until 3) {
                val byte = digest[i].toInt() and 0xFF
                append(hex[byte ushr 4])
                append(hex[byte and 0x0F])
            }
        }
    }
}
