package com.apoorvdarshan.verceltics.ui.components.lines

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LineChartModelTest {
    @Test
    fun countsStartAtZeroAndEndOnARoundValue() {
        val scale = LineChartModel.scale(listOf(3.0, 1_832.0, 940.0))
        assertEquals(listOf(0.0, 1_000.0, 2_000.0), scale.lines)
        assertEquals(0f, scale.fraction(0.0), 0f)
        assertEquals(1f, scale.fraction(2_000.0), 0f)
    }

    @Test
    fun ranksRunFromTheBestPositionDownAndEmptySeriesStillHaveAScale() {
        val ranks = LineChartModel.scale(listOf(4.2, 9.8), isInverted = true)
        assertEquals(4.0, ranks.top, 0.0)
        assertTrue(ranks.bottom >= 9.8)
        assertTrue(ranks.fraction(4.2) > ranks.fraction(9.8))
        assertEquals(listOf(0.0, 1.0, 2.0), LineChartModel.scale(emptyList()).lines)
        assertEquals(listOf(0.0, 1.0, 2.0), LineChartModel.scale(listOf(0.0, Double.NaN)).lines)
    }

    @Test
    fun touchesSnapToTheNearestPoint() {
        val points = evenLinePoints(listOf("a", "b", "c", "d").map { it to 1.0 })
        assertEquals(0, LineChartModel.nearestIndex(points, -0.2f))
        assertEquals(1, LineChartModel.nearestIndex(points, 0.36f))
        assertEquals(3, LineChartModel.nearestIndex(points, 1.4f))
        assertNull(LineChartModel.nearestIndex(emptyList(), 0.5f))
    }

    @Test
    fun dateLabelsKeepBothEnds() {
        assertEquals(listOf(0, 1, 2), LineChartModel.labelIndices(3))
        val labels = LineChartModel.labelIndices(30)
        assertEquals(4, labels.size)
        assertEquals(0, labels.first())
        assertEquals(29, labels.last())
    }

    @Test
    fun theCurveIsFlatAtPeaksSoItNeverOvershoots() {
        val tangents = LineChartModel.monotoneTangents(listOf(0f, 1f, 2f, 3f), listOf(0f, 10f, 4f, 4f))
        assertEquals(0f, tangents[1], 0f)
        assertEquals(0f, tangents[2], 0f)
        assertEquals(0f, tangents[3], 0f)
    }
}
