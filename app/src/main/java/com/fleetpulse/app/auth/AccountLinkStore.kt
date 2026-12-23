package com.fleetpulse.app.auth

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fleetpulse.app.data.prefs.fleetDataStore
import kotlinx.coroutines.flow.first
import java.util.UUID

/**
 * Optional association between a signed-in account and the existing device-local
 * dataset. Only an opaque local link UID is stored; no account email or token.
 * Room rows are never rewritten, so vehicle IDs and relationships are untouched.
 */
interface AccountLinkStore {
    suspend fun linkedAccountUid(): String?
    suspend fun linkAccount(uid: String)
    suspend fun clearLink()
}

/** Ensures each local dataset has a stable identifier for a future sync phase. */
interface LocalDatasetIdStore {
    suspend fun localDatasetId(): String
}

class PreferencesAccountLinkStore(
    private val context: Context,
) : AccountLinkStore {

    private val linkedUidKey = stringPreferencesKey("linked_account_uid")

    override suspend fun linkedAccountUid(): String? =
        context.fleetDataStore.data.first()[linkedUidKey]?.takeIf { it.isNotBlank() }

    override suspend fun linkAccount(uid: String) {
        if (uid.isBlank()) return
        context.fleetDataStore.edit { it[linkedUidKey] = uid }
    }

    override suspend fun clearLink() {
        context.fleetDataStore.edit { it.remove(linkedUidKey) }
    }
}

class PreferencesLocalDatasetIdStore(
    private val context: Context,
) : LocalDatasetIdStore {

    private val datasetIdKey = stringPreferencesKey("local_dataset_id")

    override suspend fun localDatasetId(): String {
        val existing = context.fleetDataStore.data.first()[datasetIdKey]
        if (!existing.isNullOrBlank()) return existing
        var generated = ""
        context.fleetDataStore.edit { prefs ->
            val current = prefs[datasetIdKey]
            if (current.isNullOrBlank()) {
                generated = UUID.randomUUID().toString()
                prefs[datasetIdKey] = generated
            } else {
                generated = current
            }
        }
        return generated
    }
}
