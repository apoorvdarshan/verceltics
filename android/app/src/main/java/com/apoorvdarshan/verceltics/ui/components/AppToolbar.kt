package com.apoorvdarshan.verceltics.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.domain.IntegrationProvider
import com.apoorvdarshan.verceltics.ui.components.lines.LineProgress
import com.apoorvdarshan.verceltics.ui.components.lines.PageTitle
import com.apoorvdarshan.verceltics.ui.components.lines.pageMargin
import com.apoorvdarshan.verceltics.ui.theme.Lines

/**
 * Toolbar of a page. A root page shows its large title beside the account switcher and actions; a
 * page opened from another one shows a compact title beside [leading], its Back action. Pass no
 * title when the page's content starts with it.
 */
@Composable
fun AppToolbar(
    title: String?,
    leading: (@Composable () -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (leading == null) 60.dp else 52.dp)
            .padding(start = if (leading == null) pageMargin() else 8.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        if (title == null) {
            Spacer(Modifier.weight(1f))
        } else if (leading == null) {
            PageTitle(title, Modifier.weight(1f))
        } else {
            Text(
                title,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp).semantics { heading() },
                style = Lines.type.section,
                color = Lines.colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        trailing()
    }
}

@Composable
fun AppToolbarAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier.size(48.dp),
    enabled: Boolean = true,
    testTag: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    Surface(onClick = onClick, enabled = enabled, modifier = modifier.then(if (testTag == null) Modifier else Modifier.testTag(testTag)), shape = CircleShape, color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center, content = content)
    }
}

@Composable
fun BackAction(onClick: () -> Unit, testTag: String? = null, contentDescription: String = "Back", enabled: Boolean = true) {
    val haptic = LocalHapticFeedback.current
    AppToolbarAction(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onClick()
        },
        enabled = enabled,
        testTag = testTag,
    ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription, Modifier.size(24.dp)) }
}

/** Refresh that turns into the travelling stop while [isWorking]. */
@Composable
fun RefreshAction(
    isWorking: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    testTag: String? = null,
    workingDescription: String = contentDescription,
    enabled: Boolean = !isWorking,
) {
    val haptic = LocalHapticFeedback.current
    AppToolbarAction(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onClick()
        },
        enabled = enabled,
        testTag = testTag,
    ) {
        Box(
            Modifier.fillMaxSize().semantics {
                this.contentDescription = if (isWorking) workingDescription else contentDescription
                if (isWorking) progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            },
            contentAlignment = Alignment.Center,
        ) {
            if (isWorking) {
                LineProgress(color = Lines.colors.textSecondary)
            } else {
                Icon(Icons.Rounded.Refresh, contentDescription = null, Modifier.size(24.dp))
            }
        }
    }
}

/** Refresh, or the way out of a request that is still running. */
@Composable
fun RefreshOrCancelAction(
    isCancelable: Boolean,
    isWorking: Boolean,
    canRefresh: Boolean,
    onRefresh: () -> Unit,
    onCancel: () -> Unit,
    refreshDescription: String,
    testTag: String,
) {
    val haptic = LocalHapticFeedback.current
    if (!isCancelable && !isWorking && !canRefresh) return
    AppToolbarAction(
        enabled = isCancelable || !isWorking,
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            if (isCancelable) onCancel() else onRefresh()
        },
        testTag = testTag,
    ) {
        when {
            isCancelable -> Icon(Icons.Rounded.Close, contentDescription = "Cancel request")
            isWorking -> LineProgress(color = Lines.colors.textSecondary)
            else -> Icon(Icons.Rounded.Refresh, contentDescription = refreshDescription)
        }
    }
}

/** Opens the account menu: the current account's mark in a circle with a small arrow. */
@Composable
fun AccountMenuButton(provider: IntegrationProvider?, onClick: () -> Unit, contentDescription: String, testTag: String? = null) {
    AccountMenuButton(onClick, contentDescription, testTag) {
        if (provider != null) ProviderLogo(provider, Modifier.size(22.dp))
    }
}

@Composable
fun AccountMenuButton(
    onClick: () -> Unit,
    contentDescription: String,
    testTag: String? = null,
    stateDescription: String? = null,
    mark: @Composable () -> Unit,
) {
    AppToolbarAction(onClick = onClick, modifier = Modifier.size(width = 56.dp, height = 48.dp), testTag = testTag) {
        Row(
            Modifier.fillMaxSize().semantics {
                this.contentDescription = contentDescription
                role = Role.Button
                stateDescription?.let { this.stateDescription = it }
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
        ) {
            mark()
            Icon(Icons.Rounded.KeyboardArrowDown, null, modifier = Modifier.size(18.dp), tint = Lines.colors.textSecondary)
        }
    }
}

/** Menu container shared by every account, range and action menu. */
@Composable
fun AppMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.widthIn(min = 240.dp, max = 340.dp).then(if (testTag == null) Modifier else Modifier.testTag(testTag)),
        containerColor = Lines.colors.surface,
        shape = Lines.shapes.group,
        tonalElevation = 0.dp,
        shadowElevation = 6.dp,
        content = content,
    )
}

/** One choice of an [AppMenu]; the current one carries a check mark instead of a tinted row. */
@Composable
fun AppMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    isSelected: Boolean = false,
    isDestructive: Boolean = false,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    val haptic = LocalHapticFeedback.current
    val color = if (isDestructive) Lines.colors.danger else Lines.colors.textPrimary
    DropdownMenuItem(
        text = {
            Column {
                Text(text, style = Lines.type.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                supporting?.let { Text(it, style = Lines.type.small, color = Lines.colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        },
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onClick()
        },
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .then(if (testTag == null) Modifier else Modifier.testTag(testTag)),
        leadingIcon = leading ?: icon?.let { { Icon(it, contentDescription = null, Modifier.size(20.dp)) } },
        trailingIcon = when {
            trailing != null -> trailing
            isSelected -> ({ Icon(Icons.Rounded.Check, contentDescription = null, Modifier.size(20.dp), tint = Lines.colors.textPrimary) })
            else -> null
        },
        enabled = enabled,
        colors = MenuDefaults.itemColors(
            textColor = color,
            leadingIconColor = if (isDestructive) color else Lines.colors.textSecondary,
            trailingIconColor = Lines.colors.textSecondary,
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
    )
}

/** Quiet heading for a group of choices inside an [AppMenu]. */
@Composable
fun AppMenuHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 4.dp).semantics { heading() },
        style = Lines.type.small,
        color = Lines.colors.textSecondary,
    )
}

@Composable
fun AppMenuDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 18.dp, vertical = 6.dp), color = Lines.colors.divider)
}
