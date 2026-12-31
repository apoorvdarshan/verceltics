package com.apoorvdarshan.verceltics.ui.components.lines

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.data.network.map
import com.apoorvdarshan.verceltics.ui.theme.Lines
import kotlin.math.abs

/** A chart point: [position] runs from 0 to 1 across the plot. */
data class LinePoint(val position: Float, val value: Double, val label: String, val detail: String = label)

/** Evenly spaced points from a label and value per step. */
fun evenLinePoints(values: List<Pair<String, Double>>): List<LinePoint> = values.mapIndexed { index, (label, value) ->
    LinePoint(if (values.size < 2) 1f else index / (values.size - 1f), value, label)
}

/**
 * A [LineChart] under its caption: [idleValue] and [idleNote] at rest, and the touched point's
 * value and date while dragging.
 */
@Composable
fun CaptionedLineChart(
    points: List<LinePoint>,
    color: Color,
    formatValue: (Double) -> String,
    idleValue: String,
    idleNote: String,
    contentDescription: String,
    testTag: String,
    modifier: Modifier = Modifier,
    formatAxis: (Double) -> String = formatValue,
    height: Dp = 200.dp,
    isInverted: Boolean = false,
) {
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
    val selected = selectedIndex?.let(points::getOrNull)
    Column(modifier) {
        Row(Modifier.padding(bottom = 8.dp).testTag("$testTag.caption"), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                if (selected == null) idleValue else formatValue(selected.value),
                modifier = Modifier.alignByBaseline(),
                style = Lines.type.supporting.copy(fontWeight = FontWeight.SemiBold),
                color = Lines.colors.textPrimary,
            )
            Text(
                if (selected == null) idleNote else "on ${selected.detail}",
                modifier = Modifier.alignByBaseline(),
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        LineChart(
            points = points,
            color = color,
            formatValue = formatAxis,
            contentDescription = contentDescription,
            selectedDescription = selected?.let { "${it.detail}, ${formatValue(it.value)}" },
            height = height,
            selectedIndex = selectedIndex,
            onSelect = { selectedIndex = it },
            isInverted = isInverted,
            modifier = Modifier.testTag(testTag),
        )
    }
}

/**
 * One rounded line with a dot at its last point, on three quiet grid lines. Dragging sideways
 * moves the dot along the line and reports the point through [onSelect]; letting go reports null.
 * A tap keeps its point selected until the next tap on it.
 * [isInverted] draws small values at the top, for ranks. Points in [gaps] start a new stroke.
 */
@Composable
fun LineChart(
    points: List<LinePoint>,
    color: Color,
    formatValue: (Double) -> String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    selectedDescription: String? = null,
    height: Dp = 200.dp,
    selectedIndex: Int? = null,
    onSelect: (Int?) -> Unit = {},
    isInverted: Boolean = false,
    gaps: Set<Int> = emptySet(),
) {
    if (points.isEmpty()) return
    val haptic = LocalHapticFeedback.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val measurer = rememberTextMeasurer()
    val labelStyle = Lines.type.smallest.copy(color = Lines.colors.textTertiary)
    val divider = Lines.colors.divider
    val canvas = Lines.colors.canvas
    val scale = remember(points, isInverted) { LineChartModel.scale(points.map(LinePoint::value), isInverted) }
    val labels = remember(points) { LineChartModel.labelIndices(points.size) }
    val currentPoints by rememberUpdatedState(points)
    val currentSelection by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)

    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics {
                this.contentDescription = contentDescription
                selectedDescription?.let { stateDescription = it }
                if (points.size > 1) {
                    customActions = listOf(
                        CustomAccessibilityAction("Next point") {
                            onSelect(((selectedIndex ?: -1) + 1).coerceAtMost(points.lastIndex))
                            true
                        },
                        CustomAccessibilityAction("Previous point") {
                            onSelect(((selectedIndex ?: points.size) - 1).coerceAtLeast(0))
                            true
                        },
                    )
                }
            }
            .pointerInput(Unit) {
                val inset = DotInset.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    fun select(index: Int?) {
                        if (index == currentSelection) return
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        currentOnSelect(index)
                    }
                    fun indexAt(x: Float): Int? {
                        val fraction = (x - inset) / (size.width - 2 * inset).coerceAtLeast(1f)
                        return LineChartModel.nearestIndex(currentPoints, fraction)
                    }
                    var isScrubbing = false
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (!isScrubbing && !change.isConsumed) select(indexAt(change.position.x).takeIf { it != currentSelection })
                            break
                        }
                        val travel = change.position - down.position
                        if (!isScrubbing) {
                            // A vertical drag belongs to the page's scrolling.
                            if (abs(travel.y) > touchSlop && abs(travel.y) > abs(travel.x)) break
                            if (abs(travel.x) > touchSlop) isScrubbing = true
                        }
                        if (isScrubbing && change.positionChange() != Offset.Zero) {
                            change.consume()
                            select(indexAt(change.position.x))
                        }
                    }
                    if (isScrubbing) currentOnSelect(null)
                }
            },
    ) {
        val inset = DotInset.toPx()
        val labelHeight = measurer.measure("0", labelStyle).size.height
        val top = labelHeight + 4.dp.toPx()
        val bottom = size.height - labelHeight - 10.dp.toPx()
        fun y(value: Double): Float = bottom - (bottom - top) * scale.fraction(value)
        fun x(index: Int): Float = inset + (size.width - 2 * inset) * points[index].position

        scale.lines.forEach { line ->
            val lineY = y(line)
            val layout = measurer.measure(formatValue(line), labelStyle)
            val above = lineY - labelHeight - 2.dp.toPx()
            // The label sits above its grid line, or below it where the chart line starts there.
            val isCrossed = lineY < bottom && points.indices.any {
                x(it) <= layout.size.width + inset && y(points[it].value) in above - 4.dp.toPx()..lineY
            }
            drawLine(divider, Offset(0f, lineY), Offset(size.width, lineY), 1.dp.toPx())
            drawText(layout, topLeft = Offset(0f, if (isCrossed) lineY + 3.dp.toPx() else above))
        }
        var previousEnd = Float.NEGATIVE_INFINITY
        labels.forEachIndexed { position, index ->
            val layout = measurer.measure(points[index].label, labelStyle, maxLines = 1)
            val left = (x(index) - layout.size.width / 2f).coerceIn(0f, (size.width - layout.size.width).coerceAtLeast(0f))
            // The last date always shows; a middle one gives way when they would touch.
            val lastLeft = size.width - layout.size.width
            val fits = left > previousEnd + 10.dp.toPx() &&
                (position == labels.lastIndex || left + 2 * layout.size.width + 10.dp.toPx() <= lastLeft + layout.size.width)
            if (fits) {
                drawText(layout, topLeft = Offset(left, size.height - labelHeight))
                previousEnd = left + layout.size.width
            }
        }

        val stroke = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val starts = (listOf(0) + gaps.filter { it in 1..points.lastIndex }).sorted()
        starts.forEachIndexed { part, start ->
            val end = starts.getOrNull(part + 1) ?: points.size
            val indices = start until end
            val path = LineChartModel.monotonePath(indices.map(::x), indices.map { y(points[it].value) })
            if (end - start > 1) drawPath(path, color, style = stroke) else drawCircle(color, 2.dp.toPx(), Offset(x(start), y(points[start].value)))
        }

        val index = selectedIndex?.takeIf { it in points.indices } ?: points.lastIndex
        val stop = Offset(x(index), y(points[index].value))
        if (selectedIndex != null) drawLine(divider, Offset(stop.x, top), Offset(stop.x, bottom), 1.dp.toPx())
        drawCircle(canvas, DotInset.toPx() + 3.dp.toPx(), stop)
        drawCircle(color, DotInset.toPx(), stop)
    }
}

private val DotInset = 6.5.dp
