package com.apoorvdarshan.verceltics.ui.cloudflare.storage

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareFormat
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareRestClient
import com.apoorvdarshan.verceltics.data.cloudflare.storage.CloudflareKVKey
import com.apoorvdarshan.verceltics.data.cloudflare.storage.cloudflareStorageDisplayValue
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionResultBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareConfirmationHost
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareOperationsContext
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareWriteNotice
import com.apoorvdarshan.verceltics.ui.components.ControlSearchField
import com.apoorvdarshan.verceltics.ui.components.SheetPage
import com.apoorvdarshan.verceltics.ui.components.ThemedActionButton
import com.apoorvdarshan.verceltics.ui.components.lines.Choice
import com.apoorvdarshan.verceltics.ui.components.lines.ChoiceChips
import com.apoorvdarshan.verceltics.ui.components.lines.DetailHeader
import com.apoorvdarshan.verceltics.ui.components.lines.FormField
import com.apoorvdarshan.verceltics.ui.components.lines.GroupLoading
import com.apoorvdarshan.verceltics.ui.components.lines.GroupNote
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.RowIconAction
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.TextAction
import com.apoorvdarshan.verceltics.ui.components.lines.ValueRow
import com.apoorvdarshan.verceltics.ui.components.lines.groupItems
import com.apoorvdarshan.verceltics.ui.hosting.ProviderListPage
import com.apoorvdarshan.verceltics.ui.hosting.countLabel
import com.apoorvdarshan.verceltics.ui.theme.Lines

