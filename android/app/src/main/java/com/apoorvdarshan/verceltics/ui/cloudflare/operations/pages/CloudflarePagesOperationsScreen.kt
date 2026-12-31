package com.apoorvdarshan.verceltics.ui.cloudflare.operations.pages

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareRestClient
import com.apoorvdarshan.verceltics.data.cloudflare.operations.pages.CloudflarePagesApi
import com.apoorvdarshan.verceltics.data.cloudflare.operations.pages.CloudflarePagesCustomDomain
import com.apoorvdarshan.verceltics.data.cloudflare.operations.pages.CloudflarePagesDeploymentConfiguration
import com.apoorvdarshan.verceltics.data.cloudflare.operations.pages.CloudflarePagesDirectUploadContract
import com.apoorvdarshan.verceltics.data.cloudflare.operations.pages.CloudflarePagesEnvironment
import com.apoorvdarshan.verceltics.data.cloudflare.operations.pages.CloudflarePagesProjectDetail
import com.apoorvdarshan.verceltics.data.cloudflare.operations.pages.CloudflarePagesProjectEditDraft
import com.apoorvdarshan.verceltics.data.registrar.RegistrarValues.date
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionResultBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareConfirmationHost
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareOperationsContext
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareWriteNotice
import com.apoorvdarshan.verceltics.ui.components.lines.ActionFlow
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.Choice
import com.apoorvdarshan.verceltics.ui.components.lines.ChoiceChips
import com.apoorvdarshan.verceltics.ui.components.lines.DetailHeader
import com.apoorvdarshan.verceltics.ui.components.lines.EmptyState
import com.apoorvdarshan.verceltics.ui.components.lines.FilledLine
import com.apoorvdarshan.verceltics.ui.components.lines.GroupBlock
import com.apoorvdarshan.verceltics.ui.components.lines.GroupHeading
import com.apoorvdarshan.verceltics.ui.components.lines.GroupNote
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.LineProgress
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRail
import com.apoorvdarshan.verceltics.ui.components.lines.RowAction
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.RowMenu
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.StatusText
import com.apoorvdarshan.verceltics.ui.components.lines.Tag
import com.apoorvdarshan.verceltics.ui.components.lines.ValueRow
import com.apoorvdarshan.verceltics.ui.components.lines.sentenceCase
import com.apoorvdarshan.verceltics.ui.hosting.ProviderListPage
import com.apoorvdarshan.verceltics.ui.theme.Lines
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun CloudflarePagesOperationsRoute(
    client: CloudflareRestClient,
    accountId: String,
    projectName: String,
    context: CloudflareOperationsContext,
    modifier: Modifier = Modifier,
) {
    val viewModel = viewModel(key = "cloudflare.pages.operations|$accountId|$projectName") {
        CloudflarePagesOperationsViewModel(CloudflarePagesApi(client), accountId, projectName)
    }
    CloudflarePagesRefreshEffect(context.refreshSignal) { viewModel.load() }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val latestContext by rememberUpdatedState(context)
    LaunchedEffect(state.didDeleteProject) {
        if (state.didDeleteProject) {
            latestContext.inventoryChanged()
            latestContext.closeResource()
        }
    }
    val appContext = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val chosen = runCatching {
                withContext(Dispatchers.IO) {
                    val folder = CloudflarePagesDocumentTreeFolder(appContext.contentResolver, uri)
                    folder to folder.displayName
                }
            }.getOrNull()
            if (chosen == null) {
                viewModel.closeUpload()
            } else {
                viewModel.requestUpload(chosen.first, chosen.second)
            }
        }
    }
    CloudflarePagesOperationsScreen(
        viewModel = viewModel,
        onChooseFolder = { if (viewModel.validateUploadDraft()) folderPicker.launch(null) },
        modifier = modifier,
    )
}

