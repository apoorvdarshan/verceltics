package com.apoorvdarshan.verceltics.ui.components.lines

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.theme.Lines
import com.apoorvdarshan.verceltics.ui.theme.tabular

/** One line of a breakdown list; [fraction] is its share of the largest value. */
data class Share(
    val label: String,
    val value: String,
    val fraction: Float,
    val contentDescription: String? = null,
    val testTag: String? = null,
    val onClick: (() -> Unit)? = null,
)

private const val COLLAPSED_SHARES = 5

/** The top five rows, then "Show all". [key] keeps the expanded state per list. */
@Composable
fun ShareRows(
    shares: List<Share>,
    color: Color,
    modifier: Modifier = Modifier,
    key: String? = null,
    labelStyle: TextStyle = Lines.type.body,
) {
    var showsAll by rememberSaveable(key) { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            (if (showsAll) shares else shares.take(COLLAPSED_SHARES)).forEach { ShareRow(it, color, labelStyle = labelStyle) }
        }
        if (shares.size > COLLAPSED_SHARES) {
            TextAction(if (showsAll) "Show fewer" else "Show all ${shares.size}", onClick = { showsAll = !showsAll })
        }
    }
}

@Composable
fun ShareRow(share: Share, color: Color, modifier: Modifier = Modifier, labelStyle: TextStyle = Lines.type.body) {
    Column(
        modifier
            .fillMaxWidth()
            .then(if (share.testTag == null) Modifier else Modifier.testTag(share.testTag))
            .then(if (share.onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = share.onClick))
            .semantics(mergeDescendants = true) { share.contentDescription?.let { contentDescription = it } },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                share.label,
                modifier = Modifier.weight(1f).alignByBaseline(),
                style = labelStyle,
                color = Lines.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                share.value,
                modifier = Modifier.alignByBaseline(),
                style = Lines.type.supporting.tabular,
                color = Lines.colors.textSecondary,
                maxLines = 1,
            )
        }
        FilledLine(share.fraction, color, Modifier.padding(top = 7.dp))
    }
}

/** A line filled to [fraction] of its track. */
@Composable
fun FilledLine(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    val track = Lines.colors.track
    Canvas(modifier.fillMaxWidth().height(5.dp)) {
        val radius = size.height / 2f
        val end = size.width - radius
        horizontal(track, radius, end, radius)
        if (fraction > 0f) horizontal(color, radius, radius + (end - radius) * fraction.coerceIn(0f, 1f), radius)
    }
}

/** Parts of a whole on one line, in order, each in its own colour. [parts] are fractions of the total. */
@Composable
fun PartsLine(parts: List<Pair<Float, Color>>, contentDescription: String, modifier: Modifier = Modifier) {
    val total = parts.sumOf { it.first.coerceAtLeast(0f).toDouble() }.toFloat()
    val track = Lines.colors.track
    Canvas(modifier.fillMaxWidth().height(9.dp).semantics { this.contentDescription = contentDescription }) {
        val y = size.height / 2f
        val radius = 2.5.dp.toPx()
        if (total <= 0f) {
            horizontal(track, radius, size.width - radius, y)
            return@Canvas
        }
        val shown = parts.filter { it.first > 0f }
        val gap = 4.dp.toPx()
        // Every part keeps at least a dot, so a small share stays visible.
        val room = size.width - gap * (shown.size - 1) - radius * 2 * shown.size
        var start = 0f
        shown.forEach { (value, color) ->
            val end = start + radius * 2 + room * value / total
            horizontal(color, start + radius, end - radius, y)
            start = end + gap
        }
    }
}

@Composable
fun scoreColor(score: Double): Color = when {
    score >= 90 -> Lines.colors.success
    score >= 50 -> Lines.colors.warning
    else -> Lines.colors.danger
}

/** Label and score over a 0 to 100 track with a dot at the score. */
@Composable
fun ScoreLine(label: String, score: Double?, scoreText: String, modifier: Modifier = Modifier, testTag: String? = null) {
    val track = Lines.colors.track
    val color = score?.let { scoreColor(it) } ?: Lines.colors.textTertiary
    Column(
        modifier
            .fillMaxWidth()
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag))
            .semantics(mergeDescendants = true) { },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(label, Modifier.weight(1f).alignByBaseline(), style = Lines.type.body, color = Lines.colors.textPrimary)
            Text(
                scoreText,
                modifier = Modifier.alignByBaseline(),
                style = Lines.type.rowTitle,
                color = if (score == null || score >= 90) Lines.colors.textPrimary else color,
            )
        }
        Canvas(Modifier.padding(top = 5.dp).fillMaxWidth().height(13.dp)) {
            val radius = size.height / 2f
            val y = size.height / 2f
            val cap = TrackWidth.toPx() / 2f
            horizontal(track, cap, size.width - cap, y)
            if (score != null) {
                val x = radius + (size.width - 2 * radius) * (score / 100.0).coerceIn(0.0, 1.0).toFloat()
                horizontal(color, cap, x, y)
                drawCircle(color, radius, Offset(railX(x), y))
            }
        }
    }
}
