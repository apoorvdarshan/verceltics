package com.apoorvdarshan.verceltics.ui.cloudflare.operations.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.data.cloudflare.operations.pages.CloudflarePagesEnvironment
import com.apoorvdarshan.verceltics.data.cloudflare.operations.pages.CloudflarePagesProjectEditDraft
import com.apoorvdarshan.verceltics.data.registrar.RegistrarValues.date
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionResultBanner
import com.apoorvdarshan.verceltics.ui.components.SheetPage
import com.apoorvdarshan.verceltics.ui.components.ThemedActionButton
import com.apoorvdarshan.verceltics.ui.components.lines.Choice
import com.apoorvdarshan.verceltics.ui.components.lines.ChoiceChips
import com.apoorvdarshan.verceltics.ui.components.lines.FormField
import com.apoorvdarshan.verceltics.ui.components.lines.GroupBlock
import com.apoorvdarshan.verceltics.ui.components.lines.MenuField
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.StatusText
import com.apoorvdarshan.verceltics.ui.components.lines.ToggleRow
import com.apoorvdarshan.verceltics.ui.components.lines.ValueRow
import com.apoorvdarshan.verceltics.ui.components.lines.sentenceCase
import com.apoorvdarshan.verceltics.ui.theme.Lines

/** iOS `CloudflarePagesProjectEditorSheet`. Saving opens a confirmation stating the new settings. */
@Composable
internal fun CloudflarePagesProjectEditorSheet(
    draft: CloudflarePagesProjectEditDraft,
    error: String?,
    isSaving: Boolean,
    onChange: (CloudflarePagesProjectEditDraft) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    SheetPage("Project settings", onDismiss = { if (!isSaving) onDismiss() }, testTag = "cloudflare.pages.editor") {
        RowSection("Build pipeline") {
            GroupBlock {
                FormField(
                    draft.productionBranch,
                    { onChange(draft.copy(productionBranch = it)) },
                    "Production branch",
                    testTag = "cloudflare.pages.editor.branch",
                )
                FormField(draft.buildCommand, { onChange(draft.copy(buildCommand = it)) }, "Build command", isCode = true)
                FormField(
                    draft.destinationDirectory,
                    { onChange(draft.copy(destinationDirectory = it)) },
                    "Output directory",
                )
                FormField(draft.rootDirectory, { onChange(draft.copy(rootDirectory = it)) }, "Root directory")
            }
            ToggleRow("Build caching", draft.buildCaching, { onChange(draft.copy(buildCaching = it)) })
        }
        if (draft.sourceType != null) {
            RowSection("Git automation") {
                ToggleRow(
                    "Production deployments",
                    draft.productionDeploymentsEnabled,
                    { onChange(draft.copy(productionDeploymentsEnabled = it)) },
                )
                GroupBlock {
                    val options = CloudflarePagesProjectEditDraft.PREVIEW_SETTINGS
                    MenuField(
                        label = "Preview deployments",
                        options = options.map { it.first }.let { values ->
                            if (draft.previewDeploymentSetting in values) values else values + draft.previewDeploymentSetting
                        },
                        selected = draft.previewDeploymentSetting,
                        optionLabel = { value -> options.firstOrNull { it.first == value }?.second ?: value },
                        onSelect = { onChange(draft.copy(previewDeploymentSetting = it)) },
                        testTag = "cloudflare.pages.editor.preview",
                    )
                }
                ToggleRow(
                    "Pull request comments",
                    draft.pullRequestCommentsEnabled,
                    { onChange(draft.copy(pullRequestCommentsEnabled = it)) },
                )
                GroupBlock {
                    if (draft.previewDeploymentSetting == "custom") {
                        FormField(
                            draft.previewBranchIncludes,
                            { onChange(draft.copy(previewBranchIncludes = it)) },
                            "Preview branch includes",
                        )
                        FormField(
                            draft.previewBranchExcludes,
                            { onChange(draft.copy(previewBranchExcludes = it)) },
                            "Preview branch excludes",
                        )
                    }
                    FormField(draft.pathIncludes, { onChange(draft.copy(pathIncludes = it)) }, "Path includes")
                    FormField(draft.pathExcludes, { onChange(draft.copy(pathExcludes = it)) }, "Path excludes")
                }
            }
        }
        Text(
            "Separate multiple branches or paths with commas. Secret variables and Analytics credentials are never sent by this editor, so existing sensitive values remain untouched.",
            style = Lines.type.supporting,
            color = Lines.colors.textSecondary,
        )
        error?.let { CloudflareActionResultBanner(CloudflareActionBanner(it, isError = true)) }
        ThemedActionButton(
            text = if (isSaving) "Saving" else "Save",
            onClick = onSave,
            enabled = !isSaving && draft.productionBranch.isNotBlank(),
            isBusy = isSaving,
            modifier = Modifier.fillMaxWidth(),
            testTag = "cloudflare.pages.editor.save",
        )
    }
}

