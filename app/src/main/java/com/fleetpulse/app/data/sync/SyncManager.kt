package com.fleetpulse.app.data.sync

import com.fleetpulse.app.auth.AuthSessionState
import com.fleetpulse.app.data.db.SharedMembershipStatus
import com.fleetpulse.app.data.db.SyncEntityTypes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Shared in-memory session marker used by the Room write hook. It is non-null
 * only when signed in, cloud sync is enabled and the first-sync decision for
 * that account is complete. New writes are then stamped PENDING for that
 * account immediately; sign-out or disabling clears it so writes stay local.
 */
class SyncSession {
    val activeOwnerUid = MutableStateFlow<String?>(null)

    /**
     * UID currently signed in, independent of whether cloud sync is enabled or
     * the first-sync decision has been made. Used to hide another account's
     * already-owned local records from the signed-in account's views.
     */
    val signedInUid = MutableStateFlow<String?>(null)
}

/**
 * Coordinates optional Firestore sync, initial guest/cloud merge decisions,
 * WorkManager triggers and the Account screen's sync state. Local saves never
 * call this class synchronously; they write Room + pending metadata and only
 * ask WorkManager to run later.
 */
class SyncManager(
    private val gateway: CloudSyncGateway?,
    private val store: SyncLocalStore,
    private val settings: SyncSettingsStore,
    private val session: SyncSession,
    private val engine: SyncEngine?,
    private val scope: CoroutineScope,
    private val sharingStore: SharingStore? = null,
    private val now: () -> Long = { System.currentTimeMillis() },
    private val scheduleBackground: () -> Unit = {},
) {
    private val _state = MutableStateFlow(
        SyncUiState(configured = gateway != null),
    )
    val state: StateFlow<SyncUiState> = _state.asStateFlow()

    private val syncMutex = Mutex()
    private var started = false
    private var pendingJob: Job? = null
    private var foregroundJob: Job? = null
    @Volatile
    private var foreground = false

    val isConfigured: Boolean get() = gateway != null

    fun start(authSession: Flow<AuthSessionState>) {
        if (started) return
        started = true
        scope.launch {
            combine(authSession, settings.enabled) { auth, enabled -> auth to enabled }
                .distinctUntilChanged()
                .collectLatest { (auth, enabled) -> handleSession(auth, enabled) }
        }
    }

    fun requestBackgroundSync() {
        if (gateway != null && settingsSnapshotReady()) scheduleBackground()
    }

    /** Called from the atomic Room write hook; schedules work only if ready. */
    fun requestBackgroundSyncIfActive() {
        if (gateway != null && session.activeOwnerUid.value != null) {
            scope.launch { scheduleBackground() }
        }
    }

    private fun settingsSnapshotReady(): Boolean = _state.value.enabled && _state.value.signedIn

    /**
     * Starts/stops lightweight foreground Firestore observers. Listeners are
     * active only while the UI is in the foreground, skip their initial
     * snapshot, and simply request an incremental sync; WorkManager remains the
     * durable path when the app is backgrounded or killed.
     */
    fun setForeground(active: Boolean) {
        foreground = active
        if (active) refreshForegroundListener() else {
            foregroundJob?.cancel()
            foregroundJob = null
        }
    }

    /** Re-arms listeners after accepting, sharing or leaving a shared vehicle. */
    fun restartForegroundListener() {
        if (!foreground) return
        foregroundJob?.cancel()
        foregroundJob = null
        refreshForegroundListener()
    }

    private fun refreshForegroundListener() {
        // A listener started for this account already sees all future changes;
        // leave it running instead of cancelling a coroutine that may be the
        // caller currently completing a sync.
        if (foregroundJob?.isActive == true) return
        foregroundJob = null
        if (!foreground || gateway == null) return
        val uid = _state.value.accountUid ?: return
        if (!_state.value.signedIn || !_state.value.enabled) return
        foregroundJob = scope.launch {
            val since = runCatching { foregroundSince(uid) }.getOrNull() ?: return@launch
            val flows = mutableListOf<Flow<Unit>>()
            remoteChanges(uid, since)?.let { flows += it }
            flows += gateway.observeSharedMemberships(uid)
            val sharedIds = runCatching {
                sharingStore?.sharedVehiclesFor(uid)
                    .orEmpty()
                    .filter { it.status == SharedMembershipStatus.ACTIVE }
                    .map { it.vehicleSyncId }
                    .toSet()
            }.getOrNull().orEmpty()
            if (sharedIds.isNotEmpty()) {
                flows += gateway.observeSharedChanges(uid, sharedIds, 1L)
            }
            if (flows.isEmpty()) return@launch
            val flow = flows.reduce { acc, next -> merge(acc, next) }
            try {
                flow.collect {
                    if (foreground && _state.value.accountUid == uid && _state.value.enabled) {
                        runCatching { syncNowInternal(uid, manual = false) }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Listener failures are non-fatal; background recovery remains.
            }
        }
    }

    suspend fun foregroundSince(uid: String): Long =
        SyncEntityTypes.PULL_ORDER.minOfOrNull { settings.cursor(uid, it) } ?: 0L

    fun remoteChanges(uid: String, sinceServerMs: Long): Flow<Unit>? {
        if (gateway == null || sinceServerMs <= 0L) return null
        return gateway.observeChanges(uid, sinceServerMs)
    }

    suspend fun setEnabled(enabled: Boolean) {
        settings.setEnabled(enabled)
        if (!enabled) {
            session.activeOwnerUid.value = null
            foregroundJob?.cancel()
            _state.update {
                it.copy(
                    enabled = false,
                    phase = SyncPhase.DISABLED,
                    progressMessage = null,
                    errorMessage = null,
                )
            }
        } else {
            _state.update { it.copy(enabled = true) }
        }
    }

    suspend fun resolveInitialChoice(choice: InitialSyncChoice) {
        val uid = _state.value.accountUid ?: return
        if (gateway == null || engine == null) return
        syncMutex.withLock {
            if (_state.value.accountUid != uid) return
            _state.update {
                it.copy(
                    phase = SyncPhase.SYNCING,
                    progressMessage = "Preparing your first sync…",
                    errorMessage = null,
                )
            }
            try {
                val result = engine.initialSync(uid, choice)
                if (result.completed) {
                    val successAt = now()
                    settings.setReady(uid, true)
                    settings.setLastSyncAt(uid, successAt)
                    session.activeOwnerUid.value = uid
                    refreshForegroundListener()
                    _state.update {
                        it.copy(
                            phase = if (it.pendingCount > 0) SyncPhase.WAITING else SyncPhase.SYNCED,
                            lastSuccessAt = successAt,
                            situation = InitialSyncSituation.NONE,
                            progressMessage = null,
                            errorMessage = null,
                        )
                    }
                } else {
                    val message = result.lastError
                        ?: "Initial sync did not finish. Your local data is safe; try again."
                    _state.update {
                        it.copy(
                            phase = SyncPhase.FAILED,
                            progressMessage = null,
                            errorMessage = message,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        phase = SyncPhase.FAILED,
                        progressMessage = null,
                        errorMessage = "Initial sync failed: ${friendlyError(e)}",
                    )
                }
            }
        }
    }

    suspend fun retry() {
        val current = _state.value
        val uid = current.accountUid ?: return
        if (!settings.isEnabled()) return
        if (!settings.isReady(uid)) {
            detectInitial(uid)
        } else {
            session.activeOwnerUid.value = uid
            syncNowInternal(uid, manual = true)
        }
    }

    suspend fun syncNow(): SyncRunResult? {
        val current = _state.value
        val uid = current.accountUid ?: return null
        return syncNowInternal(uid, manual = true)
    }

    /**
     * Called by [SyncWorker]. Returns true when WorkManager should retry with
     * backoff (temporary network/Firestore failure). Permanent rule/schema
     * errors stay recorded on the record without a retry storm.
     */
    suspend fun syncFromWorker(uid: String): Boolean {
        if (gateway == null || engine == null) return false
        if (!settings.isEnabled() || !settings.isReady(uid)) return false
        return syncMutex.withLock {
            if (!settings.isEnabled() || !settings.isReady(uid)) return@withLock false
            session.activeOwnerUid.value = uid
            try {
                val result = engine.syncIncremental(uid)
                finishRun(uid, result)
                result.transientFailures > 0
            } catch (e: CancellationException) {
                throw e
            } catch (e: CloudTransientException) {
                failRun(uid, friendlyError(e))
                true
            } catch (e: Exception) {
                failRun(uid, friendlyError(e))
                false
            }
        }
    }

    suspend fun detachDeletedAccount(uid: String) {
        session.activeOwnerUid.value = null
        if (session.signedInUid.value == uid) session.signedInUid.value = null
        store.detachOwner(uid)
    }

    private suspend fun handleSession(auth: AuthSessionState, enabled: Boolean) {
        pendingJob?.cancel()
        pendingJob = null
        foregroundJob?.cancel()
        foregroundJob = null
        if (gateway == null || auth is AuthSessionState.NotConfigured) {
            session.activeOwnerUid.value = null
            session.signedInUid.value = null
            _state.value = SyncUiState(
                configured = gateway != null,
                enabled = enabled,
                phase = SyncPhase.DISABLED,
            )
            return
        }
        if (auth !is AuthSessionState.SignedIn) {
            session.activeOwnerUid.value = null
            session.signedInUid.value = null
            _state.value = SyncUiState(
                configured = true,
                signedIn = false,
                enabled = enabled,
                phase = if (enabled) SyncPhase.IDLE else SyncPhase.DISABLED,
            )
            return
        }

        val uid = auth.account.uid
        session.signedInUid.value = uid
        val lastSuccess = settings.lastSyncAt(uid)
        _state.value = SyncUiState(
            configured = true,
            signedIn = true,
            accountUid = uid,
            enabled = enabled,
            phase = if (enabled) SyncPhase.CHECKING else SyncPhase.DISABLED,
            lastSuccessAt = lastSuccess,
        )
        watchPending(uid)
        if (!enabled) {
            session.activeOwnerUid.value = null
            return
        }
        if (settings.isReady(uid)) {
            session.activeOwnerUid.value = uid
            _state.update {
                it.copy(
                    phase = if (lastSuccess != null) SyncPhase.SYNCED else SyncPhase.WAITING,
                )
            }
            syncNowInternal(uid, manual = false)
        } else {
            session.activeOwnerUid.value = null
            detectInitial(uid)
        }
    }

    private fun watchPending(uid: String) {
        pendingJob = scope.launch {
            store.observePendingCount(uid).collect { count ->
                _state.update { current ->
                    if (current.accountUid != uid) return@update current
                    val phase = when {
                        current.phase == SyncPhase.CHECKING ||
                            current.phase == SyncPhase.NEEDS_DECISION ||
                            current.phase == SyncPhase.SYNCING ||
                            current.phase == SyncPhase.DISABLED ||
                            current.phase == SyncPhase.FAILED -> current.phase

                        count > 0 -> SyncPhase.WAITING
                        current.lastSuccessAt != null -> SyncPhase.SYNCED
                        else -> current.phase
                    }
                    current.copy(pendingCount = count, phase = phase)
                }
            }
        }
    }

    private suspend fun detectInitial(uid: String) {
        val gw = gateway ?: return
        syncMutex.withLock {
            if (_state.value.accountUid != uid) return
            _state.update {
                it.copy(
                    phase = SyncPhase.CHECKING,
                    progressMessage = "Checking cloud data…",
                    errorMessage = null,
                    situation = InitialSyncSituation.NONE,
                )
            }
            try {
                val local = store.countEligibleLocal(uid)
                val cloud = gw.countDocuments(uid)
                val situation = when {
                    local == 0 && cloud == 0 -> InitialSyncSituation.NONE
                    local > 0 && cloud == 0 -> InitialSyncSituation.LOCAL_ONLY
                    local == 0 && cloud > 0 -> InitialSyncSituation.CLOUD_ONLY
                    else -> InitialSyncSituation.BOTH_LOCAL_AND_CLOUD
                }
                if (situation == InitialSyncSituation.NONE) {
                    // "No personal local or cloud rows" is not the same as
                    // "nothing to sync": this account may be an active member
                    // of shared vehicles owned by someone else. Run the normal
                    // initial pull so shared memberships/roots/history are
                    // discovered before marking the account ready.
                    val result = engine?.initialSync(uid, InitialSyncChoice.MERGE)
                    if (result != null && !result.completed) {
                        _state.update {
                            it.copy(
                                phase = SyncPhase.FAILED,
                                progressMessage = null,
                                errorMessage = result.lastError
                                    ?: "Initial sync did not finish. Your local data is safe; try again.",
                            )
                        }
                        return@withLock
                    }
                    val successAt = now()
                    settings.setReady(uid, true)
                    settings.setLastSyncAt(uid, successAt)
                    session.activeOwnerUid.value = uid
                    refreshForegroundListener()
                    _state.update {
                        it.copy(
                            phase = if (it.pendingCount > 0) SyncPhase.WAITING else SyncPhase.SYNCED,
                            lastSuccessAt = successAt,
                            localEligibleCount = local,
                            cloudCount = cloud,
                            situation = InitialSyncSituation.NONE,
                            progressMessage = null,
                            errorMessage = null,
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            phase = SyncPhase.NEEDS_DECISION,
                            localEligibleCount = local,
                            cloudCount = cloud,
                            situation = situation,
                            progressMessage = null,
                            errorMessage = null,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        phase = SyncPhase.FAILED,
                        progressMessage = null,
                        errorMessage = "Couldn't check cloud data: ${friendlyError(e)}",
                    )
                }
            }
        }
    }

    private suspend fun syncNowInternal(uid: String, manual: Boolean): SyncRunResult? {
        if (gateway == null || engine == null) return null
        return syncMutex.withLock {
            val current = _state.value
            if (current.accountUid != uid || !current.signedIn || !current.enabled) return@withLock null
            if (!settings.isEnabled() || !settings.isReady(uid)) return@withLock null
            _state.update {
                if (it.accountUid != uid) it
                else it.copy(
                    phase = SyncPhase.SYNCING,
                    progressMessage = if (manual) "Syncing now…" else "Syncing changes…",
                    errorMessage = null,
                )
            }
            try {
                val result = engine.syncIncremental(uid)
                finishRun(uid, result)
                result
            } catch (e: CancellationException) {
                throw e
            } catch (e: CloudTransientException) {
                failRun(uid, friendlyError(e))
                SyncRunResult(transientFailures = 1, lastError = friendlyError(e))
            } catch (e: Exception) {
                failRun(uid, friendlyError(e))
                SyncRunResult(permanentFailures = 1, lastError = friendlyError(e))
            }
        }
    }

    private suspend fun finishRun(uid: String, result: SyncRunResult) {
        if (result.completed) {
            val successAt = now()
            settings.setLastSyncAt(uid, successAt)
            refreshForegroundListener()
            _state.update { current ->
                if (current.accountUid != uid) return@update current
                current.copy(
                    phase = if (current.pendingCount > 0) SyncPhase.WAITING else SyncPhase.SYNCED,
                    lastSuccessAt = successAt,
                    progressMessage = null,
                    errorMessage = null,
                )
            }
        } else {
            val message = result.lastError ?: "Some changes could not be synced."
            failRun(uid, message)
        }
    }

    private suspend fun failRun(uid: String, message: String) {
        val lastSuccess = settings.lastSyncAt(uid)
        _state.update { current ->
            if (current.accountUid != uid) return@update current
            current.copy(
                phase = SyncPhase.FAILED,
                lastSuccessAt = lastSuccess ?: current.lastSuccessAt,
                progressMessage = null,
                errorMessage = message,
            )
        }
    }

    private fun friendlyError(e: Exception): String =
        e.message?.takeIf { it.isNotBlank() } ?: "Network unavailable"
}
