package com.apoorvdarshan.verceltics.ui.cloudflare.operations.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareRestClient
import com.apoorvdarshan.verceltics.data.cloudflare.operations.pages.CloudflarePagesDeployment
import com.apoorvdarshan.verceltics.data.cloudflare.operations.pages.CloudflarePagesEnvironment
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.cloudflare.CloudflarePagesProjectUi
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionResultBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareConfirmationHost
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareOperationsContext
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareWriteNotice
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.Choice
import com.apoorvdarshan.verceltics.ui.components.lines.ChoiceChips
import com.apoorvdarshan.verceltics.ui.components.lines.DetailHeader
import com.apoorvdarshan.verceltics.ui.components.lines.GroupLoading
import com.apoorvdarshan.verceltics.ui.components.lines.GroupNote
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.RowAction
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.RowMenu
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.StatusText
import com.apoorvdarshan.verceltics.ui.components.lines.ValueRow
import com.apoorvdarshan.verceltics.ui.components.lines.sentenceCase
import com.apoorvdarshan.verceltics.ui.hosting.ProviderListPage
import com.apoorvdarshan.verceltics.ui.theme.Lines

/** Creates the project detail ViewModel for the selected Pages project and renders it. */
@Composable
internal fun CloudflarePagesProjectDetailRoute(
    summary: CloudflarePagesProjectUi,
    client: CloudflareRestClient,
    accountId: String,
    context: CloudflareOperationsContext,
    modifier: Modifier = Modifier,
) {
    val viewModel = viewModel(key = "cloudflare.pages.detail|$accountId|${summary.name}") {
        CloudflarePagesProjectDetailViewModel(client, accountId, summary.name)
    }
    CloudflarePagesRefreshEffect(context.refreshSignal) { viewModel.load() }
    CloudflarePagesProjectDetailScreen(
        viewModel = viewModel,
        summary = summary,
        onOpenOperations = { context.navigate(CloudflarePagesRoutes.operations(accountId, summary.name)) },
        onOpenDeployment = { deployment -> context.navigate(CloudflarePagesRoutes.deployment(accountId, summary.name, deployment)) },
        modifier = modifier,
    )
}