/** iOS `CloudflarePagesAddDomainSheet`. */
@Composable
internal fun CloudflarePagesAddDomainSheet(
    error: String?,
    isAdding: Boolean,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var domain by rememberSaveable { mutableStateOf("") }
    SheetPage("Custom domain", onDismiss = { if (!isAdding) onDismiss() }, testTag = "cloudflare.pages.addDomainSheet") {
        Text(
            "Cloudflare will check DNS ownership, validate the hostname and provision its certificate.",
            style = Lines.type.supporting,
            color = Lines.colors.textSecondary,
        )
        FormField(
            value = domain,
            onValueChange = { domain = it },
            label = "Hostname",
            placeholder = "www.example.com",
            isCode = true,
            keyboardType = KeyboardType.Uri,
            testTag = "cloudflare.pages.addDomain.field",
        )
        error?.let { CloudflareActionResultBanner(CloudflareActionBanner(it, isError = true)) }
        ThemedActionButton(
            text = if (isAdding) "Adding domain" else "Add domain",
            onClick = { onAdd(domain) },
            enabled = !isAdding && domain.isNotBlank(),
            isBusy = isAdding,
            modifier = Modifier.fillMaxWidth(),
            testTag = "cloudflare.pages.addDomain.submit",
        )
    }
}

/** iOS `CloudflarePagesDirectUploadSheet`: choose environment, branch and message, then the folder. */
@Composable
internal fun CloudflarePagesDirectUploadSheet(
    draft: CloudflarePagesDirectUploadDraft,
    error: String?,
    onChange: (CloudflarePagesDirectUploadDraft) -> Unit,
    onChooseFolder: () -> Unit,
    onDismiss: () -> Unit,
) {
    SheetPage("Direct upload", onDismiss = onDismiss, testTag = "cloudflare.pages.uploadSheet") {
        Text(
            "Deploy a prebuilt folder. Assets are hashed on this device, deduplicated by Cloudflare and then attached to a new Pages deployment.",
            style = Lines.type.supporting,
            color = Lines.colors.textSecondary,
        )
        RowSection("Deployment") {
            GroupBlock {
                ChoiceChips(
                    choices = CloudflarePagesEnvironment.entries.map { Choice(it, it.label, testTag = "cloudflare.pages.upload.environment.${it.label}") },
                    selected = draft.environment,
                    onSelected = { onChange(draft.copy(environment = it)) },
                )
                if (draft.environment == CloudflarePagesEnvironment.PRODUCTION) {
                    ValueRow("Production branch", draft.productionBranch?.takeIf(String::isNotEmpty) ?: "Cloudflare default")
                } else {
                    FormField(
                        draft.previewBranch,
                        { onChange(draft.copy(previewBranch = it)) },
                        "Preview branch",
                        testTag = "cloudflare.pages.upload.previewBranch",
                    )
                }
                FormField(
                    draft.commitMessage,
                    { onChange(draft.copy(commitMessage = it)) },
                    "Commit message (optional)",
                    testTag = "cloudflare.pages.upload.message",
                )
            }
        }
        error?.let { CloudflareActionResultBanner(CloudflareActionBanner(it, isError = true)) }
        Text(
            "Choose the output folder, not the source project. Each file may be up to 25 MiB, and the account plan controls the file-count limit. Raw Pages Functions source must be bundled first.",
            style = Lines.type.supporting,
            color = Lines.colors.textSecondary,
        )
        ThemedActionButton(
            text = "Choose folder and deploy",
            onClick = onChooseFolder,
            modifier = Modifier.fillMaxWidth(),
            testTag = "cloudflare.pages.upload.chooseFolder",
        )
    }
}

/** iOS `CloudflarePagesDomainDetailSheet`: domain metadata and validation records. */
@Composable
internal fun CloudflarePagesDomainDetailSheet(
    detail: CloudflarePagesDomainDetailState,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    val current = detail.domain
    SheetPage(current.name, onDismiss = onDismiss, testTag = "cloudflare.pages.domainDetail") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatusText(
                (current.status ?: "unknown").sentenceCase(),
                if (current.isActive) Lines.colors.success else Lines.colors.warning,
                Modifier.weight(1f),
            )
            SecondaryButton(
                if (detail.isRefreshing) "Refreshing" else "Refresh",
                onClick = onRefresh,
                isBusy = detail.isRefreshing,
            )
        }
        detail.error?.let { CloudflareActionResultBanner(CloudflareActionBanner(it, isError = true)) }
        RowSection("Domain") {
            ValueRow("Domain ID", current.domainId ?: current.id, isCode = true, isCopyable = true)
            ValueRow("Zone tag", current.zoneTag ?: "Not linked")
            ValueRow("Certificate authority", CloudflarePagesText.certificateAuthority(current, "Pending"))
            ValueRow("Created", CloudflarePagesText.date(current.createdDate))
        }
        RowSection("Validation") {
            ValueRow("Method", current.validationMethod?.uppercase() ?: "Not assigned")
            ValueRow("Validation status", current.validationStatus?.let(CloudflarePagesText::capitalized) ?: "Pending")
            ValueRow("Verification status", current.verificationStatus?.let(CloudflarePagesText::capitalized) ?: "Pending")
            current.txtName?.let { ValueRow("TXT name", it, isCode = true, isCopyable = true) }
            current.txtValue?.let { ValueRow("TXT value", it, isCode = true, isCopyable = true) }
            (current.validationErrorMessage ?: current.verificationErrorMessage)?.let {
                ValueRow("Cloudflare message", it)
            }
        }
    }
}
