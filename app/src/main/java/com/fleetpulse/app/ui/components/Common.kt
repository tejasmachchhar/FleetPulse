package com.fleetpulse.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fleetpulse.app.ui.theme.FleetTheme
import kotlinx.coroutines.launch
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme.shapes
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------------------------------------------------------------------------
// Formatting helpers (India-focused: ₹, km, kWh, L, en-IN digit grouping)
// ---------------------------------------------------------------------------

private val inLocale = Locale("en", "IN")

fun formatNum(value: Double?, decimals: Int = 1): String {
    if (value == null || value.isNaN() || value.isInfinite()) return "—"
    val nf = NumberFormat.getNumberInstance(inLocale).apply {
        minimumFractionDigits = decimals
        maximumFractionDigits = decimals
    }
    return nf.format(value)
}

fun formatINR(value: Double?, decimals: Int = 0): String {
    if (value == null || value.isNaN() || value.isInfinite()) return "—"
    return "₹" + formatNum(value, decimals)
}

fun formatOdometer(value: Double?): String = formatNum(value, 0) + " km"

fun todayIso(): String = LocalDate.now().toString()

private val displayDate = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US)

fun formatDate(iso: String?): String {
    if (iso.isNullOrBlank() || iso.length < 10) return iso ?: "—"
    return runCatching { LocalDate.parse(iso).format(displayDate) }.getOrDefault(iso)
}

fun isoFromMillisUtc(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate().toString()

fun millisUtcFromIso(iso: String): Long? =
    runCatching { LocalDate.parse(iso).atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli() }.getOrNull()

fun parseColor(hex: String): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(Color(0xFF2563EB))

// ---------------------------------------------------------------------------
// Building blocks
// ---------------------------------------------------------------------------

@Composable
fun SectionCard(
    title: String? = null,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (title != null) {
                AdaptiveHeaderRow(
                    primary = {
                        Column {
                            Text(title, style = MaterialTheme.typography.titleMedium)
                            if (subtitle != null) {
                                Text(
                                    subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    trailing = trailing,
                )
            }
            content()
        }
    }
}

@Composable
fun KpiCard(
    label: String,
    value: String,
    caption: String? = null,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    badge: String? = null,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                label.uppercase(Locale.US),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                value,
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (badge != null) {
                Text(
                    badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    modifier = Modifier
                        .background(
                            MaterialTheme.colorScheme.primaryContainer,
                            RoundedCornerShape(6.dp),
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            if (caption != null) {
                Text(
                    caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Lays out a pair of KPI cards side by side when the available width and
 * font scale leave enough room for their numeric values; otherwise stacks
 * them at full width so values and captions are never squeezed.
 */
@Composable
fun AdaptiveKpiRow(
    modifier: Modifier = Modifier,
    first: @Composable () -> Unit,
    second: @Composable () -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Compare the width left after text scaling: a phone card keeps its
        // two KPI cards side by side at normal font scale, while larger fonts
        // or split-screen fold them into a readable single column.
        val effectiveWidth = maxWidth / fontScale.coerceAtLeast(1f)
        val stacked = maxWidth < 260.dp || effectiveWidth < 250.dp
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                first()
                second()
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) { first() }
                Box(Modifier.weight(1f)) { second() }
            }
        }
    }
}

/**
 * Places two fields side by side when the container is wide enough and the
 * font scale is normal; otherwise stacks them so labels, values and inline
 * suffixes keep their full width.
 */
@Composable
fun AdaptiveTwoColumn(
    modifier: Modifier = Modifier,
    minInlineWidth: Dp = 250.dp,
    spacing: Dp = 10.dp,
    first: @Composable () -> Unit,
    second: @Composable () -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (maxWidth < minInlineWidth || fontScale > 1.25f) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
                first()
                second()
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                Box(Modifier.weight(1f)) { first() }
                Box(Modifier.weight(1f)) { second() }
            }
        }
    }
}

/**
 * Lays out a set of metric columns into as many columns as fit at the current
 * width and font scale. Compact phones and large font scales fold a 3- or
 * 4-column strip into 2 columns (or 1) so numerical values never break mid-
 * number.
 */
internal fun adaptiveMetricColumns(
    availableWidthPx: Int,
    minItemWidthPx: Int,
    spacingPx: Int,
    preferredColumns: Int,
): Int {
    if (availableWidthPx <= 0 || minItemWidthPx <= 0) return 1
    return ((availableWidthPx + spacingPx) / (minItemWidthPx + spacingPx))
        .coerceIn(1, preferredColumns.coerceAtLeast(1))
}

@Composable
fun AdaptiveMetricGrid(
    modifier: Modifier = Modifier,
    preferredColumns: Int = 3,
    minItemWidth: Dp = 120.dp,
    spacing: Dp = 10.dp,
    content: @Composable () -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = content,
    ) { measurables, constraints ->
        val width = constraints.maxWidth.coerceAtLeast(0)
        val spacingPx = spacing.roundToPx()
        val minWidthPx = (minItemWidth.value * density * fontScale).toInt()
            .coerceAtLeast(minItemWidth.roundToPx())
            .coerceAtLeast(1)
        val columns = adaptiveMetricColumns(
            availableWidthPx = width,
            minItemWidthPx = minWidthPx,
            spacingPx = spacingPx,
            preferredColumns = preferredColumns,
        )
        val itemWidth = if (measurables.isEmpty()) 0 else
            ((width - spacingPx * (columns - 1)) / columns).coerceAtLeast(0)
        val placeables = measurables.map {
            it.measure(
                Constraints(
                    minWidth = itemWidth,
                    maxWidth = itemWidth,
                    minHeight = 0,
                    maxHeight = constraints.maxHeight,
                ),
            )
        }
        val rows = placeables.chunked(columns)
        val rowHeights = rows.map { row -> row.maxOfOrNull { it.height } ?: 0 }
        val totalHeight = rowHeights.sum() + spacingPx * (rows.size - 1).coerceAtLeast(0)
        layout(width, constraints.constrainHeight(totalHeight)) {
            var y = 0
            rows.forEachIndexed { rowIndex, row ->
                var x = 0
                val rowHeight = rowHeights[rowIndex]
                row.forEach { placeable ->
                    placeable.place(x, y + (rowHeight - placeable.height) / 2)
                    x += itemWidth + spacingPx
                }
                y += rowHeight + spacingPx
            }
        }
    }
}

/**
 * Long ID/email value with a Copy action. On narrow screens or large font
 * scales the copy button moves below the value so the address stays readable
 * instead of being squeezed into a one-character column.
 */
@Composable
fun AdaptiveValueCopyRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    valueStyle: TextStyle,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
    copyLabel: String = "Copy",
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val stacked = maxWidth < 280.dp || fontScale > 1.25f
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(label, style = MaterialTheme.typography.labelSmall)
                        Text(value, style = valueStyle)
                    }
                }
                OutlinedButton(
                    onClick = onCopy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(copyLabel)
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelSmall)
                    Text(value, style = valueStyle)
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onCopy,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(copyLabel)
                }
            }
        }
    }
}