/** iOS `CloudflarePagesProjectDetailView`. */
@Composable
fun CloudflarePagesProjectDetailScreen(
    viewModel: CloudflarePagesProjectDetailViewModel,
    summary: CloudflarePagesProjectUi,
    onOpenOperations: () -> Unit,
    onOpenDeployment: (CloudflarePagesDeployment) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val banner by viewModel.banner.collectAsStateWithLifecycle()
    val working by viewModel.working.collectAsStateWithLifecycle()
    val proAccess = LocalProAccess.current
    val uriHandler = LocalUriHandler.current
    val project = state.project
    val name = project?.name ?: summary.name
    val domains = project?.domains ?: summary.domains
    val subdomain = project?.subdomain ?: summary.subdomain

    ProviderListPage(
        "cloudflare.pages.detail",
        modifier,
        isRefreshing = state.isLoading || state.isRefreshing,
        onRefresh = viewModel::load,
    ) {
        item("hero") {
            val environment = project?.latestDeployment?.environment
            DetailHeader(
                domains.firstOrNull() ?: subdomain ?: "Cloudflare Pages",
                status = environment?.wireValue?.sentenceCase(),
                statusColor = if (environment == CloudflarePagesEnvironment.PRODUCTION) Lines.colors.success else Lines.colors.warning,
                testTag = "cloudflare.pages.hero",
            ) {
                (domains.firstOrNull() ?: subdomain)?.let { host ->
                    SecondaryButton("Open site", onClick = { uriHandler.openPagesUrl(host) })
                }
                SecondaryButton(
                    "Dashboard",
                    onClick = { uriHandler.openPagesUrl("https://dash.cloudflare.com/${viewModel.accountId}/pages/view/$name") },
                )
            }
        }
        state.projectError?.let { error ->
            item("project-error") {
                Banner(
                    "$error Showing the last successful project details.",
                    title = "Project refresh failed",
                    actionText = "Try again",
                    onAction = viewModel::load,
                )
            }
        }
        item("project") {
            RowSection("Project") {
                ValueRow("Project ID", project?.id ?: summary.id, isCode = true, isCopyable = true)
                ValueRow("Production branch", project?.productionBranch ?: summary.productionBranch ?: "Not set")
                ValueRow("Functions", if (project?.usesFunctions == true) "Enabled" else "Not detected")
                project?.framework?.takeIf(String::isNotEmpty)?.let { framework ->
                    ValueRow("Framework", listOfNotNull(framework, project.frameworkVersion).joinToString(" "))
                }
                ValueRow("Domains", domains.joinToString(", ").ifEmpty { "None" })
            }
        }
        item("operations") {
            RowGroup {
                GroupRow(
                    "Pages operations",
                    subtitle = "Domains, builds, bindings, deployments and project settings",
                    showsChevron = true,
                    testTag = "cloudflare.pages.openOperations",
                    onClick = onOpenOperations,
                )
            }
        }
        item("write-notice") { CloudflareWriteNotice() }
        banner?.let { item("banner") { CloudflareActionResultBanner(it, onDismiss = viewModel::dismissBanner) } }
        item("deployments") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle("Deployments", Modifier.padding(top = 18.dp), count = state.deployments.size.takeIf { it > 0 }?.toString())
                ChoiceChips(
                    choices = listOf(null, CloudflarePagesEnvironment.PRODUCTION, CloudflarePagesEnvironment.PREVIEW).map {
                        val label = it?.label ?: "All"
                        Choice(it, label, testTag = "cloudflare.pages.deploymentFilter.$label")
                    },
                    selected = state.environmentFilter,
                    onSelected = viewModel::selectEnvironment,
                )
                state.deploymentsError?.takeIf { state.deployments.isNotEmpty() }?.let { error ->
                    Banner(
                        "$error Showing the last successful result.",
                        title = "Deployment refresh failed",
                        actionText = "Try again",
                        onAction = viewModel::load,
                    )
                }
                RowGroup(testTag = "cloudflare.pages.deployments") {
                    when {
                        state.isLoading || (!state.hasLoadedDeployments && state.deploymentsError == null) -> GroupLoading("Loading deployments")
                        state.deploymentsError != null && state.deployments.isEmpty() -> GroupNote("Deployments unavailable", state.deploymentsError)
                        state.deployments.isEmpty() -> GroupNote("No deployments", "This Pages project has no deployments.")
                        else -> state.deployments.forEach { deployment ->
                            CloudflarePagesDeploymentRow(
                                deployment = deployment,
                                isWorking = deployment.id in working,
                                onOpen = { onOpenDeployment(deployment) },
                                onOpenUrl = { uriHandler.openPagesUrl(deployment.url) },
                                onRetry = { proAccess.requestPro { viewModel.requestRetry(deployment) } },
                                onRollback = { proAccess.requestPro { viewModel.requestRollback(deployment) } },
                                onDelete = { proAccess.requestPro { viewModel.requestDelete(deployment) } },
                            )
                        }
                    }
                }
            }
        }
    }
    CloudflareConfirmationHost(viewModel)
}

@Composable
internal fun CloudflarePagesDeploymentRow(
    deployment: CloudflarePagesDeployment,
    isWorking: Boolean,
    onOpen: () -> Unit,
    onOpenUrl: () -> Unit,
    onRetry: () -> Unit,
    onRollback: () -> Unit,
    onDelete: () -> Unit,
) {
    val tag = "cloudflare.pages.deployment.${deployment.id}"
    GroupRow(
        deployment.displayId,
        subtitle = deployment.url ?: deployment.aliases.firstOrNull() ?: deployment.environment?.wireValue ?: "Deployment",
        isCode = true,
        subtitleLines = 1,
        onClick = onOpen,
        testTag = tag,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val environment = if (deployment.isSkipped == true) "Skipped" else deployment.environment?.wireValue?.sentenceCase()
                environment?.let { StatusText(it, CloudflarePagesColors.deployment(deployment)) }
                RowMenu(
                    contentDescription = "Actions for deployment ${deployment.displayId}",
                    actions = listOfNotNull(
                        deployment.url?.let { RowAction("Open deployment", Icons.Rounded.ArrowOutward, onClick = onOpenUrl) },
                        RowAction("Retry deployment", Icons.Rounded.Replay, testTag = "$tag.retry", onClick = onRetry),
                        RowAction("Roll back production", Icons.AutoMirrored.Rounded.Undo, testTag = "$tag.rollback", onClick = onRollback),
                        RowAction("Delete deployment", Icons.Rounded.Delete, isDestructive = true, testTag = "$tag.delete", onClick = onDelete),
                    ),
                    isWorking = isWorking,
                    testTag = "$tag.menu",
                )
            }
        },
    )
}

/** Runs [onRefresh] each time the Cloudflare top-bar refresh fires after this screen appeared. */
@Composable
internal fun CloudflarePagesRefreshEffect(signal: Int, onRefresh: () -> Unit) {
    var handled by rememberSaveable { mutableIntStateOf(signal) }
    val latest by rememberUpdatedState(onRefresh)
    LaunchedEffect(signal) {
        if (signal != handled) {
            handled = signal
            latest()
        }
    }
}
