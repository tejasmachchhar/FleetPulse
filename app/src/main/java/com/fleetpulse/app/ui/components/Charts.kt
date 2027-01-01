@file:OptIn(ExperimentalTextApi::class)

package com.fleetpulse.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

data class ChartSeries(
    val name: String,
    val color: Color,
    val values: List<Double?>,
)

/** Rounded "nice" upper bound for an axis. */
private fun niceMax(raw: Double): Double {
    if (raw <= 0 || raw.isNaN() || raw.isInfinite()) return 1.0
    val exponent = floor(log10(raw))
    val fraction = raw / 10.0.pow(exponent)
    val nice = when {
        fraction <= 1.0 -> 1.0
        fraction <= 2.0 -> 2.0
        fraction <= 2.5 -> 2.5
        fraction <= 5.0 -> 5.0
        else -> 10.0
    }
    return nice * 10.0.pow(exponent)
}

private fun axisMax(values: List<Double?>): Double {
    val max = values.filterNotNull().maxOrNull() ?: 0.0
    return niceMax(max * 1.05)
}

/**
 * Picks the smallest step that keeps every displayed x-axis label from
 * overlapping its neighbour at the current width, label length and font scale.
 * Returns 1 when all labels fit; falls back to showing a single label.
 */
internal fun chooseChartLabelStep(
    labelCount: Int,
    labelWidths: List<Float>,
    plotWidth: Float,
    gap: Float,
    lineChart: Boolean,
): Int {
    if (labelCount <= 1) return 1
    if (labelWidths.isEmpty() || plotWidth <= 0f) return 1
    val maxLabelWidth = labelWidths.maxOrNull() ?: return 1
    for (step in 1..labelCount) {
        val indices = (0 until labelCount step step).toList()
        var lastRight = Float.NEGATIVE_INFINITY
        var fits = true
        indices.forEachIndexed { position, index ->
            val center = if (lineChart) {
                plotWidth * index / (labelCount - 1).toFloat()
            } else {
                plotWidth * (index + 0.5f) / labelCount.toFloat()
            }
            val width = labelWidths.getOrElse(index) { maxLabelWidth }
                .coerceAtMost(if (lineChart) plotWidth else plotWidth / labelCount * step)
            val rawLeft = center - width / 2f
            val left = if (lineChart) rawLeft.coerceIn(0f, (plotWidth - width).coerceAtLeast(0f)) else rawLeft
            val right = (left + width).coerceAtMost(plotWidth)
            if (position > 0 && left < lastRight + gap) fits = false
            lastRight = max(lastRight, right)
        }
        if (fits) return step
    }
    return labelCount
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChartLegend(series: List<ChartSeries>, suffix: String = "") {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        series.forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(9.dp)
                        .background(s.color, RoundedCornerShape(3.dp)),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    s.name + suffix,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun DrawScope.measureAxisLabels(
    texts: List<String>,
    textMeasurer: TextMeasurer,
    style: TextStyle,
): List<TextLayoutResult> =
    texts.map { text -> textMeasurer.measure(AnnotatedString(text), style) }

private fun DrawScope.drawXAxisLabel(
    layout: TextLayoutResult,
    centerX: Float,
    topY: Float,
    canvasWidth: Float,
) {
    val left = (centerX - layout.size.width / 2f)
        .coerceAtLeast(0f)
        .coerceAtMost((canvasWidth - layout.size.width).coerceAtLeast(0f))
    drawText(layout, topLeft = Offset(left, topY))
}

private fun formatAxisValue(value: Double, max: Double): String =
    if (value >= 1000) "${(value / 1000).toInt()}k"
    else if (max < 10) "%.1f".format(value) else "%.0f".format(value)

@Composable
fun GroupedBarChart(
    labels: List<String>,
    series: List<ChartSeries>,
    modifier: Modifier = Modifier,
    height: Dp = 190.dp,
    stacked: Boolean = false,
    valuePrefix: String = "",
    showLegend: Boolean = true,
) {
    val textMeasurer = rememberTextMeasurer()
    val onSurface = MaterialTheme.colorScheme.onSurfaceVariant
    val grid = MaterialTheme.colorScheme.outlineVariant
    val pointCenter = MaterialTheme.colorScheme.surface
    val labelStyle = TextStyle(fontSize = 9.sp, color = onSurface)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showLegend) ChartLegend(series)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height),
        ) {
            drawBarChart(
                labels = labels,
                series = series,
                stacked = stacked,
                textMeasurer = textMeasurer,
                labelStyle = labelStyle,
                gridColor = grid,
                valuePrefix = valuePrefix,
            )
        }
    }
}

