package com.apoorvdarshan.verceltics.ui.components.lines

import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.components.AppMenu
import com.apoorvdarshan.verceltics.ui.components.AppMenuItem
import com.apoorvdarshan.verceltics.ui.components.AppToolbarAction
import com.apoorvdarshan.verceltics.ui.theme.Lines
import java.text.NumberFormat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Rows on one filled surface, with a hairline between any two that show something. */
@Composable
fun RowGroup(modifier: Modifier = Modifier, testTag: String? = null, content: @Composable () -> Unit) {
    val divider = Lines.colors.divider
    var breaks by remember { mutableStateOf(emptyList<Int>()) }
    Layout(
        content = content,
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag))
            .clip(Lines.shapes.group)
            .background(Lines.colors.surface)
            .drawBehind {
                val inset = GroupInset.toPx()
                val thickness = 1.dp.toPx()
                breaks.forEach { y ->
                    drawRect(divider, Offset(if (layoutDirection == LayoutDirection.Rtl) 0f else inset, y.toFloat()), Size(size.width - inset, thickness))
                }
            },
    ) { measurables, constraints ->
        val rows = measurables.map { it.measure(constraints.copy(minWidth = constraints.maxWidth, minHeight = 0)) }
        val gap = 1.dp.roundToPx()
        val tops = IntArray(rows.size)
        val lines = mutableListOf<Int>()
        var y = 0
        rows.forEachIndexed { index, row ->
            if (row.height > 0 && y > 0) {
                lines += y
                y += gap
            }
            tops[index] = y
            y += row.height
        }
        breaks = lines
        layout(constraints.maxWidth, y.coerceAtLeast(constraints.minHeight)) {
            rows.forEachIndexed { index, row -> row.placeRelative(0, tops[index]) }
        }
    }
}

/** A heading on the page with its rows below it, and at most one thing to do to all of them. */
@Composable
fun RowSection(
    title: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    supporting: String? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    actionEnabled: Boolean = true,
    actionTestTag: String? = null,
    testTag: String? = null,
    content: @Composable () -> Unit,
) {
    Column(modifier.fillMaxWidth().then(if (testTag == null) Modifier else Modifier.testTag(testTag)).padding(top = 18.dp)) {
        SectionTitle(
            title,
            count = count?.let { NumberFormat.getIntegerInstance().format(it) },
            supporting = supporting,
            trailing = if (actionText == null || onAction == null) null else ({ TextAction(actionText, onAction, enabled = actionEnabled, testTag = actionTestTag) }),
        )
        RowGroup(content = content)
    }
}

/** What a group says when it has no rows, or what its rows mean. */
@Composable
fun GroupNote(title: String?, message: String?, modifier: Modifier = Modifier, testTag: String? = null) {
    Column(
        modifier
            .fillMaxWidth()
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag))
            .padding(horizontal = GroupInset, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        title?.let { Text(it, style = Lines.type.body, color = Lines.colors.textPrimary) }
        message?.takeIf(String::isNotBlank)?.let { Text(it, style = Lines.type.supporting, color = Lines.colors.textSecondary) }
    }
}

/** A [DetailRow] whose value can be selected and, when it is worth pasting elsewhere, copied. */
@Composable
fun ValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    isCode: Boolean = false,
    isCopyable: Boolean = false,
    valueColor: Color = Lines.colors.textPrimary,
    testTag: String? = null,
) {
    SelectionContainer {
        DetailRow(
            label,
            value,
            modifier = modifier,
            valueColor = valueColor,
            valueStyle = if (isCode) Lines.type.code else Lines.type.body,
            testTag = testTag,
            trailing = if (isCopyable) ({ CopyAction(label, value) }) else null,
        )
    }
}

/** Copies [value]; the glyph confirms it for a moment. */
@Composable
fun CopyAction(what: String, value: String, modifier: Modifier = Modifier, testTag: String? = null) {
    val clipboard = LocalClipboard.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var isCopied by remember(value) { mutableStateOf(false) }
    Box(
        modifier
            .size(32.dp)
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag))
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                scope.launch {
                    if (runCatching { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(what, value))) }.isSuccess) {
                        isCopied = true
                        delay(1_600)
                        isCopied = false
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (isCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
            contentDescription = if (isCopied) "Copied $what" else "Copy $what",
            modifier = Modifier.size(18.dp),
            tint = if (isCopied) Lines.colors.success else Lines.colors.textTertiary,
        )
    }
}

/** The state of a page's subject, under its title: what it is, how it is, and what can be done with it. */
@Composable
fun DetailHeader(
    subtitle: String?,
    modifier: Modifier = Modifier,
    status: String? = null,
    statusColor: Color = Lines.colors.success,
    statusTestTag: String? = null,
    metrics: List<Metric> = emptyList(),
    testTag: String? = null,
    actions: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().then(if (testTag == null) Modifier else Modifier.testTag(testTag)),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                subtitle.orEmpty(),
                modifier = Modifier.weight(1f),
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            status?.let { StatusText(it.sentenceCase(), statusColor, if (statusTestTag == null) Modifier else Modifier.testTag(statusTestTag)) }
        }
        if (metrics.isNotEmpty()) MetricTrio(metrics)
        actions?.let { ActionFlow { it() } }
    }
}

