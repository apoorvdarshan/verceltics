package com.apoorvdarshan.verceltics.ui.vercel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.ui.VercelDeploymentDetailUiState
import com.apoorvdarshan.verceltics.ui.VercelDeploymentUi
import com.apoorvdarshan.verceltics.ui.VercelProjectUi
import com.apoorvdarshan.verceltics.ui.components.AppPullToRefresh
import com.apoorvdarshan.verceltics.ui.components.AppToolbar
import com.apoorvdarshan.verceltics.ui.components.BackAction
import com.apoorvdarshan.verceltics.ui.components.RefreshAction
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.ButtonPair
import com.apoorvdarshan.verceltics.ui.components.lines.DetailRow
import com.apoorvdarshan.verceltics.ui.components.lines.FilledGroup
import com.apoorvdarshan.verceltics.ui.components.lines.GroupItems
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRail
import com.apoorvdarshan.verceltics.ui.components.lines.LogRailRow
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.Rail
import com.apoorvdarshan.verceltics.ui.components.lines.RailPosition
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SectionGap
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.color
import com.apoorvdarshan.verceltics.ui.components.lines.sentenceCase
import com.apoorvdarshan.verceltics.ui.theme.Lines
import java.text.DateFormat
import java.util.Date

/** Maximum build events rendered, matching iOS. */
const val VERCEL_MAX_RENDERED_EVENTS: Int = 80

/**
 * One deployment (iOS `DeploymentDetailView`), in the order people ask: did it work, what was it,
 * when. Then its details and the newest build events, with a banner when a refresh fails over
 * cached events.
 *
 * Pull down to reload the events (iOS `.refreshable`). Regular-width windows center the page at
 * 920dp and put the details beside the events when both columns fit; phones stack them.
 */