/** iOS `CloudflarePagesOperationsView`. [onChooseFolder] opens the Storage Access Framework folder picker. */
@Composable
fun CloudflarePagesOperationsScreen(
    viewModel: CloudflarePagesOperationsViewModel,
    onChooseFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val banner by viewModel.banner.collectAsStateWithLifecycle()
    val working by viewModel.working.collectAsStateWithLifecycle()
    val proAccess = LocalProAccess.current
    val uriHandler = LocalUriHandler.current
    val project = state.project
    val isWorking = working.isNotEmpty()

    ProviderListPage(
        "cloudflare.pages.operations",
        modifier,
        isRefreshing = state.isLoading || state.isRefreshing,
        onRefresh = viewModel::load,
    ) {
        when {
            state.isLoading && project == null -> item("loading") { LoadingRail(rows = 3, contentDescription = "Loading Pages project") }
            project == null -> item("error") {
                EmptyState(
                    "Pages project unavailable",
                    state.loadError ?: "Cloudflare did not return this project.",
                    actionText = "Try again",
                    onAction = viewModel::load,
                )
            }
            else -> {
                item("hero") { ProjectHeader(project) }
                item("write-notice") { CloudflareWriteNotice() }
                banner?.let { item("banner") { CloudflareActionResultBanner(it, onDismiss = viewModel::dismissBanner) } }
                state.loadError?.let { error ->
                    item("load-error") {
                        Banner(
                            "$error Showing the last successful project details.",
                            title = "Project refresh failed",
                            actionText = "Try again",
                            onAction = viewModel::load,
                        )
                    }
                }
                item("identity") { IdentityPanel(project) }
                item("build") { BuildPanel(project) }
                item("source") { SourcePanel(project) }
                item("environment") { EnvironmentPanel(project, state.environment, viewModel::selectEnvironment) }
                item("domains") {
                    DomainsPanel(
                        domains = state.domains,
                        error = state.domainsError,
                        working = working,
                        onAdd = { proAccess.requestPro(viewModel::openAddDomain) },
                        onOpen = viewModel::openDomain,
                        onRetry = { domain -> proAccess.requestPro { viewModel.requestRetryValidation(domain) } },
                        onDelete = { domain -> proAccess.requestPro { viewModel.requestDeleteDomain(domain) } },
                    )
                }
                item("deploy") {
                    DeployPanel(
                        project = project,
                        state = state,
                        deploymentsPath = viewModel.deploymentsPath,
                        uploading = CloudflarePagesPrompts.DIRECT_UPLOAD_WORKING_ID in working,
                        isWorking = isWorking,
                        onUpload = { proAccess.requestPro(viewModel::openUpload) },
                        onCancelUpload = viewModel::cancelUpload,
                        onRedeploy = { proAccess.requestPro(viewModel::requestRedeploy) },
                        onGuide = { uriHandler.openPagesUrl("https://developers.cloudflare.com/pages/get-started/direct-upload/") },
                    )
                }
                item("maintenance") {
                    MaintenancePanel(
                        project = project,
                        isWorking = isWorking,
                        onEdit = { proAccess.requestPro(viewModel::openEditor) },
                        onPurge = { proAccess.requestPro(viewModel::requestPurgeBuildCache) },
                        onDelete = { proAccess.requestPro(viewModel::requestDeleteProject) },
                    )
                }
            }
        }
    }

    state.editorDraft?.let { draft ->
        CloudflarePagesProjectEditorSheet(
            draft = draft,
            error = state.editorError,
            isSaving = "project-settings" in working,
            onChange = viewModel::updateDraft,
            onSave = viewModel::requestSave,
            onDismiss = viewModel::closeEditor,
        )
    }
    if (state.isAddingDomain) {
        CloudflarePagesAddDomainSheet(
            error = state.addDomainError,
            isAdding = "add-domain" in working,
            onAdd = viewModel::requestAddDomain,
            onDismiss = viewModel::closeAddDomain,
        )
    }
    state.uploadDraft?.let { draft ->
        CloudflarePagesDirectUploadSheet(
            draft = draft,
            error = state.uploadDraftError,
            onChange = viewModel::updateUploadDraft,
            onChooseFolder = onChooseFolder,
            onDismiss = viewModel::closeUpload,
        )
    }
    state.domainDetail?.let { detail ->
        CloudflarePagesDomainDetailSheet(
            detail = detail,
            onRefresh = viewModel::refreshDomainDetail,
            onDismiss = viewModel::closeDomain,
        )
    }
    CloudflareConfirmationHost(viewModel)
}

