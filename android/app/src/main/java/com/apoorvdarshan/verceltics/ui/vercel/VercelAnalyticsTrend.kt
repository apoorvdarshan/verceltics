package com.apoorvdarshan.verceltics.ui.vercel

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.VercelAnalyticsDataUi
import com.apoorvdarshan.verceltics.ui.components.lines.CaptionedLineChart
import com.apoorvdarshan.verceltics.ui.components.lines.LinePoint
import com.apoorvdarshan.verceltics.ui.components.lines.Metric
import com.apoorvdarshan.verceltics.ui.components.lines.MetricTrio
import com.apoorvdarshan.verceltics.ui.components.lines.metricColor
import com.apoorvdarshan.verceltics.ui.theme.Lines
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Visitors, page views and bounce rate, and the line of the selected one. The caption under the
 * metrics names the peak; dragging along the line moves its stop and shows that point instead.
 * Hourly series longer than 48 points roll up into days.
 */
@Composable
internal fun VercelAnalyticsTrend(
    data: VercelAnalyticsDataUi,
    metric: VercelChartMetric,
    onMetricSelected: (VercelChartMetric) -> Unit,
    chartHeight: Dp,
    metricColumns: Int,
    modifier: Modifier = Modifier,
) {
    val available = remember(data.timeseries) { VercelChartModel.availableMetrics(data.timeseries) }
    val activeMetric = if (metric in available) metric else available.first()
    val series = remember(data.timeseries, activeMetric) { VercelChartModel.series(data.timeseries, activeMetric) }
    val locale = LocalLocale.current.platformLocale
    val formats = remember(locale) { ChartDateFormats(locale) }
    val intraday = remember(series) { VercelChartModel.isIntraday(series) }

    Column(modifier.fillMaxWidth()) {
        MetricTrio(
            metrics = data.metrics(),
            selectedIndex = activeMetric.ordinal,
            onSelected = { index -> VercelChartMetric.entries[index].takeIf { it in available }?.let(onMetricSelected) },
            columns = metricColumns,
            modifier = Modifier.testTag("workspace.hosting.analytics.stats"),
        )
        if (series.size < 2) {
            Text(
                "Not enough ${activeMetric.label.lowercase(Locale.ROOT)} data to draw a line yet.",
                modifier = Modifier.padding(top = 24.dp).testTag("workspace.hosting.analytics.chart.empty"),
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
            )
            return@Column
        }
        val points = remember(series, formats, intraday) {
            series.mapIndexed { index, point ->
                LinePoint(
                    position = VercelChartModel.xFraction(series, index),
                    value = point.value,
                    label = formats.axis(point.timeMillis, intraday),
                    detail = formats.selection(point.timeMillis, intraday),
                )
            }
        }
        val peak = requireNotNull(VercelChartModel.peak(series))
        val total = VercelChartModel.formatValue(VercelChartModel.headline(series, activeMetric), activeMetric)
        val peakValue = VercelChartModel.formatValue(peak.value, activeMetric)
        CaptionedLineChart(
            points = points,
            color = metricColor(activeMetric.ordinal),
            formatValue = { VercelChartModel.formatValue(it, activeMetric) },
            formatAxis = { VercelChartModel.formatAxisValue(it, activeMetric) },
            idleValue = peakValue,
            idleNote = "at the peak on ${formats.selection(peak.timeMillis, intraday)}",
            contentDescription = "${activeMetric.label} chart, ${series.size} points, $total " +
                (if (activeMetric == VercelChartMetric.BOUNCE_RATE) "average" else "total") +
                ", peak $peakValue on ${formats.axis(peak.timeMillis, intraday)}.",
            height = chartHeight,
            testTag = "workspace.hosting.analytics.chart",
            modifier = Modifier.padding(top = 22.dp),
        )
    }
}

/** In the order of [VercelChartMetric]. A rising bounce rate is the only rise that is bad. */
private fun VercelAnalyticsDataUi.metrics(): List<Metric> {
    fun metric(metric: VercelChartMetric, value: String, change: Double?, invert: Boolean = false) = Metric(
        label = metric.label,
        value = value,
        change = formatVercelDelta(change),
        isGood = when (vercelDeltaTone(change, invert)) {
            VercelDeltaTone.GOOD -> true
            VercelDeltaTone.BAD -> false
            VercelDeltaTone.NONE -> null
        },
        testTag = "workspace.hosting.analytics.stat.${metric.label.lowercase(Locale.ROOT).replace(' ', '-')}",
    )
    return listOf(
        metric(
            VercelChartMetric.VISITORS,
            formatVercelCount(overview.visitors),
            vercelPercentChange(overview.visitors, previousOverview?.visitors),
        ),
        metric(
            VercelChartMetric.PAGE_VIEWS,
            formatVercelCount(overview.pageViews),
            vercelPercentChange(overview.pageViews, previousOverview?.pageViews),
        ),
        metric(
            VercelChartMetric.BOUNCE_RATE,
            formatVercelBounceRate(overview.bounceRate),
            vercelBounceChange(overview.bounceRate, previousOverview?.bounceRate),
            invert = true,
        ),
    )
}

private class ChartDateFormats(locale: Locale) {
    private val day = SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "MMMd"), locale)
    private val time = SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "jm"), locale)
    private val dayTime = SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "MMMdjm"), locale)

    fun axis(timeMillis: Long, intraday: Boolean): String =
        (if (intraday) time else day).format(Date(timeMillis))

    fun selection(timeMillis: Long, intraday: Boolean): String =
        (if (intraday) dayTime else day).format(Date(timeMillis))
}
