package com.apoorvdarshan.verceltics.ui.cloudflare.operations.pages

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareDates
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareRestClient
import com.apoorvdarshan.verceltics.data.cloudflare.operations.pages.CloudflarePagesApi
import com.apoorvdarshan.verceltics.data.cloudflare.operations.pages.CloudflarePagesDeployment
import com.apoorvdarshan.verceltics.data.cloudflare.operations.pages.CloudflarePagesDeploymentLog
import com.apoorvdarshan.verceltics.data.cloudflare.operations.pages.CloudflarePagesStage
import com.apoorvdarshan.verceltics.data.registrar.RegistrarValues.date
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionResultBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareConfirmationHost
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareOperationsContext
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareOperationsViewModel
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareWriteNotice
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.cloudflareUserMessage
import com.apoorvdarshan.verceltics.ui.components.lines.DetailHeader
import com.apoorvdarshan.verceltics.ui.components.lines.GroupBlock
import com.apoorvdarshan.verceltics.ui.components.lines.GroupLoading
import com.apoorvdarshan.verceltics.ui.components.lines.GroupNote
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRail
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.StatusText
import com.apoorvdarshan.verceltics.ui.components.lines.ValueRow
import com.apoorvdarshan.verceltics.ui.components.lines.sentenceCase
import com.apoorvdarshan.verceltics.ui.hosting.ProviderListPage
import com.apoorvdarshan.verceltics.ui.theme.Lines
import java.time.Duration
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CloudflarePagesDeploymentDetailState(
    val deployment: CloudflarePagesDeployment? = null,
    val logs: List<CloudflarePagesDeploymentLog> = emptyList(),
    val isLoading: Boolean = true,
    /** A reload over an already loaded deployment (pull-to-refresh / toolbar refresh). */
    val isRefreshing: Boolean = false,
    val detailError: String? = null,
    val logsError: String? = null,
    val deleted: Boolean = false,
)

/** iOS `CloudflarePagesDeploymentDetailViewModel`, plus the deployment actions iOS offers in the list. */
class CloudflarePagesDeploymentDetailViewModel(
    private val api: CloudflarePagesApi,
    val accountId: String,
    val projectName: String,
    val deploymentId: String,
) : CloudflareOperationsViewModel() {
    private val _state = MutableStateFlow(CloudflarePagesDeploymentDetailState())
    val state: StateFlow<CloudflarePagesDeploymentDetailState> = _state.asStateFlow()
    private var loadJob: Job? = null

    init {
        load()
    }

    fun load() {
        loadJob?.cancel()
        _state.update {
            it.copy(isLoading = it.deployment == null, isRefreshing = it.deployment != null, detailError = null, logsError = null)
        }
        loadJob = viewModelScope.launch {
            val (detail, logs) = coroutineScope {
                val detail = async { capture { api.fetchDeployment(accountId, projectName, deploymentId) } }
                val logs = async { capture { api.fetchDeploymentLogs(accountId, projectName, deploymentId) } }
                detail.await() to logs.await()
            }
            _state.update { current ->
                current.copy(
                    deployment = detail.getOrNull() ?: current.deployment,
                    detailError = detail.exceptionOrNull()?.let(::cloudflareUserMessage),
                    logs = logs.getOrNull() ?: current.logs,
                    logsError = logs.exceptionOrNull()?.let(::cloudflareUserMessage),
                    isLoading = false,
                    isRefreshing = false,
                )
            }
        }
    }

    fun requestRetry() {
        val deployment = _state.value.deployment ?: return
        requestConfirmation(CloudflarePagesPrompts.retry(projectName, deployment)) { confirmation ->
            api.retryDeployment(accountId, projectName, deployment.id, confirmation)
            showSuccess("Deployment retry started.")
            load()
        }
    }

    fun requestRollback() {
        val deployment = _state.value.deployment ?: return
        requestConfirmation(CloudflarePagesPrompts.rollback(projectName, deployment)) { confirmation ->
            api.rollbackDeployment(accountId, projectName, deployment.id, confirmation)
            showSuccess("Production rollback started.")
            load()
        }
    }

    fun requestDelete() {
        val deployment = _state.value.deployment ?: return
        requestConfirmation(CloudflarePagesPrompts.deleteDeployment(projectName, deployment)) { confirmation ->
            api.deleteDeployment(accountId, projectName, deployment.id, confirmation)
            showSuccess("Deployment deleted.")
            _state.update { it.copy(deleted = true) }
        }
    }

    private suspend fun <T> capture(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Result.failure(error)
    }
}

