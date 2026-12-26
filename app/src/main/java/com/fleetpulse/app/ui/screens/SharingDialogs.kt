package com.fleetpulse.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fleetpulse.app.auth.AuthSessionState
import com.fleetpulse.app.data.db.SharedInvitationEntity
import com.fleetpulse.app.data.db.SharedMemberEntity
import com.fleetpulse.app.data.db.SharedRoles
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.data.sync.InvitationCodec
import com.fleetpulse.app.data.sync.RemoteInvitation
import com.fleetpulse.app.data.sync.ShareInvite
import com.fleetpulse.app.ui.MainViewModel
import com.fleetpulse.app.ui.SharingUiState
import com.fleetpulse.app.ui.VehicleSharingUi
import com.fleetpulse.app.ui.components.ConfirmDialog
import com.fleetpulse.app.ui.components.formatDate
import com.fleetpulse.app.ui.components.isoFromMillisUtc
import com.fleetpulse.app.ui.theme.FleetAmber
import com.fleetpulse.app.ui.theme.FleetBlue
import com.fleetpulse.app.ui.theme.FleetRed
import kotlinx.coroutines.launch

internal fun roleLabel(role: String): String = when (role) {
    SharedRoles.OWNER -> "Owner"
    SharedRoles.EDITOR -> "Editor"
    SharedRoles.VIEWER -> "Viewer"
    else -> "Member"
}

/**
 * Share/manage dialog for one vehicle. Private vehicles show what sharing will
 * include; owners manage invitations, roles, removal, ownership transfer and
 * stopping sharing; members see a read-only member list; revoked members see
 * why local changes were preserved.
 */