@Composable
fun StatusBadge(status: String) {
    val statusColors = FleetTheme.statusColors
    val (bg, fg) = when (status) {
        "ERROR", "Overdue" -> statusColors.dangerContainer to statusColors.onDangerContainer
        "CHECK", "Due Soon" -> statusColors.warningContainer to statusColors.onWarningContainer
        "Completed", "Logged" -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        else -> statusColors.successContainer to statusColors.onSuccessContainer
    }
    Text(
        status,
        style = MaterialTheme.typography.labelSmall,
        color = fg,
        modifier = Modifier
            .background(bg, RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
fun VehicleDot(colorHex: String, size: Dp = 10.dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(parseColor(colorHex)),
    )
}

@Composable
fun LabelValueRow(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .padding(top = 2.dp),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(2.2f),
        )
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(64.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
        }
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 420.dp),
        )
        Text(
            message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 420.dp),
        )
        if (actionLabel != null && onAction != null) {
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(actionLabel)
            }
        }
    }
}

/**
 * Wrap a group of action buttons onto as many lines as needed instead of
 * squeezing the trailing button into a clipped column when width is tight
 * (compact phones, split-screen or increased font/display scaling).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdaptiveActionRow(
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(8.dp),
    content: @Composable () -> Unit,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = horizontalArrangement,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content()
    }
}

/** Standard end-aligned, wrapping dialog footer actions. */
@Composable
fun DialogActionRow(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    AdaptiveActionRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
    ) {
        content()
    }
}

