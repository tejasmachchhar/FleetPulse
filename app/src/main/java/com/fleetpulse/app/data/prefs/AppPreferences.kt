package com.fleetpulse.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.fleetDataStore: DataStore<Preferences> by preferencesDataStore(name = "fleetpulse_prefs")

data class AppPreferencesState(
    val themeMode: String = "system",
    val onboardingComplete: Boolean = false,
    /** Remembered manual dismissal of the minimized onboarding setup chip. */
    val onboardingChipDismissed: Boolean = false,
    val notificationsEnabled: Boolean = true,
    /** Last dashboard filters, restored on the next launch. */
    val filterVehicleId: String = "ALL",
    val filterPeriodKey: String = "all",
    val filterCustomFrom: String = "2026-01-01",
    val filterCustomTo: String = "2027-12-31",
    /** Last entry form opened from the quick-entry action. */
    val lastEntryMode: String = "quick",
    /**
     * Vehicle used by the most recently saved usage entry. Empty until an
     * entry is saved. Quick Entry prefers it over the first active vehicle so
     * logging stays consistent across screens.
     */
    val lastVehicleId: String = "",
    /** False until DataStore has emitted its first value. */
    val loaded: Boolean = false,
    /**
     * Reminder keys (manual entry or schedule) and the signature last
     * notified. Empty until the worker posts its first alert.
     */
    val notifiedReminders: String = "",
    /**
     * Dismissal key of the non-mandatory app update the user hid from Home.
     * A newer release (different versionCode/key) reappears.
     */
    val dismissedUpdateKey: String = "",
    /** Milestone 7 history analytics display preferences; local only. */
    val analyticsRangeKey: String = "all",
    val analyticsVehicleId: String = "",
    /** "ALL" or a battery generation number for separated history analytics. */
    val analyticsBatteryGeneration: String = "ALL",
    val analyticsShowAdditions: Boolean = true,
    val analyticsShowUsage: Boolean = true,
    /**
     * Encoded visible session-card fields. Absent key loads the full default
     * set; an explicit empty string means the user hid every optional detail.
     */
    val analyticsVisibleFields: String = DEFAULT_ANALYTICS_FIELDS,
) {
    companion object {
        /**
         * Must match [com.fleetpulse.app.domain.AnalyticsSessionField] keys
         * (timestamp, odometer, notes, cost, basis).
         */
        const val DEFAULT_ANALYTICS_FIELDS = "timestamp,odometer,notes,cost,basis"
    }
}

class AppPreferences(private val context: Context) {

    private object Keys {
        val theme = stringPreferencesKey("theme_mode")
        val onboarding = booleanPreferencesKey("onboarding_complete")
        val onboardingChipDismissed = booleanPreferencesKey("onboarding_chip_dismissed")
        val notifications = booleanPreferencesKey("notifications_enabled")
        val filterVehicle = stringPreferencesKey("filter_vehicle_id")
        val filterPeriod = stringPreferencesKey("filter_period_key")
        val filterFrom = stringPreferencesKey("filter_custom_from")
        val filterTo = stringPreferencesKey("filter_custom_to")
        val lastEntryMode = stringPreferencesKey("last_entry_mode")
        val lastVehicle = stringPreferencesKey("last_vehicle_id")
        val notifiedReminders = stringPreferencesKey("notified_reminders")
        val dismissedUpdateKey = stringPreferencesKey("dismissed_update_key")
        val analyticsRange = stringPreferencesKey("analytics_range_key")
        val analyticsVehicle = stringPreferencesKey("analytics_vehicle_id")
        val analyticsBatteryGeneration = stringPreferencesKey("analytics_battery_generation")
        val analyticsShowAdditions = booleanPreferencesKey("analytics_show_additions")
        val analyticsShowUsage = booleanPreferencesKey("analytics_show_usage")
        val analyticsVisibleFields = stringPreferencesKey("analytics_visible_fields")
    }

