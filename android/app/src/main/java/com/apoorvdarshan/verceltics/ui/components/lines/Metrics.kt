package com.apoorvdarshan.verceltics.ui.components.lines

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.theme.Lines
import kotlin.math.roundToInt

/** One column of a [MetricTrio]. [isGood] colours [change]; null leaves it grey. */
data class Metric(
    val label: String,
    val value: String,
    val change: String? = null,
    val isGood: Boolean? = null,
    val testTag: String? = null,
    val contentDescription: String? = null,
)

/** The metrics' line colours in order: blue, ink, violet, and green for a fourth. */
@Composable
fun metricColor(index: Int): Color = when (index % 4) {
    0 -> Lines.colors.lineHosting
    1 -> Lines.colors.textPrimary
    2 -> Lines.colors.lineSites
    else -> Lines.colors.success
}

/**
 * Metrics side by side, each led by a short line in its own colour. With [onSelected]
 * the trio is a metric switch: the selected line grows to its column's width.
 */
@Composable
fun MetricTrio(
    metrics: List<Metric>,
    modifier: Modifier = Modifier,
    selectedIndex: Int? = null,
    onSelected: ((Int) -> Unit)? = null,
    columns: Int = metrics.size,
) {
    val stacked = LocalDensity.current.fontScale >= 1.5f
    val rows = metrics.withIndex().chunked(if (stacked) 1 else columns.coerceAtLeast(1))
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                row.forEach { (index, metric) -> MetricColumn(metric, index, selectedIndex, onSelected, Modifier.weight(1f)) }
                repeat(rows.first().size - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun MetricColumn(metric: Metric, index: Int, selectedIndex: Int?, onSelected: ((Int) -> Unit)?, modifier: Modifier) {
    val haptic = LocalHapticFeedback.current
    val isSelected = index == selectedIndex
    val spec = spring<Float>(dampingRatio = 0.9f, stiffness = 380f)
    val growth by animateFloatAsState(if (isSelected) 1f else 0f, spec, label = "metricLine")
    val lineAlpha by animateFloatAsState(if (selectedIndex == null || isSelected) 1f else 0.35f, spec, label = "metricLineAlpha")
    Column(
        modifier
            .then(if (metric.testTag == null) Modifier else Modifier.testTag(metric.testTag))
            .then(
                if (onSelected == null) {
                    Modifier.semantics(mergeDescendants = true) { }
                } else {
                    // The growing line is the feedback; a ripple would crop its round ends.
                    Modifier.selectable(isSelected, interactionSource = null, indication = null, role = Role.Tab) {
                            if (!isSelected) {
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onSelected(index)
                            }
                        }
                },
            )
            .then(
                if (metric.contentDescription == null) Modifier else Modifier.semantics { contentDescription = metric.contentDescription },
            )
            .padding(vertical = 4.dp),
    ) {
        Box(
            Modifier
                .graphicsLayer { alpha = lineAlpha }
                .layout { measurable, constraints ->
                    val short = 24.dp.roundToPx()
                    val width = (short + (constraints.maxWidth - short) * growth).roundToInt().coerceAtLeast(0)
                    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                    layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
                }
                .height(5.dp)
                .background(metricColor(index), CircleShape),
        )
        Text(
            metric.label,
            modifier = Modifier.padding(top = 12.dp),
            style = Lines.type.small,
            color = Lines.colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            metric.value,
            modifier = Modifier.padding(top = 1.dp),
            style = Lines.type.title,
            color = Lines.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        metric.change?.let { change ->
            Text(
                change,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .semantics { metric.isGood?.let { stateDescription = if (it) "Improved" else "Worsened" } },
                style = Lines.type.small,
                color = when (metric.isGood) {
                    true -> Lines.colors.success
                    false -> Lines.colors.danger
                    null -> Lines.colors.textSecondary
                },
                maxLines = 1,
            )
        }
    }
}

/** [MetricTrio] for a page's totals: up to three side by side on phones, more when there is room. */
@Composable
fun MetricGrid(metrics: List<Metric>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        MetricTrio(metrics, columns = metricColumns(metrics.size, maxWidth))
    }
}

internal fun metricColumns(count: Int, width: Dp): Int = when {
    count <= 3 -> count.coerceAtLeast(1)
    width >= 600.dp -> (width / 150.dp).toInt().coerceIn(3, count)
    count % 3 == 0 -> 3
    else -> 2
}
