package com.apoorvdarshan.verceltics.ui.cloudflare.storage

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareDates
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareFormat
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareRestClient
import com.apoorvdarshan.verceltics.data.cloudflare.storage.CloudflareR2Configuration
import com.apoorvdarshan.verceltics.data.cloudflare.storage.CloudflareR2ConfigurationPresets
import com.apoorvdarshan.verceltics.data.cloudflare.storage.CloudflareR2Jurisdictions
import com.apoorvdarshan.verceltics.data.cloudflare.storage.CloudflareR2Object
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionResultBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareConfirmationHost
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareOperationsContext
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareWriteNotice
import com.apoorvdarshan.verceltics.ui.components.SheetPage
import com.apoorvdarshan.verceltics.ui.components.ThemedActionButton
import com.apoorvdarshan.verceltics.ui.components.ThemedActionTone
import com.apoorvdarshan.verceltics.ui.components.lines.CodeBlock
import com.apoorvdarshan.verceltics.ui.components.lines.DetailHeader
import com.apoorvdarshan.verceltics.ui.components.lines.FormField
import com.apoorvdarshan.verceltics.ui.components.lines.GroupBlock
import com.apoorvdarshan.verceltics.ui.components.lines.GroupLoading
import com.apoorvdarshan.verceltics.ui.components.lines.GroupNote
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.LineProgress
import com.apoorvdarshan.verceltics.ui.components.lines.RowAction
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.RowMenu
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SelectableRow
import com.apoorvdarshan.verceltics.ui.components.lines.TextAction
import com.apoorvdarshan.verceltics.ui.components.lines.ValueRow
import com.apoorvdarshan.verceltics.ui.hosting.ProviderListPage
import com.apoorvdarshan.verceltics.ui.theme.Lines

