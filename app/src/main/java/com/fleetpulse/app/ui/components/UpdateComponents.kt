package com.fleetpulse.app.ui.components

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fleetpulse.app.data.update.AppUpdateUiState
import com.fleetpulse.app.data.update.ReleaseInfo
import com.fleetpulse.app.data.update.UpdateDownloadState
import com.fleetpulse.app.data.update.summarizeUpdateNotes
import com.fleetpulse.app.support.SupportActions
import java.util.Locale

/**
 * Home-screen update availability chip. Rendered only for a newer release;
 * non-mandatory updates can be dismissed for that specific release key.
 */
@Composable
fun UpdateAvailabilityChip(
    updateState: AppUpdateUiState,
    downloadState: UpdateDownloadState,
    dismissedKey: String,
    onDownloadUpdate: () -> Unit,
    onDismissUpdate: (ReleaseInfo) -> Unit,
    onOpenInstallerSettings: () -> Unit,
    onOpenInstaller: () -> Unit,
) {
    val available = updateState as? AppUpdateUiState.UpdateAvailable ?: return
    val release = available.release
    if (!release.mandatory && dismissedKey == release.dismissKey()) return

    val context = LocalContext.current
    val summary = summarizeUpdateNotes(release.notes)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    Icons.Default.NewReleases,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (release.mandatory) {
                            "Required update · ${release.tagName}"
                        } else {
                            "Update available · ${release.tagName}"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "Installed ${available.currentVersion}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!release.mandatory) {
                    IconButton(
                        onClick = { onDismissUpdate(release) },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Dismiss update",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            Text(
                summary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (release.apk != null) {
                UpdateDownloadControls(
                    release = release,
                    downloadState = downloadState,
                    onDownloadUpdate = onDownloadUpdate,
                    onOpenInstallerSettings = onOpenInstallerSettings,
                    onOpenInstaller = onOpenInstaller,
                )
            } else {
                Button(onClick = { openUpdateUrl(context, release.htmlUrl) }) {
                    Text("View release page")
                }
            }
            Row(horizontalArrangement = Arrangement.Start) {
                TextButton(onClick = { openUpdateUrl(context, release.htmlUrl) }) {
                    Text("Release notes & details")
                }
            }
        }
    }
}

/**
 * Shared download/verify/install status row used by the Home chip and About.
 */
@Composable
fun UpdateDownloadControls(
    release: ReleaseInfo,
    downloadState: UpdateDownloadState,
    onDownloadUpdate: () -> Unit,
    onOpenInstallerSettings: () -> Unit,
    onOpenInstaller: () -> Unit,
) {
    val apk = release.apk ?: return
    val state = when (val current = downloadState) {
        UpdateDownloadState.Idle -> UpdateDownloadState.Idle
        is UpdateDownloadState.Downloading ->
            current.takeIf { it.versionCode == release.versionCode } ?: UpdateDownloadState.Idle
        is UpdateDownloadState.Verifying ->
            current.takeIf { it.versionCode == release.versionCode } ?: UpdateDownloadState.Idle
        is UpdateDownloadState.InstallerOpened ->
            current.takeIf { it.versionCode == release.versionCode } ?: UpdateDownloadState.Idle
        is UpdateDownloadState.PermissionRequired ->
            current.takeIf { it.versionCode == release.versionCode } ?: UpdateDownloadState.Idle
        is UpdateDownloadState.ReadyToInstall ->
            current.takeIf { it.versionCode == release.versionCode } ?: UpdateDownloadState.Idle
        is UpdateDownloadState.Failed ->
            current.takeIf { it.versionCode == release.versionCode } ?: UpdateDownloadState.Idle
    }

    when (state) {
        UpdateDownloadState.Idle -> Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Button(onClick = onDownloadUpdate) {
                Text("Download & install")
            }
            Text(
                "${formatUpdateBytes(apk.sizeBytes)} · verified SHA-256, package and signing certificate",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        is UpdateDownloadState.Downloading -> Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Downloading ${state.versionName}…",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )
                Text(
                    "${state.percent}%",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
            LinearProgressIndicator(
                progress = { state.percent / 100f },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "${formatUpdateBytes(state.bytesDownloaded)} of ${formatUpdateBytes(state.totalBytes)} · " +
                    "interrupted downloads resume from the saved part",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        is UpdateDownloadState.Verifying -> Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                "Verifying size, SHA-256, package identity and signing certificate…",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        is UpdateDownloadState.InstallerOpened -> Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                "Android installer opened for ${state.versionName}. Confirm installation in the " +
                    "system screen; FleetPulse never installs silently.",
                style = MaterialTheme.typography.bodySmall,
            )
            TextButton(onClick = onOpenInstaller) { Text("Open installer again") }
        }
        is UpdateDownloadState.PermissionRequired -> Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                "Allow FleetPulse to install unknown apps in Android settings. The system " +
                    "installer will open automatically when you return to FleetPulse.",
                style = MaterialTheme.typography.bodySmall,
            )
            Button(onClick = onOpenInstallerSettings) { Text("Open install settings") }
        }
        is UpdateDownloadState.ReadyToInstall -> Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(state.message, style = MaterialTheme.typography.bodySmall)
            Button(onClick = onOpenInstaller) { Text("Open Android installer") }
        }
        is UpdateDownloadState.Failed -> Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                state.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            if (state.canRetry) {
                Button(onClick = onDownloadUpdate) { Text("Retry download") }
            }
        }
    }
}

private fun openUpdateUrl(context: Context, url: String) {
    if (!SupportActions.openUrl(context, url)) {
        Toast.makeText(
            context,
            "No app is available to open this link.",
            Toast.LENGTH_SHORT,
        ).show()
    }
}

private fun formatUpdateBytes(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return if (safe >= 1_048_576L) {
        String.format(Locale.US, "%.1f MB", safe / 1_048_576.0)
    } else {
        String.format(Locale.US, "%.0f KB", safe / 1024.0)
    }
}
