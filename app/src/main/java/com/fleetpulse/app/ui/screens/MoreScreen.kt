package com.fleetpulse.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fleetpulse.app.auth.AuthSessionState
import com.fleetpulse.app.auth.accountSummary
import com.fleetpulse.app.data.prefs.AppPreferencesState
import com.fleetpulse.app.ui.components.ScreenHeader
import com.fleetpulse.app.ui.components.SectionCard
import com.fleetpulse.app.ui.theme.FleetTheme

@Composable
fun MoreScreen(
    prefs: AppPreferencesState,
    sampleTotal: Int,
    referenceDatabaseVersion: String?,
    authSession: AuthSessionState = AuthSessionState.NotConfigured,
    onRefreshReferenceData: () -> Unit,
    onAccount: () -> Unit = {},
    onCalibration: () -> Unit,
    onBatteryReplacements: () -> Unit = {},
    onSettings: () -> Unit,
    onData: () -> Unit,
    onGuide: () -> Unit,
    onGettingStarted: () -> Unit = {},
    onVerification: () -> Unit,
    onFeedback: () -> Unit,
    onAbout: () -> Unit,
    onAnalysis: () -> Unit,
    onAnalyticsHistory: () -> Unit = {},
    onTripPlan: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(
                title = "More",
                subtitle = "Everything else, grouped by purpose",
            )
        }

        if (sampleTotal > 0) {
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(FleetTheme.statusColors.warning.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Science, null, tint = FleetTheme.statusColors.warning)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Sample Mode is active", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "$sampleTotal reference records are loaded. They are marked [SAMPLE] and can be removed " +
                                "from Data Management without touching your own records.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            SectionCard(title = "Account (optional)", subtitle = "Guest mode stays the default") {
                MenuRow(
                    icon = Icons.Default.AccountCircle,
                    title = "Account",
                    subtitle = accountSummary(authSession),
                    tint = FleetTheme.statusColors.info,
                    onClick = onAccount,
                )
            }
        }

        item {
            SectionCard(title = "Your data") {
                MenuRow(
                    icon = Icons.Default.CloudSync,
                    title = "Refresh reference data",
                    subtitle = "Vehicle database " + (referenceDatabaseVersion ?: "bundled") +
                        " · check GitHub for a newer batch",
                    tint = FleetTheme.statusColors.accent,
                    onClick = onRefreshReferenceData,
                )
                MenuRow(
                    icon = Icons.Default.Insights,
                    title = "Analysis",
                    subtitle = "Mileage, efficiency and cost breakdowns",
                    tint = FleetTheme.statusColors.info,
                    onClick = onAnalysis,
                )
                MenuRow(
                    icon = Icons.Default.History,
                    title = "History analytics",
                    subtitle = "Charging, refuelling and usage sessions with daily charts",
                    tint = FleetTheme.statusColors.accent,
                    onClick = onAnalyticsHistory,
                )
                MenuRow(
                    icon = Icons.Default.Route,
                    title = "Trip estimate",
                    subtitle = "Energy and cost for a planned distance",
                    tint = FleetTheme.statusColors.accent,
                    onClick = onTripPlan,
                )
                MenuRow(
                    icon = Icons.Default.Folder,
                    title = "Data Management",
                    subtitle = "Backups, CSV exports, sample data",
                    tint = FleetTheme.statusColors.success,
                    onClick = onData,
                )
                MenuRow(
                    icon = Icons.Default.Settings,
                    title = "Settings",
                    subtitle = "Tariffs, charger efficiency, alerts and appearance",
                    tint = FleetTheme.statusColors.info,
                    onClick = onSettings,
                )
                MenuRow(
                    icon = Icons.Default.Tune,
                    title = "Calibration",
                    subtitle = "Voltage → battery % curve per EV",
                    tint = FleetTheme.statusColors.accent,
                    onClick = onCalibration,
                )
                MenuRow(
                    icon = Icons.Default.BatteryChargingFull,
                    title = "Battery replacements",
                    subtitle = "Replacement records, battery generations and baselines",
                    tint = FleetTheme.statusColors.accent,
                    onClick = onBatteryReplacements,
                )
            }
        }

        item {
            SectionCard(title = "Help & learning") {
                MenuRow(
                    icon = Icons.Default.Info,
                    title = "Getting Started",
                    subtitle = "Replay the first-time tutorial",
                    tint = FleetTheme.statusColors.info,
                    onClick = onGettingStarted,
                )
                MenuRow(
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    title = "User Guide",
                    subtitle = "How every number is calculated",
                    tint = FleetTheme.statusColors.warning,
                    onClick = onGuide,
                )
                MenuRow(
                    icon = Icons.Default.SupportAgent,
                    title = "Feedback & Support",
                    subtitle = "Report a bug, suggest an improvement, or support the project",
                    tint = FleetTheme.statusColors.info,
                    onClick = onFeedback,
                )
            }
        }

        item {
            SectionCard(title = "Verify & about") {
                MenuRow(
                    icon = Icons.Default.Verified,
                    title = "Calculation Verification",
                    subtitle = "Run the built-in suite against reference values",
                    tint = FleetTheme.statusColors.success,
                    onClick = onVerification,
                )
                MenuRow(
                    icon = Icons.Default.Info,
                    title = "About FleetPulse",
                    subtitle = "Version, project links, changelog and licence",
                    tint = FleetTheme.statusColors.info,
                    onClick = onAbout,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.Bolt, null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("FleetPulse", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Native Android edition · offline by design",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CloudOff, null, tint = FleetTheme.statusColors.success, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "No account required, no analytics. Your data stays in the local Room database " +
                            "and in the backups you choose to export. Optional Google sign-in (when " +
                            "configured) links an account without uploading vehicle data in this release. " +
                            "Network access also covers optional vehicle-reference and app-release checks; " +
                            "everything keeps working offline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "Theme: ${prefs.themeMode} · Notifications: ${if (prefs.notificationsEnabled) "on" else "off"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .background(tint.copy(alpha = 0.13f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            Icons.Default.ChevronRight,
            null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}
