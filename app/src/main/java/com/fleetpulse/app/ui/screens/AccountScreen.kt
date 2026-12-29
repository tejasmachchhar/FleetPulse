package com.fleetpulse.app.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material3.Switch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fleetpulse.app.auth.AuthSessionState
import com.fleetpulse.app.auth.displayLabel
import com.fleetpulse.app.data.sync.InitialSyncChoice
import com.fleetpulse.app.data.sync.InitialSyncSituation
import com.fleetpulse.app.data.sync.SyncPhase
import com.fleetpulse.app.data.sync.SyncUiState
import com.fleetpulse.app.ui.components.ScrollableDialog
import com.fleetpulse.app.ui.components.SectionCard
import com.fleetpulse.app.ui.components.SubpageScaffold
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.fleetpulse.app.ui.theme.FleetTheme

/**
 * Optional account screen. Guest mode is always visible and unaffected; no
 * Firebase call is made from this composable — actions go through the view model.
 */
@Composable
fun AccountScreen(
    session: AuthSessionState,
    busy: Boolean,
    deleteReauthRequired: Boolean,
    syncState: SyncUiState = SyncUiState(),
    onSignIn: (Context) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: (Context) -> Unit,
    onCancelDeleteReauth: () -> Unit,
    onSetCloudSyncEnabled: (Boolean) -> Unit = {},
    onResolveInitialSync: (InitialSyncChoice) -> Unit = {},
    onRetrySync: () -> Unit = {},
    onSyncNow: () -> Unit = {},
    onContinueAsGuest: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete) {
        ScrollableDialog(
            onDismissRequest = { if (!busy) confirmDelete = false },
            title = "Delete FleetPulse account?",
            actions = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { confirmDelete = false },
                        enabled = !busy,
                    ) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            confirmDelete = false
                            onDeleteAccount(context)
                        },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = FleetTheme.statusColors.danger),
                    ) {
                        Text("Delete account")
                    }
                }
            },
        ) {
            Text(
                "This deletes your optional FleetPulse sign-in account after fresh Google " +
                    "verification. Any FleetPulse cloud data belonging to this account is deleted " +
                    "first; if that cannot be completed, the account is not deleted. Your local " +
                    "vehicles, usage, maintenance, settings and backups on this device are NOT " +
                    "deleted. Deleting this sign-in does not delete your Google Account.",
            )
        }
    }

    if (deleteReauthRequired) {
        ScrollableDialog(
            onDismissRequest = { if (!busy) onCancelDeleteReauth() },
            title = "Verify with Google again",
            actions = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onCancelDeleteReauth,
                        enabled = !busy,
                    ) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onDeleteAccount(context) },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = FleetTheme.statusColors.danger),
                    ) {
                        Text("Verify & delete")
                    }
                }
            },
        ) {
            Text(
                "Google requires a recent sign-in before deleting this account. Verify again " +
                    "to finish deletion. Nothing on this device has been changed.",
            )
        }
    }

    SubpageScaffold(
        title = "Account",
        subtitle = "Optional Google sign-in",
        onBack = onBack,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 0.dp, end = 0.dp, top = 4.dp, bottom = 40.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SectionCard(
                    title = "Guest mode",
                    subtitle = "Always available — no account needed",
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CloudOff, null, tint = FleetTheme.statusColors.success, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "FleetPulse works fully offline without signing in. Onboarding, vehicle " +
                                "tracking, calculations, reminders and backups never require an account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (session !is AuthSessionState.SignedIn) {
                        OutlinedButton(
                            onClick = onContinueAsGuest,
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Continue without an account")
                        }
                    }
                }
            }

            when (session) {
                AuthSessionState.Loading -> item {
                    SectionCard(title = "Checking account") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Reading the saved session. Your local data is already available.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }

                AuthSessionState.NotConfigured -> item {
                    SectionCard(
                        title = "Google sign-in not configured",
                        subtitle = "This build is guest-only",
                    ) {
                        Text(
                            "Firebase configuration (google-services.json) was not included when " +
                                "this app was built, so sign-in is unavailable. Every local feature " +
                                "still works and your data is unchanged.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "To enable optional sign-in, follow docs/FIREBASE_SETUP.md and rebuild " +
                                "with the Firebase Console configuration.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                AuthSessionState.SignedOut -> item {
                    SectionCard(
                        title = "Sign in with Google",
                        subtitle = "Optional — local data stays local until you choose to sync",
                    ) {
                        Text(
                            "Signing in links an optional account to this device's existing local " +
                                "data. If the account is empty, you choose whether to upload this " +
                                "device's records for backup and multi-device sync; if both device and " +
                                "cloud have records, you choose how to merge them. Nothing is uploaded " +
                                "until you decide.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = { onSignIn(context) },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Signing in…")
                            } else {
                                Icon(Icons.Default.AccountCircle, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Sign in with Google")
                            }
                        }
                        Text(
                            "You can cancel the Google prompt at any time and keep using FleetPulse " +
                                "without an account.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                is AuthSessionState.SignedIn -> {
                    val account = session.account
                    item {
                        SectionCard(
                            title = "Signed in",
                            subtitle = "Optional account linked to local data",
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.AccountCircle,
                                    null,
                                    tint = FleetTheme.statusColors.info,
                                    modifier = Modifier.size(34.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        account.displayLabel(),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    account.email?.takeIf { it != account.displayLabel() }?.let { email ->
                                        Text(
                                            email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            Text(
                                "Your local vehicles, usage, maintenance, settings and backups stay " +
                                    "on this device. With cloud sync on, changes sync to your private " +
                                    "Firestore space for this account. Signing out does not delete or " +
                                    "change local records. While a different account is signed in, " +
                                    "records owned by this account are hidden from that account's " +
                                    "screens and backups and are never uploaded to or downloaded " +
                                    "from it; they reappear when this account signs back in or in " +
                                    "guest mode. App settings remain one device-level row.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = onSignOut,
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (busy) "Working…" else "Sign out")
                            }
                        }
                    }
                    item {
                        CloudSyncCard(
                            sync = syncState,
                            onSetEnabled = onSetCloudSyncEnabled,
                            onChoose = onResolveInitialSync,
                            onRetry = onRetrySync,
                            onSyncNow = onSyncNow,
                        )
                    }
                    item {
                        SectionCard(
                            title = "Delete account",
                            subtitle = "Removes the optional sign-in account only",
                        ) {
                            Text(
                                "Deleting the account removes your FleetPulse sign-in identity after " +
                                    "fresh Google verification. Cloud-synchronised data for this account " +
                                    "is cleared first; if clearing fails, deletion stops so no cloud data " +
                                    "is orphaned. Local data on this device is not deleted and can still " +
                                    "be used as a guest or linked to another account. Your Google Account " +
                                    "is not affected.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = { confirmDelete = true },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = FleetTheme.statusColors.danger),
                            ) {
                                Icon(Icons.Default.DeleteForever, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Delete account…")
                            }
                        }
                    }
                }
            }

            item {
                SectionCard(
                    title = "What sign-in uses",
                    subtitle = "Minimum data, no passwords",
                ) {
                    Text(
                        "Google sign-in uses Android Credential Manager. FleetPulse never sees or " +
                            "stores your Google password and never logs authentication tokens. Only " +
                            "your Google account ID, display name and email are used to show the " +
                            "signed-in account in the app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Room remains the local source of truth: every save is local first and " +
                            "works offline. Cloud sync is optional, only runs for a signed-in " +
                            "account when enabled, and stores data under that account's private " +
                            "Firestore path. The local database is one device dataset: sign-out " +
                            "keeps every row, guest mode shows the whole device dataset, and a " +
                            "signed-in account only sees its own records plus still-unowned guest " +
                            "records.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}


@Composable
private fun CloudSyncCard(
    sync: SyncUiState,
    onSetEnabled: (Boolean) -> Unit,
    onChoose: (InitialSyncChoice) -> Unit,
    onRetry: () -> Unit,
    onSyncNow: () -> Unit,
) {
    SectionCard(
        title = "Cloud sync",
        subtitle = if (sync.enabled) "On · private to this account" else "Off · local-only on this device",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Cloud sync enabled", style = MaterialTheme.typography.bodyMedium)
                Text(
                    if (sync.enabled) "Local saves are queued and synced in the background."
                    else "Saves stay on this device. Nothing is uploaded or downloaded.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = sync.enabled,
                onCheckedChange = onSetEnabled,
            )
        }

        val icon = when (sync.phase) {
            SyncPhase.SYNCED -> Icons.Default.CloudDone
            SyncPhase.FAILED -> Icons.Default.SyncProblem
            SyncPhase.DISABLED -> Icons.Default.CloudOff
            else -> Icons.Default.CloudSync
        }
        val status = when {
            !sync.enabled || sync.phase == SyncPhase.DISABLED -> "Cloud sync is off"
            sync.phase == SyncPhase.CHECKING -> sync.progressMessage ?: "Checking cloud data…"
            sync.phase == SyncPhase.NEEDS_DECISION -> "Choose what to do with this device's data"
            sync.phase == SyncPhase.SYNCING -> sync.progressMessage ?: "Syncing changes…"
            sync.phase == SyncPhase.FAILED -> sync.errorMessage ?: "Sync failed. Local data is safe."
            sync.phase == SyncPhase.WAITING ->
                if (sync.pendingCount > 0) "Waiting to sync · ${sync.pendingCount} pending"
                else "Waiting to sync"
            sync.phase == SyncPhase.SYNCED -> "Synced"
            else -> "Not synced yet"
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                icon,
                null,
                tint = when (sync.phase) {
                    SyncPhase.FAILED -> FleetTheme.statusColors.danger
                    SyncPhase.SYNCED -> FleetTheme.statusColors.success
                    else -> FleetTheme.statusColors.info
                },
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                status,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (sync.phase == SyncPhase.FAILED) FleetTheme.statusColors.danger else MaterialTheme.colorScheme.onSurface,
            )
        }
        if (sync.phase == SyncPhase.SYNCING || sync.phase == SyncPhase.CHECKING) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        }
        Text(
            "Last successful sync: ${formatSyncTime(sync.lastSuccessAt)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (sync.pendingCount > 0 && sync.enabled) {
            Text(
                "${sync.pendingCount} local ${if (sync.pendingCount == 1) "change" else "changes"} " +
                    "waiting to sync. They are already saved on this device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (sync.enabled && sync.phase == SyncPhase.NEEDS_DECISION) {
            when (sync.situation) {
                InitialSyncSituation.BOTH_LOCAL_AND_CLOUD -> {
                    Text(
                        "This device has ${sync.localEligibleCount} local " +
                            "${if (sync.localEligibleCount == 1) "record" else "records"}; your account " +
                            "already has ${sync.cloudCount ?: 0} cloud " +
                            "${if ((sync.cloudCount ?: 0) == 1) "record" else "records"}.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "Merging keeps both sides, skips exact duplicates, and never overwrites your " +
                            "local data with an empty cloud. Records edited on two devices use a " +
                            "conflict policy: vehicles/settings merge non-overlapping fields and prefer " +
                            "the cloud on the same field; fuel, charging, maintenance, tariff and " +
                            "calibration logs keep both versions so nothing valid is discarded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { onChoose(InitialSyncChoice.MERGE) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.CloudUpload, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Merge local and cloud (recommended)")
                    }
                }
                InitialSyncSituation.LOCAL_ONLY -> {
                    Text(
                        "This device has ${sync.localEligibleCount} local " +
                            "${if (sync.localEligibleCount == 1) "record" else "records"}. Your " +
                            "account has no cloud records yet.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "Uploading backs up the existing records on this device to your private " +
                            "cloud space. Nothing is deleted from this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { onChoose(InitialSyncChoice.UPLOAD_LOCAL) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.CloudUpload, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Upload local data")
                    }
                }
                InitialSyncSituation.CLOUD_ONLY -> {
                    Text(
                        "Your account has ${sync.cloudCount ?: 0} cloud " +
                            "${if ((sync.cloudCount ?: 0) == 1) "record" else "records"}. This device " +
                            "has no user records yet.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "Downloading adds your cloud records to this device. Local sample and " +
                            "reference data is not touched.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { onChoose(InitialSyncChoice.DOWNLOAD_CLOUD) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.CloudSync, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Download from cloud")
                    }
                }
                InitialSyncSituation.NONE -> Unit
            }
        }

        if (sync.enabled && sync.phase == SyncPhase.FAILED) {
            Button(
                onClick = onRetry,
                enabled = sync.phase != SyncPhase.SYNCING,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Retry sync")
            }
        } else if (sync.enabled && sync.phase == SyncPhase.SYNCED && sync.pendingCount > 0) {
            OutlinedButton(
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Sync pending changes")
            }
        } else if (sync.enabled && sync.phase == SyncPhase.WAITING) {
            OutlinedButton(
                onClick = onSyncNow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Sync now")
            }
        }
    }
}

private fun formatSyncTime(millis: Long?): String {
    if (millis == null || millis <= 0L) return "Never"
    return runCatching {
        DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm")
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(millis))
    }.getOrDefault("Never")
}
