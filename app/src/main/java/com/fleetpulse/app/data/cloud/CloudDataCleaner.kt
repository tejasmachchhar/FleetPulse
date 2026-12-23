package com.fleetpulse.app.data.cloud

/**
 * Deletes any cloud-owned account data before a Firebase account is deleted.
 * Release 1 performs no Firestore writes, so the no-op implementation is exact:
 * no cloud data exists to orphan. Release 2+ must replace it with a
 * Firestore-backed implementation using the restrictive rules in
 * `firestore.rules` and must throw on failure so account deletion stops.
 */
interface CloudDataCleaner {
    suspend fun clearAccountData(uid: String)
}

class NoCloudDataCleaner : CloudDataCleaner {
    override suspend fun clearAccountData(uid: String) = Unit
}
