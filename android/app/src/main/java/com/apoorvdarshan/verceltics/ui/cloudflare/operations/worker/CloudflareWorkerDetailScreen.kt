package com.apoorvdarshan.verceltics.ui.cloudflare.operations.worker

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apoorvdarshan.verceltics.data.cloudflare.operations.worker.CloudflareWorkerDeploymentInfo
import com.apoorvdarshan.verceltics.data.cloudflare.operations.worker.titleCased
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.cloudflare.CloudflareWorkerUi
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionResultBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareConfirmationHost
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareWriteNotice
import com.apoorvdarshan.verceltics.ui.components.lines.DetailHeader
import com.apoorvdarshan.verceltics.ui.components.lines.GroupBlock
import com.apoorvdarshan.verceltics.ui.components.lines.GroupLoading
import com.apoorvdarshan.verceltics.ui.components.lines.GroupNote
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.RowIconAction
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.ValueRow
import com.apoorvdarshan.verceltics.ui.hosting.ProviderListPage
import com.apoorvdarshan.verceltics.ui.theme.Lines

/** Port of iOS `CloudflareWorkerDetailView`. */
@Composable
fun CloudflareWorkerDetailScreen(
    viewModel: CloudflareWorkerDetailViewModel,
    fallback: CloudflareWorkerUi,
    refreshSignal: Int,
    onOpenOperations: () -> Unit,
    onWorkerDeleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val banner by viewModel.banner.collectAsStateWithLifecycle()
    val working by viewModel.working.collectAsStateWithLifecycle()
    val proAccess = LocalProAccess.current
    val uriHandler = LocalUriHandler.current
    val deleted by rememberUpdatedState(onWorkerDeleted)
    LaunchedEffect(state.didDeleteWorker) { if (state.didDeleteWorker) deleted() }
    CloudflareWorkerRefreshEffect(refreshSignal) { viewModel.load(forceRefresh = true) }
    CloudflareConfirmationHost(viewModel)

    val worker = state.worker
    val scriptName = viewModel.scriptName
    val hasModules = worker?.hasModules ?: fallback.hasModules
    val routes = worker?.routes.orEmpty()

    ProviderListPage(
        "cloudflare.workerDetail",
        modifier,
        isRefreshing = state.isLoading || state.isRefreshing,
        onRefresh = { viewModel.load(forceRefresh = true) },
    ) {
        item("hero") {
            DetailHeader(
                if (hasModules == true) "Modules Worker" else "Service Worker",
                status = "Deployed",
                statusColor = Lines.colors.success,
                testTag = "cloudflare.worker.hero",
            ) {
                routes.firstOrNull()?.let { workerUrl(it.pattern) }?.let { url ->
                    SecondaryButton(
                        "Open route",
                        onClick = { runCatching { uriHandler.openUri(url) } },
                        testTag = "cloudflare.worker.openRoute",
                    )
                }
                SecondaryButton(
                    "Dashboard",
                    onClick = {
                        runCatching {
                            uriHandler.openUri("https://dash.cloudflare.com/${viewModel.accountId}/workers/services/view/$scriptName/production")
                        }
                    },
                    testTag = "cloudflare.worker.dashboard",
                )
            }
        }
        state.workerError?.let { error ->
            item("worker-error") { CloudflareActionResultBanner(CloudflareActionBanner(error, isError = true)) }
        }
        item("runtime") {
            RowSection("Runtime", testTag = "cloudflare.worker.runtime") {
                ValueRow("Compatibility date", worker?.compatibilityDate ?: fallback.compatibilityDate ?: "Default")
                ValueRow("Format", if (hasModules == true) "ES modules" else "Service Worker")
                ValueRow(
                    "Static assets",
                    if ((worker?.hasAssets ?: fallback.hasAssets) == true) "Included" else "None detected",
                )
                ValueRow("Usage model", worker?.usageModel?.titleCased() ?: "Account default")
                worker?.compatibilityFlags?.takeIf { it.isNotEmpty() }?.let {
                    ValueRow("Compatibility flags", it.joinToString(", "))
                }
                (worker?.handlers ?: fallback.handlers).takeIf { it.isNotEmpty() }?.let {
                    ValueRow("Handlers", it.joinToString(", "))
                }
            }
        }
        item("operations-link") {
            RowGroup {
                GroupRow(
                    "Worker operations",
                    subtitle = "Versions, live logs, secrets, cron, domains and settings",
                    showsChevron = true,
                    testTag = "cloudflare.worker.operations",
                    onClick = onOpenOperations,
                )
            }
        }
        item("routes") {
            RowSection("Routes", count = routes.size, testTag = "cloudflare.worker.routes") {
                if (routes.isEmpty()) {
                    GroupNote("No routes returned", "The Worker may use a workers.dev domain or custom domain instead.")
                } else {
                    routes.forEach { route ->
                        val url = workerUrl(route.pattern)
                        GroupRow(
                            route.pattern,
                            subtitle = route.script ?: "Worker route",
                            trailing = if (url == null) {
                                null
                            } else {
                                {
                                    RowIconAction(
                                        Icons.Rounded.ArrowOutward,
                                        "Open ${route.pattern}",
                                        onClick = { runCatching { uriHandler.openUri(url) } },
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
        item("write-notice") { CloudflareWriteNotice() }
        banner?.let { current ->
            item("banner") { CloudflareActionResultBanner(current, onDismiss = viewModel::dismissBanner) }
        }
        item("deployments") {
            RowSection("Deployments", count = state.deployments.size, testTag = "cloudflare.worker.deployments") {
                when {
                    state.isLoading -> GroupLoading("Loading deployments")
                    state.deploymentsError != null && state.deployments.isEmpty() -> GroupNote("Deployments unavailable", state.deploymentsError.orEmpty())
                    state.deployments.isEmpty() -> GroupNote("No deployments", "Cloudflare did not return deployment history for this Worker.")
                    else -> state.deployments.forEach { deployment ->
                        DeploymentRow(
                            deployment = deployment,
                            working = deployment.id in working,
                            onDelete = { proAccess.requestPro { viewModel.requestDeleteDeployment(deployment) } },
                        )
                    }
                }
            }
        }
        item("danger") {
            RowGroup(testTag = "cloudflare.worker.danger") {
                GroupBlock {
                    Text(
                        "Deleting the Worker removes the script from Cloudflare and stops traffic routed to it.",
                        style = Lines.type.supporting,
                        color = Lines.colors.textSecondary,
                    )
                    SecondaryButton(
                        "Delete Worker",
                        onClick = { proAccess.requestPro(viewModel::requestDeleteWorker) },
                        isBusy = scriptName in working,
                        isDestructive = true,
                        testTag = "cloudflare.worker.delete",
                    )
                }
            }
        }
    }
}

@Composable
private fun DeploymentRow(deployment: CloudflareWorkerDeploymentInfo, working: Boolean, onDelete: () -> Unit) {
    val tag = "cloudflare.worker.deployment.${deployment.id}"
    GroupRow(
        deployment.id.take(14),
        subtitle = deploymentSubtitle(deployment),
        isCode = true,
        subtitleLines = 2,
        testTag = tag,
        trailing = {
            RowIconAction(
                Icons.Rounded.Delete,
                "Delete deployment",
                onClick = onDelete,
                isWorking = working,
                color = Lines.colors.danger,
                testTag = "$tag.delete",
            )
        },
    )
}

/** iOS `deploymentSubtitle`. */
internal fun deploymentSubtitle(deployment: CloudflareWorkerDeploymentInfo): String = buildList {
    deployment.source?.takeIf(String::isNotEmpty)?.let { add(it.titleCased()) }
    deployment.strategy?.takeIf(String::isNotEmpty)?.let { add(it.titleCased()) }
    if (deployment.versions.isNotEmpty()) add("${deployment.versions.size} versions")
    deployment.authorEmail?.takeIf(String::isNotEmpty)?.let(::add)
}.joinToString(", ").ifEmpty { "Worker deployment" }

/** iOS `workerURL(from:)`: strips wildcards and slashes and defaults to HTTPS. */
internal fun workerUrl(pattern: String): String? {
    val normalized = pattern.replace("*", "").trim('/')
    if (normalized.isEmpty()) return null
    return if (normalized.startsWith("http")) normalized else "https://$normalized"
}

/** Runs [onRefresh] when the Cloudflare top-bar refresh fires after this screen appeared. */
@Composable
internal fun CloudflareWorkerRefreshEffect(signal: Int, onRefresh: () -> Unit) {
    var handled by rememberSaveable { mutableIntStateOf(signal) }
    val latest by rememberUpdatedState(onRefresh)
    LaunchedEffect(signal) {
        if (signal != handled) {
            handled = signal
            latest()
        }
    }
}
