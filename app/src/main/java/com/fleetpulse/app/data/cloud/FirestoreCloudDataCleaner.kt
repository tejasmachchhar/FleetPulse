package com.fleetpulse.app.data.cloud

import com.fleetpulse.app.data.sync.CloudSyncGateway

/**
 * Deletes all Firestore documents under `/users/{uid}` before the Firebase Auth
 * account is removed. Any failure propagates to [FirebaseAuthRepository] so
 * account deletion stops instead of leaving orphaned cloud data behind.
 */
class FirestoreCloudDataCleaner(
    private val gateway: CloudSyncGateway,
) : CloudDataCleaner {
    override suspend fun clearAccountData(uid: String) {
        gateway.deleteAllForAccount(uid)
    }
}
