package com.fleetpulse.app.ui.screens

import com.fleetpulse.app.ui.components.AdaptiveTwoColumn
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fleetpulse.app.data.update.AppUpdateUiState
import com.fleetpulse.app.data.update.UpdateDownloadState
import com.fleetpulse.app.support.BuildInfo
import com.fleetpulse.app.support.SupportActions
import com.fleetpulse.app.support.SupportConfig
import com.fleetpulse.app.ui.components.ProjectLinkRow
import com.fleetpulse.app.ui.components.SubpageScaffold
import com.fleetpulse.app.ui.components.SectionCard
import com.fleetpulse.app.ui.components.UpdateDownloadControls
import com.fleetpulse.app.ui.theme.FleetTheme

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    updateState: AppUpdateUiState = AppUpdateUiState.Idle,
    onCheckUpdate: () -> Unit = {},
    downloadState: UpdateDownloadState = UpdateDownloadState.Idle,
    onDownloadUpdate: () -> Unit = {},
    onOpenInstallerSettings: () -> Unit = {},
    onOpenInstaller: () -> Unit = {},
) {
    val context = LocalContext.current

    fun open(url: String) {
        if (!SupportActions.openUrl(context, url)) {
            Toast.makeText(context, "No app is available to open this link.", Toast.LENGTH_SHORT).show()
        }
    }

    SubpageScaffold(
        title = "About FleetPulse",
        subtitle = "Project links, release information and build details",
        onBack = onBack,
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionCard(title = "FleetPulse") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(15.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.Bolt,
                            null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(27.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            "FleetPulse - Smart Vehicle Management",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "Native Android edition · offline by design",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    "Offline-first tracking for electric and petrol two-wheelers: mileage, energy and fuel use, " +
                        "maintenance, running costs, and local backups.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CloudOff, null, tint = FleetTheme.statusColors.success, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "No analytics, no ads, and no account required. Optional Google sign-in is " +
                            "available in builds with Firebase configuration; network access also covers " +
                            "optional checks for vehicle-reference data and new app releases; your records " +
                            "stay in the local Room database and in the backups you choose to export.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            SectionCard(
                title = "Project links",
                subtitle = "Opened in your browser or the matching app",
            ) {
                ProjectLinkRow(
                    icon = Icons.Default.Code,
                    title = "GitHub Repository",
                    subtitle = "Source code, issues and releases",
                    tint = FleetTheme.statusColors.info,
                    onClick = { open(SupportConfig.REPOSITORY_URL) },
                )
                ProjectLinkRow(
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    title = "Documentation / User Guide",
                    subtitle = "Install, entries, backups and calculations",
                    tint = FleetTheme.statusColors.warning,
                    onClick = { open(SupportConfig.DOCUMENTATION_URL) },
                )
                ProjectLinkRow(
                    icon = Icons.Default.Description,
                    title = "Changelog / Release Notes",
                    subtitle = "What changed in each published version",
                    tint = FleetTheme.statusColors.accent,
                    onClick = { open(SupportConfig.CHANGELOG_URL) },
                )
                ProjectLinkRow(
                    icon = Icons.Default.NewReleases,
                    title = "Latest Release",
                    subtitle = "Download the latest APK and checksums",
                    tint = FleetTheme.statusColors.info,
                    onClick = { open(SupportConfig.RELEASES_URL) },
                )
                ProjectLinkRow(
                    icon = Icons.Default.PrivacyTip,
                    title = "Privacy Information",
                    subtitle = "What stays local and what a report contains",
                    tint = FleetTheme.statusColors.success,
                    onClick = { open(SupportConfig.PRIVACY_URL) },
                )
                ProjectLinkRow(
                    icon = Icons.Default.SupportAgent,
                    title = "Support & Reporting",
                    subtitle = "How to report a problem without sharing private data",
                    tint = FleetTheme.statusColors.warning,
                    onClick = { open(SupportConfig.SUPPORT_URL) },
                )
            }
        }

        item {
            SectionCard(
                title = "App updates",
                subtitle = "Latest stable release on GitHub",
            ) {
                when (val state = updateState) {
                    AppUpdateUiState.Idle -> Text(
                        "No check has run yet in this session.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    AppUpdateUiState.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Checking for updates…", style = MaterialTheme.typography.bodyMedium)
                    }
                    is AppUpdateUiState.UpToDate -> {
                        Text(
                            "You're up to date (${state.currentVersion}).",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "The latest stable release is ${state.latestVersion}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    is AppUpdateUiState.UpdateAvailable -> {
                        Text(
                            "FleetPulse ${state.release.tagName} is available.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "Installed ${state.currentVersion}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (state.release.mandatory) {
                            Text(
                                "This release is marked as a required update by the release policy. " +
                                    "Android still asks for your confirmation and FleetPulse keeps working offline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        if (state.release.title != "FleetPulse ${state.release.tagName}") {
                            Text(state.release.title, style = MaterialTheme.typography.bodySmall)
                        }
                        state.release.publishedAt?.take(10)?.let { date ->
                            Text(
                                "Published $date",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        state.release.notes?.let { notes ->
                            Text(
                                notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 8,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        UpdateDownloadControls(
                            release = state.release,
                            downloadState = downloadState,
                            onDownloadUpdate = onDownloadUpdate,
                            onOpenInstallerSettings = onOpenInstallerSettings,
                            onOpenInstaller = onOpenInstaller,
                        )
                        OutlinedButton(onClick = { open(state.release.htmlUrl) }) {
                            Text("View release page")
                        }
                    }
                    AppUpdateUiState.Offline -> Text(
                        "You're offline. The update check needs a connection; every other feature keeps " +
                            "working from your local data.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    is AppUpdateUiState.Unavailable -> Text(
                        "Update check unavailable: ${state.reason}.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    is AppUpdateUiState.Invalid -> Text(
                        "Update information could not be verified (${state.reason}). No link is shown.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                OutlinedButton(
                    onClick = onCheckUpdate,
                    enabled = updateState != AppUpdateUiState.Checking,
                ) {
                    Text(
                        if (updateState is AppUpdateUiState.UpdateAvailable) {
                            "Check again"
                        } else {
                            "Check for updates"
                        },
                    )
                }
                Text(
                    "Updates are downloaded only when you tap Download & install. The APK is " +
                        "verified against its release SHA-256, package identity, version code and " +
                        "the installed app's signing certificate before Android's own installer " +
                        "prompts for confirmation. FleetPulse never installs silently.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SectionCard(
                title = "Enjoying FleetPulse?",
                subtitle = "Two quick ways to help the project",
            ) {
                Text(
                    "FleetPulse is free, open source and has no ads. Optional Google sign-in never " +
                        "replaces local guest use. A star helps other " +
                        "riders find it, and sharing is the fastest way to support development.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AdaptiveTwoColumn(
                    first = {
                        OutlinedButton(
                            onClick = { open(SupportConfig.REPOSITORY_URL) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Star on GitHub") }
                    },
                    second = {
                        Button(
                            onClick = {
                                SupportActions.shareText(
                                    context,
                                    "FleetPulse — offline-first mileage, energy and running-cost tracking " +
                                        "for electric and petrol two-wheelers.\n${SupportConfig.REPOSITORY_URL}",
                                    "Share FleetPulse",
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Share app") }
                    },
                )
            }
        }

        item {
            SectionCard(title = "This build") {
                Text(
                    "FleetPulse ${BuildInfo.VERSION_NAME} (versionCode ${BuildInfo.VERSION_CODE}) · " +
                        "${BuildInfo.BUILD_TYPE} build",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "Package: ${BuildInfo.PACKAGE_NAME} · Android 8.0+",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "FleetPulse is open source under the MIT License. Project links above are the verified public " +
                        "destinations for this build.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    }
}