internal fun trailingLeavesPrimaryRoom(
    availableWidth: Int,
    trailingWidths: List<Int>,
    spacing: Int,
    minPrimaryFraction: Float = 0.42f,
): Boolean {
    if (trailingWidths.isEmpty()) return true
    if (availableWidth <= 0) return false
    val trailingWidth = trailingWidths.sum() + spacing * (trailingWidths.size - 1)
    val remaining = availableWidth - trailingWidth - spacing
    if (remaining <= 0) return false
    return remaining >= (availableWidth * minPrimaryFraction).toInt()
}

/**
 * Header row with a title/subtitle block and optional trailing action(s).
 * Keeps actions beside the title while the heading still gets a comfortable
 * share of the row; otherwise moves the actions beneath the title at full
 * width so the heading never collapses into a narrow vertical column.
 */
@Composable
fun AdaptiveHeaderRow(
    primary: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    if (trailing == null) {
        Box(modifier.fillMaxWidth()) { primary() }
        return
    }
    val fontScale = LocalDensity.current.fontScale
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            primary()
            trailing()
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val spacing = 8.dp.roundToPx()
        val verticalSpacing = 8.dp.roundToPx()
        val childConstraints = Constraints(
            minWidth = 0,
            minHeight = 0,
            maxWidth = width,
            maxHeight = constraints.maxHeight,
        )
        val trailingPlaceables = measurables.drop(1).map { it.measure(childConstraints) }
        val trailingWidths = trailingPlaceables.map { it.width }
        val trailingWidth = trailingWidths.sum() +
            spacing * (trailingWidths.size - 1).coerceAtLeast(0)
        val minPrimaryFraction = (0.42f * fontScale.coerceAtLeast(1f)).coerceIn(0.42f, 0.7f)
        val inline = trailingLeavesPrimaryRoom(
            availableWidth = width,
            trailingWidths = trailingWidths,
            spacing = spacing,
            minPrimaryFraction = minPrimaryFraction,
        )
        val primaryMaxWidth = if (inline) {
            (width - trailingWidth - if (trailingPlaceables.isEmpty()) 0 else spacing)
                .coerceAtLeast(0)
        } else {
            width
        }
        val primaryPlaceable = measurables[0].measure(
            childConstraints.copy(maxWidth = primaryMaxWidth),
        )
        val rtl = layoutDirection == LayoutDirection.Rtl
        fun lineWidth(indices: List<Int>): Int =
            indices.sumOf { trailingPlaceables[it].width } +
                spacing * (indices.size - 1).coerceAtLeast(0)
        fun lineHeight(indices: List<Int>): Int =
            indices.maxOfOrNull { trailingPlaceables[it].height } ?: 0
        fun Placeable.PlacementScope.placeEndLine(indices: List<Int>, top: Int, height: Int) {
            if (indices.isEmpty()) return
            if (rtl) {
                var cursor = lineWidth(indices)
                indices.forEach { index ->
                    val placeable = trailingPlaceables[index]
                    cursor -= placeable.width
                    placeable.place(cursor, top + (height - placeable.height) / 2)
                    cursor -= spacing
                }
            } else {
                var cursor = width - lineWidth(indices)
                indices.forEach { index ->
                    val placeable = trailingPlaceables[index]
                    placeable.place(cursor, top + (height - placeable.height) / 2)
                    cursor += placeable.width + spacing
                }
            }
        }
        if (inline) {
            val rowHeight = maxOf(
                primaryPlaceable.height,
                trailingPlaceables.maxOfOrNull { it.height } ?: 0,
            )
            val primaryX = if (rtl) width - primaryPlaceable.width else 0
            layout(width, constraints.constrainHeight(rowHeight)) {
                primaryPlaceable.place(primaryX, (rowHeight - primaryPlaceable.height) / 2)
                placeEndLine(trailingPlaceables.indices.toList(), 0, rowHeight)
            }
        } else {
            val trailingRows = packActionRows(trailingWidths, width, spacing)
            val rowsHeight = trailingRows.sumOf { lineHeight(it) } +
                verticalSpacing * (trailingRows.size - 1).coerceAtLeast(0)
            val totalHeight = primaryPlaceable.height +
                if (trailingRows.isEmpty()) 0 else verticalSpacing + rowsHeight
            val primaryX = if (rtl) width - primaryPlaceable.width else 0
            layout(width, constraints.constrainHeight(totalHeight)) {
                primaryPlaceable.place(primaryX, 0)
                var y = primaryPlaceable.height + verticalSpacing
                trailingRows.forEach { row ->
                    val height = lineHeight(row)
                    placeEndLine(row, y, height)
                    y += height + verticalSpacing
                }
            }
        }
    }
}