@Composable
fun CloudflareKVNamespaceRoute(
    client: CloudflareRestClient,
    accountId: String,
    namespaceId: String,
    title: String,
    context: CloudflareOperationsContext,
    routeKey: String,
    modifier: Modifier = Modifier,
) {
    val viewModel = viewModel(key = routeKey) { CloudflareKVNamespaceViewModel(storageApi(client), accountId, namespaceId, title) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    CloudflareStorageRefreshEffect(context.refreshSignal) { viewModel.load() }
    LaunchedEffect(state.didDelete) { if (state.didDelete) context.close() }
    CloudflareKVNamespaceScreen(viewModel, modifier)
}

/** iOS `CloudflareKVNamespaceView`: keys, the value editor, rename and deletion. */
@Composable
fun CloudflareKVNamespaceScreen(viewModel: CloudflareKVNamespaceViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val banner by viewModel.banner.collectAsStateWithLifecycle()
    val working by viewModel.working.collectAsStateWithLifecycle()
    val proAccess = LocalProAccess.current
    var query by rememberSaveable { mutableStateOf("") }
    CloudflareConfirmationHost(viewModel)

    state.editor?.let { editor ->
        KVValueEditorSheet(
            editor = editor,
            isSaving = editor.keyName.trim() in working,
            onChange = viewModel::updateEditor,
            // The editor also shows existing values, so only saving asks for Pro.
            onSave = { proAccess.requestPro(viewModel::requestSaveValue) },
            onDismiss = viewModel::dismissEditor,
        )
    }
    if (state.isRenaming) {
        KVRenameSheet(
            currentTitle = state.namespace.title,
            error = state.renameError,
            isSaving = CloudflareKVNamespaceViewModel.RENAME_WORKING_ID in working,
            onRename = viewModel::requestRename,
            onDismiss = viewModel::dismissRename,
        )
    }

    val keys = state.keys.filter {
        query.isBlank() || it.name.contains(query, true) ||
            (it.metadata != null && cloudflareStorageDisplayValue(it.metadata).contains(query, true))
    }

    ProviderListPage(
        "cloudflare.storage.kvScreen",
        modifier,
        isRefreshing = state.isLoading || state.isRefreshing,
        onRefresh = viewModel::load,
    ) {
        item("hero") {
            DetailHeader("Workers KV namespace, ${countLabel(state.keys.size, "keys")}") {
                SecondaryButton("Rename", onClick = { proAccess.requestPro(viewModel::openRename) }, testTag = "cloudflare.storage.kv.rename")
            }
        }
        item("id") {
            RowGroup { ValueRow("Namespace ID", state.namespace.id, isCode = true, isCopyable = true) }
        }
        item("notice") { CloudflareWriteNotice() }
        banner?.let { item("banner") { CloudflareActionResultBanner(it, viewModel::dismissBanner) } }
        item("keys") {
            Column(Modifier.padding(top = 18.dp).testTag("cloudflare.storage.kv.keys")) {
                SectionTitle(
                    "Keys",
                    count = keys.size.takeIf { it > 0 }?.let { CloudflareFormat.grouped(it.toLong()) },
                    trailing = { TextAction("Write", { proAccess.requestPro { viewModel.openEditor(null) } }, testTag = "cloudflare.storage.kv.write") },
                )
                ControlSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search KV keys",
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "cloudflare.storage.kv.search",
                )
            }
        }
        if (state.isLoading || keys.isEmpty()) {
            item("keys-empty") {
                RowGroup {
                    when {
                        state.isLoading -> GroupLoading("Loading keys")
                        query.isBlank() -> GroupNote("No keys", "Write the first value to this namespace.")
                        else -> GroupNote("No matches", "No KV keys match your search.")
                    }
                }
            }
        } else {
            groupItems(keys, key = { "key-${it.name}" }) { key ->
                KVKeyRow(
                    key = key,
                    isWorking = key.name in working,
                    onOpen = { viewModel.openEditor(key) },
                    onDelete = { proAccess.requestPro { viewModel.requestDeleteKey(key) } },
                )
            }
        }
        item("danger") {
            RowSection("Danger zone") {
                GroupRow(
                    "Delete namespace",
                    subtitle = "This permanently removes the namespace and every value.",
                    trailing = {
                        SecondaryButton(
                            "Delete",
                            onClick = { proAccess.requestPro(viewModel::requestDeleteNamespace) },
                            isBusy = CloudflareKVNamespaceViewModel.DELETE_WORKING_ID in working,
                            isDestructive = true,
                            testTag = "cloudflare.storage.kv.deleteNamespace",
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun KVKeyRow(key: CloudflareKVKey, isWorking: Boolean, onOpen: () -> Unit, onDelete: () -> Unit) {
    GroupRow(
        key.name,
        subtitle = CloudflareKVNamespaceViewModel.keySubtitle(key),
        testTag = "cloudflare.storage.kv.key.${key.name}",
        trailing = {
            RowIconAction(
                Icons.Rounded.Delete,
                "Delete ${key.name}",
                onDelete,
                isWorking = isWorking,
                color = Lines.colors.danger,
                testTag = "cloudflare.storage.kv.deleteKey.${key.name}",
            )
        },
        onClick = onOpen,
    )
}

/** iOS `CloudflareKVValueEditor`. */
@Composable
private fun KVValueEditorSheet(
    editor: CloudflareKVEditorState,
    isSaving: Boolean,
    onChange: ((CloudflareKVEditorState) -> CloudflareKVEditorState) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    SheetPage(
        if (editor.existingKey == null) "Write a value" else editor.keyName,
        onDismiss = { if (!isSaving) onDismiss() },
        testTag = "cloudflare.storage.kv.editor",
    ) {
        FormField(
            value = editor.keyName,
            onValueChange = { value -> onChange { it.copy(keyName = value) } },
            label = "Key",
            placeholder = "settings/theme",
            enabled = editor.existingKey == null,
            testTag = "cloudflare.storage.kv.editor.key",
        )
        ChoiceChips(
            choices = CloudflareKVEncoding.entries.map { Choice(it, it.label, testTag = "cloudflare.storage.kv.editor.encoding.${it.label}") },
            selected = editor.encoding,
            onSelected = { encoding -> onChange { it.copy(encoding = encoding) } },
        )
        FormField(
            value = editor.contentType,
            onValueChange = { value -> onChange { it.copy(contentType = value) } },
            label = "Content type",
            placeholder = "text/plain",
        )
        FormField(
            value = editor.expirationTtl,
            onValueChange = { value -> onChange { it.copy(expirationTtl = value.filter(Char::isDigit)) } },
            label = "Expires in (seconds)",
            placeholder = "Never",
            keyboardType = KeyboardType.Number,
            testTag = "cloudflare.storage.kv.editor.ttl",
        )
        if (editor.isLoadingValue) {
            GroupLoading("Reading value")
        } else {
            FormField(
                value = editor.value,
                onValueChange = { value -> onChange { it.copy(value = value) } },
                label = if (editor.encoding == CloudflareKVEncoding.TEXT) "Text value" else "Base64 value",
                singleLine = false,
                minLines = 6,
                isCode = true,
                testTag = "cloudflare.storage.kv.editor.value",
            )
        }
        editor.error?.let { CloudflareActionResultBanner(CloudflareActionBanner(it, isError = true)) }
        CloudflareWriteNotice()
        ThemedActionButton(
            text = "Save",
            onClick = onSave,
            enabled = editor.canSave,
            isBusy = isSaving,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            testTag = "cloudflare.storage.kv.editor.save",
        )
    }
}

/** iOS `CloudflareKVRenameView`. */
@Composable
private fun KVRenameSheet(
    currentTitle: String,
    error: String?,
    isSaving: Boolean,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by rememberSaveable(currentTitle) { mutableStateOf(currentTitle) }
    SheetPage("Rename namespace", onDismiss = { if (!isSaving) onDismiss() }, testTag = "cloudflare.storage.kv.renameSheet") {
        FormField(
            title,
            { title = it },
            "Title",
            placeholder = "APPLICATION_CACHE",
            testTag = "cloudflare.storage.kv.renameTitle",
        )
        error?.let { CloudflareActionResultBanner(CloudflareActionBanner(it, isError = true)) }
        CloudflareWriteNotice()
        ThemedActionButton(
            text = "Rename",
            onClick = { onRename(title) },
            enabled = title.isNotBlank() && title.trim() != currentTitle,
            isBusy = isSaving,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            testTag = "cloudflare.storage.kv.renameSubmit",
        )
    }
}