@Composable
private fun ProjectHeader(project: CloudflarePagesProjectDetail) {
    val latest = project.latestDeployment
    DetailHeader(
        project.subdomain ?: "Cloudflare Pages",
        status = latest?.displayStatus?.sentenceCase() ?: "Ready",
        statusColor = CloudflarePagesColors.deploymentStatus(latest?.displayStatus),
    ) {
        project.framework?.takeIf(String::isNotEmpty)?.let { framework ->
            Tag(listOfNotNull(framework, project.frameworkVersion).joinToString(" "))
        }
        Tag(project.productionBranch ?: "No production branch")
        if (project.usesFunctions == true) Tag("Functions")
    }
}

@Composable
private fun IdentityPanel(project: CloudflarePagesProjectDetail) {
    RowSection("Project identity") {
        ValueRow("Project ID", project.id, isCode = true, isCopyable = true)
        ValueRow("Pages subdomain", project.subdomain ?: "Not assigned")
        ValueRow("Created", CloudflarePagesText.date(project.createdDate))
        ValueRow("Canonical deployment", CloudflarePagesText.deploymentLabel(project.canonicalDeployment))
        ValueRow("Production script", project.productionScriptName ?: "Not provisioned")
        ValueRow("Preview script", project.previewScriptName ?: "Not provisioned")
    }
}

@Composable
private fun BuildPanel(project: CloudflarePagesProjectDetail) {
    RowSection("Build pipeline") {
        val config = project.buildConfig
        if (config == null) {
            GroupNote("No build configuration", "This project may use direct uploads.")
        } else {
            ValueRow("Build command", CloudflarePagesText.valueOrNotSet(config.buildCommand), isCode = true)
            ValueRow("Output directory", CloudflarePagesText.valueOrNotSet(config.destinationDirectory))
            ValueRow("Root directory", CloudflarePagesText.valueOrNotSet(config.rootDirectory))
            ValueRow("Build cache", CloudflarePagesText.enabled(config.buildCaching))
            ValueRow("Web Analytics tag", CloudflarePagesText.valueOrNotSet(config.webAnalyticsTag))
            ValueRow(
                "Analytics token",
                if (config.webAnalyticsTokenConfigured) "Configured, value hidden" else "Not configured",
            )
        }
    }
}

@Composable
private fun SourcePanel(project: CloudflarePagesProjectDetail) {
    RowSection("Source control") {
        val source = project.source
        val config = source?.config
        if (source == null || config == null) {
            GroupNote("Direct upload project", "No Git repository is connected to this project.")
        } else {
            ValueRow("Provider", source.type?.sentenceCase() ?: "Unknown")
            ValueRow("Repository", listOfNotNull(config.owner, config.repositoryName).joinToString("/").ifEmpty { "Not set" })
            ValueRow("Owner ID", CloudflarePagesText.valueOrNotSet(config.ownerId))
            ValueRow("Repository ID", CloudflarePagesText.valueOrNotSet(config.repositoryId))
            ValueRow("Source production branch", CloudflarePagesText.valueOrNotSet(config.productionBranch))
            ValueRow("Legacy deployment switch", CloudflarePagesText.enabled(config.deploymentsEnabled))
            ValueRow("Production deploys", CloudflarePagesText.enabled(config.productionDeploymentsEnabled))
            ValueRow("Preview deploys", config.previewDeploymentSetting?.let(CloudflarePagesText::capitalized) ?: "Not set")
            ValueRow("Pull request comments", CloudflarePagesText.enabled(config.pullRequestCommentsEnabled))
            ValueRow(
                "Preview branches",
                CloudflarePagesText.ruleText(config.previewBranchIncludes, config.previewBranchExcludes),
            )
            ValueRow("Path filters", CloudflarePagesText.ruleText(config.pathIncludes, config.pathExcludes))
        }
    }
}

