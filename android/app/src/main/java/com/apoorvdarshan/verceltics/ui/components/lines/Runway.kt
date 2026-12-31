package com.apoorvdarshan.verceltics.ui.components.lines

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.theme.Lines
import kotlin.math.roundToInt

private val DotRadius = 6.5.dp
internal val TrackWidth = 5.dp

/** Days covered by every runway on a page, so their lengths can be compared. */
const val RUNWAY_DAYS = 365

const val RUNWAY_WARNING_DAYS = 30

/** Where a runway ends, as a share of the 12 months shown. Null when the date is unknown. */
fun runwayFraction(daysLeft: Int?): Float? = daysLeft?.let { (it.toFloat() / RUNWAY_DAYS).coerceIn(0f, 1f) }

@Composable
fun runwayColor(daysLeft: Int?): Color = when {
    daysLeft == null -> Lines.colors.textTertiary
    daysLeft < 0 -> Lines.colors.danger
    daysLeft <= RUNWAY_WARNING_DAYS -> Lines.colors.warning
    else -> Lines.colors.textPrimary
}

/** The time scale shared by all runway rows, shown once above the first. */
@Composable
fun RunwayScale(modifier: Modifier = Modifier) {
    val labels = listOf("Today", "3 mo", "6 mo", "9 mo", "1 yr")
    Layout(
        modifier = modifier.fillMaxWidth().clearAndSetSemantics { },
        content = { labels.forEach { Text(it, style = Lines.type.smallest, color = Lines.colors.textTertiary, maxLines = 1) } },
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(Constraints()) }
        val radius = DotRadius.roundToPx()
        val span = constraints.maxWidth - 2 * radius
        layout(constraints.maxWidth, placeables.maxOf { it.height }) {
            placeables.forEachIndexed { index, placeable ->
                val center = radius + span * index / (placeables.size - 1)
                placeable.placeRelative((center - placeable.width / 2).coerceIn(0, constraints.maxWidth - placeable.width), 0)
            }
        }
    }
}

/** The line alone: a dot at today, a dot at the expiry day and the track behind them. */
@Composable
fun RunwayLine(daysLeft: Int?, modifier: Modifier = Modifier) {
    val track = Lines.colors.track
    val color = runwayColor(daysLeft)
    Canvas(modifier.fillMaxWidth().height(DotRadius * 2)) {
        val radius = DotRadius.toPx()
        val y = size.height / 2f
        val start = radius
        val end = size.width - radius
        horizontal(track, start, end, y)
        val fraction = runwayFraction(daysLeft) ?: return@Canvas
        drawCircle(color, radius, Offset(railX(start), y))
        if (daysLeft == null || daysLeft < 0) return@Canvas
        val stop = start + (end - start) * fraction
        horizontal(color, start, stop, y)
        if (daysLeft <= RUNWAY_DAYS) drawCircle(color, radius, Offset(railX(stop), y))
    }
}

internal fun DrawScope.horizontal(color: Color, from: Float, to: Float, y: Float, width: Float = TrackWidth.toPx()) {
    drawLine(color, Offset(railX(from), y), Offset(railX(to), y), width, StrokeCap.Round)
}

/** A whole portfolio on one line: every domain is a stop at its expiry day, 12 months wide. */
@Composable
fun RunwayStops(daysLeft: List<Int>, modifier: Modifier = Modifier) {
    val track = Lines.colors.track
    val canvas = Lines.colors.canvas
    // The most urgent stop is drawn last, so it stays visible where stops meet.
    val stops = daysLeft.sortedDescending().map { runwayFraction(it) to runwayColor(it) }
    Canvas(modifier.fillMaxWidth().height(DotRadius * 2).clearAndSetSemantics { }) {
        val radius = 5.dp.toPx()
        val gap = 2.dp.toPx()
        val y = size.height / 2f
        val start = radius + gap
        val end = size.width - radius - gap
        horizontal(track, start, end, y)
        stops.forEach { (fraction, color) ->
            val center = Offset(railX(start + (end - start) * (fraction ?: 0f)), y)
            drawCircle(canvas, radius + gap, center)
            drawCircle(color, radius, center)
        }
    }
}