internal fun canPlaceHeaderActionsInline(
    availableWidth: Int,
    backWidth: Int,
    titleWidth: Int,
    actionWidths: List<Int>,
    actionSpacing: Int,
): Boolean {
    if (actionWidths.isEmpty()) return true
    val actionsWidth = actionWidths.sum() + actionSpacing * (actionWidths.size - 1)
    return backWidth + titleWidth + actionSpacing + actionsWidth <= availableWidth
}

internal fun packActionRows(
    itemWidths: List<Int>,
    maxWidth: Int,
    spacing: Int,
): List<List<Int>> {
    if (itemWidths.isEmpty()) return emptyList()
    val rows = mutableListOf<List<Int>>()
    var current = mutableListOf<Int>()
    var currentWidth = 0
    itemWidths.forEachIndexed { index, itemWidth ->
        val needed = if (current.isEmpty()) itemWidth else currentWidth + spacing + itemWidth
        if (current.isNotEmpty() && needed > maxWidth) {
            rows += current
            current = mutableListOf(index)
            currentWidth = itemWidth
        } else {
            current += index
            currentWidth = needed
        }
    }
    if (current.isNotEmpty()) rows += current
    return rows
}

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null,
    titleStyle: TextStyle? = null,
    titleFontWeight: FontWeight? = null,
) {
    val resolvedTitleStyle = titleStyle ?: MaterialTheme.typography.titleLarge
    Layout(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        content = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
            Text(
                title,
                style = resolvedTitleStyle,
                fontWeight = titleFontWeight,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            actions?.invoke()
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val hasBack = onBack != null
        var index = 0
        val backMeasurable = if (hasBack) measurables[index++] else null
        val titleMeasurable = measurables[index++]
        val subtitleMeasurable = if (subtitle != null) measurables[index++] else null
        val actionMeasurables = measurables.drop(index)

        val childConstraints = Constraints(
            minWidth = 0,
            minHeight = 0,
            maxWidth = width,
            maxHeight = constraints.maxHeight,
        )
        val backPlaceable = backMeasurable?.measure(childConstraints)
        val backWidth = backPlaceable?.width ?: 0
        val actionPlaceables = actionMeasurables.map { it.measure(childConstraints) }
        val actionSpacing = 8.dp.roundToPx()
        val verticalSpacing = 8.dp.roundToPx()
        val actionWidths = actionPlaceables.map { it.width }
        val actionsWidth = actionWidths.sum() +
            actionSpacing * (actionWidths.size - 1).coerceAtLeast(0)
        val availableForTitle = (width - backWidth - actionsWidth -
            if (actionPlaceables.isEmpty()) 0 else actionSpacing).coerceAtLeast(0)
        val fullTitleWidth = (width - backWidth).coerceAtLeast(0)
        val titlePlaceable = titleMeasurable.measure(
            childConstraints.copy(maxWidth = fullTitleWidth),
        )
        val inline = actionPlaceables.isEmpty() || titlePlaceable.width <= availableForTitle
        val subtitlePlaceable = subtitleMeasurable?.measure(
            childConstraints.copy(maxWidth = if (inline) availableForTitle else fullTitleWidth),
        )

        val rtl = layoutDirection == LayoutDirection.Rtl
        fun actionLineWidth(indices: List<Int>): Int =
            indices.sumOf { actionPlaceables[it].width } +
                actionSpacing * (indices.size - 1).coerceAtLeast(0)

        fun actionLineHeight(indices: List<Int>): Int =
            indices.maxOfOrNull { actionPlaceables[it].height } ?: 0

        fun Placeable.PlacementScope.placeActionLine(indices: List<Int>, top: Int, height: Int) {
            if (indices.isEmpty()) return
            if (rtl) {
                var cursor = actionLineWidth(indices)
                indices.forEach { actionIndex ->
                    val placeable = actionPlaceables[actionIndex]
                    cursor -= placeable.width
                    placeable.place(cursor, top + (height - placeable.height) / 2)
                    cursor -= actionSpacing
                }
            } else {
                var cursor = width - actionLineWidth(indices)
                indices.forEach { actionIndex ->
                    val placeable = actionPlaceables[actionIndex]
                    placeable.place(cursor, top + (height - placeable.height) / 2)
                    cursor += placeable.width + actionSpacing
                }
            }
        }

        val titleBlockHeight = titlePlaceable.height + (subtitlePlaceable?.height ?: 0)
        if (inline) {
            val rowHeight = maxOf(
                titleBlockHeight,
                backPlaceable?.height ?: 0,
                actionPlaceables.maxOfOrNull { it.height } ?: 0,
            )
            layout(width, constraints.constrainHeight(rowHeight)) {
                if (backPlaceable != null) {
                    val backX = if (rtl) width - backPlaceable.width else 0
                    backPlaceable.place(backX, (rowHeight - backPlaceable.height) / 2)
                }
                val blockTop = (rowHeight - titleBlockHeight) / 2
                val titleX = if (rtl) width - backWidth - titlePlaceable.width else backWidth
                titlePlaceable.place(titleX, blockTop)
                if (subtitlePlaceable != null) {
                    val subtitleX = if (rtl) width - backWidth - subtitlePlaceable.width else backWidth
                    subtitlePlaceable.place(subtitleX, blockTop + titlePlaceable.height)
                }
                placeActionLine(actionPlaceables.indices.toList(), 0, rowHeight)
            }
        } else {
            // Keep the title and subtitle at full readable width, then flow
            // the actions underneath so neither the heading nor buttons clip.
            val actionRows = packActionRows(actionWidths, width, actionSpacing)
            val firstRowHeight = maxOf(titleBlockHeight, backPlaceable?.height ?: 0)
            val rowsHeight = actionRows.sumOf { actionLineHeight(it) } +
                verticalSpacing * (actionRows.size - 1).coerceAtLeast(0)
            val totalHeight = firstRowHeight +
                if (actionRows.isEmpty()) 0 else verticalSpacing + rowsHeight
            layout(width, constraints.constrainHeight(totalHeight)) {
                if (backPlaceable != null) {
                    val backX = if (rtl) width - backPlaceable.width else 0
                    backPlaceable.place(backX, (firstRowHeight - backPlaceable.height) / 2)
                }
                val blockTop = (firstRowHeight - titleBlockHeight) / 2
                val titleX = if (rtl) width - backWidth - titlePlaceable.width else backWidth
                titlePlaceable.place(titleX, blockTop)
                if (subtitlePlaceable != null) {
                    val subtitleX = if (rtl) width - backWidth - subtitlePlaceable.width else backWidth
                    subtitlePlaceable.place(subtitleX, blockTop + titlePlaceable.height)
                }
                var y = firstRowHeight + verticalSpacing
                actionRows.forEach { row ->
                    val height = actionLineHeight(row)
                    placeActionLine(row, y, height)
                    y += height + verticalSpacing
                }
            }
        }
    }
}

/**
 * Shared frame for every More sub-page: a pinned Material 3 top app bar with
 * a visible Back action and the page title/subtitle, above a single scrolling
 * content area. The root shell already applies the safe-drawing/status-bar
 * insets, so the nested Scaffold deliberately consumes zero window insets to
 * avoid double padding. Only [content] scrolls; the app bar never leaves.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubpageScaffold(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    actions: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(Modifier.fillMaxWidth()) {
                ScreenHeader(
                    title = title,
                    subtitle = subtitle,
                    onBack = onBack,
                    actions = actions,
                    titleStyle = MaterialTheme.typography.titleMedium,
                    titleFontWeight = FontWeight.SemiBold,
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
            }
        },
    ) { innerPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VehicleFilterDropdown(
    vehicles: List<com.fleetpulse.app.data.db.Vehicle>,
    selectedId: String,
    onSelect: (String) -> Unit,
    includeAll: Boolean = true,
    modifier: Modifier = Modifier,
    label: String = "Vehicle",
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = if (selectedId == "ALL") {
        "All vehicles"
    } else {
        vehicles.firstOrNull { it.id == selectedId }?.name ?: "All vehicles"
    }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = selectedName,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (includeAll) {
                DropdownMenuItem(
                    text = { Text("All vehicles") },
                    onClick = {
                        onSelect("ALL")
                        expanded = false
                    },
                )
            }
            vehicles.forEach { v ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            VehicleDot(v.color)
                            Spacer(Modifier.width(8.dp))
                            Text(v.name + if (v.archived) " (archived)" else "")
                        }
                    },
                    onClick = {
                        onSelect(v.id)
                        expanded = false
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OptionChips(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (key, label) ->
            FilterChip(
                selected = selected == key,
                onClick = { onSelect(key) },
                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDateField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPicker by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = formatDate(value),
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        trailingIcon = {
            TextButton(onClick = { showPicker = true }) { Text("Pick") }
        },
    )
    if (showPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = millisUtcFromIso(value) ?: System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onValueChange(isoFromMillisUtc(it)) }
                    showPicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
fun DecimalField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    suffix: String? = null,
    placeholder: String = "",
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { new ->
            // Editable fields hold comma-free decimal text. Accept a pasted
            // grouped value by stripping separators, but never reformat while
            // typing (which would move the cursor or block Backspace).
            val cleaned = new.replace(",", "").replace(" ", "")
            if (cleaned.isEmpty() || cleaned.matches(Regex("^\\d*\\.?\\d*$"))) {
                onValueChange(cleaned)
            }
        },
        label = { Text(label) },
        suffix = suffix?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
        placeholder = placeholder.takeIf { it.isNotBlank() }?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewOnIme(),
        shape = RoundedCornerShape(14.dp),
    )
}

/**
 * Keeps the focused text field visible when the IME opens. Compose's text
 * fields bring themselves into view on focus, but the keyboard usually starts
 * animating after that focus event. Re-requesting on each IME inset change keeps
 * the field above the keyboard while the inset animates.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.bringIntoViewOnIme(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    var focused by remember { mutableStateOf(false) }
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)

    LaunchedEffect(focused, imeBottom) {
        if (focused && imeBottom > 0) {
            // Let this inset update reach layout before asking the scrollable
            // parent to reveal the field.
            withFrameNanos { }
            requester.bringIntoView()
        }
    }

    return this
        .bringIntoViewRequester(requester)
        .onFocusChanged { state ->
            focused = state.isFocused
            if (state.isFocused) {
                scope.launch { requester.bringIntoView() }
            }
        }
}

/**
 * Shared edge-to-edge scrollable dialog pattern: safe-drawing insets (which
 * include the IME), an adaptive maximum height, a scrollable body, and an
 * action footer that stays fixed at the bottom of the card. Long messages,
 * forms, lists and import previews should all use this instead of a plain
 * AlertDialog whose text/actions can be clipped or scrolled away.
 */
@Composable
fun ScrollableDialog(
    onDismissRequest: () -> Unit,
    title: String,
    maxWidth: Dp = 560.dp,
    contentSpacing: Dp = 12.dp,
    actions: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = maxWidth),
                shape = AlertDialogDefaults.shape,
                color = AlertDialogDefaults.containerColor,
                tonalElevation = 6.dp,
            ) {
                Column(Modifier.padding(24.dp)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = AlertDialogDefaults.titleContentColor,
                    )
                    Spacer(Modifier.height(16.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(contentSpacing),
                        content = content,
                    )
                    Spacer(Modifier.height(20.dp))
                    actions()
                }
            }
        }
    }
}

