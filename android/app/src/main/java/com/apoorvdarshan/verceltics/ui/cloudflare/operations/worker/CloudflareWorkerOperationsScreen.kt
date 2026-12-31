package com.apoorvdarshan.verceltics.ui.cloudflare.operations.worker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareDates
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareFormat
import com.apoorvdarshan.verceltics.data.cloudflare.operations.cloudflareDisplayText
import com.apoorvdarshan.verceltics.data.cloudflare.operations.worker.CloudflareWorkerOperationsApi
import com.apoorvdarshan.verceltics.data.cloudflare.operations.worker.CloudflareWorkerSecretText
import com.apoorvdarshan.verceltics.data.cloudflare.operations.worker.CloudflareWorkerVersionInfo
import com.apoorvdarshan.verceltics.data.cloudflare.operations.worker.titleCased
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareToolsFormat
import com.apoorvdarshan.verceltics.data.network.ProviderJsonValue
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionResultBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareConfirmationHost
import com.apoorvdarshan.verceltics.ui.components.SheetPage
import com.apoorvdarshan.verceltics.ui.components.lines.DetailHeader
import com.apoorvdarshan.verceltics.ui.components.lines.DisclosureRow
import com.apoorvdarshan.verceltics.ui.components.lines.FormField
import com.apoorvdarshan.verceltics.ui.components.lines.GroupLoading
import com.apoorvdarshan.verceltics.ui.components.lines.GroupNote
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.Metric
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.RowIconAction
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.StatusText
import com.apoorvdarshan.verceltics.ui.components.lines.ToggleRow
import com.apoorvdarshan.verceltics.ui.components.lines.ValueRow
import com.apoorvdarshan.verceltics.ui.hosting.ProviderListPage
import com.apoorvdarshan.verceltics.ui.theme.Lines

private enum class WorkerEditor { SECRET, SCHEDULE, DOMAIN, OBSERVABILITY, SUBDOMAIN }

