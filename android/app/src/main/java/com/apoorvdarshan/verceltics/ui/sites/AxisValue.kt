package com.apoorvdarshan.verceltics.ui.sites

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/** Short axis label: 1.2K, 3.4M, 0.25, 12. Mirrors Swift's compact number notation. */
internal fun formatCompactAxisValue(value: Double, locale: Locale = Locale.getDefault()): String {
    if (!value.isFinite()) return ""
    val absolute = abs(value)
    val (scaled, suffix) = when {
        absolute >= 1_000_000_000 -> value / 1_000_000_000 to "B"
        absolute >= 1_000_000 -> value / 1_000_000 to "M"
        absolute >= 1_000 -> value / 1_000 to "K"
        else -> value to ""
    }
    val fractionDigits = when {
        suffix.isNotEmpty() -> 1
        absolute == 0.0 || absolute >= 100 -> 0
        absolute >= 10 -> 1
        else -> 2
    }
    val format = NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = 0
        maximumFractionDigits = fractionDigits
        isGroupingUsed = true
    }
    return format.format(scaled) + suffix
}
