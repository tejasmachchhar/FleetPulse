package com.fleetpulse.app.ui

import android.app.Application
import android.content.Context
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fleetpulse.app.FleetPulseApp
import com.fleetpulse.app.auth.AccountIdentity
import com.fleetpulse.app.auth.AuthError
import com.fleetpulse.app.auth.AuthSessionState
import com.fleetpulse.app.auth.DeleteAccountOutcome
import com.fleetpulse.app.auth.SignInOutcome
import com.fleetpulse.app.auth.authErrorMessage
import com.fleetpulse.app.auth.displayLabel
import com.fleetpulse.app.data.backup.BackupBuildInput
import com.fleetpulse.app.data.backup.BackupManager
import com.fleetpulse.app.data.backup.BackupPayload
import com.fleetpulse.app.data.db.BatteryReplacement
import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.DEFAULT_BATTERY_GENERATION
import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
import com.fleetpulse.app.data.db.FILL_FULL_TANK
import com.fleetpulse.app.data.db.MaintenanceEntry
import com.fleetpulse.app.data.db.MaintenanceSchedule
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.ReserveEvent
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.SharedInvitationEntity
import com.fleetpulse.app.data.db.SharedMemberEntity
import com.fleetpulse.app.data.db.SharedMembershipStatus
import com.fleetpulse.app.data.db.SharedRoles
import com.fleetpulse.app.data.db.SharedVehicleEntity
import com.fleetpulse.app.data.db.SyncEntityTypes
import com.fleetpulse.app.data.db.SyncRecord
import com.fleetpulse.app.data.db.SyncStates
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.data.prefs.AppPreferencesState
import com.fleetpulse.app.data.repo.FleetRepository
import com.fleetpulse.app.data.repo.VehicleReferenceRefreshStatus
import com.fleetpulse.app.data.repo.VehicleReferenceRepository
import com.fleetpulse.app.data.sync.InitialSyncChoice
import com.fleetpulse.app.data.sync.InvitationCodec
import com.fleetpulse.app.data.sync.RemoteInvitation
import com.fleetpulse.app.data.sync.ShareInvite
import com.fleetpulse.app.data.sync.SharedAttribution
import com.fleetpulse.app.data.sync.SyncUiState
import com.fleetpulse.app.data.update.AndroidApkInspector
import com.fleetpulse.app.data.update.AppUpdateRepository
import com.fleetpulse.app.data.update.AppUpdateUiState
import com.fleetpulse.app.data.update.DataStoreUpdateCheckCache
import com.fleetpulse.app.data.update.InstallLaunchResult
import com.fleetpulse.app.data.update.ReleaseInfo
import com.fleetpulse.app.data.update.UpdateApkDownloader
import com.fleetpulse.app.data.update.UpdateCheckResult
import com.fleetpulse.app.data.update.UpdateDownloadOutcome
import com.fleetpulse.app.data.update.UpdateDownloadState
import com.fleetpulse.app.data.update.UpdateInstallLauncher
import com.fleetpulse.app.data.update.UrlConnectionUpdateDownloadClient
import com.fleetpulse.app.data.update.toUpdateArtifact
import com.fleetpulse.app.data.update.toUiState
import com.fleetpulse.app.domain.AdaptiveCalibration
import com.fleetpulse.app.domain.AnalyticsDateRange
import com.fleetpulse.app.domain.BatteryGenerations
import com.fleetpulse.app.domain.CalcEngine
import com.fleetpulse.app.domain.EngineState
import com.fleetpulse.app.domain.EntryDefaults
import com.fleetpulse.app.domain.EvalOptions
import com.fleetpulse.app.domain.EvalResult
import com.fleetpulse.app.domain.SampleData
import com.fleetpulse.app.domain.UsageImport
import com.fleetpulse.app.domain.UsageImportPreview
import com.fleetpulse.app.domain.VerificationResult
import com.fleetpulse.app.domain.VerificationSuite
import com.fleetpulse.app.support.BuildInfo
import com.fleetpulse.app.support.DiagnosticsLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.util.UUID

data class DashboardFilter(
    val vehicleId: String = "ALL",
    val periodKey: String = "all",
    val customFrom: String = "2026-01-01",
    val customTo: String = "2027-12-31",
)

