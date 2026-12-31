package com.apoorvdarshan.verceltics.ui.vercel

import com.apoorvdarshan.verceltics.ui.VercelAnalyticsPointUi
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.roundToLong

private const val DAY_MILLIS = 86_400_000L

enum class VercelChartMetric(val label: String) {
    VISITORS("Visitors"),
    PAGE_VIEWS("Page views"),
    BOUNCE_RATE("Bounce rate"),
}

data class VercelChartPoint(
    val timeMillis: Long,
    val value: Double,
)

/**
 * Pure math behind the analytics trend, shared with iOS `AnalyticsChart`: metric availability,
 * hourly-to-daily roll-up past 48 points, headline and peak values and date positions.
 */
object VercelChartModel {
    const val DAILY_ROLLUP_THRESHOLD: Int = 48

    /** Bounce rate is offered only when at least one point reports it. */
    fun availableMetrics(points: List<VercelAnalyticsPointUi>): List<VercelChartMetric> =
        if (points.any { it.bounceRate != null }) {
            VercelChartMetric.entries
        } else {
            listOf(VercelChartMetric.VISITORS, VercelChartMetric.PAGE_VIEWS)
        }

    /** Vercel keys are ISO-8601 instants (with or without fractions) or UTC calendar dates. */
    fun parseKey(key: String): Long? {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) return null
        parseOrNull { Instant.parse(trimmed).toEpochMilli() }?.let { return it }
        parseOrNull { OffsetDateTime.parse(trimmed).toInstant().toEpochMilli() }?.let { return it }
        return parseOrNull { LocalDate.parse(trimmed).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
    }

    fun series(
        points: List<VercelAnalyticsPointUi>,
        metric: VercelChartMetric,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<VercelChartPoint> {
        val raw = points.mapNotNull { point ->
            val time = parseKey(point.key) ?: return@mapNotNull null
            val value = when (metric) {
                VercelChartMetric.VISITORS -> point.visitors.toDouble()
                VercelChartMetric.PAGE_VIEWS -> point.pageViews.toDouble()
                VercelChartMetric.BOUNCE_RATE -> point.bounceRate ?: return@mapNotNull null
            }
            VercelChartPoint(time, value)
        }.sortedBy(VercelChartPoint::timeMillis)
        return if (raw.size > DAILY_ROLLUP_THRESHOLD) aggregateDaily(raw, metric, zone) else raw
    }

    /** Sums each local calendar day (bounce rate is averaged), keyed at the day's start. */
    fun aggregateDaily(
        points: List<VercelChartPoint>,
        metric: VercelChartMetric,
        zone: ZoneId,
    ): List<VercelChartPoint> = points
        .groupBy { Instant.ofEpochMilli(it.timeMillis).atZone(zone).toLocalDate() }
        .map { (day, dayPoints) ->
            val total = dayPoints.sumOf(VercelChartPoint::value)
            VercelChartPoint(
                timeMillis = day.atStartOfDay(zone).toInstant().toEpochMilli(),
                value = if (metric == VercelChartMetric.BOUNCE_RATE) total / dayPoints.size else total,
            )
        }
        .sortedBy(VercelChartPoint::timeMillis)

    /** The total for counts; the mean for bounce rate. */
    fun headline(series: List<VercelChartPoint>, metric: VercelChartMetric): Double {
        if (series.isEmpty()) return 0.0
        val total = series.sumOf(VercelChartPoint::value)
        return if (metric == VercelChartMetric.BOUNCE_RATE) total / series.size else total
    }

    /** The first highest point. */
    fun peak(series: List<VercelChartPoint>): VercelChartPoint? = series.maxByOrNull(VercelChartPoint::value)

    /** Horizontal position (0..1) of a point, by time. */
    fun xFraction(series: List<VercelChartPoint>, index: Int): Float {
        if (series.size <= 1) return 0.5f
        val start = series.first().timeMillis
        val end = series.last().timeMillis
        if (end <= start) return index.toFloat() / (series.size - 1)
        return ((series[index].timeMillis - start).toDouble() / (end - start)).toFloat()
    }

    /** Whether the points are hours of at most two days, so labels should show times. */
    fun isIntraday(series: List<VercelChartPoint>): Boolean {
        if (series.size < 2) return false
        val span = series.last().timeMillis - series.first().timeMillis
        return span <= 2 * DAY_MILLIS && span / (series.size - 1) < DAY_MILLIS
    }

    /** Whole grouped numbers for counts, `42%` for bounce rate. */
    fun formatValue(value: Double, metric: VercelChartMetric): String {
        val rounded = value.roundToLong()
        return if (metric == VercelChartMetric.BOUNCE_RATE) "$rounded%" else String.format(Locale.US, "%,d", rounded)
    }

    /** Compact axis labels: `1.2K`, `3M`, `40%`. */
    fun formatAxisValue(value: Double, metric: VercelChartMetric): String =
        if (metric == VercelChartMetric.BOUNCE_RATE) {
            "${value.roundToLong()}%"
        } else {
            formatVercelMetric(value.roundToLong())
        }

    private inline fun parseOrNull(block: () -> Long): Long? = try {
        block()
    } catch (_: DateTimeParseException) {
        null
    } catch (_: ArithmeticException) {
        null
    }
}
