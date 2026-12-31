package com.apoorvdarshan.verceltics.ui.components.lines

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.components.rememberReducedMotion
import com.apoorvdarshan.verceltics.ui.theme.Lines
import java.util.Locale

enum class StatusTone { HEALTHY, PROGRESS, WARNING, DANGER, NEUTRAL }

val StatusTone.color: Color
    @Composable get() = when (this) {
        StatusTone.HEALTHY -> Lines.colors.success
        StatusTone.PROGRESS -> Lines.colors.lineHosting
        StatusTone.WARNING -> Lines.colors.warning
        StatusTone.DANGER -> Lines.colors.danger
        StatusTone.NEUTRAL -> Lines.colors.textTertiary
    }

/** Text only takes a colour when something needs attention. */
val StatusTone.textColor: Color
    @Composable get() = when (this) {
        StatusTone.WARNING, StatusTone.DANGER -> color
        else -> Lines.colors.textSecondary
    }

/** An 8 dot and a short sentence-case state. */
@Composable
fun StatusText(text: String, tone: StatusTone, modifier: Modifier = Modifier) = StatusText(text, tone.color, modifier)

@Composable
fun StatusText(text: String, color: Color, modifier: Modifier = Modifier) {
    val needsAttention = color == Lines.colors.warning || color == Lines.colors.danger
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Text(text, style = Lines.type.small, color = if (needsAttention) color else Lines.colors.textSecondary)
    }
}

/** A small raised capsule for a fact about a row, such as a permission or a framework. */
@Composable
fun Tag(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier
            .background(Lines.colors.surfaceRaised, CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        style = Lines.type.smallest,
        color = Lines.colors.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Turns an API state such as "READY" or "not_found" into display text: "Ready", "Not found". */
fun String.sentenceCase(): String {
    val words = replace('_', ' ')
    val quiet = if (words.any(Char::isLowerCase)) words else words.lowercase(Locale.ROOT)
    return quiet.replaceFirstChar { it.titlecase(Locale.ROOT) }
}

private fun String.isName(): Boolean = drop(1).any { it.isUpperCase() || it.isDigit() }

internal fun String.startsWithAcronym(): Boolean = substringBefore(' ').isName()

/** A label after a number: "Active Users" reads "active users", "GA4 users" stays. */
fun String.midSentence(): String = quietTitle().let { if (startsWithAcronym()) it else it.replaceFirstChar(Char::lowercaseChar) }

/** Provider labels come in title case: "Active Users" reads "Active users", names like "GA4" stay. */
fun String.quietTitle(): String = replace("ageviews", "age views").split(' ').mapIndexed { index, word ->
    when {
        word == "Url" -> "URL"
        index == 0 || word.isName() || word.length < 2 -> word
        else -> word.replaceFirstChar(Char::lowercaseChar)
    }
}.joinToString(" ")

/** Surface group with a line in the state colour at its leading edge. */
@Composable
fun Banner(
    message: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    tone: StatusTone = StatusTone.WARNING,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    actionEnabled: Boolean = true,
    testTag: String? = null,
    actionTestTag: String? = testTag?.let { "$it.action" },
    isAssertive: Boolean = false,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag))
            .semantics { liveRegion = if (isAssertive) LiveRegionMode.Assertive else LiveRegionMode.Polite }
            .background(Lines.colors.surface, Lines.shapes.group)
            .height(IntrinsicSize.Min)
            .padding(start = 16.dp, end = 18.dp, top = 16.dp, bottom = if (actionText == null) 16.dp else 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .padding(bottom = if (actionText == null) 0.dp else 12.dp)
                .width(Rail.LineWidth)
                .fillMaxHeight()
                .background(tone.color, CircleShape),
        )
        Column(Modifier.weight(1f)) {
            title?.let { Text(it, style = Lines.type.rowTitle, color = Lines.colors.textPrimary) }
            Text(
                message,
                modifier = Modifier.padding(top = if (title == null) 0.dp else 3.dp),
                style = Lines.type.supporting,
                color = if (title == null) Lines.colors.textPrimary else Lines.colors.textSecondary,
            )
            content?.invoke(this)
            if (actionText != null && onAction != null) {
                TextAction(
                    actionText,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onAction()
                    },
                    enabled = actionEnabled,
                    testTag = actionTestTag,
                )
            }
        }
    }
}

