package com.apoorvdarshan.verceltics.ui.components.lines

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.theme.Lines
import com.apoorvdarshan.verceltics.ui.theme.LinesShapes

/** Capsule, 52 high, in the Hosting blue. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isBusy: Boolean = false,
    icon: ImageVector? = null,
    testTag: String? = null,
) = CapsuleButton(
    text, onClick, modifier, Lines.colors.lineHosting, Lines.colors.onLineHosting, 52.dp, enabled, isBusy, icon, testTag,
)

/** Capsule, 48 high, raised surface with ink text. [isDestructive] turns only the text red; [isCompact] suits three in a row. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isBusy: Boolean = false,
    isDestructive: Boolean = false,
    isCompact: Boolean = false,
    icon: ImageVector? = null,
    testTag: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) = CapsuleButton(
    text, onClick, modifier, Lines.colors.surfaceRaised,
    if (isDestructive) Lines.colors.danger else Lines.colors.textPrimary, 48.dp, enabled, isBusy, icon, testTag, trailing,
    horizontalPadding = if (isCompact) 8.dp else 22.dp,
)

@Composable
private fun CapsuleButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    container: Color,
    content: Color,
    minHeight: Dp,
    enabled: Boolean,
    isBusy: Boolean,
    icon: ImageVector?,
    testTag: String?,
    trailing: (@Composable () -> Unit)? = null,
    horizontalPadding: Dp = 22.dp,
) {
    // A disabled button often says what is missing, so its text stays readable.
    val contentColor = if (enabled) content else Lines.colors.textTertiary
    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 64.dp, minHeight = minHeight)
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag))
            .then(
                if (isBusy) {
                    Modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }
                } else {
                    Modifier
                },
            )
            .clip(LinesShapes.capsule)
            .background(if (enabled) container else Lines.colors.surfaceRaised)
            .clickable(enabled = enabled && !isBusy, role = Role.Button, onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            isBusy -> LineProgress(color = contentColor)
            icon != null -> Icon(icon, null, Modifier.size(18.dp), tint = contentColor)
        }
        Text(
            text,
            modifier = Modifier.weight(1f, fill = false),
            style = Lines.type.button,
            color = contentColor,
            textAlign = TextAlign.Center,
        )
        trailing?.invoke()
    }
}

/** Plain text action, such as "Show all" or a banner's "Try again". Keeps a 48 touch target. */
@Composable
fun TextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Lines.colors.lineHosting,
    style: TextStyle = Lines.type.button,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    Box(
        modifier = modifier
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag))
            .clip(LinesShapes.control)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(text, style = style, color = color.copy(alpha = if (enabled) 1f else 0.4f))
    }
}

/** A website's address that opens it. */
@Composable
fun SiteLink(address: String, onClick: () -> Unit, modifier: Modifier = Modifier, testTag: String? = null) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag))
            .clip(LinesShapes.control)
            .clickable(role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onClick()
            }
            .heightIn(min = 48.dp)
            .semantics { contentDescription = "Open $address" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            address,
            modifier = Modifier.weight(1f, fill = false),
            style = Lines.type.body.copy(fontWeight = FontWeight.Medium),
            color = Lines.colors.lineHosting,
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
        )
        ExternalLinkIcon(tint = Lines.colors.lineHosting)
    }
}

/** Marks something that opens outside the app. */
@Composable
fun ExternalLinkIcon(modifier: Modifier = Modifier, tint: Color = Lines.colors.textTertiary) {
    Icon(Icons.Rounded.ArrowOutward, contentDescription = null, modifier = modifier.size(18.dp), tint = tint)
}

/** Raised capsule that opens a menu or a choice; shows the current value and a small arrow. */
@Composable
fun MenuChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    Row(
        modifier = modifier
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag))
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp)
            .clip(LinesShapes.capsule)
            .background(Lines.colors.surfaceRaised)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(start = 16.dp, end = 11.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text,
            modifier = Modifier.weight(1f, fill = false),
            style = Lines.type.supporting.copy(fontWeight = FontWeight.Medium),
            color = Lines.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.size(18.dp), tint = Lines.colors.textSecondary)
    }
}

/** One choice of a [SegmentedChoice] or [ChoiceChips]. */
data class Choice<T>(
    val value: T,
    val label: String,
    val testTag: String? = null,
    val contentDescription: String? = null,
)

/** Capsule track; the selected segment is ink with canvas text. Stacks at large font scales. */
@Composable
fun <T> SegmentedChoice(
    choices: List<Choice<T>>,
    selected: T,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    stacked: Boolean = LocalDensity.current.fontScale >= 1.5f,
    trackColor: Color = Lines.colors.surface,
    role: Role = Role.Tab,
) {
    val shape = if (stacked) LinesShapes.group else LinesShapes.capsule
    val track = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(trackColor)
        .padding(4.dp)
        .selectableGroup()
    if (stacked) {
        Column(track) { choices.forEach { ChoiceChip(it, selected, onSelected, enabled, Color.Transparent, Modifier.fillMaxWidth(), role) } }
    } else {
        SegmentRow(track) { choices.forEach { ChoiceChip(it, selected, onSelected, enabled, Color.Transparent, role = role) } }
    }
}

