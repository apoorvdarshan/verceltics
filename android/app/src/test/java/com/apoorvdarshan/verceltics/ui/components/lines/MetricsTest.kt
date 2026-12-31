package com.apoorvdarshan.verceltics.ui.components.lines

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class MetricsTest {
    @Test
    fun upToThreeMetricsShareOneRowAndMoreWrapEvenly() {
        assertEquals(1, metricColumns(count = 1, width = 360.dp))
        assertEquals(3, metricColumns(count = 3, width = 360.dp))
        assertEquals(2, metricColumns(count = 4, width = 360.dp))
        assertEquals(3, metricColumns(count = 6, width = 360.dp))
    }

    @Test
    fun wideWindowsFitMoreMetricsBesideEachOther() {
        assertEquals(4, metricColumns(count = 8, width = 600.dp))
        assertEquals(6, metricColumns(count = 8, width = 950.dp))
        assertEquals(4, metricColumns(count = 4, width = 1_080.dp))
    }
}