@Composable
fun VehicleSharingDialog(
    vehicle: Vehicle,
    sharing: VehicleSharingUi?,
    state: SharingUiState,
    onDismiss: () -> Unit,
    onShareVehicle: (String, String) -> Unit,
    onRefresh: (String) -> Unit,
    onCreateInvitation: (String, String, String, (ShareInvite) -> Unit) -> Unit,
    onRevokeInvitation: (String, String) -> Unit,
    onRemoveMember: (String, String, String) -> Unit,
    onChangeRole: (String, String, String, String) -> Unit,
    onTransferOwnership: (String, String, String) -> Unit,
    onStopSharing: (String, String) -> Unit,
) {
    var showInviteForm by remember { mutableStateOf(false) }
    var inviteRole by remember { mutableStateOf(SharedRoles.EDITOR) }
    var inviteEmail by remember { mutableStateOf("") }
    var createdInvite by remember { mutableStateOf<ShareInvite?>(null) }
    var removeTarget by remember { mutableStateOf<SharedMemberEntity?>(null) }
    var transferTarget by remember { mutableStateOf<SharedMemberEntity?>(null) }
    var stopConfirm by remember { mutableStateOf(false) }

    val active = sharing?.takeIf { it.isShared }
    val syncId = sharing?.vehicleSyncId

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .heightIn(max = 660.dp),
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            vehicle.name,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            when {
                                sharing == null || sharing.isStopped -> "Private vehicle · share with people you trust"
                                sharing.isUnverified -> "Restored shared vehicle · verification pending"
                                sharing.isRevoked -> "Shared access ended"
                                else -> "Shared vehicle · ${roleLabel(sharing.role)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = onDismiss) { Text("Close") }
                }

                when {
                    sharing == null || sharing.isStopped -> {
                        if (sharing?.isStopped == true) {
                            Text(
                                "Sharing was stopped. Sharing again keeps this vehicle's existing history " +
                                    "and stable cloud identity.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text("What becomes shared", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Vehicle setup and specs · fuel and EV charging entries · odometer and " +
                                "ride-only readings · maintenance records · expenses and shared history.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text("What stays private", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Your fuel/charging tariffs, app settings, backups and every other vehicle. " +
                                "Members never see your account data or unrelated vehicles.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "One canonical shared vehicle is used for every member; existing history is " +
                                "migrated once and never copied into duplicate vehicles.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        when {
                            !state.configured -> Text(
                                "Cloud sharing isn't configured in this build. Local FleetPulse use is unchanged.",
                                style = MaterialTheme.typography.bodySmall,
                                color = FleetAmber,
                            )
                            state.signedInUid == null -> Text(
                                "Sign in with Google and enable cloud sync in Account to share a vehicle. " +
                                    "Guest mode remains fully available.",
                                style = MaterialTheme.typography.bodySmall,
                                color = FleetAmber,
                            )
                            !state.syncEnabled -> Text(
                                "Cloud sync is off. Enable it in Account before sharing this vehicle.",
                                style = MaterialTheme.typography.bodySmall,
                                color = FleetAmber,
                            )
                            else -> Button(
                                onClick = { onShareVehicle(vehicle.id, vehicle.name) },
                                shape = RoundedCornerShape(12.dp),
                            ) { Text("Share vehicle") }
                        }
                    }

                    sharing.isUnverified -> {
                        Text(
                            "This shared vehicle was restored from a backup. Its local copy is " +
                                "read-only until cloud sync verifies your membership. When online, " +
                                "sync from Account; if access isn't valid, the copy stays read-only " +
                                "for review or export.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        UnsyncedChangesNotice(sharing)
                        Text(
                            "Export a backup from More → Data management before deleting anything.",
                            style = MaterialTheme.typography.bodySmall,
                            color = FleetAmber,
                        )
                    }

                    sharing.isRevoked -> {
                        Text(
                            "You no longer have access to this shared vehicle. The copy on this device " +
                                "is preserved for review or export; changes saved here were not uploaded " +
                                "and will never be uploaded under another account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        UnsyncedChangesNotice(sharing)
                        Text(
                            "Export a backup from More → Data management before deleting anything.",
                            style = MaterialTheme.typography.bodySmall,
                            color = FleetAmber,
                        )
                    }

                    active != null -> {
                        val ownerLabel = if (active.isOwner) {
                            "You own this shared vehicle."
                        } else {
                            "Shared by ${active.ownerLabel}."
                        }
                        Text(
                            "$ownerLabel ${active.members.size} active " +
                                if (active.members.size == 1) "member." else "members.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            when (active.role) {
                                SharedRoles.OWNER ->
                                    "Owner: manage invitations, roles, removal, ownership transfer and " +
                                        "vehicle setup, schedules, calibration and all shared records."
                                SharedRoles.EDITOR ->
                                    "Editor: add fuel, charging, odometer, maintenance and expense entries, " +
                                        "and edit or delete your own entries. Setup, schedules and calibration " +
                                        "stay owner-only."
                                else ->
                                    "Viewer access is read-only. You can see shared history but cannot add " +
                                        "or change records."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        UnsyncedChangesNotice(active)

                        if (active.isOwner) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { showInviteForm = !showInviteForm },
                                    shape = RoundedCornerShape(12.dp),
                                ) { Text(if (showInviteForm) "Close invite form" else "Invite member") }
                                OutlinedButton(
                                    onClick = { onRefresh(active.vehicleSyncId) },
                                    shape = RoundedCornerShape(12.dp),
                                ) { Text("Refresh") }
                            }

                            if (showInviteForm) {
                                Text("Invite a member", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = inviteRole == SharedRoles.EDITOR,
                                        onClick = { inviteRole = SharedRoles.EDITOR },
                                        label = { Text("Editor") },
                                    )
                                    FilterChip(
                                        selected = inviteRole == SharedRoles.VIEWER,
                                        onClick = { inviteRole = SharedRoles.VIEWER },
                                        label = { Text("Viewer") },
                                    )
                                }
                                Text(
                                    if (inviteRole == SharedRoles.EDITOR) {
                                        "Editors can add entries and edit or delete their own entries."
                                    } else {
                                        "Viewers can only read the shared history."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedTextField(
                                    value = inviteEmail,
                                    onValueChange = { inviteEmail = it },
                                    label = { Text("Email (optional)") },
                                    supportingText = {
                                        Text("Leave blank for a link/code-only invitation.")
                                    },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                )
                                Button(
                                    onClick = {
                                        onCreateInvitation(
                                            active.vehicleSyncId,
                                            inviteRole,
                                            inviteEmail,
                                        ) { invite ->
                                            createdInvite = invite
                                            showInviteForm = false
                                            inviteEmail = ""
                                        }
                                    },
                                    enabled = inviteEmail.isBlank() || inviteEmail.contains("@"),
                                    shape = RoundedCornerShape(12.dp),
                                ) { Text("Create invitation link") }
                            }

                            val pendingInvites = active.pendingInvitations
                            if (pendingInvites.isNotEmpty()) {
                                Text(
                                    "Pending invitations",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                pendingInvites.forEach { invitation ->
                                    PendingInvitationRow(
                                        invitation = invitation,
                                        onRevoke = {
                                            onRevokeInvitation(active.vehicleSyncId, invitation.token)
                                        },
                                    )
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onRefresh(active.vehicleSyncId) },
                                shape = RoundedCornerShape(12.dp),
                            ) { Text("Refresh") }
                        }

                        Text("Members", style = MaterialTheme.typography.titleSmall)
                        if (active.members.isEmpty()) {
                            Text(
                                "No active members are cached yet. Tap Refresh when online.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        active.members.forEach { member ->
                            MemberRow(
                                member = member,
                                ownerUid = active.ownerUid,
                                currentUid = state.signedInUid,
                                canManage = active.isOwner,
                                onChangeRole = { newRole ->
                                    onChangeRole(
                                        active.vehicleSyncId,
                                        member.uid,
                                        newRole,
                                        member.displayName,
                                    )
                                },
                                onRemove = { removeTarget = member },
                                onTransfer = { transferTarget = member },
                            )
                        }

                        if (active.isOwner) {
                            OutlinedButton(
                                onClick = { stopConfirm = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Stop sharing this vehicle", color = FleetRed)
                            }
                        }
                    }
                }
            }
        }
    }

    createdInvite?.let { invite ->
        InviteShareDialog(
            invite = invite,
            vehicleName = vehicle.name,
            onDismiss = { createdInvite = null },
        )
    }

    if (syncId != null) {
        removeTarget?.let { member ->
            val name = member.displayName.trim().ifBlank { "Member" }
            ConfirmDialog(
                title = "Remove $name?",
                message = "They lose access to this shared vehicle immediately. Entries they already " +
                    "added remain in the shared history.",
                confirmLabel = "Remove member",
                destructive = true,
                onConfirm = { onRemoveMember(syncId, member.uid, member.displayName) },
                onDismiss = { removeTarget = null },
            )
        }
        transferTarget?.let { member ->
            val name = member.displayName.trim().ifBlank { "this member" }
            ConfirmDialog(
                title = "Make $name the owner?",
                message = "$name will control sharing, roles, removal and vehicle setup. You keep " +
                    "editor access and can still edit or delete your own entries.",
                confirmLabel = "Transfer ownership",
                onConfirm = { onTransferOwnership(syncId, member.uid, member.displayName) },
                onDismiss = { transferTarget = null },
            )
        }
        if (stopConfirm) {
            ConfirmDialog(
                title = "Stop sharing ${vehicle.name}?",
                message = "Every member loses access immediately and pending invitations are revoked. " +
                    "The vehicle and its full history remain on your device and sync as private " +
                    "personal data again.",
                confirmLabel = "Stop sharing",
                destructive = true,
                onConfirm = { onStopSharing(syncId, vehicle.name) },
                onDismiss = { stopConfirm = false },
            )
        }
    }
}

@Composable
private fun UnsyncedChangesNotice(sharing: VehicleSharingUi) {
    if (!sharing.hasUnsyncedChanges) return
    val summary = buildString {
        if (sharing.pendingCount > 0) append("${sharing.pendingCount} change(s) waiting to sync")
        if (sharing.failedCount > 0) {
            if (isNotEmpty()) append(" · ")
            append("${sharing.failedCount} change(s) could not upload")
        }
    }
    Text(
        summary,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.SemiBold,
        color = if (sharing.failedCount > 0) FleetRed else FleetAmber,
    )
    sharing.lastError?.takeIf { it.isNotBlank() }?.let { message ->
        Text(
            message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PendingInvitationRow(
    invitation: SharedInvitationEntity,
    onRevoke: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "${roleLabel(invitation.role)} · " +
                        invitation.invitedEmail.ifBlank { "Link/code only" },
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "Single use · expires ${formatDate(isoFromMillisUtc(invitation.expiresAt))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onRevoke) { Text("Revoke", color = FleetRed) }
        }
    }
}

@Composable
private fun MemberRow(
    member: SharedMemberEntity,
    ownerUid: String,
    currentUid: String?,
    canManage: Boolean,
    onChangeRole: (String) -> Unit,
    onRemove: () -> Unit,
    onTransfer: () -> Unit,
) {
    val name = member.displayName.trim().ifBlank { "Member" }
    val you = if (member.uid == currentUid) " (you)" else ""
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "$name$you",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                roleLabel(member.role),
                style = MaterialTheme.typography.labelSmall,
                color = FleetBlue,
            )
        }
        if (canManage && member.uid != ownerUid && member.role != SharedRoles.OWNER) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = {
                    onChangeRole(
                        if (member.role == SharedRoles.EDITOR) SharedRoles.VIEWER
                        else SharedRoles.EDITOR,
                    )
                }) {
                    Text(if (member.role == SharedRoles.EDITOR) "Make viewer" else "Make editor")
                }
                TextButton(onClick = onTransfer) { Text("Make owner") }
                TextButton(onClick = onRemove) { Text("Remove", color = FleetRed) }
            }
        }
    }
}