data class UiSnapshot(
    val state: EngineState,
    val evaluation: EvalResult,
    val filter: DashboardFilter,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FleetPulseApp
    private val repo: FleetRepository = app.repository
    val vehicleReference = VehicleReferenceRepository(application)

    /** `database_version` currently in use (bundled or refreshed), for the More screen. */
    private val _referenceDatabaseVersion = MutableStateFlow<String?>(null)
    val referenceDatabaseVersion: StateFlow<String?> = _referenceDatabaseVersion

    @Volatile
    private var referenceRefreshInFlight = false

    // App update check --------------------------------------------------
    private val appUpdate = AppUpdateRepository(
        cache = DataStoreUpdateCheckCache(application),
        currentVersion = BuildInfo.VERSION_NAME,
        currentVersionCode = BuildInfo.VERSION_CODE.toInt(),
        packageName = BuildInfo.PACKAGE_NAME,
    )

    private val _appUpdateState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
    val appUpdateState: StateFlow<AppUpdateUiState> = _appUpdateState

    @Volatile
    private var updateCheckInFlight = false

    // In-app APK download and installer hand-off ------------------------
    private val updateApkInspector = AndroidApkInspector(application)
    private val updateInstallLauncher = UpdateInstallLauncher(application)
    private val _updateDownloadState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val updateDownloadState: StateFlow<UpdateDownloadState> = _updateDownloadState

    @Volatile
    private var updateDownloadInFlight = false

    @Volatile
    private var verifiedUpdateFile: File? = null

    @Volatile
    private var verifiedUpdateVersionName: String = ""

    @Volatile
    private var verifiedUpdateVersionCode: Int = 0

    @Volatile
    private var autoLaunchInstallerOnPermission = false

    val preferences: StateFlow<AppPreferencesState> = app.preferences.state
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppPreferencesState())

    // Optional account (Release 1) — guest mode is the default and never
    // requires Firebase configuration or network access.
    private val authRepository = app.authRepository

    val authSession: StateFlow<AuthSessionState> = authRepository.session.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        if (authRepository.isConfigured) AuthSessionState.Loading else AuthSessionState.NotConfigured,
    )

    private val _authBusy = MutableStateFlow(false)
    val authBusy: StateFlow<Boolean> = _authBusy

    private val _deleteReauthRequired = MutableStateFlow(false)
    val deleteReauthRequired: StateFlow<Boolean> = _deleteReauthRequired

    // Release 2 cloud sync: Account screen only; Home stays uncluttered.
    val syncState: StateFlow<SyncUiState> = app.syncManager.state

    // Release 3 sharing: derived UI projection of Room metadata, cached
    // members/invitations and sync records. No network call happens here.
    val sharingState: StateFlow<SharingUiState> = combine(
        app.sharingManager.observeSharedVehicles(),
        app.sharingManager.observeMembers(),
        app.sharingManager.observeInvitations(),
        repo.syncRecords,
        app.syncManager.state,
    ) { sharedVehicles, members, invitations, records, sync ->
        buildSharingState(sharedVehicles, members, invitations, records, sync)
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        SharingUiState(
            configured = app.sharingManager.isSupported,
            syncEnabled = app.syncManager.state.value.enabled,
        ),
    )

    fun setCloudSyncEnabled(enabled: Boolean) = viewModelScope.launch {
        app.syncManager.setEnabled(enabled)
    }

    fun resolveInitialSync(choice: InitialSyncChoice) = viewModelScope.launch {
        app.syncManager.resolveInitialChoice(choice)
    }

    fun retrySync() = viewModelScope.launch {
        app.syncManager.retry()
    }

    fun syncNow() = viewModelScope.launch {
        val result = app.syncManager.syncNow()
        if (result != null) {
            toast(
                if (result.completed) "Cloud sync complete."
                else result.lastError ?: "Sync could not finish. Local data is safe.",
            )
        }
    }

    fun setAppForeground(active: Boolean) {
        app.syncManager.setForeground(active)
    }

    // Release 3 sharing ------------------------------------------------
    private fun sharingAccount(): AccountIdentity? =
        (authSession.value as? AuthSessionState.SignedIn)?.account

    private fun sharingUidForWrite(requireSyncEnabled: Boolean = true): String? {
        if (!app.sharingManager.isSupported) {
            toast("Cloud sharing isn't configured in this build.")
            return null
        }
        val sync = app.syncManager.state.value
        val uid = sync.accountUid
        if (!sync.configured) {
            toast("Cloud sharing isn't configured in this build.")
            return null
        }
        if (!sync.signedIn || uid == null) {
            toast("Sign in with Google and enable cloud sync to use shared vehicles.")
            return null
        }
        if (requireSyncEnabled && !sync.enabled) {
            toast("Cloud sync is off. Enable it in Account before sharing vehicles.")
            return null
        }
        return uid
    }

    private fun triggerSharedSync() {
        app.syncManager.restartForegroundListener()
        app.syncManager.requestBackgroundSyncIfActive()
        viewModelScope.launch {
            if (app.syncManager.state.value.enabled) {
                runCatching { app.syncManager.syncNow() }
            }
        }
    }

    /** Converts the existing local vehicle into one canonical shared vehicle. */
    fun shareVehicle(vehicleLocalId: String, vehicleName: String) {
        val uid = sharingUidForWrite() ?: return
        val account = sharingAccount()
        val displayName = account?.displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: account?.email?.substringBefore('@')?.trim()?.takeIf { it.isNotBlank() }
            ?: "Owner"
        viewModelScope.launch {
            app.sharingManager.shareExistingVehicle(uid, vehicleLocalId, displayName)
                .onSuccess {
                    toast("$vehicleName is now shared. Invite members to collaborate.")
                    triggerSharedSync()
                }
                .onFailure {
                    toast(it.message ?: "Could not share this vehicle. Local data is unchanged.")
                }
        }
    }

    fun createSharingInvitation(
        vehicleSyncId: String,
        role: String,
        email: String,
        onCreated: (ShareInvite) -> Unit = {},
    ) {
        val uid = sharingUidForWrite() ?: return
        viewModelScope.launch {
            app.sharingManager.createInvitation(uid, vehicleSyncId, role, email)
                .onSuccess {
                    toast("Invitation created. Share it with one person; the link works once.")
                    onCreated(it)
                    app.syncManager.requestBackgroundSyncIfActive()
                }
                .onFailure { toast(it.message ?: "Could not create an invitation.") }
        }
    }

    fun revokeSharingInvitation(vehicleSyncId: String, token: String) {
        val uid = sharingUidForWrite() ?: return
        viewModelScope.launch {
            app.sharingManager.revokeInvitation(uid, vehicleSyncId, token)
                .onSuccess { toast("Invitation revoked.") }
                .onFailure { toast(it.message ?: "Could not revoke this invitation.") }
        }
    }

    fun refreshSharing(vehicleSyncId: String) {
        val uid = sharingUidForWrite() ?: return
        viewModelScope.launch {
            app.sharingManager.refresh(uid, vehicleSyncId)
                .onSuccess { toast("Sharing details refreshed.") }
                .onFailure { toast(it.message ?: "Could not refresh sharing details.") }
        }
    }

    fun removeSharingMember(vehicleSyncId: String, memberUid: String, memberName: String) {
        val uid = sharingUidForWrite() ?: return
        val name = memberName.trim().ifBlank { "Member" }
        viewModelScope.launch {
            app.sharingManager.removeMember(uid, vehicleSyncId, memberUid)
                .onSuccess {
                    toast("Removed $name. Their access ends immediately.")
                    app.syncManager.requestBackgroundSyncIfActive()
                }
                .onFailure { toast(it.message ?: "Could not remove this member.") }
        }
    }

    fun changeSharingRole(
        vehicleSyncId: String,
        memberUid: String,
        role: String,
        memberName: String,
    ) {
        val uid = sharingUidForWrite() ?: return
        val name = memberName.trim().ifBlank { "Member" }
        viewModelScope.launch {
            app.sharingManager.updateMemberRole(uid, vehicleSyncId, memberUid, role)
                .onSuccess { toast("$name now has ${role.lowercase()} access.") }
                .onFailure { toast(it.message ?: "Could not change this member's role.") }
        }
    }

    fun transferSharingOwnership(
        vehicleSyncId: String,
        newOwnerUid: String,
        newOwnerName: String,
    ) {
        val uid = sharingUidForWrite() ?: return
        val name = newOwnerName.trim().ifBlank { "New owner" }
        viewModelScope.launch {
            app.sharingManager.transferOwnership(uid, vehicleSyncId, newOwnerUid)
                .onSuccess {
                    toast("Ownership transferred to $name. You now have editor access.")
                    triggerSharedSync()
                }
                .onFailure { toast(it.message ?: "Could not transfer ownership.") }
        }
    }

    fun stopSharing(vehicleSyncId: String, vehicleName: String) {
        val uid = sharingUidForWrite() ?: return
        viewModelScope.launch {
            app.sharingManager.stopSharing(uid, vehicleSyncId)
                .onSuccess {
                    toast(
                        "Sharing stopped. $vehicleName is private again and its records " +
                            "sync to your personal cloud.",
                    )
                    triggerSharedSync()
                }
                .onFailure { toast(it.message ?: "Could not stop sharing this vehicle.") }
        }
    }

    /** Validates and fetches an invitation for the signed-in account. */
    suspend fun previewInvitation(raw: String): Result<RemoteInvitation> {
        val parsed = InvitationCodec.parse(raw)
            ?: return Result.failure(IllegalStateException("Enter a valid invitation link or code."))
        if (!app.sharingManager.isSupported) {
            return Result.failure(
                IllegalStateException("Cloud sharing isn't configured in this build."),
            )
        }
        val sync = app.syncManager.state.value
        val uid = sync.accountUid
        if (!sync.signedIn || uid == null) {
            return Result.failure(
                IllegalStateException("Sign in with Google to accept a shared vehicle invitation."),
            )
        }
        if (!sync.enabled) {
            return Result.failure(
                IllegalStateException(
                    "Cloud sync is off. Enable it in Account before accepting this invitation.",
                ),
            )
        }
        val (vehicleId, token) = parsed
        return try {
            val invite = app.sharingManager.previewInvitation(uid, vehicleId, token)
                .getOrThrow()
                ?: error("This invitation is no longer available.")
            when {
                invite.status == "accepted" ->
                    error("This invitation has already been used.")
                invite.status != "pending" ->
                    error("This invitation was revoked and can no longer be used.")
                invite.expiresAt <= System.currentTimeMillis() ->
                    error("This invitation has expired. Ask the owner for a new one.")
            }
            val myEmail = sharingAccount()?.email.orEmpty().trim()
            if (invite.invitedEmail.isNotBlank() && myEmail.isNotEmpty() &&
                !invite.invitedEmail.equals(myEmail, ignoreCase = true)
            ) {
                error("This invitation was sent to a different email address.")
            }
            Result.success(invite)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    e.message?.takeIf { it.isNotBlank() } ?: "Could not check this invitation.",
                    e,
                ),
            )
        }
    }

    suspend fun acceptInvitation(vehicleId: String, token: String): Result<Unit> {
        if (!app.sharingManager.isSupported) {
            val message = "Cloud sharing isn't configured in this build."
            toast(message)
            return Result.failure(IllegalStateException(message))
        }
        val sync = app.syncManager.state.value
        val uid = sync.accountUid
        val account = sharingAccount()
        if (!sync.signedIn || uid == null || account == null) {
            val message = "Sign in with Google to accept this invitation."
            toast(message)
            return Result.failure(IllegalStateException(message))
        }
        if (!sync.enabled) {
            val message = "Cloud sync is off. Enable it in Account before accepting this invitation."
            toast(message)
            return Result.failure(IllegalStateException(message))
        }
        val displayName = account.displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: account.email?.substringBefore('@')?.trim()?.takeIf { it.isNotBlank() }
            ?: "Member"
        val result = app.sharingManager.acceptInvitation(
            uid = uid,
            vehicleId = vehicleId,
            token = token,
            displayName = displayName.take(80),
            email = account.email.orEmpty(),
        )
        result.onSuccess {
            toast("Invitation accepted. The shared vehicle will appear after sync.")
            triggerSharedSync()
        }.onFailure {
            toast(it.message ?: "Could not accept this invitation. Check your connection and try again.")
        }
        return result.map { }
    }

    // Shared-vehicle write policy guards --------------------------------
    private fun sharingForVehicle(vehicleLocalId: String): VehicleSharingUi? =
        sharingState.value.vehicles[vehicleLocalId]

    private fun requireVehicleLogWrite(vehicleLocalId: String): Boolean {
        val sharing = sharingForVehicle(vehicleLocalId) ?: return true
        if (sharing.isUnverified) {
            toast("This restored shared vehicle is read-only until cloud sync verifies access.")
            return false
        }
        if (sharing.isRevoked) {
            toast("Access to this shared vehicle ended. Changes on this device are read-only; export a backup before deleting.")
            return false
        }
        if (sharing.isShared && !sharing.canWrite) {
            toast("Viewer access is read-only. Ask the vehicle owner for editor access.")
            return false
        }
        return true
    }

    private fun requireVehicleOwnerWrite(vehicleLocalId: String, action: String): Boolean {
        val sharing = sharingForVehicle(vehicleLocalId) ?: return true
        if (sharing.isUnverified) {
            toast("This restored shared vehicle is read-only until cloud sync verifies access.")
            return false
        }
        if (sharing.isRevoked) {
            toast("Access to this shared vehicle ended. Changes on this device are read-only.")
            return false
        }
        if (sharing.isShared && !sharing.isOwner) {
            toast("Only the vehicle owner can $action on a shared vehicle.")
            return false
        }
        return true
    }

    private fun requireRecordModify(entityType: String, localId: String): Boolean {
        val state = sharingState.value
        val meta = state.recordMeta["$entityType:$localId"] ?: return true
        val sharing = state.vehiclesBySyncId[meta.sharedVehicleSyncId] ?: return true
        if (sharing.isUnverified) {
            toast("This restored shared vehicle is read-only until cloud sync verifies access.")
            return false
        }
        if (sharing.isRevoked) {
            toast("Access to this shared vehicle ended. Changes on this device are read-only; export a backup before deleting.")
            return false
        }
        if (!sharing.isShared) return true
        if (!sharing.canWrite) {
            toast("Viewer access is read-only. Ask the vehicle owner for editor access.")
            return false
        }
        if (!sharing.isOwner && meta.createdBy != state.signedInUid) {
            toast("Editors can only edit or delete entries they added.")
            return false
        }
        return true
    }

    fun canModifyUsage(id: String): Boolean = canModifyRecord(SyncEntityTypes.USAGE, id)
    fun canModifyMaintenance(id: String): Boolean = canModifyRecord(SyncEntityTypes.MAINTENANCE, id)
    fun canModifyReserve(id: String): Boolean = canModifyRecord(SyncEntityTypes.RESERVE, id)
    fun canEditVehicleSetup(vehicleLocalId: String): Boolean {
        val sharing = sharingForVehicle(vehicleLocalId) ?: return true
        return !sharing.isRevoked && !sharing.isUnverified && (!sharing.isShared || sharing.isOwner)
    }
    fun canWriteVehicleLogs(vehicleLocalId: String): Boolean {
        val sharing = sharingForVehicle(vehicleLocalId) ?: return true
        return !sharing.isRevoked && !sharing.isUnverified && (!sharing.isShared || sharing.canWrite)
    }
    fun canDeleteVehicle(vehicleLocalId: String): Boolean {
        val sharing = sharingForVehicle(vehicleLocalId) ?: return true
        return !sharing.isShared && !sharing.isRevoked && !sharing.isUnverified
    }

    private fun canModifyRecord(entityType: String, localId: String): Boolean {
        val state = sharingState.value
        val meta = state.recordMeta["$entityType:$localId"] ?: return true
        val sharing = state.vehiclesBySyncId[meta.sharedVehicleSyncId] ?: return true
        if (sharing.isRevoked || sharing.isUnverified) return false
        if (!sharing.isShared) return true
        if (!sharing.canWrite) return false
        if (sharing.isOwner) return true
        return meta.createdBy == state.signedInUid
    }

    fun signInWithGoogle(activityContext: Context) {
        if (!_authBusy.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                when (val outcome = authRepository.signInWithGoogle(activityContext)) {
                    is SignInOutcome.Success ->
                        toast(
                            "Signed in as ${outcome.account.displayLabel()}. " +
                                "Local data on this device is unchanged.",
                        )
                    SignInOutcome.Cancelled ->
                        toast("Sign-in cancelled. FleetPulse keeps working without an account.")
                    is SignInOutcome.Failure ->
                        toast(authErrorMessage(outcome.error))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast(authErrorMessage(AuthError.UNEXPECTED))
            } finally {
                _authBusy.value = false
            }
        }
    }

    fun signOut() {
        if (!_authBusy.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                authRepository.signOut()
                _deleteReauthRequired.value = false
                toast("Signed out. Local data stayed on this device.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast("Could not sign out. Please try again.")
            } finally {
                _authBusy.value = false
            }
        }
    }

    fun deleteAccount(activityContext: Context) {
        if (!_authBusy.compareAndSet(false, true)) return
        _deleteReauthRequired.value = false
        val deletingUid = (authSession.value as? AuthSessionState.SignedIn)?.account?.uid
        viewModelScope.launch {
            try {
                when (val outcome = authRepository.deleteAccount(activityContext)) {
                    DeleteAccountOutcome.Deleted -> {
                        _deleteReauthRequired.value = false
                        if (deletingUid != null) {
                            app.syncManager.detachDeletedAccount(deletingUid)
                        }
                        toast("Account deleted. Local data on this device is unchanged.")
                    }
                    DeleteAccountOutcome.ReauthRequired -> {
                        _deleteReauthRequired.value = true
                        toast(authErrorMessage(AuthError.REAUTH_REQUIRED, deleting = true))
                    }
                    is DeleteAccountOutcome.Failure ->
                        toast(authErrorMessage(outcome.error, deleting = true))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast(authErrorMessage(AuthError.UNEXPECTED, deleting = true))
            } finally {
                _authBusy.value = false
            }
        }
    }

    fun cancelDeleteReauth() {
        _deleteReauthRequired.value = false
    }

    private val _creating = MutableStateFlow(false)
    val creating: StateFlow<Boolean> = _creating
    fun setCreating(value: Boolean) {
        _creating.value = value
    }

    fun startCreateVehicle(
        block: suspend () -> String?,
        onComplete: () -> Unit,
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            val error = try {
                block()
            } catch (e: Exception) {
                "Could not save vehicle: ${e.message ?: "unexpected error"}"
            }
            if (error == null) onComplete() else onError(error)
        }
    }

    val filter = MutableStateFlow(DashboardFilter())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    val snapshot: StateFlow<UiSnapshot?> = combine(repo.state, filter) { state, f ->
        UiSnapshot(
            state = state,
            evaluation = CalcEngine.evaluate(
                state,
                EvalOptions(
                    referenceDate = LocalDate.now(),
                    periodKey = f.periodKey,
                    customDateFrom = f.customFrom,
                    customDateTo = f.customTo,
                ),
            ),
            filter = f,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val rawState: StateFlow<EngineState?> = repo.state
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            val state = repo.state.filterNotNull().first()
            val persisted = app.preferences.state.first()
            // Restore last-used filters, but never select a vehicle that no
            // longer exists or has been archived.
            val vehicleId = persisted.filterVehicleId.takeIf { id ->
                id == "ALL" || state.vehicles.any { it.id == id && !it.archived }
            } ?: "ALL"
            val periodKey = persisted.filterPeriodKey.takeIf { it in PERIOD_KEYS } ?: "all"
            filter.value = filter.value.copy(
                vehicleId = vehicleId,
                periodKey = periodKey,
                customFrom = persisted.filterCustomFrom,
                customTo = persisted.filterCustomTo,
            )
            if ((state.vehicles.isNotEmpty() || state.usageEntries.isNotEmpty()) &&
                !persisted.onboardingComplete
            ) {
                app.preferences.setOnboardingComplete(true)
            }
        }
        // Opportunistic reference-database check once per app start. Failures
        // are silent; the bundled data keeps the app fully usable offline.
        viewModelScope.launch {
            _referenceDatabaseVersion.value = vehicleReference.loadManifest()?.databaseVersion
            refreshReferenceData(manual = false)
        }
        // Silent, throttled check for a newer stable app release. It never
        // blocks the UI and never downloads anything by itself.
        checkForAppUpdate(manual = false)
    }

    private companion object {
        val PERIOD_KEYS = setOf(
            "all", "current_month", "last_30", "last_90", "current_fy", "prev_fy", "custom",
        )
        val ENTRY_MODES = setOf("quick", "ev_charge", "petrol_fill", "ride_only", "maintenance")
    }

    private val _verification = MutableStateFlow<List<VerificationResult>>(emptyList())
    val verification: StateFlow<List<VerificationResult>> = _verification

    private val _lastImportPreview = MutableStateFlow<BackupPayload?>(null)
    val lastImportPreview: StateFlow<BackupPayload?> = _lastImportPreview

    fun toast(message: String) {
        _messages.tryEmit(message)
    }

    // Vehicle reference database ----------------------------------------
    /**
     * Checks the remote reference database for a newer batch. Manual refreshes
     * force a re-download and always report the outcome; the automatic startup
     * check only speaks up when the bundled data was actually replaced.
     */
    fun refreshReferenceData(manual: Boolean) {
        if (referenceRefreshInFlight) return
        referenceRefreshInFlight = true
        viewModelScope.launch {
            try {
                val result = vehicleReference.refreshRemoteIfStale(force = manual)
                result.databaseVersion?.let { _referenceDatabaseVersion.value = it }
                when {
                    result.status == VehicleReferenceRefreshStatus.UPDATED ->
                        toast("Reference data updated to ${result.databaseVersion}.")
                    manual && result.status == VehicleReferenceRefreshStatus.UP_TO_DATE ->
                        toast("Reference data is up to date (${result.databaseVersion ?: "bundled"}).")
                    manual && result.status == VehicleReferenceRefreshStatus.OFFLINE ->
                        toast("Reference data refresh failed — no connection. Bundled data is still used.")
                    manual && result.status == VehicleReferenceRefreshStatus.UNSUPPORTED_SCHEMA ->
                        toast("Remote reference schema is not supported by this app version.")
                    else -> Unit
                }
            } finally {
                referenceRefreshInFlight = false
            }
        }
    }

    // App update check --------------------------------------------------
    /**
     * Checks the latest stable GitHub release. Manual checks always report the
     * outcome through a toast; the automatic startup check is silent. The
     * repository throttles automatic checks and caches the last result, so
     * opening the app repeatedly does not hit GitHub repeatedly.
     */
    fun checkForAppUpdate(manual: Boolean) {
        if (updateCheckInFlight) return
        updateCheckInFlight = true
        viewModelScope.launch {
            try {
                _appUpdateState.value = AppUpdateUiState.Checking
                val result = appUpdate.check(force = manual)
                _appUpdateState.value = result.toUiState()
                if (manual) {
                    when (result) {
                        is UpdateCheckResult.UpToDate ->
                            toast("FleetPulse is up to date (${result.latestVersion}).")
                        is UpdateCheckResult.UpdateAvailable ->
                            toast("FleetPulse ${result.release.tagName} is available.")
                        UpdateCheckResult.Offline ->
                            toast("Update check failed — no connection. FleetPulse still works offline.")
                        is UpdateCheckResult.ServiceUnavailable ->
                            toast("Update check unavailable: ${result.reason}.")
                        is UpdateCheckResult.InvalidMetadata ->
                            toast("Update information could not be verified.")
                    }
                }
            } finally {
                updateCheckInFlight = false
            }
        }
    }

    /**
     * Called on ON_RESUME: throttled update check plus auto-launch of a
     * verified installer once the user grants Android's unknown-apps
     * permission and returns to the app.
     */
    fun onAppResumed() {
        checkForAppUpdate(manual = false)
        if (autoLaunchInstallerOnPermission && updateInstallLauncher.canRequestPackageInstalls()) {
            attemptLaunchVerifiedInstaller(autoOpenSettings = false)
        }
    }

    fun dismissUpdate(release: ReleaseInfo) {
        if (release.mandatory) return
        viewModelScope.launch {
            app.preferences.setDismissedUpdateKey(release.dismissKey())
        }
    }

    /**
     * Downloads the manifest-backed update APK, verifies SHA-256, package
     * identity, version code, minimum SDK and signing certificate, then
     * automatically opens Android's package installer when permitted.
     */
    fun downloadAndInstallUpdate() {
        val available = _appUpdateState.value as? AppUpdateUiState.UpdateAvailable ?: return
        val release = available.release
        val artifact = release.toUpdateArtifact()
        if (artifact == null) {
            toast("This release has no in-app update file. Open the release page instead.")
            return
        }
        if (updateDownloadInFlight) return
        updateDownloadInFlight = true
        val versionName = release.version.toString()
        val versionCode = artifact.versionCode
        viewModelScope.launch {
            try {
                _updateDownloadState.value = UpdateDownloadState.Downloading(
                    versionName = versionName,
                    versionCode = versionCode,
                    bytesDownloaded = 0L,
                    totalBytes = artifact.sizeBytes,
                )
                val downloader = UpdateApkDownloader(
                    updatesDir = File(app.filesDir, "updates"),
                    client = UrlConnectionUpdateDownloadClient(),
                    inspector = updateApkInspector,
                    currentVersionCode = BuildInfo.VERSION_CODE.toInt(),
                    currentSignerSha256 = updateApkInspector.installedSignerSha256(),
                    currentSdkInt = Build.VERSION.SDK_INT,
                    expectedPackageName = BuildInfo.PACKAGE_NAME,
                )
                val outcome = downloader.downloadAndVerify(
                    artifact = artifact,
                    onProgress = { downloaded, total ->
                        _updateDownloadState.value = UpdateDownloadState.Downloading(
                            versionName = versionName,
                            versionCode = versionCode,
                            bytesDownloaded = downloaded,
                            totalBytes = total,
                        )
                    },
                    onVerifying = {
                        _updateDownloadState.value = UpdateDownloadState.Verifying(
                            versionName = versionName,
                            versionCode = versionCode,
                        )
                    },
                )
                when (outcome) {
                    is UpdateDownloadOutcome.Ready -> {
                        verifiedUpdateFile = outcome.apkFile
                        verifiedUpdateVersionName = versionName
                        verifiedUpdateVersionCode = versionCode
                        _updateDownloadState.value = UpdateDownloadState.ReadyToInstall(
                            versionName = versionName,
                            versionCode = versionCode,
                            message = "Download verified. Opening Android installer…",
                        )
                        attemptLaunchVerifiedInstaller(autoOpenSettings = true)
                    }
                    is UpdateDownloadOutcome.Failed -> {
                        _updateDownloadState.value = UpdateDownloadState.Failed(
                            versionName = versionName,
                            versionCode = versionCode,
                            message = outcome.message,
                            canRetry = outcome.retryable,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _updateDownloadState.value = UpdateDownloadState.Failed(
                    versionName = versionName,
                    versionCode = versionCode,
                    message = "Update download failed. Check your connection and retry.",
                    canRetry = true,
                )
            } finally {
                updateDownloadInFlight = false
            }
        }
    }

    /** Re-opens Android's unknown-apps permission screen for FleetPulse. */
    fun openUpdateInstallSettings() {
        if (!updateInstallLauncher.openUnknownSourcesSettings()) {
            toast("Could not open Android's install permission settings.")
        }
    }

    /** Manual re-open of the verified installer (for example after cancelling it). */
    fun openVerifiedUpdateInstaller() {
        if (verifiedUpdateFile == null) {
            toast("The downloaded update is no longer available. Check for updates again.")
            return
        }
        if (!updateInstallLauncher.canRequestPackageInstalls()) {
            openUpdateInstallSettings()
            return
        }
        attemptLaunchVerifiedInstaller(autoOpenSettings = false)
    }

    private fun attemptLaunchVerifiedInstaller(autoOpenSettings: Boolean) {
        val file = verifiedUpdateFile ?: return
        val versionName = verifiedUpdateVersionName
        val versionCode = verifiedUpdateVersionCode
        when (val result = updateInstallLauncher.launchInstaller(file)) {
            InstallLaunchResult.Launched -> {
                autoLaunchInstallerOnPermission = false
                _updateDownloadState.value = UpdateDownloadState.InstallerOpened(
                    versionName = versionName,
                    versionCode = versionCode,
                )
            }
            InstallLaunchResult.NeedsPermission -> {
                autoLaunchInstallerOnPermission = true
                _updateDownloadState.value = UpdateDownloadState.PermissionRequired(
                    versionName = versionName,
                    versionCode = versionCode,
                )
                if (autoOpenSettings) updateInstallLauncher.openUnknownSourcesSettings()
            }
            is InstallLaunchResult.Failed -> {
                autoLaunchInstallerOnPermission = false
                _updateDownloadState.value = UpdateDownloadState.ReadyToInstall(
                    versionName = versionName,
                    versionCode = versionCode,
                    message = result.message,
                )
            }
        }
    }

    // Dashboard filters -------------------------------------------------
    fun setVehicleFilter(id: String) {
        filter.value = filter.value.copy(vehicleId = id)
        viewModelScope.launch { app.preferences.setVehicleFilter(id) }
    }

    fun setPeriodFilter(key: String) {
        filter.value = filter.value.copy(periodKey = key)
        // Remember the real range rather than a one-off custom selection.
        if (key != "custom") viewModelScope.launch { app.preferences.setPeriodFilter(key) }
    }

    fun setCustomRange(from: String, to: String) {
        filter.value = filter.value.copy(customFrom = from, customTo = to, periodKey = "custom")
        viewModelScope.launch { app.preferences.setCustomRange(from, to) }
    }

    // Milestone 7 history analytics display preferences ----------------
    fun setAnalyticsRange(key: String) {
        if (key in AnalyticsDateRange.keys) {
            viewModelScope.launch { app.preferences.setAnalyticsRange(key) }
        }
    }

    fun setAnalyticsVehicle(id: String) {
        if (id.isNotBlank()) {
            viewModelScope.launch { app.preferences.setAnalyticsVehicleId(id) }
        }
    }

    fun setAnalyticsBatteryGeneration(generation: String) {
        val value = generation.trim().uppercase()
        if (value == "ALL" || value.toIntOrNull()?.let { it >= DEFAULT_BATTERY_GENERATION } == true) {
            viewModelScope.launch { app.preferences.setAnalyticsBatteryGeneration(value) }
        }
    }

    fun setAnalyticsShowAdditions(value: Boolean) {
        viewModelScope.launch { app.preferences.setAnalyticsShowAdditions(value) }
    }

    fun setAnalyticsShowUsage(value: Boolean) {
        viewModelScope.launch { app.preferences.setAnalyticsShowUsage(value) }
    }

    fun setAnalyticsVisibleFields(encoded: String) {
        viewModelScope.launch { app.preferences.setAnalyticsVisibleFields(encoded) }
    }

    /** Remembers which entry form the quick-entry action should open directly. */
    fun setLastEntryMode(mode: String) {
        if (mode in ENTRY_MODES) {
            viewModelScope.launch { app.preferences.setLastEntryMode(mode) }
        }
    }

    /** Remembers the vehicle of the last saved entry for the next Quick Entry. */
    fun setLastVehicleId(id: String) {
        if (id.isNotBlank()) {
            viewModelScope.launch { app.preferences.setLastVehicleId(id) }
        }
    }

    // Onboarding --------------------------------------------------------
    fun completeOnboarding(withDemoData: Boolean) {
        viewModelScope.launch {
            if (withDemoData) {
                repo.ensureSettings(SampleData.settings())
                repo.loadDemoData()
            } else {
                repo.ensureSettings(SampleData.cleanSettings())
            }
            app.preferences.setOnboardingComplete(true)
        }
    }

    fun replayOnboarding() = viewModelScope.launch {
        // Replaying the tutorial also restores the minimized setup chip if the
        // person previously dismissed it.
        app.preferences.setOnboardingComplete(false)
        app.preferences.setOnboardingChipDismissed(false)
    }

    fun dismissOnboardingChip() = viewModelScope.launch {
        app.preferences.setOnboardingChipDismissed(true)
    }

    // Theme / notifications --------------------------------------------
    fun setThemeMode(mode: String) = viewModelScope.launch { app.preferences.setThemeMode(mode) }

    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch {
        app.preferences.setNotificationsEnabled(enabled)
    }

    // Vehicles ----------------------------------------------------------
    fun nextVehicleId(): String {
        val ids = rawState.value?.vehicles.orEmpty().map { it.id }
        var n = ids.size + 1
        while (ids.contains("Vh$n")) n++
        return "Vh$n"
    }

    fun saveVehicle(vehicle: Vehicle, isNew: Boolean): Boolean {
        val current = rawState.value ?: run {
            toast("Still loading the local database. Try again in a moment.")
            return false
        }
        if (isNew && current.vehicles.any { it.id.equals(vehicle.id, ignoreCase = true) }) {
            toast("Vehicle ID \"${vehicle.id}\" already exists.")
            return false
        }
        if (vehicle.name.isBlank()) {
            toast("Vehicle name is required.")
            return false
        }
        if (vehicle.energySource == SOURCE_ELECTRICITY &&
            (vehicle.batteryCapacity ?: 0.0) <= 0.0
        ) {
            toast("Battery capacity is required for an electric vehicle.")
            return false
        }
        if (vehicle.energySource == SOURCE_ELECTRICITY && (vehicle.batteryRate ?: 0.0) <= 0.0) {
            toast("Battery rate per kWh is required for battery wear estimation.")
            return false
        }
        if (!isNew && !requireVehicleOwnerWrite(vehicle.id, "change vehicle setup")) return false
        val existing = if (isNew) null else current.vehicles.firstOrNull { it.id == vehicle.id }
        // Vehicle setup never edits calibration-observation metadata; preserve
        // it when an existing vehicle is saved from the wizard.
        val toSave = if (existing == null) {
            vehicle.copy(isSample = false)
        } else {
            vehicle.copy(
                isSample = false,
                lastObservedFullChargeVoltage = existing.lastObservedFullChargeVoltage,
                lastObservedFullChargeAt = existing.lastObservedFullChargeAt,
                calibrationRevision = existing.calibrationRevision,
                calibrationUpdatedAt = existing.calibrationUpdatedAt,
                originalFullChargeVoltage = existing.originalFullChargeVoltage,
            )
        }
        viewModelScope.launch {
            repo.saveVehicle(toSave)
            val saved = if (isNew) "Added ${vehicle.name} to the fleet." else "Updated ${vehicle.name}."
            val hasTariff = CalcEngine.getEffectivePrice(
                vehicle.energySource,
                LocalDate.now().toString(),
                rawState.value?.priceHistory.orEmpty(),
            ) != null
            toast(
                if (hasTariff) {
                    saved
                } else {
                    "$saved No ${vehicle.energySource} tariff is effective today — add one in Settings so costs can be calculated."
                },
            )
        }
        return true
    }

    fun setVehicleArchived(id: String, archived: Boolean) {
        if (!requireVehicleOwnerWrite(id, "archive or restore the vehicle")) return
        viewModelScope.launch {
            repo.setVehicleArchived(id, archived)
            if (archived && filter.value.vehicleId == id) {
                filter.value = filter.value.copy(vehicleId = "ALL")
            }
            toast(if (archived) "Vehicle archived. History is preserved." else "Vehicle restored to active fleet.")
        }
    }

    fun deleteVehicleCascade(id: String, name: String) {
        val sharing = sharingForVehicle(id)
        if (sharing?.isShared == true) {
            toast("Stop sharing $name before deleting it.")
            return
        }
        if (sharing?.isRevoked == true) {
            toast("Access to this shared vehicle ended. Export a backup before deleting it.")
            return
        }
        if (sharing?.isUnverified == true) {
            toast("Restored shared vehicle is read-only until cloud sync verifies access.")
            return
        }
        viewModelScope.launch {
            if (repo.vehicleCount() <= 1) {
                toast("At least one vehicle must remain in the fleet.")
                return@launch
            }
            runCatching { repo.deleteVehicle(id) }
                .onFailure {
                    toast(it.message ?: "Could not delete this vehicle.")
                    return@launch
                }
            if (filter.value.vehicleId == id) filter.value = filter.value.copy(vehicleId = "ALL")
            toast("$name and its records were deleted.")
        }
    }

    // Usage -------------------------------------------------------------
    fun saveUsage(entry: UsageEntry, isNew: Boolean, updateDefaultTariff: Boolean = false): Boolean {
        val current = rawState.value ?: run {
            toast("Still loading the local database. Try again in a moment.")
            return false
        }
        val duplicate = current.usageEntries.any {
            it.id != entry.id &&
                it.vehicleId == entry.vehicleId &&
                it.date == entry.date &&
                it.fillType == entry.fillType &&
                it.odometer != null && entry.odometer != null &&
                kotlin.math.abs(it.odometer!! - entry.odometer!!) < 0.0001
        }
        if (isNew && duplicate) {
            toast("A matching entry already exists for this vehicle and date. Not saved twice.")
            return false
        }
        if (!requireVehicleLogWrite(entry.vehicleId)) return false
        if (!isNew && !requireRecordModify(SyncEntityTypes.USAGE, entry.id)) return false
        viewModelScope.launch {
            val saved = entry.copy(isSample = false, createdAt = if (isNew) System.currentTimeMillis() else entry.createdAt)
            repo.saveUsage(saved)
            // Ageing observations are owner-managed vehicle metadata. A shared
            // editor's logs are still stored and can inform the read-only status
            // display, but must not write owner-only shared vehicle documents.
            if (canPersistVehicleObservation(saved.vehicleId)) {
                repo.refreshFullChargeObservation(saved.vehicleId)
            }
            val tariffSaved = if (updateDefaultTariff) persistDefaultTariff(saved, current) else false
            app.preferences.setLastVehicleId(saved.vehicleId)
            toast(
                buildString {
                    append(if (isNew) "Usage entry saved." else "Usage entry updated.")
                    if (tariffSaved) append(" Tariff saved as the default from ${saved.date}.")
                },
            )
        }
        return true
    }

    /**
     * Makes the price typed on a usage entry the tariff in force from that
     * date. Existing rows for the same source and date are corrected rather
     * than duplicated; a price that already matches is a no-op. Historical
     * costs before [UsageEntry.date] are never rewritten.
     */
    private suspend fun persistDefaultTariff(entry: UsageEntry, state: EngineState): Boolean {
        val vehicle = state.vehicles.firstOrNull { it.id == entry.vehicleId } ?: return false
        return when (
            val write = EntryDefaults.tariffWrite(
                price = entry.unitPrice,
                date = entry.date,
                energySource = vehicle.energySource,
                priceHistory = state.priceHistory,
            )
        ) {
            null -> false
            is EntryDefaults.TariffWrite.Insert -> {
                repo.savePrice(
                    PriceEntry(
                        id = UUID.randomUUID().toString(),
                        energySource = vehicle.energySource,
                        effectiveFrom = entry.date,
                        price = write.price,
                        note = "Saved from a usage entry",
                    ),
                )
                true
            }
            is EntryDefaults.TariffWrite.Update -> {
                repo.savePrice(
                    write.existing.copy(
                        price = write.price,
                        note = "Updated from a usage entry",
                        isSample = false,
                    ),
                )
                true
            }
        }
    }

    /**
     * True when full-charge observation metadata may be written to the vehicle
     * row: local/guest rows or an owner on a shared vehicle. Shared editors and
     * viewers never mutate owner-only vehicle/calibration metadata.
     */
    private fun canPersistVehicleObservation(vehicleLocalId: String): Boolean {
        val sharing = sharingForVehicle(vehicleLocalId) ?: return true
        return !sharing.isShared || sharing.isOwner
    }

    fun deleteUsage(id: String) {
        if (!requireRecordModify(SyncEntityTypes.USAGE, id)) return
        val deletedEntry = rawState.value?.usageEntries?.firstOrNull { it.id == id }
        viewModelScope.launch {
            repo.deleteUsage(id)
            if (deletedEntry != null && !deletedEntry.isSample &&
                canPersistVehicleObservation(deletedEntry.vehicleId)
            ) {
                repo.refreshFullChargeObservation(deletedEntry.vehicleId)
            }
            toast("Usage entry deleted.")
        }
    }

    // Reserve readings ---------------------------------------------------
    /**
     * Stores a reserve odometer reading. It is validated against the current
     * odometer history and deduplicated by vehicle/date/reading so a double tap
     * cannot create a phantom interval.
     */
    fun saveReserveEvent(event: ReserveEvent): Boolean {
        val current = rawState.value ?: run {
            toast("Still loading the local database. Try again in a moment.")
            return false
        }
        val vehicle = current.vehicles.firstOrNull { it.id == event.vehicleId }
        if (vehicle == null) {
            toast("Choose a vehicle for this reserve reading.")
            return false
        }
        if (event.odometer < 0) {
            toast("Odometer cannot be negative.")
            return false
        }
        if (event.date.isBlank() || runCatching { LocalDate.parse(event.date) }.isFailure) {
            toast("Enter a valid reserve date.")
            return false
        }
        val duplicate = current.reserveEvents.any {
            it.id != event.id &&
                it.vehicleId == event.vehicleId &&
                it.date == event.date &&
                kotlin.math.abs(it.odometer - event.odometer) < 0.0001
        }
        if (duplicate) {
            toast("A reserve reading for this vehicle, date and odometer already exists.")
            return false
        }
        if (!requireVehicleLogWrite(event.vehicleId)) return false
        if (current.reserveEvents.any { it.id == event.id } &&
            !requireRecordModify(SyncEntityTypes.RESERVE, event.id)
        ) return false
        viewModelScope.launch {
            repo.saveReserveEvent(event.copy(isSample = false, createdAt = System.currentTimeMillis()))
            toast("Reserve reading saved for ${vehicle.name}.")
        }
        return true
    }

    fun deleteReserveEvent(id: String, vehicleName: String) {
        if (!requireRecordModify(SyncEntityTypes.RESERVE, id)) return
        viewModelScope.launch {
            repo.deleteReserveEvent(id)
            toast("Reserve reading removed for $vehicleName.")
        }
    }

    // Usage import -------------------------------------------------------
    /**
     * Parses and validates an import without writing anything. The returned
     * preview is what the confirmation screen shows; [commitUsageImport]
     * appends only its valid rows.
     */
    fun previewUsageImport(
        json: String,
        selectedVehicleIds: Set<String>,
    ): Result<UsageImportPreview> {
        val current = rawState.value
            ?: return Result.failure(IllegalStateException("Still loading the local database. Try again in a moment."))
        if (selectedVehicleIds.isEmpty()) {
            return Result.failure(IllegalArgumentException("Select at least one vehicle before previewing."))
        }
        return UsageImport.parse(
            json = json,
            vehicles = current.vehicles,
            existing = current.usageEntries,
            settings = current.settings,
            calibration = current.calibration,
            priceHistory = current.priceHistory,
            selectedVehicleIds = selectedVehicleIds,
        )
    }

    /** Appends a confirmed preview in one transaction. Existing logs are preserved untouched. */
    fun commitUsageImport(preview: UsageImportPreview) {
        val entries = preview.validEntries
        if (entries.isEmpty()) {
            toast("Nothing to import — no valid rows.")
            return
        }
        // Import is a bulk write path: apply the same per-vehicle policy as
        // manual entry so a viewer or revoked member cannot bypass the UI.
        val outsideSelection = if (preview.selectedVehicleIds.isEmpty()) {
            emptyList()
        } else {
            entries.map { it.vehicleId }.distinct().filterNot { it in preview.selectedVehicleIds }
        }
        if (outsideSelection.isNotEmpty()) {
            toast("The import includes vehicles outside your selection. Nothing was saved.")
            return
        }
        val blocked = entries.map { it.vehicleId }.distinct().filterNot(::canWriteVehicleLogs)
        if (blocked.isNotEmpty()) {
            toast(
                if (blocked.size == 1 && sharingForVehicle(blocked.first())?.isRevoked == true) {
                    "Access to that shared vehicle ended. Imported rows were not saved."
                } else {
                    "Import includes vehicles you cannot add entries to. Ask the owner for editor access."
                },
            )
            return
        }
        val skipped = preview.totalCount - entries.size
        val state = rawState.value
        val stampedEntries = entries.map { entry ->
            val vehicle = state?.vehicles?.firstOrNull { it.id == entry.vehicleId }
            val active = if (vehicle == null) {
                DEFAULT_BATTERY_GENERATION
            } else {
                BatteryGenerations.activeGeneration(vehicle, state.batteryReplacements)
            }
            if (active > DEFAULT_BATTERY_GENERATION &&
                entry.batteryGeneration <= DEFAULT_BATTERY_GENERATION
            ) {
                entry.copy(batteryGeneration = active)
            } else {
                entry
            }
        }
        viewModelScope.launch {
            repo.appendUsage(stampedEntries)
            toast(
                buildString {
                    append("Imported ${entries.size} usage ")
                    append(if (entries.size == 1) "entry." else "entries.")
                    if (skipped > 0) append(" $skipped skipped (duplicate or invalid).")
                    append(" Existing records were not modified.")
                },
            )
        }
    }

    // Maintenance -------------------------------------------------------
    fun saveMaintenance(entry: MaintenanceEntry, isNew: Boolean) {
        if (!requireVehicleLogWrite(entry.vehicleId)) return
        if (!isNew && !requireRecordModify(SyncEntityTypes.MAINTENANCE, entry.id)) return
        viewModelScope.launch {
            repo.saveMaintenance(
                entry.copy(isSample = false, createdAt = if (isNew) System.currentTimeMillis() else entry.createdAt),
            )
            toast(if (isNew) "Maintenance record saved." else "Maintenance record updated.")
        }
    }

    fun deleteMaintenance(id: String) {
        if (!requireRecordModify(SyncEntityTypes.MAINTENANCE, id)) return
        viewModelScope.launch {
            repo.deleteMaintenance(id)
            toast("Maintenance record deleted.")
        }
    }

    fun saveMaintenanceSchedule(schedule: MaintenanceSchedule) {
        if (!requireVehicleOwnerWrite(schedule.vehicleId, "change the service schedule")) return
        viewModelScope.launch {
            repo.saveMaintenanceSchedule(schedule)
            toast("Service schedule saved for this vehicle.")
        }
    }

    fun deleteMaintenanceSchedule(vehicleId: String) {
        if (!requireVehicleOwnerWrite(vehicleId, "change the service schedule")) return
        viewModelScope.launch {
            repo.deleteMaintenanceSchedule(vehicleId)
            toast("Using the reference service interval again.")
        }
    }

    // Prices ------------------------------------------------------------
    fun savePrice(entry: PriceEntry) = viewModelScope.launch {
        repo.savePrice(entry.copy(isSample = false))
        toast("Energy tariff saved.")
    }

    fun deletePrice(id: String) = viewModelScope.launch {
        repo.deletePrice(id)
        toast("Tariff deleted.")
    }

    // Calibration -------------------------------------------------------
    fun saveCalibration(point: CalibrationPoint) {
        if (!requireVehicleOwnerWrite(point.vehicleId, "change calibration points")) return
        viewModelScope.launch {
            repo.saveCalibration(
                point.copy(isSample = false, recordedAt = System.currentTimeMillis()),
            )
            toast("Calibration point saved.")
        }
    }

    fun deleteCalibration(id: String) {
        val vehicleId = rawState.value?.calibration?.firstOrNull { it.id == id }?.vehicleId
        if (vehicleId != null && !requireVehicleOwnerWrite(vehicleId, "change calibration points")) return
        viewModelScope.launch {
            repo.deleteCalibration(id)
            toast("Calibration point removed.")
        }
    }

    /** Replaces the selected vehicle's curve with a standard template. */
    fun applyCalibrationTemplate(vehicleId: String, points: List<CalibrationPoint>) {
        if (!requireVehicleOwnerWrite(vehicleId, "change calibration points")) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            repo.replaceCalibration(
                vehicleId,
                points.map { it.copy(vehicleId = vehicleId, recordedAt = now) },
            )
            toast("Applied the ${points.size}-point template to ${vehicleName(vehicleId)}.")
        }
    }

    /** Replaces the selected vehicle's curve with a pasted/imported curve. */
    fun importCalibrationCurve(vehicleId: String, points: List<CalibrationPoint>) {
        if (!requireVehicleOwnerWrite(vehicleId, "change calibration points")) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            repo.replaceCalibration(
                vehicleId,
                points.map { it.copy(vehicleId = vehicleId, recordedAt = now) },
            )
            toast("Imported ${points.size} calibration points for ${vehicleName(vehicleId)}.")
        }
    }

    /**
     * Applies the user-confirmed ageing-aware 100% voltage update. Recomputes
     * the recommendation from the latest local state/observations so a stale
     * dialog cannot apply a different curve, then replaces the curve through
     * the same transactional repository path as templates/imports while
     * preserving lower/middle calibration points and all historical entries.
     */
    fun applyAdaptiveCalibration(vehicleId: String, expectedVoltage: Double? = null): Boolean {
        if (!requireVehicleOwnerWrite(vehicleId, "update battery calibration")) return false
        val state = rawState.value ?: run {
            toast("Still loading the local database. Try again in a moment.")
            return false
        }
        val vehicle = state.vehicles.firstOrNull { it.id == vehicleId } ?: run {
            toast("That vehicle is no longer available.")
            return false
        }
        val generation = BatteryGenerations.activeGeneration(vehicle, state.batteryReplacements)
        val status = AdaptiveCalibration.analyze(
            vehicle = vehicle,
            calibration = state.calibration.filter { it.vehicleId == vehicleId },
            usageEntries = state.usageEntries,
            batteryGeneration = generation,
        )
        val newVoltage = status.recommendedVoltage
        val replacement = status.replacementPoints
        if (!status.adjustmentRecommended || newVoltage == null || replacement == null) {
            toast(status.conflict ?: status.recommendationReason)
            return false
        }
        if (expectedVoltage != null &&
            kotlin.math.abs(newVoltage - expectedVoltage) > 1e-6
        ) {
            toast("Full-charge observations changed; review the updated calibration suggestion.")
            return false
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updated = replacement.mapIndexed { index, point ->
                if (index == replacement.lastIndex) point.copy(recordedAt = now) else point
            }
            repo.replaceCalibration(vehicleId, updated, adaptive = true)
            val label = String.format(java.util.Locale.US, "%.1f", newVoltage)
            toast(
                "Battery calibration updated: 100% at $label V. Lower points and history are unchanged.",
            )
        }
        return true
    }

    fun clearCalibrationCurve(vehicleId: String) {
        if (!requireVehicleOwnerWrite(vehicleId, "change calibration points")) return
        viewModelScope.launch {
            repo.clearCalibration(vehicleId)
            toast("Calibration curve cleared for ${vehicleName(vehicleId)}.")
        }
    }

    // Battery replacements (Milestone 8) -------------------------------
    fun saveBatteryReplacement(replacement: BatteryReplacement, isNew: Boolean): Boolean {
        val state = rawState.value ?: run {
            toast("Still loading the local database. Try again in a moment.")
            return false
        }
        val vehicle = state.vehicles.firstOrNull { it.id == replacement.vehicleId } ?: run {
            toast("Choose a vehicle for this battery replacement.")
            return false
        }
        if (!requireVehicleOwnerWrite(replacement.vehicleId, "record battery replacements")) {
            return false
        }
        val existing = state.batteryReplacements.firstOrNull { it.id == replacement.id }
        val expectedGeneration = existing?.generation ?: (
            BatteryGenerations.activeGeneration(vehicle, state.batteryReplacements) + 1
        )
        BatteryGenerations.validateReplacement(
            replacement.copy(generation = maxOf(2, expectedGeneration)),
        )?.let {
            toast(it)
            return false
        }
        viewModelScope.launch {
            runCatching {
                repo.saveBatteryReplacement(replacement.copy(isSample = false))
            }.onSuccess {
                toast(
                    if (isNew) {
                        "Battery replacement recorded. Gen $expectedGeneration now uses its own calibration curve."
                    } else {
                        "Battery replacement updated."
                    },
                )
            }.onFailure {
                toast(it.message ?: "Could not save this battery replacement.")
            }
        }
        return true
    }

    fun deleteBatteryReplacement(id: String) {
        val state = rawState.value ?: return
        val existing = state.batteryReplacements.firstOrNull { it.id == id } ?: return
        if (!requireVehicleOwnerWrite(existing.vehicleId, "delete battery replacement records")) return
        viewModelScope.launch {
            runCatching { repo.deleteBatteryReplacement(id) }
                .onSuccess { toast("Battery replacement removed. History stays attached to its generation.") }
                .onFailure { toast(it.message ?: "Could not remove this battery replacement.") }
        }
    }

    fun canEditBatteryReplacements(vehicleLocalId: String): Boolean = canEditVehicleSetup(vehicleLocalId)

    private fun vehicleName(vehicleId: String): String =
        rawState.value?.vehicles?.firstOrNull { it.id == vehicleId }?.name ?: vehicleId

    // Settings ----------------------------------------------------------
    fun saveSettings(settings: SettingsEntity) = viewModelScope.launch {
        repo.saveSettings(settings.copy(id = 1))
        toast("Settings saved.")
    }

    // Demo data ---------------------------------------------------------
    fun loadDemoData() = viewModelScope.launch {
        repo.loadDemoData()
        toast("Reference sample data loaded (marked as SAMPLE).")
    }

    fun removeSampleData() = viewModelScope.launch {
        repo.removeSampleData()
        // A removed demo vehicle may have been the active dashboard filter.
        filter.value = filter.value.copy(vehicleId = "ALL")
        toast("Sample records removed. Your own records were preserved.")
    }

    // Backup / restore --------------------------------------------------
    suspend fun buildBackup(): String? {
        val s = rawState.value ?: return null
        return BackupManager.buildJson(
            BackupBuildInput(
                vehicles = s.vehicles,
                usage = s.usageEntries,
                maintenance = s.maintenanceEntries,
                prices = s.priceHistory,
                calibration = s.calibration,
                settings = s.settings,
                reserveEvents = s.reserveEvents,
                maintenanceSchedules = s.maintenanceSchedules,
                syncRecords = repo.snapshotSyncRecords(),
                batteryReplacements = s.batteryReplacements,
            ),
        )
    }

    fun previewImport(json: String): Result<BackupPayload> {
        val parsed = BackupManager.parse(json)
        parsed.onSuccess { _lastImportPreview.value = it }
            .onFailure { DiagnosticsLogger.logError("BackupImport", it) }
        return parsed
    }

    fun confirmImport(payload: BackupPayload) {
        // Restoring replaces local entity/sync tables while shared metadata may
        // belong to another account on this device, so block while any account
        // has active, revoked or restored-unverified sharing state.
        if (sharingState.value.hasBlockingSharing) {
            toast(
                "Restoring a backup isn't available while a shared or restored shared vehicle is on this device. " +
                    "Stop sharing, or sync to verify restored access, before restoring so shared history isn't overwritten.",
            )
            return
        }
        viewModelScope.launch {
            runCatching {
                repo.restoreAll(
                    vehicles = payload.vehicles,
                    usage = payload.usage,
                    maintenance = payload.maintenance,
                    prices = payload.prices,
                    calibration = payload.calibration,
                    reserveEvents = payload.reserveEvents,
                    maintenanceSchedules = payload.maintenanceSchedules,
                    settings = payload.settings,
                    syncRecords = payload.syncRecords,
                    batteryReplacements = payload.batteryReplacements,
                )
            }.onSuccess {
                _lastImportPreview.value = null
                filter.value = filter.value.copy(vehicleId = "ALL")
                toast("Backup restored: ${payload.vehicles.size} vehicles, ${payload.usage.size} usage entries.")
                triggerSharedSync()
            }.onFailure {
                DiagnosticsLogger.logError("BackupRestore", it)
                toast("Restore failed: ${it.message ?: "unknown error"}")
            }
        }
    }

    fun clearImportPreview() {
        _lastImportPreview.value = null
    }

    fun usageCsv(): String? = snapshot.value?.evaluation?.let { BackupManager.usageCsv(it) }
    fun maintenanceCsv(): String? = snapshot.value?.evaluation?.let { BackupManager.maintenanceCsv(it) }

    // Verification ------------------------------------------------------
    fun runVerification() {
        _verification.value = VerificationSuite.run()
    }

    fun sampleCounts(): Triple<Int, Int, Int> {
        val s = rawState.value ?: return Triple(0, 0, 0)
        return Triple(
            s.usageEntries.count { it.isSample },
            s.maintenanceEntries.count { it.isSample },
            s.calibration.count { it.isSample },
        )
    }

    /** Used by the analysis screen for "latest verified" lookups. */
    fun currentOdometer(vehicleId: String): Double {
        val s = rawState.value ?: return 0.0
        val ev = CalcEngine.evaluate(s, EvalOptions(referenceDate = LocalDate.now()))
        return ev.vehicleAllTimeStats[vehicleId]?.currentOdometer ?: 0.0
    }

    fun isDuplicateOdometer(vehicleId: String, odometer: Double?, excludeId: String?): Boolean {
        if (odometer == null) return false
        return rawState.value?.usageEntries.orEmpty().any {
            it.id != excludeId && it.vehicleId == vehicleId && it.odometer != null &&
                kotlin.math.abs(it.odometer!! - odometer) < 0.0001
        }
    }

    fun previousFullEntry(vehicleId: String, beforeDate: String): UsageEntry? {
        return rawState.value?.usageEntries.orEmpty()
            .filter {
                it.vehicleId == vehicleId && it.date <= beforeDate &&
                    (it.fillType == FILL_FULL_CHARGE || it.fillType == FILL_FULL_TANK)
            }
            .maxByOrNull { it.date }
    }
}