/**
 * Alert-dialog replacement for forms. The regular Material3 AlertDialog is a
 * small, centred window and can be covered by the keyboard. This keeps the
 * same Material styling but uses an edge-to-edge dialog, applies safeDrawing
 * (which includes the IME), scrolls the form body, and keeps the actions fixed
 * at the bottom of the card.
 */
@Composable
fun KeyboardAwareFormDialog(
    onDismissRequest: () -> Unit,
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true,
    dismissLabel: String = "Cancel",
    content: @Composable () -> Unit,
) {
    ScrollableDialog(
        onDismissRequest = onDismissRequest,
        title = title,
        actions = {
            DialogActionRow {
                TextButton(onClick = onDismissRequest) { Text(dismissLabel) }
                TextButton(onClick = onConfirm, enabled = confirmEnabled) { Text(confirmLabel) }
            }
        },
    ) {
        content()
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "Confirm",
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ScrollableDialog(
        onDismissRequest = onDismiss,
        title = title,
        actions = {
            DialogActionRow {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                TextButton(onClick = {
                    onConfirm()
                    onDismiss()
                }) {
                    Text(
                        confirmLabel,
                        color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
    ) {
        Text(message, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun FormSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            title.uppercase(Locale.US),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        content()
    }
}

@Composable
fun Gap(height: Dp) = Spacer(Modifier.height(height))
