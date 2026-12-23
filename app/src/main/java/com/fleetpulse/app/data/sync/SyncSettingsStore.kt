package com.fleetpulse.app.data.sync

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fleetpulse.app.data.prefs.fleetDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Account-scoped sync settings. Everything is keyed by the Firebase UID so
 * switching accounts cannot reuse another account's cursor or setup state.
 */
interface SyncSettingsStore {
    val enabled: Flow<Boolean>
    suspend fun isEnabled(): Boolean
    suspend fun setEnabled(value: Boolean)

    /** True once the user resolved the first guest/cloud sync decision. */
    suspend fun isReady(uid: String): Boolean
    suspend fun setReady(uid: String, ready: Boolean)

    suspend fun lastSyncAt(uid: String): Long?
    suspend fun setLastSyncAt(uid: String, millis: Long)

    suspend fun cursor(uid: String, entityType: String): Long
    suspend fun setCursor(uid: String, entityType: String, millis: Long)
}

class PreferencesSyncSettings(
    private val context: Context,
) : SyncSettingsStore {

    private object Keys {
        val enabled = booleanPreferencesKey("cloud_sync_enabled")
        fun ready(uid: String) = booleanPreferencesKey("sync_ready_$uid")
        fun lastSync(uid: String) = longPreferencesKey("sync_last_success_$uid")
        fun cursor(uid: String, entityType: String) =
            longPreferencesKey("sync_cursor_${uid}_$entityType")
        val reset = stringPreferencesKey("sync_reset_marker")
    }

    override val enabled: Flow<Boolean> = context.fleetDataStore.data.map { it[Keys.enabled] ?: true }

    override suspend fun isEnabled(): Boolean =
        context.fleetDataStore.data.first()[Keys.enabled] ?: true

    override suspend fun setEnabled(value: Boolean) {
        context.fleetDataStore.edit { it[Keys.enabled] = value }
    }

    override suspend fun isReady(uid: String): Boolean =
        context.fleetDataStore.data.first()[Keys.ready(uid)] ?: false

    override suspend fun setReady(uid: String, ready: Boolean) {
        context.fleetDataStore.edit { it[Keys.ready(uid)] = ready }
    }

    override suspend fun lastSyncAt(uid: String): Long? {
        val value = context.fleetDataStore.data.first()[Keys.lastSync(uid)] ?: return null
        return value.takeIf { it > 0L }
    }

    override suspend fun setLastSyncAt(uid: String, millis: Long) {
        context.fleetDataStore.edit { it[Keys.lastSync(uid)] = millis }
    }

    override suspend fun cursor(uid: String, entityType: String): Long =
        context.fleetDataStore.data.first()[Keys.cursor(uid, entityType)] ?: 0L

    override suspend fun setCursor(uid: String, entityType: String, millis: Long) {
        context.fleetDataStore.edit { it[Keys.cursor(uid, entityType)] = millis }
    }
}