@Composable
private fun InviteShareDialog(
    invite: ShareInvite,
    vehicleName: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val expires = formatDate(isoFromMillisUtc(invite.expiresAt))
    val shareText = buildString {
        append("Join my FleetPulse vehicle \"$vehicleName\" as ${roleLabel(invite.role)}.\n")
        append("Open this link: ${invite.link}\n")
        append("Or enter invitation code: ${invite.code}\n")
        append("Single use · expires $expires.")
    }

    fun copy(label: String, value: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("FleetPulse invitation", value))
        Toast.makeText(context, "$label copied.", Toast.LENGTH_SHORT).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Invitation ready") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Send this to one person. It works once, expires $expires, and cannot be reused " +
                        "after acceptance or revocation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Link",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SelectionContainer {
                    Text(invite.link, style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "Code",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SelectionContainer {
                    Text(invite.code, style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "Access: ${roleLabel(invite.role)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = FleetBlue,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { copy("Link", invite.link) }, shape = RoundedCornerShape(12.dp)) {
                        Text("Copy link")
                    }
                    OutlinedButton(onClick = { copy("Code", invite.code) }, shape = RoundedCornerShape(12.dp)) {
                        Text("Copy code")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "FleetPulse vehicle invitation")
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(Intent.createChooser(send, "Share invitation"))
                },
                shape = RoundedCornerShape(12.dp),
            ) { Text("Share…") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    )
}

/**
 * Accept flow for a deep link or a pasted invitation code. It previews the
 * invitation only after sign-in, explains offline errors, and never bypasses
 * the server-side single-use acceptance transaction.
 */
@Composable
fun InvitationAcceptDialog(
    raw: String,
    vm: MainViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val session by vm.authSession.collectAsStateWithLifecycle()
    val sync by vm.syncState.collectAsStateWithLifecycle()
    val parsed = remember(raw) { InvitationCodec.parse(raw) }
    var loading by remember(raw) { mutableStateOf(true) }
    var invite by remember(raw) { mutableStateOf<RemoteInvitation?>(null) }
    var error by remember(raw) { mutableStateOf<String?>(null) }
    var accepting by remember(raw) { mutableStateOf(false) }
    var attempt by remember(raw) { mutableIntStateOf(0) }

    val signedIn = session is AuthSessionState.SignedIn
    LaunchedEffect(raw, signedIn, sync.accountUid, sync.enabled, attempt) {
        if (parsed == null) {
            loading = false
            invite = null
            error = null
            return@LaunchedEffect
        }
        if (!signedIn) {
            loading = false
            invite = null
            error = null
            return@LaunchedEffect
        }
        if (sync.accountUid == null) {
            loading = true
            return@LaunchedEffect
        }
        loading = true
        invite = null
        error = null
        val result = vm.previewInvitation(raw)
        result.onSuccess { invite = it }
            .onFailure { error = it.message ?: "Could not check this invitation." }
        loading = false
    }

    AlertDialog(
        onDismissRequest = { if (!accepting) onDismiss() },
        title = { Text("Shared vehicle invitation") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    parsed == null -> Text(
                        "This invitation link or code isn't valid. Ask the owner for a new link.",
                    )
                    session is AuthSessionState.NotConfigured -> Text(
                        "Cloud sharing isn't configured in this build, so invitations can't be " +
                            "opened here. Local FleetPulse use is unchanged.",
                    )
                    session is AuthSessionState.Loading -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Checking account…")
                    }
                    !signedIn -> {
                        Text(
                            "Sign in with Google to accept this invitation. New users can create " +
                                "an account during sign-in; your local FleetPulse data stays safe on " +
                                "this device until you choose to sync.",
                        )
                        Button(
                            onClick = { vm.signInWithGoogle(context) },
                            shape = RoundedCornerShape(12.dp),
                        ) { Text("Sign in with Google") }
                    }
                    !sync.enabled -> Text(
                        "Cloud sync is off. Enable it in Account before accepting this invitation.",
                    )
                    loading -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Checking invitation…")
                    }
                    error != null -> {
                        Text(
                            error.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = { attempt++ }) { Text("Try again") }
                    }
                    invite != null -> {
                        val inv = invite!!
                        Text(
                            "You've been invited to join a shared vehicle as " +
                                "${roleLabel(inv.role)}.",
                        )
                        if (inv.invitedEmail.isNotBlank()) {
                            Text(
                                "Invitation for ${inv.invitedEmail}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            "Expires ${formatDate(isoFromMillisUtc(inv.expiresAt))}. Single use only.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            if (inv.role == SharedRoles.VIEWER) {
                                "Viewer access is read-only: you can see shared history but cannot " +
                                    "add or change records."
                            } else {
                                "Editor access lets you add fuel, charging, odometer, maintenance " +
                                    "and expense entries, and edit or delete your own entries."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "After accepting, the shared vehicle and its history sync to this " +
                                "account. Your private tariffs, settings and other vehicles stay private.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (invite != null && signedIn && sync.enabled) {
                Button(
                    enabled = !accepting,
                    shape = RoundedCornerShape(12.dp),
                    onClick = {
                        val inv = invite ?: return@Button
                        accepting = true
                        scope.launch {
                            val result = vm.acceptInvitation(inv.vehicleId, inv.token)
                            accepting = false
                            result.onSuccess { onDismiss() }
                                .onFailure {
                                    error = it.message
                                        ?: "Could not accept this invitation. Check your connection and try again."
                                    invite = null
                                }
                        }
                    },
                ) { Text(if (accepting) "Joining…" else "Accept invitation") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !accepting) { Text("Close") }
        },
    )
}
