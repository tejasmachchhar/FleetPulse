package com.fleetpulse.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResponsiveLayoutTest {

    @Test
    fun headerKeepsTitleAndActionsInlineWhenTheyFit() {
        assertTrue(
            canPlaceHeaderActionsInline(
                availableWidth = 520,
                backWidth = 0,
                titleWidth = 160,
                actionWidths = listOf(120, 160),
                actionSpacing = 8,
            ),
        )
    }

    @Test
    fun headerStacksActionsWhenTheyWouldSqueezeTitle() {
        // Compact phone / large font scale: title plus both Vehicle actions do
        // not fit beside each other, so actions move below at full title width.
        assertFalse(
            canPlaceHeaderActionsInline(
                availableWidth = 328,
                backWidth = 0,
                titleWidth = 150,
                actionWidths = listOf(105, 145),
                actionSpacing = 8,
            ),
        )
    }

    @Test
    fun headerWithoutActionsAlwaysUsesTitleRow() {
        assertTrue(
            canPlaceHeaderActionsInline(
                availableWidth = 200,
                backWidth = 48,
                titleWidth = 152,
                actionWidths = emptyList(),
                actionSpacing = 8,
            ),
        )
    }

    @Test
    fun headerAccountsForBackButtonAndSpacing() {
        // 48 + 120 + 8 + 130 = 306, exactly fits.
        assertTrue(
            canPlaceHeaderActionsInline(
                availableWidth = 306,
                backWidth = 48,
                titleWidth = 120,
                actionWidths = listOf(130),
                actionSpacing = 8,
            ),
        )
        assertFalse(
            canPlaceHeaderActionsInline(
                availableWidth = 305,
                backWidth = 48,
                titleWidth = 120,
                actionWidths = listOf(130),
                actionSpacing = 8,
            ),
        )
    }

    @Test
    fun actionRowKeepsTrailingButtonIntactByWrappingIt() {
        // VehicleCard row at standard width: the third button no longer gets a
        // zero/negative remaining width and is not turned into a tall capsule.
        val rows = packActionRows(
            itemWidths = listOf(120, 112, 72),
            maxWidth = 300,
            spacing = 8,
        )
        assertEquals(listOf(listOf(0, 1), listOf(2)), rows)
    }

    @Test
    fun actionRowWrapsAllButtonsWhenFontScaleEnlargesEachButton() {
        val rows = packActionRows(
            itemWidths = listOf(180, 170, 130),
            maxWidth = 320,
            spacing = 8,
        )
        assertEquals(listOf(listOf(0), listOf(1, 2)), rows)
    }

    @Test
    fun actionRowWrapsIntoMultipleLinesOnVeryNarrowScreens() {
        val rows = packActionRows(
            itemWidths = listOf(150, 160, 140),
            maxWidth = 180,
            spacing = 8,
        )
        assertEquals(listOf(listOf(0), listOf(1), listOf(2)), rows)
    }

    @Test
    fun actionRowReturnsEmptyListForNoActions() {
        assertTrue(packActionRows(emptyList(), maxWidth = 300, spacing = 8).isEmpty())
    }

    @Test
    fun actionRowKeepsSingleOversizedItemOnItsOwnLine() {
        // A single action is measured with maxWidth = availableWidth, so this is
        // mainly a guard against empty/negative line widths in the layout logic.
        val rows = packActionRows(
            itemWidths = listOf(400),
            maxWidth = 320,
            spacing = 8,
        )
        assertEquals(listOf(listOf(0)), rows)
    }

    @Test
    fun chartLabelsKeepEveryItemWhenThereIsRoom() {
        assertEquals(
            1,
            chooseChartLabelStep(
                labelCount = 6,
                labelWidths = List(6) { 20f },
                plotWidth = 300f,
                gap = 8f,
                lineChart = false,
            ),
        )
    }

    @Test
    fun chartLabelsSkipOverlappingLabelsAtLargeFontScale() {
        // 12 bars in 200px with 40px labels: steps 1/2 overlap, step 3 fits.
        assertEquals(
            3,
            chooseChartLabelStep(
                labelCount = 12,
                labelWidths = List(12) { 40f },
                plotWidth = 200f,
                gap = 8f,
                lineChart = false,
            ),
        )
    }

    @Test
    fun lineChartLabelsKeepEdgesVisibleAndSkipMiddleOverlap() {
        // Two 40px labels fit across a 100px plot with the 8px gap.
        assertEquals(
            1,
            chooseChartLabelStep(
                labelCount = 2,
                labelWidths = listOf(40f, 40f),
                plotWidth = 100f,
                gap = 8f,
                lineChart = true,
            ),
        )
        // Three labels: the middle label would collide with the right edge, so
        // step 2 keeps the start and end labels visible instead.
        assertEquals(
            2,
            chooseChartLabelStep(
                labelCount = 3,
                labelWidths = listOf(40f, 40f, 40f),
                plotWidth = 100f,
                gap = 8f,
                lineChart = true,
            ),
        )
    }

    @Test
    fun chartLabelStepHandlesTinyAndEmptyInputs() {
        assertEquals(1, chooseChartLabelStep(0, emptyList(), 100f, 8f, false))
        assertEquals(1, chooseChartLabelStep(1, listOf(999f), 100f, 8f, true))
        assertEquals(1, chooseChartLabelStep(5, emptyList(), 100f, 8f, false))
    }

    @Test
    fun metricGridFoldsColumnsOnCompactWidthsAndLargeFonts() {
        // 4-column strip on a 360px-wide card: three 105px columns fit, not four.
        assertEquals(3, adaptiveMetricColumns(360, 105, 12, 4))
        assertEquals(2, adaptiveMetricColumns(300, 105, 12, 4))
        assertEquals(1, adaptiveMetricColumns(150, 105, 12, 4))
        // Large font raises effective min width (105 * 1.6 = 168): 2 columns.
        assertEquals(2, adaptiveMetricColumns(360, 168, 12, 4))
        // Preferred column count is an upper bound.
        assertEquals(3, adaptiveMetricColumns(1000, 100, 10, 3))
    }
    @Test
    fun sectionHeaderKeepsSmallTrailingActionInline() {
        assertTrue(trailingLeavesPrimaryRoom(296, listOf(48), 8, 0.42f))
        assertTrue(trailingLeavesPrimaryRoom(296, listOf(120), 8, 0.42f))
        assertTrue(trailingLeavesPrimaryRoom(296, emptyList(), 8, 0.42f))
    }

    @Test
    fun sectionHeaderStacksTrailingActionsWhenPrimaryWouldBeSqueezed() {
        assertFalse(trailingLeavesPrimaryRoom(296, listOf(150, 90), 8, 0.42f))
        // Large font scale raises the required primary share.
        assertFalse(trailingLeavesPrimaryRoom(296, listOf(120), 8, 0.63f))
        assertFalse(trailingLeavesPrimaryRoom(200, listOf(160), 8, 0.42f))
    }

}