    val state: Flow<AppPreferencesState> = context.fleetDataStore.data.map { p ->
        AppPreferencesState(
            themeMode = p[Keys.theme] ?: "system",
            onboardingComplete = p[Keys.onboarding] ?: false,
            onboardingChipDismissed = p[Keys.onboardingChipDismissed] ?: false,
            notificationsEnabled = p[Keys.notifications] ?: true,
            filterVehicleId = p[Keys.filterVehicle] ?: "ALL",
            filterPeriodKey = p[Keys.filterPeriod] ?: "all",
            filterCustomFrom = p[Keys.filterFrom] ?: "2026-01-01",
            filterCustomTo = p[Keys.filterTo] ?: "2027-12-31",
            lastEntryMode = p[Keys.lastEntryMode] ?: "quick",
            lastVehicleId = p[Keys.lastVehicle] ?: "",
            notifiedReminders = p[Keys.notifiedReminders] ?: "",
            dismissedUpdateKey = p[Keys.dismissedUpdateKey] ?: "",
            analyticsRangeKey = p[Keys.analyticsRange] ?: "all",
            analyticsVehicleId = p[Keys.analyticsVehicle] ?: "",
            analyticsBatteryGeneration = p[Keys.analyticsBatteryGeneration] ?: "ALL",
            analyticsShowAdditions = p[Keys.analyticsShowAdditions] ?: true,
            analyticsShowUsage = p[Keys.analyticsShowUsage] ?: true,
            analyticsVisibleFields = p[Keys.analyticsVisibleFields]
                ?: AppPreferencesState.DEFAULT_ANALYTICS_FIELDS,
            loaded = true,
        )
    }

    suspend fun setThemeMode(mode: String) {
        context.fleetDataStore.edit { it[Keys.theme] = mode }
    }

    suspend fun setOnboardingComplete(value: Boolean) {
        context.fleetDataStore.edit { it[Keys.onboarding] = value }
    }

    suspend fun setOnboardingChipDismissed(value: Boolean) {
        context.fleetDataStore.edit { it[Keys.onboardingChipDismissed] = value }
    }

    suspend fun setNotificationsEnabled(value: Boolean) {
        context.fleetDataStore.edit { it[Keys.notifications] = value }
    }

    suspend fun setVehicleFilter(id: String) {
        context.fleetDataStore.edit { it[Keys.filterVehicle] = id }
    }

    suspend fun setPeriodFilter(key: String) {
        context.fleetDataStore.edit { it[Keys.filterPeriod] = key }
    }

    suspend fun setCustomRange(from: String, to: String) {
        context.fleetDataStore.edit {
            it[Keys.filterFrom] = from
            it[Keys.filterTo] = to
            it[Keys.filterPeriod] = "custom"
        }
    }

    suspend fun setLastEntryMode(mode: String) {
        context.fleetDataStore.edit { it[Keys.lastEntryMode] = mode }
    }

    suspend fun setLastVehicleId(id: String) {
        context.fleetDataStore.edit { it[Keys.lastVehicle] = id }
    }

    suspend fun setNotifiedReminders(encoded: String) {
        context.fleetDataStore.edit { it[Keys.notifiedReminders] = encoded }
    }

    suspend fun setDismissedUpdateKey(key: String) {
        context.fleetDataStore.edit { it[Keys.dismissedUpdateKey] = key }
    }

    // Milestone 7 history analytics display preferences (device-local) ---
    suspend fun setAnalyticsRange(key: String) {
        context.fleetDataStore.edit { it[Keys.analyticsRange] = key }
    }

    suspend fun setAnalyticsVehicleId(id: String) {
        context.fleetDataStore.edit { it[Keys.analyticsVehicle] = id }
    }

    suspend fun setAnalyticsBatteryGeneration(generation: String) {
        context.fleetDataStore.edit { it[Keys.analyticsBatteryGeneration] = generation }
    }

    suspend fun setAnalyticsShowAdditions(value: Boolean) {
        context.fleetDataStore.edit { it[Keys.analyticsShowAdditions] = value }
    }

    suspend fun setAnalyticsShowUsage(value: Boolean) {
        context.fleetDataStore.edit { it[Keys.analyticsShowUsage] = value }
    }

    suspend fun setAnalyticsVisibleFields(encoded: String) {
        context.fleetDataStore.edit { it[Keys.analyticsVisibleFields] = encoded }
    }
}
