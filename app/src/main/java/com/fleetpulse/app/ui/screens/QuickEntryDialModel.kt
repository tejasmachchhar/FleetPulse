package com.fleetpulse.app.ui.screens

/** The four quick-entry actions (plus the empty-fleet fallback). */
enum class QuickEntryKind(val mode: String) {
    EV_CHARGE("ev_charge"),
    PETROL_FILL("petrol_fill"),
    RIDE_ONLY("ride_only"),
    MAINTENANCE("maintenance"),
    ADD_VEHICLE("add_vehicle"),
}

data class QuickEntryDialItem(
    val kind: QuickEntryKind,
    val enabled: Boolean,
    val isPrimary: Boolean,
    val isLastUsed: Boolean,
)

/**
 * Orders the speed-dial actions with the primary action last so it sits
 * closest to the thumb above the FAB. The last-used form is primary when it
 * is still available; otherwise the first available action is primary.
 * Disabled actions stay visible so people can still see why they are missing.
 */
fun quickEntryDialItems(
    lastEntryMode: String,
    hasActiveVehicle: Boolean,
    hasElectricVehicle: Boolean,
    hasFuelVehicle: Boolean,
): List<QuickEntryDialItem> {
    if (!hasActiveVehicle) {
        return listOf(
            QuickEntryDialItem(
                kind = QuickEntryKind.ADD_VEHICLE,
                enabled = true,
                isPrimary = true,
                isLastUsed = false,
            ),
        )
    }

    val availability = mapOf(
        QuickEntryKind.EV_CHARGE to hasElectricVehicle,
        QuickEntryKind.PETROL_FILL to hasFuelVehicle,
        QuickEntryKind.RIDE_ONLY to true,
        QuickEntryKind.MAINTENANCE to true,
    )
    val declaredOrder = listOf(
        QuickEntryKind.EV_CHARGE,
        QuickEntryKind.PETROL_FILL,
        QuickEntryKind.RIDE_ONLY,
        QuickEntryKind.MAINTENANCE,
    )
    val lastUsedKind = declaredOrder.firstOrNull {
        it.mode == lastEntryMode && availability.getValue(it)
    }
    val primaryKind = lastUsedKind ?: declaredOrder.first { availability.getValue(it) }
    return (declaredOrder.filter { it != primaryKind } + primaryKind).map { kind ->
        QuickEntryDialItem(
            kind = kind,
            enabled = availability.getValue(kind),
            isPrimary = kind == primaryKind,
            isLastUsed = kind == lastUsedKind,
        )
    }
}