private fun DrawScope.drawBarChart(
    labels: List<String>,
    series: List<ChartSeries>,
    stacked: Boolean,
    textMeasurer: TextMeasurer,
    labelStyle: TextStyle,
    gridColor: Color,
    valuePrefix: String,
) {
    if (labels.isEmpty()) return
    val totals = labels.indices.map { i ->
        if (stacked) series.sumOf { it.values.getOrNull(i) ?: 0.0 }
        else series.maxOfOrNull { it.values.getOrNull(i) ?: 0.0 } ?: 0.0
    }
    val max = axisMax(totals)
    val steps = 4
    val axisLayouts = (0..steps).map { s ->
        textMeasurer.measure(AnnotatedString(formatAxisValue(max * s / steps, max)), labelStyle)
    }
    val axisLabelWidth = axisLayouts.maxOfOrNull { it.size.width } ?: 0
    val axisLabelHeight = axisLayouts.first().size.height
    val left = max(42.dp.toPx(), axisLabelWidth + 8.dp.toPx())
    val right = 6.dp.toPx()
    val top = max(8.dp.toPx(), axisLabelHeight / 2f + 2.dp.toPx())
    val bottom = max(20.dp.toPx(), axisLabelHeight + 9.dp.toPx())
    val plotW = size.width - left - right
    val plotH = size.height - top - bottom
    if (plotW <= 0 || plotH <= 0) return

    val rawLabels = labels.map {
        textMeasurer.measure(AnnotatedString(it), labelStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    val labelWidths = rawLabels.map { it.size.width.toFloat().coerceAtMost(plotW) }
    val labelStep = chooseChartLabelStep(
        labelCount = labels.size,
        labelWidths = labelWidths,
        plotWidth = plotW,
        gap = 8.dp.toPx(),
        lineChart = false,
    )

    for (s in 0..steps) {
        val y = top + plotH - (plotH * s / steps)
        drawLine(gridColor, Offset(left, y), Offset(size.width - right, y), strokeWidth = 1f)
        val layout = axisLayouts[s]
        drawText(layout, topLeft = Offset(left - layout.size.width - 4.dp.toPx(), y - layout.size.height / 2f))
    }

    val groupW = plotW / labels.size
    val barW = if (stacked) {
        (groupW * 0.5f).coerceAtMost(22.dp.toPx())
    } else {
        val count = series.size.coerceAtLeast(1)
        ((groupW * 0.62f) / count).coerceAtMost(16.dp.toPx()).coerceAtLeast(2.dp.toPx())
    }

    labels.forEachIndexed { i, label ->
        val center = left + groupW * i + groupW / 2f
        if (stacked) {
            var yBase = top + plotH
            series.forEach { s ->
                val v = s.values.getOrNull(i) ?: 0.0
                if (v > 0) {
                    val h = (v / max * plotH).toFloat()
                    drawRect(
                        color = s.color,
                        topLeft = Offset(center - barW / 2f, yBase - h),
                        size = Size(barW, h),
                    )
                    yBase -= h
                }
            }
        } else {
            val totalW = barW * series.size + (series.size - 1) * 2.dp.toPx()
            var x = center - totalW / 2f
            series.forEach { s ->
                val v = s.values.getOrNull(i) ?: 0.0
                val h = (v / max * plotH).toFloat()
                if (h > 0) {
                    drawRoundRect(
                        color = s.color,
                        topLeft = Offset(x, top + plotH - h),
                        size = Size(barW, h),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
                    )
                }
                x += barW + 2.dp.toPx()
            }
        }
        if (i % labelStep == 0) {
            val slotWidth = (groupW * labelStep - 4.dp.toPx()).toInt().coerceAtLeast(1)
            val layout = textMeasurer.measure(
                text = AnnotatedString(label),
                style = labelStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                constraints = Constraints(maxWidth = slotWidth),
            )
            drawXAxisLabel(layout, center, top + plotH + 4.dp.toPx(), size.width)
        }
    }
}

@Composable
fun LineChart(
    labels: List<String>,
    series: List<ChartSeries>,
    modifier: Modifier = Modifier,
    height: Dp = 190.dp,
    valueSuffix: String = "",
) {
    val textMeasurer = rememberTextMeasurer()
    val onSurface = MaterialTheme.colorScheme.onSurfaceVariant
    val grid = MaterialTheme.colorScheme.outlineVariant
    val pointCenter = MaterialTheme.colorScheme.surface
    val labelStyle = TextStyle(fontSize = 9.sp, color = onSurface)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ChartLegend(series, valueSuffix)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height),
        ) {
            drawLineChart(labels, series, textMeasurer, labelStyle, grid, pointCenter)
        }
    }
}

