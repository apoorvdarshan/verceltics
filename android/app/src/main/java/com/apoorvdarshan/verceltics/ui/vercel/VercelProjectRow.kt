package com.apoorvdarshan.verceltics.ui.vercel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Language
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.VercelProjectUi
import com.apoorvdarshan.verceltics.ui.components.AppMenu
import com.apoorvdarshan.verceltics.ui.components.AppMenuItem
import com.apoorvdarshan.verceltics.ui.components.lines.RailPosition
import com.apoorvdarshan.verceltics.ui.components.lines.RailRow
import com.apoorvdarshan.verceltics.ui.components.lines.RailTitle
import com.apoorvdarshan.verceltics.ui.components.lines.SupportingText
import com.apoorvdarshan.verceltics.ui.components.lines.breathing
import com.apoorvdarshan.verceltics.ui.components.lines.pressableRow
import com.apoorvdarshan.verceltics.ui.theme.Lines

/**
 * A project as a stop on its account's line: name and last deploy, domain, latest commit. A long
 * press opens the project actions; TalkBack exposes the same actions as custom actions.
 */
@Composable
fun VercelProjectRow(
    project: VercelProjectUi,
    position: RailPosition,
    actions: List<VercelProjectAction>,
    onOpen: () -> Unit,
    onAction: (VercelProjectAction) -> Unit,
    modifier: Modifier = Modifier,
    nowMillis: Long = System.currentTimeMillis(),
) {
    val haptic = LocalHapticFeedback.current
    var menuExpanded by rememberSaveable(project.id) { mutableStateOf(false) }
    // TalkBack actions are remembered, so they must call the latest (Pro-gated) handler.
    val currentOnAction by rememberUpdatedState(onAction)
    val accessibilityActions = remember(actions) {
        actions.map { action ->
            CustomAccessibilityAction(action.label) {
                currentOnAction(action)
                true
            }
        }
    }
    Box(modifier) {
        RailRow(
            position = position,
            lineColor = Lines.colors.lineHosting,
            stop = { VercelProjectIcon(domain = project.primaryDomain, name = project.name) },
            modifier = Modifier
                .fillMaxHeight()
                .testTag("workspace.hosting.project.${project.id}")
                .pressableRow(
                    onClickLabel = "Open ${project.name} analytics",
                    onLongClickLabel = "Show project actions",
                    role = null,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        menuExpanded = true
                    },
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onOpen()
                    },
                )
                .semantics(mergeDescendants = true) { customActions = accessibilityActions },
        ) {
            RailTitle(
                title = project.name,
                value = project.lastDeployment?.createdAtMillis?.let { vercelShortRelativeTime(it, nowMillis) },
                badge = if (isFreshVercelDeploy(project, nowMillis)) {
                    { FreshDeployDot() }
                } else {
                    null
                },
            )
            project.primaryDomain?.let { SupportingText(it, overflow = TextOverflow.MiddleEllipsis) }
            val latest = project.lastDeployment
            if (latest == null) {
                SupportingText("No deployments yet")
            } else {
                latest.commitMessage?.let { SupportingText(it) }
            }
        }
        AppMenu(menuExpanded, onDismissRequest = { menuExpanded = false }, testTag = "workspace.hosting.projectMenu") {
            actions.forEach { action ->
                AppMenuItem(
                    text = action.label,
                    icon = action.icon,
                    testTag = "workspace.hosting.projectMenu.${action.testTagSuffix}",
                    onClick = {
                        menuExpanded = false
                        onAction(action)
                    },
                )
            }
        }
    }
}

private val VercelProjectAction.icon: ImageVector
    get() = when (this) {
        is VercelProjectAction.OpenWebsite -> Icons.Rounded.Language
        is VercelProjectAction.CopyUrl -> Icons.Rounded.ContentCopy
        is VercelProjectAction.ViewOnVercel -> Icons.AutoMirrored.Rounded.OpenInNew
        VercelProjectAction.ViewAnalytics -> Icons.Rounded.BarChart
    }

/** Breathes beside the name of a project deployed in the last 30 minutes. */
@Composable
private fun FreshDeployDot() {
    Box(
        Modifier
            .size(8.dp)
            .breathing()
            .background(Lines.colors.success, CircleShape)
            .testTag("vercel.project.freshDeploy"),
    )
}
