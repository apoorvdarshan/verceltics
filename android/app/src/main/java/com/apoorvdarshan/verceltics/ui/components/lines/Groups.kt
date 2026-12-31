package com.apoorvdarshan.verceltics.ui.components.lines

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.theme.Lines

internal val GroupInset = 18.dp
private val GroupIconSize = 20.dp
private val GroupIconGap = 14.dp

/** Things that act as one unit: a settings list, a form or a code block. */
@Composable
fun FilledGroup(
    modifier: Modifier = Modifier,
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag))
            .clip(Lines.shapes.group)
            .background(Lines.colors.surface),
        content = content,
    )
}

/** Hairline between rows, starting where the row's text starts. */
@Composable
fun GroupDivider(hasIcon: Boolean = false, modifier: Modifier = Modifier) {
    val inset = if (hasIcon) GroupInset + GroupIconSize + GroupIconGap else GroupInset
    Box(modifier.padding(start = inset).fillMaxWidth().height(1.dp).background(Lines.colors.divider))
}

/** Lays out [items] in one filled group with dividers between them. */
@Composable
fun <T> GroupItems(items: List<T>, hasIcon: Boolean = false, row: @Composable (T) -> Unit) {
    items.forEachIndexed { index, item ->
        if (index > 0) GroupDivider(hasIcon)
        row(item)
    }
}

/** A settings row: plain icon, title, optional supporting text and trailing content. */
@Composable
fun GroupRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    titleColor: Color = Lines.colors.textPrimary,
    isCode: Boolean = false,
    subtitleLines: Int = Int.MAX_VALUE,
    showsChevron: Boolean = false,
    enabled: Boolean = true,
    testTag: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag))
            .then(
                if (onClick == null) {
                    Modifier
                } else {
                    Modifier.clickable(enabled = enabled, role = Role.Button) {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onClick()
                    }
                },
            )
            .heightIn(min = 56.dp)
            .padding(horizontal = GroupInset, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GroupIconGap),
    ) {
        when {
            leading != null -> Box(Modifier.size(GroupIconSize), contentAlignment = Alignment.Center) { leading() }
            icon != null -> Icon(icon, null, Modifier.size(GroupIconSize), tint = Lines.colors.textSecondary)
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = if (isCode) Lines.type.code else Lines.type.body,
                color = titleColor.copy(alpha = if (enabled) 1f else 0.4f),
            )
            subtitle?.takeIf(String::isNotBlank)?.let {
                Text(it, style = Lines.type.supporting, color = Lines.colors.textSecondary, maxLines = subtitleLines, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing?.invoke()
        if (showsChevron) Chevron()
    }
}

@Composable
fun Chevron(modifier: Modifier = Modifier) {
    Icon(
        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = null,
        modifier = modifier.size(20.dp),
        tint = Lines.colors.textTertiary,
    )
}

/** Label left, value right; a value that does not fit beside its label goes under it. */
@Composable
fun DetailRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = Lines.colors.textPrimary,
    valueStyle: TextStyle = Lines.type.body,
    maxValueLines: Int = Int.MAX_VALUE,
    testTag: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag))
            .then(
                if (onClick == null) {
                    Modifier.semantics(mergeDescendants = true) { }
                } else {
                    Modifier.clickable(role = Role.Button) {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onClick()
                    }
                },
            )
            .heightIn(min = 52.dp)
            .padding(horizontal = GroupInset, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LabelValue(
            modifier = Modifier.weight(1f),
            label = { Text(label, style = Lines.type.body, color = Lines.colors.textSecondary) },
            value = {
                Text(value, style = valueStyle, color = valueColor, maxLines = maxValueLines, overflow = TextOverflow.Ellipsis)
            },
        )
        trailing?.invoke()
    }
}

/** One selectable line of code, a host name or an address inside a group. */
@Composable
fun CodeRow(text: String, modifier: Modifier = Modifier) {
    SelectionContainer {
        Text(
            text,
            modifier = modifier.fillMaxWidth().padding(horizontal = GroupInset, vertical = 15.dp),
            style = Lines.type.code,
            color = Lines.colors.textPrimary,
        )
    }
}

/** Places [value] at the trailing edge, or under [label] when both do not fit on one line. */
@Composable
internal fun LabelValue(
    modifier: Modifier = Modifier,
    spacing: Dp = 16.dp,
    label: @Composable () -> Unit,
    value: @Composable () -> Unit,
) {
    Layout(contents = listOf(label, value), modifier = modifier) { (labels, values), constraints ->
        val width = constraints.maxWidth
        val labelWidth = labels.sumOf { it.maxIntrinsicWidth(Constraints.Infinity) }
        val valueWidth = values.sumOf { it.maxIntrinsicWidth(Constraints.Infinity) }
        val fitsOnOneLine = labelWidth + spacing.roundToPx() + valueWidth <= width
        val loose = Constraints(maxWidth = width)
        val labelPlaceable = labels.first().measure(loose)
        val valuePlaceable = values.first().measure(loose)
        if (fitsOnOneLine) {
            val height = maxOf(labelPlaceable.height, valuePlaceable.height)
            layout(width, height) {
                labelPlaceable.placeRelative(0, (height - labelPlaceable.height) / 2)
                valuePlaceable.placeRelative(width - valuePlaceable.width, (height - valuePlaceable.height) / 2)
            }
        } else {
            val gap = 2.dp.roundToPx()
            layout(width, labelPlaceable.height + gap + valuePlaceable.height) {
                labelPlaceable.placeRelative(0, 0)
                valuePlaceable.placeRelative(0, labelPlaceable.height + gap)
            }
        }
    }
}

/** Sentence-case section title directly on the canvas, 14 above its content, with how much there is beside it. */
@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    count: String? = null,
    countTestTag: String? = null,
    supporting: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text,
                    modifier = Modifier.weight(1f, fill = false).alignByBaseline().semantics { heading() },
                    style = Lines.type.section,
                    color = Lines.colors.textPrimary,
                )
                count?.let {
                    Text(
                        it,
                        modifier = Modifier.alignByBaseline().then(if (countTestTag == null) Modifier else Modifier.testTag(countTestTag)),
                        style = Lines.type.body,
                        color = Lines.colors.textSecondary,
                    )
                }
            }
            supporting?.let { Text(it, style = Lines.type.supporting, color = Lines.colors.textSecondary) }
        }
        trailing?.invoke()
    }
}

/** Gap between two sections of a page. */
val SectionGap = 36.dp