@Composable
fun VercelDeploymentDetailScreen(
    project: VercelProjectUi,
    deployment: VercelDeploymentUi,
    state: VercelDeploymentDetailUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val timeFormat = remember { DateFormat.getTimeInstance(DateFormat.MEDIUM) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("workspace.hosting.deployment"),
    ) {
        AppToolbar(
            title = project.name,
            leading = {
                BackAction(
                    onBack,
                    testTag = "workspace.hosting.deployment.back",
                    contentDescription = "Back to ${project.name} analytics",
                )
            },
            trailing = {
                RefreshAction(
                    isWorking = state.isLoading,
                    onClick = onRefresh,
                    contentDescription = "Refresh build events",
                    workingDescription = "Refreshing build events",
                    testTag = "workspace.hosting.deployment.refresh",
                )
            },
        )
        AppPullToRefresh(
            isRefreshing = state.isLoading,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            testTag = "workspace.hosting.deployment.pullToRefresh",
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val metrics = VercelLayout.page(
                    availableWidthDp = maxWidth.value,
                    windowWidthDp = vercelWindowWidthDp(),
                    compactPaddingDp = 20f,
                    maxContentWidthDp = VercelLayout.DETAIL_MAX_WIDTH_DP,
                )
                val twoColumns = VercelLayout.deploymentUsesTwoColumns(metrics)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("workspace.hosting.deployment.list")
                        .semantics { stateDescription = if (twoColumns) "Two columns" else "One column" },
                    contentPadding = PaddingValues(
                        start = metrics.horizontalPadding,
                        top = 10.dp,
                        end = metrics.horizontalPadding,
                        bottom = 40.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(SectionGap),
                ) {
                    item(key = "header") { DeploymentHeader(deployment, onOpenUrl) }
                    if (twoColumns) {
                        // iOS regular width: a fixed details column beside the build events.
                        item(key = "columns") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("workspace.hosting.deployment.columns"),
                                horizontalArrangement = Arrangement.spacedBy(40.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                DeploymentDetails(
                                    deployment = deployment,
                                    modifier = Modifier.width(VercelLayout.DEPLOYMENT_DETAILS_WIDTH_DP.dp),
                                )
                                DeploymentEvents(
                                    state = state,
                                    timeFormat = timeFormat,
                                    onRefresh = onRefresh,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    } else {
                        item(key = "details") { DeploymentDetails(deployment) }
                        item(key = "events-header") {
                            DeploymentEvents(state = state, timeFormat = timeFormat, onRefresh = onRefresh)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeploymentHeader(deployment: VercelDeploymentUi, onOpenUrl: (String) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val tone = vercelStatusTone(deployment.state).lines
    Column(Modifier.testTag("workspace.hosting.deployment.header")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(Modifier.size(Rail.DotSize).background(tone.color, CircleShape))
            Text(
                vercelStateText(deployment.state),
                style = Lines.type.rowTitle,
                color = if (tone == StatusTone.DANGER || tone == StatusTone.WARNING) tone.color else Lines.colors.textPrimary,
            )
        }
        Text(
            deployment.title,
            modifier = Modifier.padding(top = 10.dp).semantics { heading() },
            style = Lines.type.title,
            color = Lines.colors.textPrimary,
        )
        val locale = LocalLocale.current.platformLocale
        Text(
            listOfNotNull(
                deployment.target.sentenceCase(),
                deployment.createdAtMillis?.let { created ->
                    vercelRelativeTime(created).replaceFirstChar { it.lowercase(locale) }
                },
            ).joinToString(", "),
            modifier = Modifier.padding(top = 6.dp),
            style = Lines.type.body,
            color = Lines.colors.textSecondary,
        )
        val website = vercelWebsiteUrl(deployment.url)
        val inspector = vercelInspectorUrl(deployment.inspectorUrl)
        if (website != null || inspector != null) {
            ButtonPair(Modifier.padding(top = 22.dp).widthIn(max = 460.dp)) { buttonModifier ->
                website?.let {
                    PrimaryButton(
                        "Open website",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onOpenUrl(it)
                        },
                        modifier = buttonModifier,
                        testTag = "workspace.hosting.deployment.open",
                    )
                }
                inspector?.let {
                    SecondaryButton(
                        "Inspect",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onOpenUrl(it)
                        },
                        modifier = buttonModifier.heightIn(min = 52.dp),
                        testTag = "workspace.hosting.deployment.inspect",
                    )
                }
            }
        }
    }
}

@Composable
private fun DeploymentDetails(deployment: VercelDeploymentUi, modifier: Modifier = Modifier) {
    val rows = listOfNotNull(
        "Target" to deployment.target.sentenceCase(),
        deployment.branch?.let { "Branch" to it },
        shortVercelSha(deployment.commitSha, length = 12)?.let { COMMIT_LABEL to it },
        deployment.repository?.let { "Repository" to it },
        deployment.creator?.let { "Creator" to it },
        deployment.url?.let { "Address" to it },
    )
    Column(modifier.testTag("workspace.hosting.deployment.details")) {
        SectionTitle("Details")
        FilledGroup {
            GroupItems(rows) { (label, value) ->
                DetailRow(label, value, valueStyle = if (label == COMMIT_LABEL) Lines.type.code else Lines.type.body)
            }
        }
    }
}

private const val COMMIT_LABEL = "Commit"

@Composable
private fun DeploymentEvents(
    state: VercelDeploymentDetailUiState,
    timeFormat: DateFormat,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.testTag("workspace.hosting.deployment.events")) {
        SectionTitle("Build events")
        when {
            state.isLoading && !state.hasLoaded -> LoadingRail(rows = 3, contentDescription = "Loading events")

            state.error != null && !state.hasLoaded -> Banner(
                title = "Couldn’t load build events",
                message = state.error,
                actionText = "Try again",
                onAction = onRefresh,
                testTag = "workspace.hosting.deployment.events.error",
            )

            else -> {
                if (state.error != null) {
                    Banner(
                        title = "Event refresh failed",
                        message = "${state.error} These are the events that loaded last.",
                        actionText = "Try again",
                        onAction = onRefresh,
                        modifier = Modifier.padding(bottom = 20.dp),
                        testTag = "workspace.hosting.deployment.events.retry",
                    )
                }
                if (state.events.isEmpty()) {
                    Text("No build events returned", style = Lines.type.supporting, color = Lines.colors.textSecondary)
                }
                val events = state.events.take(VERCEL_MAX_RENDERED_EVENTS)
                events.forEachIndexed { index, event ->
                    LogRailRow(
                        position = RailPosition.of(index, events.size),
                        title = event.type.sentenceCase(),
                        time = timeFormat.format(Date(event.createdAtMillis)),
                        message = event.message,
                        tone = vercelEventTone(event.type, event.statusCode).lines,
                        modifier = Modifier.testTag("workspace.hosting.deployment.event"),
                    )
                }
            }
        }
    }
}