@Composable
internal fun CloudflarePagesDeploymentDetailRoute(
    client: CloudflareRestClient,
    accountId: String,
    projectName: String,
    deploymentId: String,
    context: CloudflareOperationsContext,
    modifier: Modifier = Modifier,
) {
    val viewModel = viewModel(key = "cloudflare.pages.deployment|$accountId|$projectName|$deploymentId") {
        CloudflarePagesDeploymentDetailViewModel(CloudflarePagesApi(client), accountId, projectName, deploymentId)
    }
    CloudflarePagesRefreshEffect(context.refreshSignal) { viewModel.load() }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val close by rememberUpdatedState(context::close)
    LaunchedEffect(state.deleted) { if (state.deleted) close() }
    CloudflarePagesDeploymentDetailScreen(viewModel, modifier)
}

/** iOS `CloudflarePagesDeploymentDetailView`: identity, source, stages, configuration and logs. */
@Composable
fun CloudflarePagesDeploymentDetailScreen(viewModel: CloudflarePagesDeploymentDetailViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val banner by viewModel.banner.collectAsStateWithLifecycle()
    val working by viewModel.working.collectAsStateWithLifecycle()
    val proAccess = LocalProAccess.current
    val uriHandler = LocalUriHandler.current
    val item = state.deployment

    ProviderListPage(
        "cloudflare.pages.deploymentDetail",
        modifier,
        isRefreshing = state.isLoading || state.isRefreshing,
        onRefresh = viewModel::load,
    ) {
        if (item == null) {
            item("loading") {
                if (state.isLoading) {
                    LoadingRail(rows = 3, contentDescription = "Loading deployment")
                } else {
                    RowGroup {
                        GroupNote("Deployment unavailable", state.detailError ?: "Cloudflare did not return this deployment.")
                    }
                }
            }
            return@ProviderListPage
        }
        item("hero") {
            val color = CloudflarePagesColors.stage(item.displayStatus)
            DetailHeader(
                item.branch ?: item.url ?: viewModel.projectName,
                status = item.displayStatus.sentenceCase(),
                statusColor = color,
                testTag = "cloudflare.pages.deploymentHero",
            ) {
                item.url?.let { url ->
                    SecondaryButton("Open deployment", onClick = { uriHandler.openPagesUrl(url) })
                }
                val busy = item.id in working
                SecondaryButton(
                    "Retry",
                    onClick = { proAccess.requestPro(viewModel::requestRetry) },
                    isBusy = busy,
                    testTag = "cloudflare.pages.deploymentDetail.retry",
                )
                SecondaryButton(
                    "Roll back",
                    onClick = { proAccess.requestPro(viewModel::requestRollback) },
                    enabled = !busy,
                    isDestructive = true,
                    testTag = "cloudflare.pages.deploymentDetail.rollback",
                )
                SecondaryButton(
                    "Delete",
                    onClick = { proAccess.requestPro(viewModel::requestDelete) },
                    enabled = !busy,
                    isDestructive = true,
                    testTag = "cloudflare.pages.deploymentDetail.delete",
                )
            }
        }
        item("write-notice") { CloudflareWriteNotice() }
        banner?.let { item("banner") { CloudflareActionResultBanner(it, onDismiss = viewModel::dismissBanner) } }
        item("identity") {
            RowSection("Deployment") {
                ValueRow("Deployment ID", item.id, isCode = true, isCopyable = true)
                ValueRow("Project", item.projectName ?: viewModel.projectName)
                ValueRow("Environment", CloudflarePagesText.environmentLabel(item.environment))
                ValueRow("URL", item.url ?: "Not returned", isCopyable = item.url != null)
                ValueRow("Aliases", item.aliases.joinToString(", ").ifEmpty { "None" })
                ValueRow("Functions", if (item.usesFunctions == true) "Used" else "Not detected")
                ValueRow("Created", CloudflarePagesText.date(item.createdDate, "Not returned"))
                ValueRow("Modified", CloudflarePagesText.date(item.modifiedDate, "Not returned"))
                state.detailError?.let { ValueRow("Refresh warning", it) }
            }
        }
        item("source") {
            RowSection("Source") {
                ValueRow("Trigger", item.triggerType ?: "Unknown")
                ValueRow("Branch", item.branch ?: "Not returned")
                ValueRow("Commit", item.commitHash ?: "Not returned", isCode = true)
                ValueRow("Message", item.commitMessage ?: "Not returned")
                ValueRow("Dirty working tree", if (item.commitDirty == true) "Yes" else "No")
            }
        }
        item("stages") {
            val stages = item.stages.ifEmpty { listOfNotNull(item.latestStage) }
            RowSection("Build stages", count = stages.size, testTag = "cloudflare.pages.stages") {
                if (stages.isEmpty()) {
                    GroupNote("No stages returned", "Cloudflare did not include build-stage history for this deployment.")
                } else {
                    stages.forEachIndexed { index, stage ->
                        val color = CloudflarePagesColors.stage(stage.status)
                        GroupRow(
                            stage.name?.let(CloudflarePagesText::capitalized) ?: "Stage ${index + 1}",
                            subtitle = stageTime(stage),
                            trailing = {
                                StatusText((stage.status ?: "unknown").sentenceCase(), color)
                            },
                        )
                    }
                }
            }
        }
        item("configuration") {
            val config = item.buildConfig
            RowSection("Build configuration") {
                ValueRow("Build command", config?.buildCommand ?: "Not set", isCode = true)
                ValueRow("Destination", config?.destinationDirectory ?: "Not set")
                ValueRow("Root directory", config?.rootDirectory ?: "Not set")
                ValueRow("Build cache", if (config?.buildCaching == true) "Enabled" else "Off")
                ValueRow("Web Analytics tag", config?.webAnalyticsTag ?: "Not set")
                ValueRow("Environment keys", item.environmentVariableNames.joinToString(", ").ifEmpty { "None returned" })
            }
        }
        item("logs") {
            RowSection("Deployment logs", count = state.logs.size, testTag = "cloudflare.pages.logs") {
                when {
                    state.isLoading && state.logs.isEmpty() -> GroupLoading("Loading logs")
                    state.logsError != null && state.logs.isEmpty() ->
                        GroupNote("Logs unavailable", requireNotNull(state.logsError))
                    state.logs.isEmpty() -> GroupNote("No logs returned", "This deployment has no build-history logs available.")
                    else -> {
                        state.logsError?.let {
                            ValueRow("Refresh warning", "$it Showing cached logs.")
                        }
                        GroupBlock(spacing = 10.dp) {
                            state.logs.forEach { log ->
                                Column {
                                    log.date?.let { date ->
                                        Text(
                                            LOG_TIME.withZone(ZoneId.systemDefault()).format(date),
                                            style = Lines.type.small,
                                            color = Lines.colors.textTertiary,
                                        )
                                    }
                                    SelectionContainer { Text(log.line, style = Lines.type.code, color = Lines.colors.textPrimary) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    CloudflareConfirmationHost(viewModel)
}

private val LOG_TIME: DateTimeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.MEDIUM)

/** iOS `stageTime`: duration when both ends are known, otherwise the start time. */
internal fun stageTime(stage: CloudflarePagesStage): String? {
    val start = CloudflareDates.parse(stage.startedOn)
    val end = CloudflareDates.parse(stage.endedOn)
    if (start != null && end != null) {
        val seconds = Duration.between(start, end).seconds.coerceAtLeast(0)
        val minutes = seconds / 60
        val remainder = seconds % 60
        return if (minutes > 0) "${minutes}m ${remainder}s" else "${remainder}s"
    }
    return start?.let { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withZone(ZoneId.systemDefault()).format(it) }
}
