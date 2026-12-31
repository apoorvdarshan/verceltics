package com.apoorvdarshan.verceltics.ui.sites

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class AxisValueTest {
    @Test
    fun axisLabelsAreCompact() {
        assertEquals("0", formatCompactAxisValue(0.0, Locale.US))
        assertEquals("1.5K", formatCompactAxisValue(1_500.0, Locale.US))
        assertEquals("2M", formatCompactAxisValue(2_000_000.0, Locale.US))
        assertEquals("0.25", formatCompactAxisValue(0.25, Locale.US))
        assertEquals("12.5", formatCompactAxisValue(12.5, Locale.US))
        assertEquals("", formatCompactAxisValue(Double.NaN, Locale.US))
    }
}