/** Port of iOS `CloudflareWorkerOperationsView`. */
@Composable
fun CloudflareWorkerOperationsScreen(
    viewModel: CloudflareWorkerOperationsViewModel,
    refreshSignal: Int,
    onOpenSource: () -> Unit,
    onOpenLiveLogs: () -> Unit,
    onOpenVersion: (CloudflareWorkerVersionInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val banner by viewModel.banner.collectAsStateWithLifecycle()
    val working by viewModel.working.collectAsStateWithLifecycle()
    val proAccess = LocalProAccess.current
    var editor by rememberSaveable { mutableStateOf<WorkerEditor?>(null) }
    var warningsExpanded by rememberSaveable { mutableStateOf(false) }
    CloudflareWorkerRefreshEffect(refreshSignal) { viewModel.load(forceRefresh = true) }
    CloudflareConfirmationHost(viewModel)

    when (editor) {
        WorkerEditor.SECRET -> SecretEditor(onDismiss = { editor = null }) { name, value ->
            editor = null
            viewModel.requestSaveSecret(name, value)
        }
        WorkerEditor.SCHEDULE -> TextEditor(
            title = "Add cron trigger",
            subtitle = "Cron expressions run in UTC. Example: */30 * * * * runs every 30 minutes.",
            label = "Cron expression",
            testTag = "cloudflare.worker.scheduleEditor",
            keyboardType = KeyboardType.Ascii,
            isValid = CloudflareWorkerOperationsApi::isValidCronExpression,
            onDismiss = { editor = null },
        ) { cron ->
            editor = null
            viewModel.requestAddSchedule(cron)
        }
        WorkerEditor.DOMAIN -> TextEditor(
            title = "Attach custom domain",
            subtitle = "Use a hostname from a zone in this Cloudflare account, such as api.example.com.",
            label = "Hostname",
            testTag = "cloudflare.worker.domainEditor",
            keyboardType = KeyboardType.Uri,
            isValid = CloudflareWorkerOperationsApi::isValidHostname,
            onDismiss = { editor = null },
        ) { hostname ->
            editor = null
            viewModel.requestAttachDomain(hostname)
        }
        WorkerEditor.OBSERVABILITY -> {
            val observability = state.scriptLevelSettings?.observability
            ToggleEditor(
                title = "Configure observability",
                subtitle = "Control persisted events, invocation logs and traces for this Worker.",
                testTag = "cloudflare.worker.observabilityEditor",
                initial = listOf(observability?.enabled ?: false, observability?.logs?.enabled ?: false, observability?.traces?.enabled ?: false),
                labels = listOf("Collect events", "Invocation logs", "Traces"),
                dependsOnFirst = true,
                onDismiss = { editor = null },
            ) { values ->
                editor = null
                viewModel.requestUpdateObservability(values[0], values[1], values[2])
            }
        }
        WorkerEditor.SUBDOMAIN -> ToggleEditor(
            title = "Configure workers.dev",
            subtitle = "Production and preview URLs can be controlled independently.",
            testTag = "cloudflare.worker.subdomainEditor",
            initial = listOf(state.subdomain?.enabled ?: false, state.subdomain?.previewsEnabled ?: false),
            labels = listOf("Production URL", "Version preview URLs"),
            dependsOnFirst = false,
            onDismiss = { editor = null },
        ) { values ->
            editor = null
            viewModel.requestUpdateSubdomain(values[0], values[1])
        }
        null -> Unit
    }

    val worker = state.worker
    ProviderListPage(
        "cloudflare.workerOperations",
        modifier,
        isRefreshing = state.isLoading || state.isRefreshing,
        onRefresh = { viewModel.load(forceRefresh = true) },
    ) {
        item("rail") {
            DetailHeader(
                "Versions, secrets, schedules and domains",
                metrics = listOf(
                    Metric("Versions", CloudflareFormat.grouped(state.versions.size.toLong())),
                    Metric("Secrets", CloudflareFormat.grouped(state.secrets.size.toLong())),
                    Metric("Domains", CloudflareFormat.grouped(state.domains.size.toLong())),
                ),
                testTag = "cloudflare.worker.capabilities",
            )
        }
        item("quick-actions") {
            RowGroup {
                GroupRow("Source", icon = Icons.Rounded.Code, showsChevron = true, testTag = "cloudflare.worker.source", onClick = onOpenSource)
                GroupRow("Live logs", icon = Icons.Rounded.Timeline, showsChevron = true, testTag = "cloudflare.worker.liveLogs", onClick = onOpenLiveLogs)
            }
        }
        item("metadata") {
            RowSection("Returned metadata", testTag = "cloudflare.worker.metadata") {
                MetadataRow("Created", worker?.createdDate?.let(CloudflareDates::formatDateTime))
                MetadataRow("Modified", worker?.modifiedDate?.let(CloudflareDates::formatDateTime))
                MetadataRow("Last deployed from", worker?.lastDeployedFrom)
                MetadataRow("ETag", worker?.etag, monospace = true)
                MetadataRow("Migration tag", worker?.migrationTag)
                MetadataRow("Script tag", worker?.tag, monospace = true)
                MetadataRow("Logpush", worker?.logpush?.let { if (it) "Enabled" else "Disabled" })
                MetadataRow("Tags", worker?.tags?.takeIf { it.isNotEmpty() }?.joinToString(", "))
                MetadataRow("Placement mode", worker?.placementMode)
                MetadataRow("Placement status", worker?.placementStatus)
                MetadataRow("Named handlers", worker?.namedHandlerCount?.takeIf { it > 0 }?.let { "$it returned" })
                MetadataRow("Tail consumers", worker?.tailConsumerCount?.takeIf { it > 0 }?.let { "$it returned" })
                if (worker == null) {
                    if (state.isLoading) {
                        GroupLoading("Loading Worker metadata")
                    } else {
                        GroupNote(null, "Cloudflare did not return metadata for this Worker.")
                    }
                }
            }
        }
        state.settings?.let { settings ->
            item("settings") {
                RowSection("Script settings response", testTag = "cloudflare.worker.settings") {
                    MetadataRow("Compatibility date", settings.compatibilityDate)
                    MetadataRow("Compatibility flags", settings.compatibilityFlags.takeIf { it.isNotEmpty() }?.joinToString(", "))
                    MetadataRow("Usage model", settings.usageModel)
                    MetadataRow("Tags", settings.tags.takeIf { it.isNotEmpty() }?.joinToString(", "))
                    MetadataRow(
                        "Annotations",
                        settings.annotations.takeIf { it.isNotEmpty() }?.entries?.sortedBy { it.key }?.joinToString(", ") { "${it.key}: ${it.value}" },
                    )
                    MetadataRow("Bindings", settings.bindings.takeIf { it.isNotEmpty() }?.let { ProviderJsonValue.Arr(it).cloudflareDisplayText })
                    MetadataRow("Cache options", settings.cacheOptions?.cloudflareDisplayText)
                    MetadataRow("Limits", settings.limits?.cloudflareDisplayText)
                    MetadataRow("Migrations", settings.migrations?.cloudflareDisplayText)
                    MetadataRow("Placement", settings.placement?.cloudflareDisplayText)
                    MetadataRow(
                        "Tail consumers",
                        settings.tailConsumers.takeIf { it.isNotEmpty() }?.let { ProviderJsonValue.Arr(it).cloudflareDisplayText },
                    )
                }
            }
        }
        if (state.warnings.isNotEmpty()) {
            item("warnings") {
                RowGroup(testTag = "cloudflare.worker.warnings") {
                    Column(Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
                        DisclosureRow(
                            "Not available for this Worker",
                            warningsExpanded,
                            { warningsExpanded = !warningsExpanded },
                            supporting = state.warnings.size.toString(),
                        )
                        if (warningsExpanded) {
                            Column(Modifier.padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.warnings.forEach { Text(it, style = Lines.type.supporting, color = Lines.colors.textSecondary) }
                            }
                        }
                    }
                }
            }
        }
        banner?.let { current ->
            item("banner") { CloudflareActionResultBanner(current, onDismiss = viewModel::dismissBanner) }
        }
        item("observability") {
            RowSection(
                "Observability",
                actionText = if (state.scriptLevelSettings == null) null else "Configure",
                onAction = { proAccess.requestPro { editor = WorkerEditor.OBSERVABILITY } },
                actionEnabled = CloudflareWorkerOperationsViewModel.OBSERVABILITY !in working,
                actionTestTag = "cloudflare.worker.observability.configure",
                testTag = "cloudflare.worker.observability",
            ) {
                val observability = state.scriptLevelSettings?.observability
                if (observability != null) {
                    StatusRow(
                        "Event collection",
                        observability.enabled,
                        observability.headSamplingRate?.let { "Sampling ${String.format(java.util.Locale.US, "%.0f", it * 100)}%" },
                    )
                    StatusRow("Invocation logs", observability.logs?.enabled == true, if (observability.logs?.persist == true) "Persisted" else null)
                    StatusRow("Traces", observability.traces?.enabled == true, observability.traces?.propagationPolicy)
                } else {
                    GroupNote(
                        "No observability settings",
                        "This Worker or account did not return script observability configuration.",
                    )
                }
            }
        }
        item("subdomain") {
            RowSection(
                "workers.dev",
                actionText = if (state.subdomain == null) null else "Configure",
                onAction = { proAccess.requestPro { editor = WorkerEditor.SUBDOMAIN } },
                actionEnabled = CloudflareWorkerOperationsViewModel.SUBDOMAIN !in working,
                actionTestTag = "cloudflare.worker.subdomain.configure",
                testTag = "cloudflare.worker.subdomain",
            ) {
                val subdomain = state.subdomain
                if (subdomain != null) {
                    StatusRow("Production URL", subdomain.enabled, viewModel.workerDevHostname)
                    StatusRow("Preview URLs", subdomain.previewsEnabled, "Version preview hostnames")
                } else {
                    GroupNote("workers.dev unavailable", "Cloudflare did not return subdomain settings for this Worker.")
                }
            }
        }
        item("versions") {
            RowSection("Deployable versions", count = state.versions.size, testTag = "cloudflare.worker.versions") {
                if (state.versions.isEmpty()) {
                    GroupNote("No deployable versions", "Version history may not be enabled for this Worker.")
                } else {
                    state.versions.forEach { version ->
                        VersionRow(
                            version = version,
                            working = CloudflareWorkerOperationsViewModel.deployWorkingId(version.id) in working,
                            onInfo = { onOpenVersion(version) },
                            onDeploy = { proAccess.requestPro { viewModel.requestDeploy(version) } },
                        )
                    }
                }
            }
        }
        item("secrets") {
            RowSection(
                "Secrets",
                count = state.secrets.size,
                actionText = "Add",
                onAction = { proAccess.requestPro { editor = WorkerEditor.SECRET } },
                actionEnabled = CloudflareWorkerOperationsViewModel.SECRET_SAVE !in working,
                actionTestTag = "cloudflare.worker.secrets.add",
                testTag = "cloudflare.worker.secrets",
            ) {
                if (state.secrets.isEmpty()) {
                    GroupNote("No secrets", "Secret values are accepted once and never displayed or saved by the app.")
                } else {
                    state.secrets.forEach { secret ->
                        DeletableRow(
                            title = secret.name,
                            subtitle = secret.type.replace('_', ' ').titleCased(),
                            working = "secret-${secret.name}" in working,
                            deleteDescription = "Delete secret ${secret.name}",
                            testTag = "cloudflare.worker.secret.${secret.name}",
                            onDelete = { proAccess.requestPro { viewModel.requestDeleteSecret(secret) } },
                        )
                    }
                }
            }
        }
        item("schedules") {
            RowSection(
                "Cron triggers",
                count = state.schedules.size,
                actionText = "Add",
                onAction = { proAccess.requestPro { editor = WorkerEditor.SCHEDULE } },
                actionEnabled = CloudflareWorkerOperationsViewModel.SCHEDULES !in working,
                actionTestTag = "cloudflare.worker.schedules.add",
                testTag = "cloudflare.worker.schedules",
            ) {
                if (state.schedules.isEmpty()) {
                    GroupNote("No cron triggers", "Add a UTC cron expression to invoke the Worker's scheduled handler.")
                } else {
                    state.schedules.forEachIndexed { index, schedule ->
                        DeletableRow(
                            title = schedule.cron,
                            subtitle = CloudflareToolsFormat.dateTime(schedule.modifiedOn ?: schedule.createdOn) ?: "UTC schedule",
                            working = CloudflareWorkerOperationsViewModel.SCHEDULES in working,
                            deleteDescription = "Delete cron ${schedule.cron}",
                            testTag = "cloudflare.worker.schedule.$index",
                            onDelete = { proAccess.requestPro { viewModel.requestDeleteSchedule(schedule) } },
                        )
                    }
                }
            }
        }
        item("domains") {
            RowSection(
                "Custom domains",
                count = state.domains.size,
                actionText = "Attach",
                onAction = { proAccess.requestPro { editor = WorkerEditor.DOMAIN } },
                actionEnabled = CloudflareWorkerOperationsViewModel.DOMAIN_ADD !in working,
                actionTestTag = "cloudflare.worker.domains.attach",
                testTag = "cloudflare.worker.domains",
            ) {
                if (state.domains.isEmpty()) {
                    GroupNote("No custom domains", "Attach a hostname from a zone in this Cloudflare account.")
                } else {
                    state.domains.forEach { domain ->
                        DeletableRow(
                            title = domain.hostname,
                            subtitle = listOfNotNull(domain.zoneName, domain.certificateId?.let { "TLS issued" }).joinToString(", "),
                            working = "domain-${domain.id}" in working,
                            deleteDescription = "Detach ${domain.hostname}",
                            testTag = "cloudflare.worker.domain.${domain.id}",
                            onDelete = { proAccess.requestPro { viewModel.requestDetachDomain(domain) } },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataRow(title: String, value: String?, monospace: Boolean = false) {
    if (!value.isNullOrEmpty()) ValueRow(title, value, isCode = monospace)
}

@Composable
private fun StatusRow(title: String, enabled: Boolean, subtitle: String?) {
    GroupRow(
        title,
        subtitle = subtitle,
        trailing = { StatusText(if (enabled) "On" else "Off", if (enabled) Lines.colors.success else Lines.colors.textTertiary) },
    )
}

@Composable
private fun VersionRow(version: CloudflareWorkerVersionInfo, working: Boolean, onInfo: () -> Unit, onDeploy: () -> Unit) {
    val tag = "cloudflare.worker.version.${version.id}"
    GroupRow(
        version.displayTitle,
        subtitle = versionSubtitle(version),
        testTag = tag,
        trailing = {
            Row {
                RowIconAction(Icons.Rounded.Info, "Version details for ${version.displayTitle}", onInfo, testTag = "$tag.info")
                RowIconAction(
                    Icons.Rounded.Send,
                    "Deploy ${version.displayTitle}",
                    onDeploy,
                    isWorking = working,
                    color = Lines.colors.lineHosting,
                    testTag = "$tag.deploy",
                )
            }
        },
    )
}

/** iOS `versionSubtitle`: source, created date and author, or the id prefix. */
internal fun versionSubtitle(version: CloudflareWorkerVersionInfo): String = listOfNotNull(
    version.metadata?.source?.titleCased(),
    version.metadata?.createdDate?.let(CloudflareDates::formatDateTime),
    version.metadata?.authorEmail,
).filter(String::isNotEmpty).joinToString(", ").ifEmpty { version.id.take(18) }

@Composable
private fun DeletableRow(
    title: String,
    subtitle: String,
    working: Boolean,
    deleteDescription: String,
    testTag: String,
    onDelete: () -> Unit,
) {
    GroupRow(
        title,
        subtitle = subtitle,
        testTag = testTag,
        trailing = {
            RowIconAction(
                Icons.Rounded.Delete,
                deleteDescription,
                onDelete,
                isWorking = working,
                color = Lines.colors.danger,
                testTag = "$testTag.delete",
            )
        },
    )
}

@Composable
private fun EditorIntro(subtitle: String) {
    Text(subtitle, style = Lines.type.supporting, color = Lines.colors.textSecondary)
}

@Composable
private fun SaveButton(enabled: Boolean, testTag: String, onSave: () -> Unit) {
    PrimaryButton("Save", onClick = onSave, enabled = enabled, modifier = Modifier.fillMaxWidth(), testTag = testTag)
}

/** iOS `CloudflareWorkerSecretEditor`. The value lives only in this sheet until it is handed over. */
@Composable
private fun SecretEditor(onDismiss: () -> Unit, onSave: (String, CloudflareWorkerSecretText) -> Unit) {
    var name by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    SheetPage("Add secret", onDismiss = onDismiss, testTag = "cloudflare.worker.secretEditor") {
        EditorIntro("The value is sent directly to Cloudflare and is never stored or shown again.")
        FormField(name, { name = it }, label = "Binding name", isCode = true, testTag = "cloudflare.worker.secretEditor.name")
        FormField(
            value,
            { value = it },
            label = "Secret value",
            singleLine = false,
            maxLines = 6,
            keyboardType = KeyboardType.Password,
            visualTransformation = PasswordVisualTransformation(),
            testTag = "cloudflare.worker.secretEditor.value",
        )
        SaveButton(name.isNotBlank() && value.isNotEmpty(), "cloudflare.worker.secretEditor.save") {
            val secret = CloudflareWorkerSecretText.of(value)
            value = ""
            onSave(name.trim(), secret)
        }
    }
}

@Composable
private fun TextEditor(
    title: String,
    subtitle: String,
    label: String,
    testTag: String,
    keyboardType: KeyboardType,
    isValid: (String) -> Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    SheetPage(title, onDismiss = onDismiss, testTag = testTag) {
        EditorIntro(subtitle)
        FormField(text, { text = it }, label = label, isCode = true, keyboardType = keyboardType, testTag = "$testTag.field")
        SaveButton(isValid(text), "$testTag.save") { onSave(text.trim()) }
    }
}

/** iOS observability and workers.dev editors. When [dependsOnFirst], later toggles need the first. */
@Composable
private fun ToggleEditor(
    title: String,
    subtitle: String,
    testTag: String,
    initial: List<Boolean>,
    labels: List<String>,
    dependsOnFirst: Boolean,
    onDismiss: () -> Unit,
    onSave: (List<Boolean>) -> Unit,
) {
    var values by remember { mutableStateOf(initial) }
    SheetPage(title, onDismiss = onDismiss, testTag = testTag) {
        EditorIntro(subtitle)
        RowGroup {
            labels.forEachIndexed { index, label ->
                ToggleRow(
                    title = label,
                    checked = values[index],
                    onCheckedChange = { checked -> values = values.toMutableList().also { it[index] = checked } },
                    enabled = !dependsOnFirst || index == 0 || values[0],
                    testTag = "$testTag.toggle.$index",
                )
            }
        }
        SaveButton(true, "$testTag.save") { onSave(values) }
    }
}