private fun DrawScope.drawLineChart(
    labels: List<String>,
    series: List<ChartSeries>,
    textMeasurer: TextMeasurer,
    labelStyle: TextStyle,
    gridColor: Color,
    pointCenterColor: Color,
) {
    if (labels.isEmpty()) return
    val max = axisMax(series.flatMap { it.values })
    val steps = 4
    val axisLayouts = (0..steps).map { s ->
        textMeasurer.measure(AnnotatedString(formatAxisValue(max * s / steps, max)), labelStyle)
    }
    val axisLabelWidth = axisLayouts.maxOfOrNull { it.size.width } ?: 0
    val axisLabelHeight = axisLayouts.first().size.height
    val left = max(42.dp.toPx(), axisLabelWidth + 8.dp.toPx())
    val right = 8.dp.toPx()
    val top = max(10.dp.toPx(), axisLabelHeight / 2f + 2.dp.toPx())
    val bottom = max(20.dp.toPx(), axisLabelHeight + 9.dp.toPx())
    val plotW = size.width - left - right
    val plotH = size.height - top - bottom
    if (plotW <= 0 || plotH <= 0) return

    val rawLabels = labels.map {
        textMeasurer.measure(AnnotatedString(it), labelStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    val labelStep = chooseChartLabelStep(
        labelCount = labels.size,
        labelWidths = rawLabels.map { it.size.width.toFloat().coerceAtMost(plotW) },
        plotWidth = plotW,
        gap = 8.dp.toPx(),
        lineChart = true,
    )

    for (s in 0..steps) {
        val y = top + plotH - (plotH * s / steps)
        drawLine(gridColor, Offset(left, y), Offset(size.width - right, y), strokeWidth = 1f)
        val layout = axisLayouts[s]
        drawText(layout, topLeft = Offset(left - layout.size.width - 4.dp.toPx(), y - layout.size.height / 2f))
    }

    val xFor = { i: Int ->
        if (labels.size == 1) left + plotW / 2f
        else left + plotW * i / (labels.size - 1).toFloat()
    }
    val yFor = { v: Double -> top + plotH - (v / max * plotH).toFloat() }

    series.forEach { s ->
        val path = Path()
        var started = false
        s.values.forEachIndexed { i, value ->
            if (value == null) {
                started = false
            } else {
                val x = xFor(i)
                val y = yFor(value)
                if (!started) {
                    path.moveTo(x, y)
                    started = true
                } else {
                    path.lineTo(x, y)
                }
            }
        }
        drawPath(path, s.color, style = Stroke(width = 2.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
        s.values.forEachIndexed { i, value ->
            if (value != null) {
                drawCircle(s.color, radius = 3.2.dp.toPx(), center = Offset(xFor(i), yFor(value)))
                drawCircle(pointCenterColor, radius = 1.4.dp.toPx(), center = Offset(xFor(i), yFor(value)))
            }
        }
    }

    labels.forEachIndexed { i, label ->
        if (i % labelStep == 0) {
            val layout = textMeasurer.measure(
                text = AnnotatedString(label),
                style = labelStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                constraints = Constraints(maxWidth = plotW.toInt().coerceAtLeast(1)),
            )
            drawXAxisLabel(layout, xFor(i), top + plotH + 4.dp.toPx(), size.width)
        }
    }
}

data class DonutSlice(val name: String, val value: Double, val color: Color)

@Composable
fun DonutChart(
    slices: List<DonutSlice>,
    modifier: Modifier = Modifier,
    centerLabel: String,
    centerValue: String,
    height: Dp = 170.dp,
) {
    val total = slices.sumOf { it.value }
    val surface = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val stack = maxWidth < 360.dp || fontScale > 1.25f
        val desiredRing = minOf(height, if (stack) maxWidth else maxWidth * 0.46f)
        val ringSize = desiredRing.coerceAtLeast(minOf(96.dp, maxWidth))
        val ring: @Composable () -> Unit = {
            Box(Modifier.size(ringSize), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(ringSize)) {
                    val stroke = 22.dp.toPx()
                    val diameter = size.minDimension - stroke
                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                    if (total <= 0) {
                        drawArc(
                            color = onSurfaceVariant.copy(alpha = 0.15f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = Size(diameter, diameter),
                            style = Stroke(width = stroke),
                        )
                    } else {
                        var start = -90f
                        slices.filter { it.value > 0 }.forEach { slice ->
                            val sweep = (slice.value / total * 360).toFloat()
                            drawArc(
                                color = slice.color,
                                startAngle = start + 1.5f,
                                sweepAngle = (sweep - 3f).coerceAtLeast(1f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = Size(diameter, diameter),
                                style = Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                            )
                            start += sweep
                        }
                    }
                }
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        centerLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        centerValue,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        val legendRows: @Composable () -> Unit = {
            slices.forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(9.dp)
                            .background(s.color, RoundedCornerShape(3.dp)),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        s.name,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        formatINR(s.value, 0),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
        if (stack) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ring()
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    legendRows()
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ring()
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    legendRows()
                }
            }
        }
    }
}

/** Distance bars with a secondary cost line (own colour-coded axes). */
@Composable
fun TrendChart(
    labels: List<String>,
    distance: ChartSeries,
    cost: ChartSeries,
    modifier: Modifier = Modifier,
    height: Dp = 210.dp,
) {
    val textMeasurer = rememberTextMeasurer()
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val grid = MaterialTheme.colorScheme.outlineVariant
    val labelStyle = TextStyle(fontSize = 9.sp, color = onSurfaceVariant)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ChartLegend(listOf(distance, cost))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height),
        ) {
            if (labels.isEmpty()) return@Canvas
            val maxKm = axisMax(distance.values)
            val maxCost = axisMax(cost.values)
            val steps = 4
            val kmLayouts = (0..steps).map { s ->
                val kmText = formatAxisValue(maxKm * s / steps, maxKm)
                textMeasurer.measure(AnnotatedString(kmText), labelStyle)
            }
            val costLayouts = (0..steps).map { s ->
                val costValue = maxCost * s / steps
                val costText = if (costValue >= 1000) "₹${(costValue / 1000).toInt()}k" else "₹${costValue.toInt()}"
                textMeasurer.measure(AnnotatedString(costText), labelStyle.copy(color = cost.color))
            }
            val left = max(42.dp.toPx(), (kmLayouts.maxOfOrNull { it.size.width } ?: 0) + 10.dp.toPx())
            val right = max(44.dp.toPx(), (costLayouts.maxOfOrNull { it.size.width } ?: 0) + 12.dp.toPx())
            val axisLabelHeight = kmLayouts.first().size.height
            val top = max(8.dp.toPx(), axisLabelHeight / 2f + 2.dp.toPx())
            val bottom = max(20.dp.toPx(), axisLabelHeight + 9.dp.toPx())
            val plotW = size.width - left - right
            val plotH = size.height - top - bottom
            if (plotW <= 0 || plotH <= 0) return@Canvas

            val rawLabels = labels.map {
                textMeasurer.measure(AnnotatedString(it), labelStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val labelStep = chooseChartLabelStep(
                labelCount = labels.size,
                labelWidths = rawLabels.map { it.size.width.toFloat().coerceAtMost(plotW) },
                plotWidth = plotW,
                gap = 8.dp.toPx(),
                lineChart = false,
            )

            for (s in 0..steps) {
                val y = top + plotH - (plotH * s / steps)
                drawLine(grid, Offset(left, y), Offset(size.width - right, y), strokeWidth = 1f)
                val layout = kmLayouts[s]
                drawText(layout, topLeft = Offset(left - layout.size.width - 4.dp.toPx(), y - layout.size.height / 2f))
                val cl = costLayouts[s]
                drawText(cl, topLeft = Offset(size.width - right + 4.dp.toPx(), y - cl.size.height / 2f))
            }

            val groupW = plotW / labels.size
            labels.forEachIndexed { i, _ ->
                val v = distance.values.getOrNull(i) ?: 0.0
                val h = (v / maxKm * plotH).toFloat()
                val barW = (groupW * 0.46f).coerceAtMost(20.dp.toPx())
                val center = left + groupW * i + groupW / 2f
                if (h > 0) {
                    drawRoundRect(
                        color = distance.color.copy(alpha = 0.85f),
                        topLeft = Offset(center - barW / 2, top + plotH - h),
                        size = Size(barW, h),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
                    )
                }
            }

            val path = Path()
            var started = false
            cost.values.forEachIndexed { i, value ->
                if (value == null) {
                    started = false
                } else {
                    val x = left + groupW * i + groupW / 2f
                    val y = top + plotH - (value / maxCost * plotH).toFloat()
                    if (!started) {
                        path.moveTo(x, y); started = true
                    } else {
                        path.lineTo(x, y)
                    }
                    drawCircle(cost.color, 3.dp.toPx(), Offset(x, y))
                }
            }
            drawPath(path, cost.color, style = Stroke(width = 2.5.dp.toPx()))

            labels.forEachIndexed { i, label ->
                if (i % labelStep == 0) {
                    val slotWidth = (groupW * labelStep - 4.dp.toPx()).toInt().coerceAtLeast(1)
                    val layout = textMeasurer.measure(
                        text = AnnotatedString(label),
                        style = labelStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = slotWidth),
                    )
                    val x = left + groupW * i + groupW / 2f
                    drawXAxisLabel(layout, x, top + plotH + 4.dp.toPx(), size.width)
                }
            }
        }
    }
}