/** Secondary buttons that take a second line when they do not fit on one. */
@Composable
fun ActionFlow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

/** Names the rows below it when one group holds more than one kind. */
@Composable
fun GroupHeading(text: String, modifier: Modifier = Modifier, count: Int? = null) {
    Row(
        modifier.fillMaxWidth().padding(start = GroupInset, end = GroupInset, top = 18.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text, Modifier.semantics { heading() }, style = Lines.type.button, color = Lines.colors.textPrimary)
        count?.let { Text(NumberFormat.getIntegerInstance().format(it), style = Lines.type.button, color = Lines.colors.textSecondary) }
    }
}

/** Fields, buttons or text inside a group, with the group's margins. */
@Composable
fun GroupBlock(modifier: Modifier = Modifier, spacing: Dp = 12.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = GroupInset, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/** Grey bars standing in for a group's rows while they load. */
@Composable
fun GroupLoading(contentDescription: String, modifier: Modifier = Modifier, rows: Int = 3) {
    Column(modifier.fillMaxWidth().breathing().semantics { this.contentDescription = contentDescription }) {
        repeat(rows) { index ->
            Column(
                Modifier.heightIn(min = 56.dp).padding(horizontal = GroupInset, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                PlaceholderBar(width = (132 + index * 37 % 60).dp, height = 14.dp)
                PlaceholderBar(width = (196 - index * 29 % 50).dp, height = 11.dp)
            }
        }
    }
}

/** One thing a [RowMenu] can do. */
data class RowAction(
    val label: String,
    val icon: ImageVector? = null,
    val isDestructive: Boolean = false,
    val testTag: String? = null,
    val onClick: () -> Unit,
)

/** The three dots at the end of a row; a travelling stop takes their place while one of them runs. */
@Composable
fun RowMenu(contentDescription: String, actions: List<RowAction>, modifier: Modifier = Modifier, isWorking: Boolean = false, testTag: String? = null) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        RowIconAction(Icons.Rounded.MoreVert, contentDescription, onClick = { isOpen = true }, modifier, isWorking, testTag = testTag)
        AppMenu(isOpen, onDismissRequest = { isOpen = false }) {
            actions.forEach { action ->
                AppMenuItem(
                    action.label,
                    onClick = {
                        isOpen = false
                        action.onClick()
                    },
                    icon = action.icon,
                    isDestructive = action.isDestructive,
                    testTag = action.testTag,
                )
            }
        }
    }
}

/** A single icon at the end of a row, lined up with the text margin of the rows around it. */
@Composable
fun RowIconAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isWorking: Boolean = false,
    enabled: Boolean = true,
    color: Color = Lines.colors.textSecondary,
    testTag: String? = null,
) {
    Box(modifier.offset(x = 12.dp).size(48.dp), contentAlignment = Alignment.Center) {
        if (isWorking) {
            LineProgress(color = Lines.colors.lineHosting, contentDescription = "Working")
        } else {
            AppToolbarAction(onClick, enabled = enabled, testTag = testTag) {
                Icon(icon, contentDescription, Modifier.size(20.dp), tint = color.copy(alpha = if (enabled) 1f else 0.4f))
            }
        }
    }
}

/**
 * A [RowGroup] for lists too long to lay out at once. [spacing] is the gap the surrounding list
 * puts between its items; the rows close it to stay on one surface.
 */
fun <T> LazyListScope.groupItems(items: List<T>, key: (T) -> Any, spacing: Dp = 14.dp, row: @Composable (T) -> Unit) {
    itemsIndexed(items, key = { _, item -> key(item) }) { index, item ->
        val isFirst = index == 0
        val isLast = index == items.lastIndex
        val flat = CornerSize(0.dp)
        val group = Lines.shapes.group
        val divider = Lines.colors.divider
        Box(
            Modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val overlap = if (isLast) 0 else spacing.roundToPx()
                    layout(placeable.width, (placeable.height - overlap).coerceAtLeast(0)) { placeable.place(0, 0) }
                }
                .clip(
                    group.copy(
                        topStart = if (isFirst) group.topStart else flat,
                        topEnd = if (isFirst) group.topEnd else flat,
                        bottomStart = if (isLast) group.bottomStart else flat,
                        bottomEnd = if (isLast) group.bottomEnd else flat,
                    ),
                )
                .background(Lines.colors.surface)
                .drawBehind {
                    if (isFirst) return@drawBehind
                    val inset = GroupInset.toPx()
                    drawRect(divider, Offset(if (layoutDirection == LayoutDirection.Rtl) 0f else inset, 0f), Size(size.width - inset, 1.dp.toPx()))
                },
        ) { row(item) }
    }
}
