package com.fleetpulse.app.data.sync

enum class InitialSyncSituation {
    NONE,
    LOCAL_ONLY,
    CLOUD_ONLY,
    BOTH_LOCAL_AND_CLOUD,
}

enum class InitialSyncChoice {
    UPLOAD_LOCAL,
    DOWNLOAD_CLOUD,
    MERGE,
}

enum class SyncPhase {
    IDLE,
    DISABLED,
    CHECKING,
    NEEDS_DECISION,
    SYNCING,
    SYNCED,
    WAITING,
    FAILED,
}

/** Everything the Account screen needs; Home shows none of these details. */
data class SyncUiState(
    val configured: Boolean = false,
    val signedIn: Boolean = false,
    val accountUid: String? = null,
    val enabled: Boolean = true,
    val phase: SyncPhase = SyncPhase.IDLE,
    val lastSuccessAt: Long? = null,
    val pendingCount: Int = 0,
    val localEligibleCount: Int = 0,
    val cloudCount: Int? = null,
    val situation: InitialSyncSituation = InitialSyncSituation.NONE,
    val progressMessage: String? = null,
    val errorMessage: String? = null,
)

data class SyncRunResult(
    val pushed: Int = 0,
    val pulled: Int = 0,
    val deletesApplied: Int = 0,
    val conflictsResolved: Int = 0,
    val duplicatesAdopted: Int = 0,
    val permanentFailures: Int = 0,
    val transientFailures: Int = 0,
    val lastError: String? = null,
) {
    val completed: Boolean
        get() = transientFailures == 0 && permanentFailures == 0
}