@Composable
private fun EnvironmentPanel(
    project: CloudflarePagesProjectDetail,
    environment: CloudflarePagesEnvironment,
    onSelect: (CloudflarePagesEnvironment) -> Unit,
) {
    val config = when (environment) {
        CloudflarePagesEnvironment.PRODUCTION -> project.deploymentConfigs?.production
        CloudflarePagesEnvironment.PREVIEW -> project.deploymentConfigs?.preview
    }
    Column(Modifier.padding(top = 18.dp).testTag("cloudflare.pages.environment")) {
        SectionTitle("Runtime")
        ChoiceChips(
            choices = CloudflarePagesEnvironment.entries.map { Choice(it, it.label, testTag = "cloudflare.pages.environmentChoice.${it.label}") },
            selected = environment,
            onSelected = onSelect,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        RowGroup {
            if (config == null) {
                GroupNote("No environment configuration", "Cloudflare returned no ${environment.wireValue} runtime settings.")
            } else {
                EnvironmentCore(config)
            }
        }
    }
    if (config == null) return
    RowSection("Environment variables", count = config.environmentVariables.size) {
        if (config.environmentVariables.isEmpty()) GroupNote(null, "No variables configured.")
        config.environmentVariables.toSortedMap().forEach { (key, variable) ->
            GroupRow(
                key,
                subtitle = if (variable.isSecret) "Secret, value hidden" else "Plain text, value hidden",
                isCode = true,
                trailing = {
                    StatusText(
                        if (variable.valueConfigured) "Set" else "Empty",
                        if (variable.valueConfigured) Lines.colors.success else Lines.colors.textTertiary,
                    )
                },
            )
        }
    }
    RowSection("Function bindings", count = config.bindingCount) {
        if (config.bindingGroups.isEmpty()) GroupNote(null, "No resource bindings configured.")
        config.bindingGroups.forEach { (group, references) ->
            GroupHeading(group.sentenceCase())
            references.toSortedMap().forEach { (key, reference) -> ValueRow(key, reference.summary.ifEmpty { "Configured" }) }
        }
    }
}

@Composable
private fun EnvironmentCore(config: CloudflarePagesDeploymentConfiguration) {
    ValueRow("Compatibility date", CloudflarePagesText.valueOrNotSet(config.compatibilityDate))
    ValueRow("Compatibility flags", config.compatibilityFlags.joinToString(", ").ifEmpty { "None" })
    ValueRow("Always latest date", CloudflarePagesText.enabled(config.alwaysUseLatestCompatibilityDate))
    ValueRow("Build image", config.buildImageMajorVersion?.let { "Version $it" } ?: "Not set")
    ValueRow("Usage model", config.usageModel?.let(CloudflarePagesText::capitalized) ?: "Standard")
    ValueRow("Fail open", CloudflarePagesText.enabled(config.failOpen))
    ValueRow("CPU limit", config.cpuMilliseconds?.let { "$it ms" } ?: "Default")
    ValueRow("Placement", config.placementMode?.let(CloudflarePagesText::capitalized) ?: "Default")
    ValueRow("Wrangler config hash", CloudflarePagesText.valueOrNotSet(config.wranglerConfigHash), isCode = true)
}

@Composable
private fun DomainsPanel(
    domains: List<CloudflarePagesCustomDomain>,
    error: String?,
    working: Set<String>,
    onAdd: () -> Unit,
    onOpen: (CloudflarePagesCustomDomain) -> Unit,
    onRetry: (CloudflarePagesCustomDomain) -> Unit,
    onDelete: (CloudflarePagesCustomDomain) -> Unit,
) {
    RowSection(
        "Custom domains",
        count = domains.size,
        actionText = "Add domain",
        onAction = onAdd,
        actionTestTag = "cloudflare.pages.addDomain",
        testTag = "cloudflare.pages.domains",
    ) {
        when {
            error != null && domains.isEmpty() -> GroupNote("Domains unavailable", error)
            domains.isEmpty() -> GroupNote("No custom domains", "Add a hostname to start Cloudflare validation and certificate issuance.")
            else -> domains.forEach { domain ->
                val tag = "cloudflare.pages.domain.${domain.name}"
                GroupRow(
                    domain.name,
                    subtitle = domain.validationErrorMessage
                        ?: "Certificate: ${CloudflarePagesText.certificateAuthority(domain, "pending")}",
                    subtitleLines = 2,
                    onClick = { onOpen(domain) },
                    testTag = tag,
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusText((domain.status ?: "unknown").sentenceCase(), CloudflarePagesColors.domain(domain))
                            RowMenu(
                                contentDescription = "Actions for ${domain.name}",
                                actions = listOf(
                                    RowAction("View details", Icons.Rounded.Info) { onOpen(domain) },
                                    RowAction("Retry validation", Icons.Rounded.Replay, testTag = "$tag.retry") { onRetry(domain) },
                                    RowAction("Remove domain", Icons.Rounded.Delete, isDestructive = true, testTag = "$tag.delete") { onDelete(domain) },
                                ),
                                isWorking = domain.id in working,
                                testTag = "$tag.menu",
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun DeployPanel(
    project: CloudflarePagesProjectDetail,
    state: CloudflarePagesOperationsState,
    deploymentsPath: String,
    uploading: Boolean,
    isWorking: Boolean,
    onUpload: () -> Unit,
    onCancelUpload: () -> Unit,
    onRedeploy: () -> Unit,
    onGuide: () -> Unit,
) {
    RowSection("Deploy a build", testTag = "cloudflare.pages.deploy") {
        project.latestDeployment?.let { latest ->
            ValueRow("Latest deployment", CloudflarePagesText.deploymentLabel(latest))
            ValueRow("Latest URL", CloudflarePagesText.valueOrNotSet(latest.url))
            ValueRow(
                "Latest source",
                listOfNotNull(latest.branch, latest.commitHash?.take(10)).joinToString(", ").ifEmpty { "Direct upload" },
            )
            ValueRow("Latest created", CloudflarePagesText.date(latest.createdDate))
        }
        GroupBlock(spacing = 6.dp) {
            Text("Direct upload", style = Lines.type.body, color = Lines.colors.textPrimary)
            Text(
                "Choose a prebuilt folder and Verceltics will hash, deduplicate and upload every asset directly to Cloudflare Pages. Binary files stay intact and are sent only to Cloudflare.",
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
            )
            SelectionContainer { Text(deploymentsPath, style = Lines.type.code, color = Lines.colors.textSecondary) }
            state.uploadProgress?.let { progress ->
                Column(
                    Modifier.fillMaxWidth().padding(top = 8.dp).testTag("cloudflare.pages.uploadProgress"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LineProgress(color = Lines.colors.lineHosting)
                        Text(progress.message, style = Lines.type.supporting, color = Lines.colors.textPrimary)
                    }
                    progress.fractionCompleted?.let { FilledLine(it.toFloat(), Lines.colors.lineHosting) }
                }
            }
            ActionFlow(Modifier.padding(top = 8.dp)) {
            if (uploading) {
                SecondaryButton(
                    "Cancel upload",
                    onClick = onCancelUpload,
                    isDestructive = true,
                    testTag = "cloudflare.pages.cancelUpload",
                )
            } else {
                SecondaryButton(
                    "Upload build",
                    onClick = onUpload,
                    enabled = !isWorking,
                    testTag = "cloudflare.pages.uploadBuild",
                )
            }
            if (project.latestDeployment != null) {
                SecondaryButton(
                    "Redeploy latest",
                    onClick = onRedeploy,
                    enabled = !isWorking,
                    testTag = "cloudflare.pages.redeploy",
                )
            }
            SecondaryButton("Upload guide", onClick = onGuide)
            }
        }
        ValueRow("Required multipart parts", CloudflarePagesDirectUploadContract.requiredParts.joinToString(", "))
        ValueRow("Optional metadata", CloudflarePagesDirectUploadContract.optionalParts.joinToString(", "))
    }
}

@Composable
private fun MaintenancePanel(
    project: CloudflarePagesProjectDetail,
    isWorking: Boolean,
    onEdit: () -> Unit,
    onPurge: () -> Unit,
    onDelete: () -> Unit,
) {
    val canEdit = CloudflarePagesProjectEditDraft.canSafelyEdit(project)
    RowSection("Project controls", testTag = "cloudflare.pages.maintenance") {
        GroupRow(
            "Build and deploy settings",
            subtitle = if (canEdit) {
                "Edit the production branch, build pipeline and Git automation."
            } else {
                "Cloudflare did not return every editable value, so this form stays read-only to avoid overwriting defaults."
            },
            showsChevron = true,
            enabled = canEdit && !isWorking,
            testTag = "cloudflare.pages.editSettings",
            onClick = onEdit,
        )
        GroupRow(
            "Purge build cache",
            subtitle = "Clear cached dependencies and build artifacts before the next deployment.",
            enabled = !isWorking,
            testTag = "cloudflare.pages.purgeCache",
            onClick = onPurge,
        )
        GroupRow(
            "Delete Pages project",
            titleColor = Lines.colors.danger,
            enabled = !isWorking,
            testTag = "cloudflare.pages.deleteProject",
            onClick = onDelete,
        )
    }
}