/**
 * Pure projection of shared-vehicle metadata for the UI. Attribution labels
 * use cached display names only; unknown actors fall back safely and raw UIDs
 * or invitation tokens never become labels.
 */
private fun buildSharingState(
    sharedVehicles: List<SharedVehicleEntity>,
    members: List<SharedMemberEntity>,
    invitations: List<SharedInvitationEntity>,
    records: List<SyncRecord>,
    sync: SyncUiState,
): SharingUiState {
    val currentUid = sync.accountUid
    // Shared metadata is per member account. Keep rows for other accounts and
    // guests out of the UI even before a cloud refresh.
    val hasBlockingSharing = sharedVehicles.any {
        it.status == SharedMembershipStatus.ACTIVE ||
            it.status == SharedMembershipStatus.REVOKED ||
            it.status == SharedMembershipStatus.UNVERIFIED
    }
    val visibleVehicles = if (currentUid == null) {
        emptyList()
    } else {
        sharedVehicles.filter { it.memberUid == currentUid }
    }
    val visibleIds = visibleVehicles.map { it.vehicleSyncId }.toSet()
    val visibleMembers = members.filter { it.vehicleSyncId in visibleIds }
    val visibleInvitations = invitations.filter { it.vehicleSyncId in visibleIds }
    val membersByVehicle = visibleMembers.groupBy { it.vehicleSyncId }
    val invitationsByVehicle = visibleInvitations.groupBy { it.vehicleSyncId }
    // The stable sync ID survives stopping/re-sharing, so an owner's stopped
    // metadata still resolves its local vehicle row and explains the state.
    val vehicleRecordBySyncId = records.asSequence()
        .filter {
            it.entityType == SyncEntityTypes.VEHICLE &&
                !it.deleted &&
                currentUid != null &&
                ((it.sharedVehicleId != null && it.sharedVehicleId in visibleIds) ||
                    (it.sharedVehicleId == null && it.ownerUid == currentUid))
        }
        .associateBy { it.syncId }

    val vehiclesByLocal = linkedMapOf<String, VehicleSharingUi>()
    val vehiclesBySync = linkedMapOf<String, VehicleSharingUi>()
    for (sv in visibleVehicles) {
        val vehicleRecord = vehicleRecordBySyncId[sv.vehicleSyncId] ?: continue
        val vehicleMembers = membersByVehicle[sv.vehicleSyncId].orEmpty().filter { it.active }
        val vehicleInvitations = invitationsByVehicle[sv.vehicleSyncId].orEmpty()
        val ownRecords = records.filter {
            it.sharedVehicleId == sv.vehicleSyncId && it.ownerUid == sv.memberUid
        }
        val failed = ownRecords.count { it.syncState == SyncStates.FAILED }
        val pending = ownRecords.count { it.syncState == SyncStates.PENDING }
        val lastError = ownRecords.asSequence()
            .filter { it.syncState == SyncStates.FAILED && !it.lastError.isNullOrBlank() }
            .mapNotNull { it.lastError }
            .lastOrNull()
            ?: sv.lastError
        val ui = VehicleSharingUi(
            vehicleLocalId = vehicleRecord.localId,
            vehicleSyncId = sv.vehicleSyncId,
            ownerUid = sv.ownerUid,
            ownerDisplayName = sv.ownerDisplayName,
            role = sv.role,
            status = sv.status,
            sharingActive = sv.sharingActive,
            members = vehicleMembers.sortedWith(
                compareBy(
                    { it.uid != sv.ownerUid },
                    {
                        when (it.role) {
                            SharedRoles.OWNER -> 0
                            SharedRoles.EDITOR -> 1
                            else -> 2
                        }
                    },
                    { it.displayName.lowercase() },
                ),
            ),
            invitations = vehicleInvitations.sortedByDescending { it.createdAt },
            pendingCount = pending,
            failedCount = failed,
            lastError = lastError,
        )
        vehiclesByLocal[vehicleRecord.localId] = ui
        vehiclesBySync[sv.vehicleSyncId] = ui
    }

    val namesByVehicle = linkedMapOf<String, MutableMap<String, String>>()
    for (sv in visibleVehicles) {
        val names = namesByVehicle.getOrPut(sv.vehicleSyncId) { linkedMapOf() }
        if (sv.ownerUid.isNotBlank() && sv.ownerDisplayName.isNotBlank()) {
            names[sv.ownerUid] = sv.ownerDisplayName.trim().take(80)
        }
        for (member in membersByVehicle[sv.vehicleSyncId].orEmpty()) {
            if (member.uid.isNotBlank() && member.displayName.isNotBlank()) {
                names[member.uid] = member.displayName.trim().take(80)
            }
        }
    }

    val usageAttribution = linkedMapOf<String, RecordAttribution>()
    val maintenanceAttribution = linkedMapOf<String, RecordAttribution>()
    val recordMeta = linkedMapOf<String, SharedRecordMeta>()
    for (record in records) {
        val sharedId = record.sharedVehicleId ?: continue
        if (record.deleted) continue
        if (sharedId !in visibleIds) continue
        recordMeta["${record.entityType}:${record.localId}"] = SharedRecordMeta(
            sharedVehicleSyncId = sharedId,
            createdBy = record.createdBy,
            lastModifiedBy = record.lastModifiedBy,
        )
        when (record.entityType) {
            SyncEntityTypes.USAGE -> {
                usageAttribution[record.localId] = RecordAttribution(
                    SharedAttribution.rowLabel(
                        record.createdBy,
                        record.lastModifiedBy,
                        currentUid,
                        namesByVehicle[sharedId].orEmpty(),
                    ),
                )
            }
            SyncEntityTypes.MAINTENANCE -> {
                maintenanceAttribution[record.localId] = RecordAttribution(
                    SharedAttribution.rowLabel(
                        record.createdBy,
                        record.lastModifiedBy,
                        currentUid,
                        namesByVehicle[sharedId].orEmpty(),
                    ),
                )
            }
        }
    }

    // Only records visible to the active account/shared set feed the display
    // reference; another account's metadata never leaks into labels.
    val vehicleSyncIds = vehicleRecordBySyncId.values
        .associate { it.localId to it.syncId }

    return SharingUiState(
        configured = sync.configured,
        signedInUid = currentUid,
        syncEnabled = sync.enabled,
        vehicles = vehiclesByLocal,
        vehiclesBySyncId = vehiclesBySync,
        vehicleSyncIds = vehicleSyncIds,
        usageAttribution = usageAttribution,
        maintenanceAttribution = maintenanceAttribution,
        recordMeta = recordMeta,
        hasBlockingSharing = hasBlockingSharing,
    )
}