@Composable
fun CloudflareR2BucketRoute(
    client: CloudflareRestClient,
    accountId: String,
    bucketName: String,
    jurisdiction: String?,
    context: CloudflareOperationsContext,
    routeKey: String,
    modifier: Modifier = Modifier,
) {
    val files = rememberStorageFiles()
    val viewModel = viewModel(key = routeKey) { CloudflareR2BucketViewModel(storageApi(client), files, accountId, bucketName, jurisdiction) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    CloudflareStorageRefreshEffect(context.refreshSignal) { viewModel.load() }
    LaunchedEffect(state.didDelete) { if (state.didDelete) context.close() }
    CloudflareR2BucketScreen(viewModel, modifier)
}

/** iOS `CloudflareR2BucketView` with typed object browsing, upload, download and deletion. */
@Composable
fun CloudflareR2BucketScreen(viewModel: CloudflareR2BucketViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val banner by viewModel.banner.collectAsStateWithLifecycle()
    val working by viewModel.working.collectAsStateWithLifecycle()
    val proAccess = LocalProAccess.current
    val uriHandler = LocalUriHandler.current
    var pendingDownloadKey by rememberSaveable { mutableStateOf<String?>(null) }
    val uploadPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.prepareUpload(it.toString()) }
    }
    val downloadPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val key = pendingDownloadKey
        pendingDownloadKey = null
        if (uri != null && key != null) viewModel.download(key, uri.toString())
    }
    val bucket = state.bucket
    CloudflareConfirmationHost(viewModel)

    state.rulesEditor?.let { draft ->
        val configuration = draft.configuration
        SheetPage(
            "Edit ${configuration.title}",
            onDismiss = viewModel::dismissRulesEditor,
            testTag = "cloudflare.storage.r2.rulesSheet",
        ) {
            Text(
                "Pick a preset or edit the JSON. Saving replaces every existing rule after you confirm.",
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
            )
            RowGroup {
                CloudflareR2ConfigurationPresets.presets(configuration).forEach { preset ->
                    SelectableRow(
                        preset.title,
                        isSelected = draft.presetId == preset.id,
                        onClick = { viewModel.applyRulesPreset(preset) },
                        subtitle = preset.summary,
                        testTag = "cloudflare.storage.r2.rulesPreset.${preset.id}",
                    )
                }
            }
            FormField(
                value = draft.text,
                onValueChange = viewModel::updateRulesText,
                label = "${configuration.title} JSON",
                singleLine = false,
                minLines = 6,
                maxLines = 18,
                isCode = true,
                isError = draft.error != null,
                testTag = "cloudflare.storage.r2.rulesJson",
            )
            draft.error?.let { CloudflareActionResultBanner(CloudflareActionBanner(it, isError = true)) }
            CloudflareWriteNotice()
            ThemedActionButton(
                text = "Replace ${configuration.title.lowercase()}",
                onClick = viewModel::requestReplaceRules,
                enabled = draft.text.isNotBlank(),
                isBusy = CloudflareR2BucketViewModel.RULES_WORKING_ID in working,
                tone = ThemedActionTone.DESTRUCTIVE,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                testTag = "cloudflare.storage.r2.rulesSubmit",
            )
        }
    }

    state.upload?.let { draft ->
        SheetPage(
            "Upload object",
            onDismiss = { if (CloudflareR2BucketViewModel.UPLOAD_WORKING_ID !in working) viewModel.dismissUpload() },
            testTag = "cloudflare.storage.r2.uploadSheet",
        ) {
            RowGroup {
                ValueRow("File", draft.file.name)
                ValueRow("Size", CloudflareFormat.bytes(draft.file.size.toLong()))
            }
            FormField(
                value = draft.key,
                onValueChange = { value -> viewModel.updateUpload { it.copy(key = value, error = null) } },
                label = "Object key",
                isCode = true,
                testTag = "cloudflare.storage.r2.uploadKey",
            )
            FormField(
                value = draft.contentType,
                onValueChange = { value -> viewModel.updateUpload { it.copy(contentType = value) } },
                label = "Content type",
            )
            draft.error?.let { CloudflareActionResultBanner(CloudflareActionBanner(it, isError = true)) }
            CloudflareWriteNotice()
            ThemedActionButton(
                text = "Upload",
                onClick = viewModel::requestUpload,
                enabled = draft.key.isNotEmpty(),
                isBusy = CloudflareR2BucketViewModel.UPLOAD_WORKING_ID in working,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                testTag = "cloudflare.storage.r2.uploadSubmit",
            )
        }
    }

    ProviderListPage(
        "cloudflare.storage.r2Screen",
        modifier,
        isRefreshing = state.isRefreshing || state.isLoadingObjects,
        onRefresh = viewModel::load,
    ) {
        item("hero") {
            DetailHeader("Cloudflare R2 bucket", status = "Available", statusColor = Lines.colors.success) {
                SecondaryButton(
                    "Dashboard",
                    onClick = {
                        runCatching {
                            uriHandler.openUri(
                                "https://dash.cloudflare.com/${viewModel.accountId}/r2/${bucket.jurisdiction ?: "default"}/buckets/${bucket.name}",
                            )
                        }
                    },
                )
            }
        }
        item("metadata") {
            RowSection("Bucket") {
                ValueRow("Name", bucket.name, isCopyable = true)
                ValueRow("Jurisdiction", bucket.jurisdiction?.uppercase() ?: "Default")
                ValueRow("Location", bucket.location?.uppercase() ?: "Automatic")
                ValueRow("Default storage class", CloudflareR2Jurisdictions.storageClassLabel(bucket.storageClass))
                bucket.createdDate?.let { ValueRow("Created", CloudflareDates.formatDateTime(it)) }
            }
        }
        item("notice") { CloudflareWriteNotice() }
        banner?.let { item("banner") { CloudflareActionResultBanner(it, viewModel::dismissBanner) } }
        item("objects") {
            RowSection(
                "Objects",
                count = state.objects.size,
                actionText = "Upload",
                onAction = { proAccess.requestPro { uploadPicker.launch(arrayOf("*/*")) } },
                actionTestTag = "cloudflare.storage.r2.upload",
                testTag = "cloudflare.storage.r2.objects",
            ) {
                if (state.prefix.isNotEmpty()) {
                    GroupRow(
                        state.prefix,
                        subtitle = "Up one folder",
                        showsChevron = true,
                        testTag = "cloudflare.storage.r2.parentFolder",
                        onClick = viewModel::openParentFolder,
                    )
                }
                when {
                    state.isLoadingObjects -> GroupLoading("Listing objects")
                    state.objectsError != null -> GroupNote("Objects unavailable", requireNotNull(state.objectsError))
                    state.objects.isEmpty() && state.folders.isEmpty() -> GroupNote("No objects", "Upload a file to store it in this bucket.")
                    else -> {
                        state.folders.forEach { folder ->
                            GroupRow(
                                CloudflareR2BucketViewModel.folderName(folder, state.prefix),
                                subtitle = "Folder",
                                showsChevron = true,
                                testTag = "cloudflare.storage.r2.folder.$folder",
                                onClick = { viewModel.openFolder(folder) },
                            )
                        }
                        state.objects.forEach { item ->
                            R2ObjectRow(
                                item = item,
                                parent = state.prefix,
                                isDownloading = CloudflareR2BucketViewModel.downloadWorkingId(item.key) in working,
                                isDeleting = item.key in working,
                                onDownload = {
                                    pendingDownloadKey = item.key
                                    downloadPicker.launch(item.key.substringAfterLast('/'))
                                },
                                onDelete = { proAccess.requestPro { viewModel.requestDeleteObject(item) } },
                            )
                        }
                        if (state.nextCursor != null) {
                            GroupBlock {
                                SecondaryButton(
                                    "Load more",
                                    onClick = viewModel::loadMoreObjects,
                                    isBusy = state.isLoadingMore,
                                    testTag = "cloudflare.storage.r2.loadMore",
                                )
                            }
                        }
                    }
                }
            }
        }
        item("configuration") {
            RowSection("Configuration", testTag = "cloudflare.storage.r2.configuration") {
                CloudflareR2Configuration.entries.forEach { configuration ->
                    val configurationState = state.configurations[configuration]
                    Column {
                        GroupRow(
                            configuration.title,
                            subtitle = (configurationState as? CloudflareR2ConfigurationState.Failed)?.message,
                            trailing = {
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    val isEditing = CloudflareR2BucketViewModel.RULES_WORKING_ID in working &&
                                        state.rulesEditor?.configuration == configuration
                                    if (configurationState is CloudflareR2ConfigurationState.Loading || isEditing) {
                                        LineProgress(color = Lines.colors.lineHosting, contentDescription = "Working")
                                    }
                                    if (configuration.isEditable) {
                                        TextAction(
                                            "Edit",
                                            onClick = { proAccess.requestPro { viewModel.openRulesEditor(configuration) } },
                                            enabled = !isEditing,
                                            testTag = "cloudflare.storage.r2.config.${configuration.name}.edit",
                                        )
                                    }
                                    TextAction(
                                        if (configurationState == null) "Load" else "Reload",
                                        onClick = { viewModel.loadConfiguration(configuration) },
                                        enabled = configurationState !is CloudflareR2ConfigurationState.Loading,
                                        testTag = "cloudflare.storage.r2.config.${configuration.name}",
                                    )
                                }
                            },
                        )
                        if (configurationState is CloudflareR2ConfigurationState.Loaded) {
                            CodeBlock(configurationState.json, Modifier.padding(start = 18.dp, end = 18.dp, bottom = 16.dp), maxLines = 40)
                        }
                    }
                }
            }
        }
        item("danger") {
            RowSection("Danger zone") {
                GroupRow(
                    "Delete bucket",
                    subtitle = "The bucket must be empty before Cloudflare will delete it.",
                    trailing = {
                        SecondaryButton(
                            "Delete",
                            onClick = { proAccess.requestPro(viewModel::requestDeleteBucket) },
                            isBusy = CloudflareR2BucketViewModel.DELETE_WORKING_ID in working,
                            isDestructive = true,
                            testTag = "cloudflare.storage.r2.deleteBucket",
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun R2ObjectRow(
    item: CloudflareR2Object,
    parent: String,
    isDownloading: Boolean,
    isDeleting: Boolean,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
) {
    GroupRow(
        CloudflareR2BucketViewModel.objectName(item.key, parent),
        subtitle = CloudflareR2BucketViewModel.objectSubtitle(item),
        testTag = "cloudflare.storage.r2.object.${item.key}",
        trailing = {
            RowMenu(
                contentDescription = "Actions for ${item.key}",
                actions = listOf(
                    RowAction("Download", Icons.Rounded.Download, testTag = "cloudflare.storage.r2.download.${item.key}", onClick = onDownload),
                    RowAction(
                        "Delete",
                        Icons.Rounded.Delete,
                        isDestructive = true,
                        testTag = "cloudflare.storage.r2.deleteObject.${item.key}",
                        onClick = onDelete,
                    ),
                ),
                isWorking = isDownloading || isDeleting,
                testTag = "cloudflare.storage.r2.object.${item.key}.menu",
            )
        },
    )
}