/** Three short logo lines, one sentence and one button. */
@Composable
fun EmptyState(
    title: String,
    message: String?,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    testTag: String? = null,
    actionTestTag: String? = testTag?.let { "$it.action" },
) {
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag))
            .padding(vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LogoLines(Modifier.width(84.dp))
        Text(
            title,
            modifier = Modifier.padding(top = 26.dp).widthIn(max = 320.dp).semantics { heading() },
            style = Lines.type.section,
            color = Lines.colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        message?.let {
            Text(
                it,
                modifier = Modifier.padding(top = 6.dp).widthIn(max = 320.dp),
                style = Lines.type.body,
                color = Lines.colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
        if (actionText != null && onAction != null) {
            PrimaryButton(
                actionText,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onAction()
                },
                modifier = Modifier.padding(top = 24.dp).widthIn(min = 180.dp),
                testTag = actionTestTag,
            )
        }
    }
}

@Composable
private fun rememberPulse(from: Float, to: Float, millis: Int): State<Float> {
    if (rememberReducedMotion()) return remember { mutableFloatStateOf(from) }
    return rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = from,
        targetValue = to,
        animationSpec = infiniteRepeatable(tween(millis), RepeatMode.Reverse),
        label = "pulseValue",
    )
}

/** Fades placeholders gently in and out; steady when animations are off. */
fun Modifier.breathing(): Modifier = composed {
    val alpha by rememberPulse(1f, 0.45f, 900)
    graphicsLayer { this.alpha = alpha }
}

/** A stop travelling along a short line: the app's small progress indicator. */
@Composable
fun LineProgress(modifier: Modifier = Modifier, color: Color = LocalContentColor.current, contentDescription: String? = null) {
    val position by if (rememberReducedMotion()) {
        remember { mutableFloatStateOf(0.5f) }
    } else {
        rememberInfiniteTransition(label = "lineProgress").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(750, easing = LinearEasing), RepeatMode.Reverse),
            label = "lineProgressPosition",
        )
    }
    Canvas(
        modifier
            .size(width = 24.dp, height = 10.dp)
            .then(if (contentDescription == null) Modifier else Modifier.semantics { this.contentDescription = contentDescription }),
    ) {
        val radius = size.height / 2f
        val y = size.height / 2f
        drawLine(color.copy(alpha = color.alpha * 0.3f), Offset(radius, y), Offset(size.width - radius, y), 3.dp.toPx(), StrokeCap.Round)
        drawCircle(color, radius, Offset(radius + (size.width - 2 * radius) * position, y))
    }
}

/** Grey bar standing in for text while a page loads. */
@Composable
fun PlaceholderBar(width: Dp?, modifier: Modifier = Modifier, height: Dp = 12.dp) {
    Box(
        modifier
            .then(if (width == null) Modifier.fillMaxWidth() else Modifier.width(width))
            .height(height)
            .background(Lines.colors.track, CircleShape)
            .clearAndSetSemantics { },
    )
}

/** A rail with blank stops and grey bars, shown while its rows load. */
@Composable
fun LoadingRail(rows: Int, modifier: Modifier = Modifier, startsAbove: Boolean = false, contentDescription: String? = null) {
    val track = Lines.colors.track
    Column(
        modifier
            .fillMaxWidth()
            .breathing()
            .then(if (contentDescription == null) Modifier else Modifier.semantics { this.contentDescription = contentDescription }),
    ) {
        repeat(rows) { index ->
            RailRow(
                position = RailPosition.of(index, rows, startsAbove),
                lineColor = track,
                stop = { Box(Modifier.size(Rail.StopSize).background(track, if (index == 0 && !startsAbove) CircleShape else Lines.shapes.stop)) },
            ) {
                PlaceholderBar(width = (132 + index * 37 % 60).dp, height = 14.dp)
                PlaceholderBar(width = (176 - index * 29 % 50).dp, modifier = Modifier.padding(top = 9.dp), height = 11.dp)
            }
        }
    }
}
