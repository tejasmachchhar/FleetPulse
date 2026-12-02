package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.PriceEntry
import kotlin.math.abs

/**
 * Pure decisions behind Quick Entry defaults. Kept free of Android types so
 * the fallback order and the tariff write-back can be unit-tested directly.
 */
object EntryDefaults {

    /**
     * Vehicle the entry form should open with.
     *
     * Order: an explicit preset (deep link, vehicle card) → the vehicle of the
     * last saved entry → the dashboard's vehicle filter → the first allowed
     * vehicle. Every candidate must still be allowed: a deleted or archived
     * vehicle can never trap the form on an empty selection.
     */
    fun chooseVehicleId(
        presetVehicleId: String?,
        lastVehicleId: String?,
        filterVehicleId: String?,
        allowedVehicleIds: List<String>,
    ): String? {
        if (allowedVehicleIds.isEmpty()) return null
        val allowed = allowedVehicleIds.toSet()
        return listOf(presetVehicleId, lastVehicleId, filterVehicleId)
            .firstOrNull { it != null && it in allowed }
            ?: allowedVehicleIds.first()
    }

    /** A price worth persisting as the tariff effective from the entry date. */
    sealed interface TariffWrite {
        data class Insert(val price: Double) : TariffWrite

        data class Update(val existing: PriceEntry, val price: Double) : TariffWrite
    }

    /**
     * Decides whether typing [price] on an entry should change the tariff.
     *
     * - `null` when no price was typed, or when it already equals the row in
     *   force for [date] (within half a paisa).
     * - [TariffWrite.Update] when a row already exists for that source and
     *   date: correcting it avoids two same-date rows with different prices.
     * - [TariffWrite.Insert] when the effective price for [date] comes from an
     *   older row (or none exists) and differs from [price].
     *
     * Rows after [date] are untouched, so historical costs never change.
     */
    fun tariffWrite(
        price: Double?,
        date: String,
        energySource: String,
        priceHistory: List<PriceEntry>,
    ): TariffWrite? {
        val value = price?.takeIf { it > 0.0 } ?: return null
        val sameDate = priceHistory.firstOrNull {
            it.energySource == energySource && it.effectiveFrom == date
        }
        if (sameDate != null) {
            return if (abs(sameDate.price - value) < 0.005) null
            else TariffWrite.Update(sameDate, value)
        }
        val effective = CalcEngine.getEffectivePrice(energySource, date, priceHistory)
        if (effective != null && abs(effective - value) < 0.005) return null
        return TariffWrite.Insert(value)
    }
}
