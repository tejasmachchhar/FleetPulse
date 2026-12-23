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
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material3.AlertDialog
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
import com.fleetpulse.app.ui.components.SectionCard
import com.fleetpulse.app.ui.components.SubpageScaffold
import com.fleetpulse.app.ui.theme.FleetBlue
import com.fleetpulse.app.ui.theme.FleetGreen
import com.fleetpulse.app.ui.theme.FleetRed

/**
 * Optional account screen. Guest mode is always visible and unaffected; no
 * Firebase call is made from this composable — actions go through the view model.
 */
@Composable
fun AccountScreen(
    session: AuthSessionState,
    busy: Boolean,
    deleteReauthRequired: Boolean,
    onSignIn: (Context) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: (Context) -> Unit,
    onCancelDeleteReauth: () -> Unit,
    onContinueAsGuest: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { if (!busy) confirmDelete = false },
            title = { Text("Delete FleetPulse account?") },
            text = {
                Text(
                    "This deletes your optional FleetPulse sign-in account. You will verify with " +
                        "Google first. Cloud sync is not enabled in this release, so FleetPulse has " +
                        "not uploaded any vehicle data to the cloud. Your local vehicles, usage, " +
                        "maintenance, settings and backups on this device are NOT deleted. Deleting " +
                        "this sign-in does not delete your Google Account.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDeleteAccount(context)
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = FleetRed),
                ) {
                    Text("Delete account")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmDelete = false },
                    enabled = !busy,
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    if (deleteReauthRequired) {
        AlertDialog(
            onDismissRequest = { if (!busy) onCancelDeleteReauth() },
            title = { Text("Verify with Google again") },
            text = {
                Text(
                    "Google requires a recent sign-in before deleting this account. Verify again " +
                        "to finish deletion. Nothing on this device has been changed.",
                )
            },
            confirmButton = {
                Button(
                    onClick = { onDeleteAccount(context) },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = FleetRed),
                ) {
                    Text("Verify & delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onCancelDeleteReauth,
                    enabled = !busy,
                ) {
                    Text("Cancel")
                }
            },
        )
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
                        Icon(Icons.Default.CloudOff, null, tint = FleetGreen, modifier = Modifier.size(20.dp))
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
                        subtitle = "Optional — local data is not uploaded in this release",
                    ) {
                        Text(
                            "Signing in links an optional account to this device's existing local " +
                                "data without replacing or duplicating vehicles, usage, maintenance " +
                                "or backups.",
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
                                    tint = FleetBlue,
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
                                    "on this device. Signing out does not delete or change them.",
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
                        SectionCard(
                            title = "Delete account",
                            subtitle = "Removes the optional sign-in account only",
                        ) {
                            Text(
                                "Deleting the account removes your FleetPulse sign-in identity after " +
                                    "fresh Google verification. Cloud sync is not enabled in this " +
                                    "release, so no vehicle data was uploaded; any future cloud data " +
                                    "belonging to this account would be cleared before deletion. " +
                                    "Local data on this device is not deleted, and your Google " +
                                    "Account is not affected.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = { confirmDelete = true },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = FleetRed),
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
                        "Local data remains the source of truth in this release. Personal cloud " +
                            "synchronization is planned for a later release and has not been enabled.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
