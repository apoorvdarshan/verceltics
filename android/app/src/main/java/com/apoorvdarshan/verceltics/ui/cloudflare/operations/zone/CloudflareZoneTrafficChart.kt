package com.apoorvdarshan.verceltics.ui.cloudflare.operations.zone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareFormat
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CloudflareAnalyticsGranularity
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CloudflareZoneAnalyticsPoint
import com.apoorvdarshan.verceltics.ui.components.lines.CaptionedLineChart
import com.apoorvdarshan.verceltics.ui.components.lines.LinePoint
import com.apoorvdarshan.verceltics.ui.components.lines.evenLinePoints
import com.apoorvdarshan.verceltics.ui.theme.Lines
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Requests over time; dragging along the line reads out one step of it. */
@Composable
fun CloudflareZoneTrafficChart(
    series: List<CloudflareZoneAnalyticsPoint>,
    granularity: CloudflareAnalyticsGranularity,
    modifier: Modifier = Modifier,
) {
    if (series.isEmpty()) return
    val points = remember(series, granularity) {
        evenLinePoints(series.map { formatTick(it.timestamp, granularity) to it.metrics.requests.toDouble() })
    }
    val peak = points.maxBy(LinePoint::value)
    fun format(value: Double) = "${CloudflareFormat.grouped(value.toLong())} requests"
    CaptionedLineChart(
        points = points,
        color = Lines.colors.lineHosting,
        formatValue = ::format,
        formatAxis = { CloudflareFormat.compact(it.toLong()) },
        idleValue = format(peak.value),
        idleNote = "at the peak on ${peak.detail}",
        contentDescription = "Requests trend from ${points.first().label} to ${points.last().label}, " +
            "peak ${CloudflareFormat.compact(peak.value.toLong())} requests.",
        testTag = "cloudflare.zone.trafficChart",
        modifier = modifier,
    )
}

private fun formatTick(instant: Instant, granularity: CloudflareAnalyticsGranularity): String {
    val pattern = if (granularity == CloudflareAnalyticsGranularity.DAILY) "d MMM" else "d MMM HH:mm"
    return DateTimeFormatter.ofPattern(pattern, Locale.getDefault()).withZone(ZoneId.systemDefault()).format(instant)
}