/** Segments share the width equally, unless a long label needs more than its share. */
@Composable
private fun SegmentRow(modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { segments, constraints ->
        val width = constraints.maxWidth
        val natural = segments.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val total = natural.sum()
        val widths = when {
            natural.all { it <= width / segments.size } -> natural.map { width / segments.size }
            total <= width -> natural.map { it + (width - total) / segments.size }
            else -> natural.map { it * width / total }
        }
        val placeables = segments.zip(widths) { segment, segmentWidth -> segment.measure(Constraints(segmentWidth, segmentWidth)) }
        layout(width, placeables.maxOfOrNull { it.height } ?: 0) {
            placeables.fold(0) { x, placeable -> placeable.placeRelative(x, 0); x + placeable.width }
        }
    }
}

/** Horizontally scrolling choices for lists too long for a [SegmentedChoice]. They scroll out over the page margin. */
@Composable
fun <T> ChoiceChips(
    choices: List<Choice<T>>,
    selected: T,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .bleed(Rail.PageMargin)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Rail.PageMargin)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        choices.forEach { ChoiceChip(it, selected, onSelected, enabled, Lines.colors.surface) }
    }
}

/** Draws [overhang] wider than its place on both sides, into the margin around it. */
private fun Modifier.bleed(overhang: Dp): Modifier = layout { measurable, constraints ->
    val extra = overhang.roundToPx()
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = constraints.maxWidth + 2 * extra))
    layout((placeable.width - 2 * extra).coerceAtLeast(0), placeable.height) { placeable.place(-extra, 0) }
}

@Composable
private fun <T> ChoiceChip(
    choice: Choice<T>,
    selected: T,
    onSelected: (T) -> Unit,
    enabled: Boolean,
    idleColor: Color,
    modifier: Modifier = Modifier,
    role: Role = Role.Tab,
) {
    val isSelected = choice.value == selected
    ChoiceChip(
        label = choice.label,
        isSelected = isSelected,
        onClick = { if (!isSelected) onSelected(choice.value) },
        modifier = modifier,
        enabled = enabled,
        idleColor = idleColor,
        role = role,
        testTag = choice.testTag,
        contentDescription = choice.contentDescription,
    )
}

/** A capsule that is ink while selected: one segment, one chip of a row, or one toggle on its own. */
@Composable
fun ChoiceChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    idleColor: Color = Lines.colors.surface,
    role: Role = Role.Tab,
    testTag: String? = null,
    contentDescription: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val container by animateColorAsState(if (isSelected) Lines.colors.textPrimary else idleColor, label = "chip")
    val content by animateColorAsState(
        if (isSelected) Lines.colors.canvas else Lines.colors.textSecondary,
        label = "chipText",
    )
    val contentColor = content.copy(alpha = if (enabled) content.alpha else 0.4f)
    Row(
        modifier = modifier
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag))
            .clip(LinesShapes.capsule)
            .background(container)
            .selectable(isSelected, enabled = enabled, role = role) {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }
            .then(if (contentDescription == null) Modifier else Modifier.semantics { this.contentDescription = contentDescription })
            .heightIn(min = 44.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        Text(
            label,
            // A weight inside a scrolling row, which has no width of its own, would measure to nothing.
            modifier = if (trailing == null) Modifier else Modifier.weight(1f, fill = false),
            style = Lines.type.supporting.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        trailing?.let { CompositionLocalProvider(LocalContentColor provides contentColor, content = it) }
    }
}

/** Choices that wrap onto as many lines as they need, for forms. */
@Composable
fun <T> ChoiceFlow(
    values: List<T>,
    isSelected: (T) -> Boolean,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: (T) -> Boolean = { true },
    role: Role = Role.RadioButton,
    testTag: (T) -> String? = { null },
) {
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        values.forEach { value ->
            ChoiceChip(label(value), isSelected(value), { onSelect(value) }, enabled = enabled(value), role = role, testTag = testTag(value))
        }
    }
}

/** Shows or hides the content below it. */
@Composable
fun DisclosureRow(
    title: String,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    testTag: String? = null,
) {
    val haptic = LocalHapticFeedback.current
    val turn by animateFloatAsState(if (isExpanded) 180f else 0f, label = "disclosure")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag))
            .clip(LinesShapes.control)
            .clickable(role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onToggle()
            }
            .semantics { stateDescription = if (isExpanded) "Expanded" else "Collapsed" }
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, Modifier.weight(1f), style = Lines.type.button, color = Lines.colors.textPrimary)
        supporting?.let {
            Text(
                it,
                modifier = Modifier.widthIn(max = 160.dp),
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.size(20.dp).rotate(turn), tint = Lines.colors.textTertiary)
    }
}

/** A row of buttons that share the width, or stack when they would not fit. */
@Composable
fun ButtonPair(modifier: Modifier = Modifier, stacked: Boolean = LocalDensity.current.fontScale >= 1.3f, content: @Composable (Modifier) -> Unit) {
    if (stacked) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) { content(Modifier.fillMaxWidth()) }
    } else {
        // One label may wrap: the buttons still share a height.
        Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            content(equalShare())
        }
    }
}

private fun RowScope.equalShare(): Modifier = Modifier.weight(1f).fillMaxHeight()
