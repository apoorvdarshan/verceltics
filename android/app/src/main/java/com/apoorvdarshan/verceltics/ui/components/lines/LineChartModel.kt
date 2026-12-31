package com.apoorvdarshan.verceltics.ui.components.lines

import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Path
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

/** The value range of a chart and its three grid lines, from the bottom up. */
internal data class ChartScale(val bottom: Double, val top: Double, val lines: List<Double>) {
    fun fraction(value: Double): Float =
        if (top == bottom) 0f else ((value - bottom) / (top - bottom)).coerceIn(0.0, 1.0).toFloat()
}

/** Pure math behind [LineChart]. */
internal object LineChartModel {
    private val NiceSteps = listOf(1.0, 1.25, 1.5, 2.0, 2.5, 3.0, 4.0, 5.0, 6.0, 7.5, 8.0, 10.0)

    /**
     * Zero, a middle and a top line at round values. Ranks ([isInverted]) run from one line above
     * the best value at the top to the worst at the bottom instead of starting at zero.
     */
    fun scale(values: List<Double>, isInverted: Boolean = false): ChartScale {
        val finite = values.filter { it.isFinite() }
        val maximum = finite.maxOrNull() ?: 0.0
        if (isInverted) {
            val best = floor((finite.minOrNull() ?: 0.0).coerceAtLeast(1.0))
            val step = niceStep((maximum - best) / 2.0)
            val worst = best + 2 * step
            return ChartScale(bottom = worst, top = best, lines = listOf(worst, best + step, best))
        }
        val step = niceStep(maximum / 2.0)
        return ChartScale(bottom = 0.0, top = 2 * step, lines = listOf(0.0, step, 2 * step))
    }

    private fun niceStep(raw: Double): Double {
        if (raw <= 0.0 || !raw.isFinite()) return 1.0
        val magnitude = 10.0.pow(floor(log10(raw)))
        val step = NiceSteps.first { it >= raw / magnitude - 1e-9 } * magnitude
        // Whole counts never need a fractional grid line.
        return if (raw >= 1.0 && magnitude <= 1.0) ceil(step) else step
    }

    fun nearestIndex(points: List<LinePoint>, fraction: Float): Int? =
        points.indices.minByOrNull { abs(points[it].position - fraction) }

    /** Up to [count] evenly spread date labels, always with both ends. */
    fun labelIndices(size: Int, count: Int = 4): List<Int> = when {
        size <= 0 -> emptyList()
        size <= count -> (0 until size).toList()
        else -> (0 until count).map { (it.toDouble() * (size - 1) / (count - 1)).roundToInt() }.distinct()
    }

    /** Fritsch-Carlson tangents: the curve never rises above or dips below its points. */
    fun monotoneTangents(xs: List<Float>, ys: List<Float>): List<Float> {
        if (xs.size < 2) return List(xs.size) { 0f }
        val slopes = (0 until xs.lastIndex).map { index ->
            val width = xs[index + 1] - xs[index]
            if (width == 0f) 0f else (ys[index + 1] - ys[index]) / width
        }
        val tangents = MutableList(xs.size) { index ->
            when {
                index == 0 -> slopes.first()
                index == xs.lastIndex -> slopes.last()
                slopes[index - 1] * slopes[index] <= 0f -> 0f
                else -> (slopes[index - 1] + slopes[index]) / 2f
            }
        }
        slopes.forEachIndexed { index, slope ->
            if (slope == 0f) {
                tangents[index] = 0f
                tangents[index + 1] = 0f
            } else {
                val a = tangents[index] / slope
                val b = tangents[index + 1] / slope
                val length = a * a + b * b
                if (length > 9f) {
                    val limit = 3f / kotlin.math.sqrt(length)
                    tangents[index] = limit * a * slope
                    tangents[index + 1] = limit * b * slope
                }
            }
        }
        return tangents
    }

    fun monotonePath(xs: List<Float>, ys: List<Float>): Path = Path().apply {
        if (xs.isEmpty()) return@apply
        val tangents = monotoneTangents(xs, ys)
        moveTo(xs.first(), ys.first())
        for (index in 0 until xs.lastIndex) {
            val third = (xs[index + 1] - xs[index]) / 3f
            cubicTo(
                xs[index] + third,
                ys[index] + tangents[index] * third,
                xs[index + 1] - third,
                ys[index + 1] - tangents[index + 1] * third,
                xs[index + 1],
                ys[index + 1],
            )
        }
    }
}
