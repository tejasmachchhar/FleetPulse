package com.fleetpulse.app.ui.screens

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.fleetpulse.app.R
import com.fleetpulse.app.ui.theme.FleetRadius
import com.fleetpulse.app.ui.theme.FleetTheme

/**
 * Single-tap quick-entry speed dial. One tap on the FAB opens the compact
 * four-action menu anchored above it; tapping an action, tapping outside,
 * tapping the FAB again, or pressing Back closes it. The primary action is the
 * bottom row, nearest the thumb. A focusable Popup makes the expanded menu
 * modal for touch and TalkBack, so the screen behind cannot be activated by
 * accident.
 */
@Composable
fun QuickEntrySpeedDial(
    lastEntryMode: String,
    hasActiveVehicle: Boolean,
    hasElectricVehicle: Boolean,
    hasFuelVehicle: Boolean,
    onEntry: (String) -> Unit,
    onMaintenance: () -> Unit,
    onAddVehicle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val items = remember(lastEntryMode, hasActiveVehicle, hasElectricVehicle, hasFuelVehicle) {
        quickEntryDialItems(
            lastEntryMode = lastEntryMode,
            hasActiveVehicle = hasActiveVehicle,
            hasElectricVehicle = hasElectricVehicle,
            hasFuelVehicle = hasFuelVehicle,
        )
    }
    val fabDescription = stringResource(
        if (expanded) R.string.quick_entry_action_close else R.string.quick_entry_action_description,
    )

    Box(modifier) {
        FloatingActionButton(
            onClick = { expanded = !expanded },
            modifier = Modifier.semantics { contentDescription = fabDescription },
            shape = RoundedCornerShape(FleetRadius.action),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (expanded) Icons.Default.Close else Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
                if (!expanded) {
                    Icon(
                        Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        if (expanded) {
            Popup(
                popupPositionProvider = AboveAnchorEndPositionProvider(gapPx = 12),
                onDismissRequest = { expanded = false },
                properties = PopupProperties(
                    focusable = true,
                    dismissOnBackPress = true,
                    dismissOnClickOutside = true,
                ),
            ) {
                QuickEntryDialMenu(
                    items = items,
                    onSelect = { kind ->
                        expanded = false
                        when (kind) {
                            QuickEntryKind.EV_CHARGE,
                            QuickEntryKind.PETROL_FILL,
                            QuickEntryKind.RIDE_ONLY,
                            -> onEntry(kind.mode)
                            QuickEntryKind.MAINTENANCE -> onMaintenance()
                            QuickEntryKind.ADD_VEHICLE -> onAddVehicle()
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun QuickEntryDialMenu(
    items: List<QuickEntryDialItem>,
    onSelect: (QuickEntryKind) -> Unit,
) {
    val configuration = LocalConfiguration.current
    BoxWithConstraints {
        val horizontalMargin = 12.dp
        val windowWidth = minOf(maxWidth, configuration.screenWidthDp.dp)
        val availableWidth = (windowWidth - horizontalMargin * 2).coerceAtLeast(120.dp)
        val menuWidth = availableWidth.coerceAtMost(320.dp)
        // Some Popup parents pass unbounded constraints; cap by the visible
        // window so the menu stays scrollable instead of running off-screen.
        val boundedHeight = if (maxHeight.value.isFinite() && maxHeight.value < 10_000f) {
            maxHeight
        } else {
            configuration.screenHeightDp.dp
        }
        val menuMaxHeight = minOf(boundedHeight, configuration.screenHeightDp.dp, 480.dp)
            .minus(24.dp)
            .coerceAtLeast(120.dp)
        Surface(
            modifier = Modifier
                .width(menuWidth)
                .heightIn(max = menuMaxHeight),
            shape = RoundedCornerShape(FleetRadius.card),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items.forEach { item ->
                    QuickEntryDialRow(item = item, onSelect = onSelect)
                }
            }
        }
    }
}

@Composable
private fun QuickEntryDialRow(
    item: QuickEntryDialItem,
    onSelect: (QuickEntryKind) -> Unit,
) {
    val icon: ImageVector
    val tint: Color
    val title: String
    val subtitle: String
    val disabledReason: String?
    when (item.kind) {
        QuickEntryKind.EV_CHARGE -> {
            icon = Icons.Default.Bolt
            tint = FleetTheme.statusColors.info
            title = "EV charge"
            subtitle = stringResource(R.string.quick_entry_ev_subtitle)
            disabledReason = stringResource(R.string.quick_entry_no_ev)
        }
        QuickEntryKind.PETROL_FILL -> {
            icon = Icons.Default.LocalGasStation
            tint = FleetTheme.statusColors.orange
            title = "Fuel refill"
            subtitle = stringResource(R.string.quick_entry_fuel_subtitle)
            disabledReason = stringResource(R.string.quick_entry_no_fuel)
        }
        QuickEntryKind.RIDE_ONLY -> {
            icon = Icons.Default.Speed
            tint = FleetTheme.statusColors.success
            title = "Odometer / ride only"
            subtitle = stringResource(R.string.quick_entry_ride_subtitle)
            disabledReason = null
        }
        QuickEntryKind.MAINTENANCE -> {
            icon = Icons.Default.Build
            tint = FleetTheme.statusColors.accent
            title = "Maintenance record"
            subtitle = stringResource(R.string.quick_entry_maintenance_subtitle)
            disabledReason = null
        }
        QuickEntryKind.ADD_VEHICLE -> {
            icon = Icons.AutoMirrored.Filled.DirectionsBike
            tint = FleetTheme.statusColors.info
            title = stringResource(R.string.quick_entry_add_vehicle)
            subtitle = stringResource(R.string.quick_entry_add_vehicle_subtitle)
            disabledReason = null
        }
    }

    val detail = if (item.enabled) subtitle else disabledReason.orEmpty()
    val lastUsed = stringResource(R.string.quick_entry_last_used)
    val accessibleLabel = buildString {
        append(title)
        if (detail.isNotBlank()) {
            append(". ")
            append(detail)
        }
        if (item.isLastUsed) {
            append(", ")
            append(lastUsed)
        }
    }
    val container = if (item.isPrimary) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        Color.Transparent
    }
    val onContainer = if (item.enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = { onSelect(item.kind) },
        enabled = item.enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .semantics { contentDescription = accessibleLabel },
        shape = RoundedCornerShape(12.dp),
        color = container,
        contentColor = onContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .padding(0.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = CircleShape,
                    color = tint.copy(alpha = if (item.enabled) 0.14f else 0.07f),
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = tint.copy(alpha = if (item.enabled) 1f else 0.4f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (item.enabled) onContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                        alpha = if (item.enabled) 1f else 0.72f,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item.isLastUsed) {
                Spacer(Modifier.width(6.dp))
                Text(
                    lastUsed,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Places the compact menu above the FAB and aligned to its trailing edge.
 * Clamped to the window so it remains reachable on small screens and large
 * font scales.
 */
private class AboveAnchorEndPositionProvider(private val gapPx: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val margin = gapPx
        val maxX = (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin)
        val x = (anchorBounds.right - popupContentSize.width).coerceIn(margin, maxX)
        val maxY = (windowSize.height - popupContentSize.height - margin).coerceAtLeast(margin)
        val preferredY = anchorBounds.top - popupContentSize.height - gapPx
        val y = preferredY.coerceIn(margin, maxY)
        return IntOffset(x, y)
    }
}