/** Blank domain rows on the same scale while a portfolio loads. */
@Composable
fun LoadingRunway(contentDescription: String, modifier: Modifier = Modifier, rows: Int = 6) {
    val track = Lines.colors.track
    Column(modifier.fillMaxWidth().breathing().semantics { this.contentDescription = contentDescription }) {
        RunwayScale(Modifier.padding(top = 10.dp, bottom = 6.dp))
        repeat(rows) { index ->
            Column(Modifier.padding(vertical = Rail.RowPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PlaceholderBar(width = (128 + index * 41 % 70).dp, height = 14.dp)
                Canvas(Modifier.fillMaxWidth().height(DotRadius * 2)) {
                    val radius = DotRadius.toPx()
                    horizontal(track, radius, size.width - radius, size.height / 2f)
                }
            }
        }
    }
}

/** A domain on the shared time scale. [exceptions] lists only what differs from a healthy domain. */
@Composable
fun RunwayRow(
    name: String,
    value: String,
    daysLeft: Int?,
    modifier: Modifier = Modifier,
    exceptions: List<String> = emptyList(),
) {
    val isUrgent = daysLeft != null && daysLeft <= RUNWAY_WARNING_DAYS
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                name,
                modifier = Modifier.weight(1f).alignByBaseline(),
                style = Lines.type.rowTitle,
                color = Lines.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
            Text(
                value,
                modifier = Modifier.alignByBaseline(),
                style = Lines.type.supporting,
                color = if (isUrgent) runwayColor(daysLeft) else Lines.colors.textSecondary,
                maxLines = 1,
            )
        }
        RunwayLine(daysLeft)
        if (exceptions.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                exceptions.forEach { Text(it, style = Lines.type.supporting, color = Lines.colors.textSecondary, maxLines = 1) }
            }
        }
    }
}

/**
 * One domain's whole life: registered, today and expiry on a single line. The part behind today
 * is spent track, the part ahead is what is left. [elapsed] is today's place between 0 and 1.
 */
@Composable
fun LifetimeLine(elapsed: Float, daysLeft: Int?, modifier: Modifier = Modifier) {
    val track = Lines.colors.track
    val past = Lines.colors.textTertiary
    val canvas = Lines.colors.canvas
    val color = runwayColor(daysLeft)
    Column(modifier.fillMaxWidth().clearAndSetSemantics { }) {
        Layout(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            content = { Text("Today", style = Lines.type.small, color = Lines.colors.textSecondary) },
        ) { measurables, constraints ->
            val label = measurables.first().measure(Constraints())
            val radius = DotRadius.roundToPx()
            val center = radius + ((constraints.maxWidth - 2 * radius) * elapsed.coerceIn(0f, 1f)).roundToInt()
            layout(constraints.maxWidth, label.height) {
                label.placeRelative((center - label.width / 2).coerceIn(0, constraints.maxWidth - label.width), 0)
            }
        }
        Canvas(Modifier.fillMaxWidth().height(DotRadius * 2)) {
            val radius = DotRadius.toPx()
            val y = size.height / 2f
            val start = radius
            val end = size.width - radius
            val today = start + (end - start) * elapsed.coerceIn(0f, 1f)
            horizontal(track, start, end, y)
            drawCircle(past, radius, Offset(railX(start), y))
            if (daysLeft == null || daysLeft >= 0) {
                horizontal(color, today, end, y)
                drawCircle(color, radius, Offset(railX(end), y))
            }
            // Today is a ring: a moment on the line rather than one of its ends.
            drawCircle(color, radius, Offset(railX(today), y))
            drawCircle(canvas, radius - 3.dp.toPx(), Offset(railX(today), y))
        }
    }
}
