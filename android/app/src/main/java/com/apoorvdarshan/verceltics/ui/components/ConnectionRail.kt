package com.apoorvdarshan.verceltics.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
import com.apoorvdarshan.verceltics.domain.Workspace
import com.apoorvdarshan.verceltics.ui.components.lines.AccountStop
import com.apoorvdarshan.verceltics.ui.components.lines.ProviderStop
import com.apoorvdarshan.verceltics.ui.components.lines.RailPosition
import com.apoorvdarshan.verceltics.ui.components.lines.RailRow
import com.apoorvdarshan.verceltics.ui.components.lines.RailTitle
import com.apoorvdarshan.verceltics.ui.components.lines.StatusText
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.SupportingText
import com.apoorvdarshan.verceltics.ui.components.lines.lineColor
import com.apoorvdarshan.verceltics.ui.components.lines.pressableRow
import com.apoorvdarshan.verceltics.ui.theme.Lines

/**
 * A connected service: one stop on its workspace's line. A healthy one shows only what it holds;
 * [problem] says in plain words what is wrong with it.
 */
@Composable
fun ConnectionRow(
    provider: IntegrationProvider,
    summary: String,
    problem: String?,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    position: RailPosition = RailPosition.MIDDLE,
    value: String? = null,
    state: String = "Connected",
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    RailRow(
        position = position,
        lineColor = lineColor(provider.workspace),
        stop = { ProviderStop(provider) },
        modifier = modifier
            .testTag(testTag)
            .semantics { stateDescription = state }
            .pressableRow(onClickLabel = "Open ${provider.displayName}") {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onClick()
            },
    ) {
        RailTitle(provider.displayName, value = value)
        SupportingText(summary, maxLines = 2)
        problem?.let { StatusText(it, StatusTone.WARNING, Modifier.padding(top = 5.dp)) }
        content?.invoke(this)
    }
}

/** The last stop of a workspace's line: one more service to connect. */
@Composable
fun AddConnectionRow(
    workspace: Workspace,
    title: String,
    message: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    continuesLine: Boolean = true,
    hasLineBelow: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current
    RailRow(
        position = RailPosition.of(continuesLine, hasLineBelow),
        lineColor = lineColor(workspace),
        stop = { AccountStop { Icon(Icons.Rounded.Add, contentDescription = null, Modifier.size(22.dp), tint = Lines.colors.textPrimary) } },
        modifier = modifier
            .testTag(testTag)
            .pressableRow {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onClick()
            },
    ) {
        RailTitle(title)
        SupportingText(message, maxLines = 3)
    }
}

/** What to tell someone about a connected service, or null when nothing needs attention. */
fun connectionProblem(isUnavailable: Boolean, hasError: Boolean, isPartial: Boolean, isStale: Boolean = false): String? = when {
    isUnavailable -> "Saved, but not loading"
    hasError -> "Couldn’t refresh"
    isPartial -> "Some data didn’t load"
    isStale -> "Showing an older saved copy"
    else -> null
}

/** Rows of different services on one line; [hasLineBelow] when an [AddConnectionRow] follows. */
@Composable
fun ConnectionRail(rows: List<@Composable (RailPosition) -> Unit>, hasLineBelow: Boolean) {
    ConnectionRows(rows, RailPosition.of(hasLineAbove = false, hasLineBelow = hasLineBelow)) { row, position -> row(position) }
}

/** Several rows of one kind that take [position] together inside a longer rail. */
@Composable
fun <T> ConnectionRows(items: Collection<T>, position: RailPosition, modifier: Modifier = Modifier, row: @Composable (T, RailPosition) -> Unit) {
    Column(modifier.fillMaxWidth()) {
        items.forEachIndexed { index, item ->
            row(
                item,
                RailPosition.of(
                    hasLineAbove = index > 0 || position.hasLineAbove,
                    hasLineBelow = index < items.size - 1 || position.hasLineBelow,
                ),
            )
        }
    }
}
