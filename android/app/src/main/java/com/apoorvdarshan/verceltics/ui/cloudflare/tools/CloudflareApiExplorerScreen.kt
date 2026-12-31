package com.apoorvdarshan.verceltics.ui.cloudflare.tools

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.data.cloudflare.CloudflareAuthMode
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareBodyEncoding
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareExplorerRequestBuilder
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareHttpMethod
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareMultipartBody
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareMultipartBuilder
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareMultipartFieldSpec
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareMultipartPart
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareRawResponse
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareToolsErrors
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareToolsException
import com.apoorvdarshan.verceltics.ui.components.SheetPage
import com.apoorvdarshan.verceltics.ui.components.ThemedActionTone
import com.apoorvdarshan.verceltics.ui.components.ThemedAlertDialog
import com.apoorvdarshan.verceltics.ui.components.lines.ActionFlow
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.Choice
import com.apoorvdarshan.verceltics.ui.components.lines.ChoiceChips
import com.apoorvdarshan.verceltics.ui.components.lines.FormField
import com.apoorvdarshan.verceltics.ui.components.lines.FormPartFields
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.LineProgress
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.ResponseSection
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.RowIconAction
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.SegmentedChoice
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.hosting.ProviderAdaptivePage
import com.apoorvdarshan.verceltics.ui.hosting.ProviderLayout
import com.apoorvdarshan.verceltics.ui.theme.Lines
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Displayed response text is bounded so huge payloads stay responsive. */
internal const val RESPONSE_DISPLAY_LIMIT_CHARACTERS = 200_000

/** Clipboard writes travel through Binder; keep them comfortably below its transaction limit. */
internal const val RESPONSE_COPY_LIMIT_CHARACTERS = 300_000

/** Port of iOS `CloudflareAPIExplorerView`. */
@Composable
internal fun CloudflareApiExplorerScreen(
    state: CloudflareExplorerUiState,
    accountId: String?,
    isOfflineSample: Boolean,
    onSelectMethod: (CloudflareHttpMethod) -> Unit,
    onUpdatePath: (String) -> Unit,
    onUpdateQuery: (String) -> Unit,
    onUpdateHeaders: (String) -> Unit,
    onUpdateBody: (String) -> Unit,
    onUpdateContentType: (String) -> Unit,
    onUpdateEncoding: (CloudflareBodyEncoding) -> Unit,
    onQuickPath: (String) -> Unit,
    onExecute: () -> Unit,
    onConfirm: () -> Unit,
    onDismissConfirmation: () -> Unit,
    onCancel: () -> Unit,
    onImportBody: (ByteArray, String) -> Unit,
    onApplyMultipart: (CloudflareMultipartBody) -> Unit,
    onRemoveAttachment: () -> Unit,
    onReportError: (String) -> Unit,
    modifier: Modifier = Modifier,
    authMode: CloudflareAuthMode = CloudflareAuthMode.API_TOKEN,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showComposer by rememberSaveable { mutableStateOf(false) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val (bytes, name) = readBoundedDocument(context, uri, CloudflareExplorerRequestBuilder.MAXIMUM_BODY_BYTES)
                    onImportBody(bytes, name)
                } catch (error: Exception) {
                    onReportError("Could not import the request body: ${importErrorMessage(error)}")
                }
            }
        }
    }

    if (state.showConfirmation) {
        val method = state.draft.method
        ThemedAlertDialog(
            title = if (method == CloudflareHttpMethod.DELETE) "Send a destructive API request?" else "Send a write API request?",
            message = "${method.name} ${CloudflareExplorerRequestBuilder.displayPath(state.draft.path)}\n" +
                "This request can change live Cloudflare resources.",
            confirmText = "Send ${method.name} request",
            confirmTone = if (method == CloudflareHttpMethod.DELETE) ThemedActionTone.DESTRUCTIVE else ThemedActionTone.PRIMARY,
            dismissText = "Cancel",
            onConfirm = onConfirm,
            onDismissRequest = onDismissConfirmation,
            testTag = "cloudflare.explorer.confirmation",
        )
    }

    if (showComposer) {
        CloudflareMultipartComposerSheet(
            schemaFields = state.multipartFields,
            onDismiss = { showComposer = false },
            onCompose = { body ->
                showComposer = false
                onApplyMultipart(body)
            },
        )
    }

    ProviderAdaptivePage(maximumContentWidth = ProviderLayout.DetailMaxWidth, modifier = modifier.fillMaxSize()) { page ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(page.contentPadding(top = 4.dp, bottom = 40.dp))
                .testTag("cloudflare.explorer"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                state.summary ?: "Send any v4 request. Your credential is added for you and never shown here.",
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
            )
            if (isOfflineSample) {
                Banner("Sample requests are answered on this device and never reach Cloudflare.", tone = StatusTone.NEUTRAL)
            }
            ExplorerRequest(
                state = state,
                accountId = accountId,
                onSelectMethod = onSelectMethod,
                onUpdatePath = onUpdatePath,
                onUpdateQuery = onUpdateQuery,
                onUpdateHeaders = onUpdateHeaders,
                onUpdateBody = onUpdateBody,
                onUpdateContentType = onUpdateContentType,
                onUpdateEncoding = onUpdateEncoding,
                onQuickPath = onQuickPath,
                onExecute = onExecute,
                onCancel = onCancel,
                onImport = { importLauncher.launch(arrayOf("*/*")) },
                onCompose = { showComposer = true },
                onRemoveAttachment = onRemoveAttachment,
            )
            state.error?.let { Banner(it, tone = StatusTone.DANGER, testTag = "cloudflare.explorer.error", isAssertive = true) }
            state.notice?.let { Banner(it, tone = StatusTone.NEUTRAL, testTag = "cloudflare.explorer.notice") }
            val response = state.response
            if (response != null) {
                CloudflareToolsErrors.explorerHint(response.statusCode, state.permissions, authMode)?.let { hint ->
                    Banner(
                        hint,
                        title = if (authMode == CloudflareAuthMode.API_TOKEN) "Token scope" else "Account access",
                        tone = StatusTone.DANGER,
                        testTag = "cloudflare.explorer.scopeHint",
                        isAssertive = true,
                    )
                }
                ExplorerResponse(response)
            } else if (!state.isExecuting && state.error == null) {
                Text(
                    "Responses stay on this screen and are never saved.",
                    style = Lines.type.supporting,
                    color = Lines.colors.textTertiary,
                )
            }
        }
    }
}

@Composable
private fun ExplorerRequest(
    state: CloudflareExplorerUiState,
    accountId: String?,
    onSelectMethod: (CloudflareHttpMethod) -> Unit,
    onUpdatePath: (String) -> Unit,
    onUpdateQuery: (String) -> Unit,
    onUpdateHeaders: (String) -> Unit,
    onUpdateBody: (String) -> Unit,
    onUpdateContentType: (String) -> Unit,
    onUpdateEncoding: (CloudflareBodyEncoding) -> Unit,
    onQuickPath: (String) -> Unit,
    onExecute: () -> Unit,
    onCancel: () -> Unit,
    onImport: () -> Unit,
    onCompose: () -> Unit,
    onRemoveAttachment: () -> Unit,
) {
    val draft = state.draft
    ChoiceChips(
        choices = CloudflareHttpMethod.entries.map { Choice(it, it.name, testTag = "cloudflare.explorer.method.${it.name}") },
        selected = draft.method,
        onSelected = onSelectMethod,
    )
    FormField(
        value = draft.path,
        onValueChange = onUpdatePath,
        label = "Path",
        placeholder = "/accounts",
        isCode = true,
        prefix = CloudflareExplorerRequestBuilder.API_PREFIX,
        testTag = "cloudflare.explorer.path",
    )
    QuickPaths(accountId, draft.path, onQuickPath)
    FormField(
        value = draft.queryText,
        onValueChange = onUpdateQuery,
        label = "Query parameters",
        placeholder = "page=1",
        singleLine = false,
        minLines = 2,
        isCode = true,
        testTag = "cloudflare.explorer.query",
    )
    FormField(
        value = draft.headerText,
        onValueChange = onUpdateHeaders,
        label = "Request headers, optional",
        placeholder = "If-Match: etag",
        singleLine = false,
        minLines = 2,
        isCode = true,
        testTag = "cloudflare.explorer.headers",
    )
    if (draft.method != CloudflareHttpMethod.GET) {
        SectionTitle("Body", Modifier.padding(top = 14.dp))
        FormField(
            value = draft.contentType,
            onValueChange = onUpdateContentType,
            label = "Content type",
            placeholder = "application/json",
            isCode = true,
            testTag = "cloudflare.explorer.contentType",
        )
        SegmentedChoice(
            choices = CloudflareBodyEncoding.entries.map { Choice(it, it.label, testTag = "cloudflare.explorer.encoding.${it.label}") },
            selected = draft.bodyEncoding,
            onSelected = onUpdateEncoding,
        )
        val attachment = state.attachment
        if (attachment != null) {
            RowGroup(testTag = "cloudflare.explorer.attachment") {
                GroupRow(
                    attachment.label,
                    subtitle = "${formatBytes(attachment.sizeBytes)}, sent as it is and not shown here",
                    trailing = { RowIconAction(Icons.Rounded.Delete, "Remove attached body", onRemoveAttachment) },
                )
            }
        } else {
            FormField(
                value = draft.bodyText,
                onValueChange = onUpdateBody,
                label = "Request body, ${draft.bodyEncoding.label}",
                singleLine = false,
                minLines = 6,
                isCode = true,
                testTag = "cloudflare.explorer.body",
            )
        }
        ActionFlow {
            SecondaryButton("Import a file", onImport, icon = Icons.Rounded.AttachFile, testTag = "cloudflare.explorer.import")
            if (draft.contentType.contains("multipart/form-data", ignoreCase = true)) {
                SecondaryButton("Compose fields and files", onCompose, testTag = "cloudflare.explorer.compose")
            }
        }
        if (draft.contentType.contains("multipart/form-data", ignoreCase = true)) {
            Text(
                "The composer adds the matching boundary and encodes the whole body as Base64. You can also paste a body you built elsewhere.",
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
            )
        }
    }
    ExecuteButton(state, onExecute, onCancel)
}

@Composable
private fun QuickPaths(accountId: String?, path: String, onQuickPath: (String) -> Unit) {
    val paths = buildList {
        add("Accounts" to "/accounts")
        add("Zones" to (accountId?.let { "/zones?account.id=$it" } ?: "/zones"))
        if (accountId != null) {
            add("Pages" to "/accounts/$accountId/pages/projects")
            add("Workers" to "/accounts/$accountId/workers/scripts")
            add("D1" to "/accounts/$accountId/d1/database")
            add("R2" to "/accounts/$accountId/r2/buckets")
            add("KV" to "/accounts/$accountId/storage/kv/namespaces")
        }
    }
    ChoiceChips(
        choices = paths.map { (title, target) -> Choice(target, title, testTag = "cloudflare.explorer.quick.$title") },
        selected = paths.firstOrNull { it.second.substringBefore('?') == path }?.second.orEmpty(),
        onSelected = onQuickPath,
    )
}

@Composable
private fun ExecuteButton(state: CloudflareExplorerUiState, onExecute: () -> Unit, onCancel: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
    if (state.isExecuting) {
        SecondaryButton(
            "Cancel request",
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onCancel()
            },
            modifier = modifier,
            testTag = "cloudflare.explorer.execute",
            trailing = { LineProgress(color = Lines.colors.lineHosting, contentDescription = "Sending") },
        )
    } else {
        PrimaryButton(
            "Send ${state.draft.method.name} request",
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onExecute()
            },
            modifier = modifier,
            enabled = state.canExecute,
            testTag = "cloudflare.explorer.execute",
        )
    }
}

@Composable
private fun ExplorerResponse(response: CloudflareRawResponse) {
    // Responses can be 32 MB: only a bounded preview is ever decoded for display.
    val preview = remember(response) { response.preview(RESPONSE_DISPLAY_LIMIT_CHARACTERS) }
    ResponseSection(
        statusCode = response.statusCode,
        isSuccess = response.isSuccess,
        body = preview.text,
        headers = remember(response) { response.headers.entries.joinToString("\n") { (name, value) -> "$name: $value" } },
        tag = "cloudflare.explorer",
        detail = response.elapsedMillis?.let { "$it ms" },
        bodyNote = if (preview.truncated) {
            "Showing the first ${RESPONSE_DISPLAY_LIMIT_CHARACTERS / 1_000}K characters of ${formatBytes(response.bodySize)}. " +
                "Copy includes up to ${RESPONSE_COPY_LIMIT_CHARACTERS / 1_000}K characters."
        } else {
            null
        },
        statusTestTag = "cloudflare.explorer.status",
        copyBody = { response.preview(RESPONSE_COPY_LIMIT_CHARACTERS).text },
    )
}

/** Port of iOS `CloudflareMultipartComposerView` as a bottom sheet. */
@Composable
private fun CloudflareMultipartComposerSheet(
    schemaFields: List<CloudflareMultipartFieldSpec>,
    onDismiss: () -> Unit,
    onCompose: (CloudflareMultipartBody) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val parts = remember {
        mutableStateListOf<CloudflareMultipartPart>().apply { addAll(schemaFields.map(CloudflareMultipartPart::fromSchema)) }
    }
    var error by remember { mutableStateOf<String?>(null) }
    var importingPartId by remember { mutableStateOf<String?>(null) }
    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val partId = importingPartId
        importingPartId = null
        if (uri == null || partId == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val remaining = CloudflareMultipartBuilder.remainingBytes(parts, partId)
                val (bytes, name) = readBoundedDocument(context, uri, remaining)
                val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                val index = parts.indexOfFirst { it.id == partId }
                if (index >= 0) parts[index] = parts[index].copy(fileName = name, mimeType = mime, fileData = bytes)
                bytes.fill(0)
                error = null
            } catch (failure: Exception) {
                error = "Could not read that file: ${importErrorMessage(failure, multipart = true)}"
            }
        }
    }
    fun add(isFile: Boolean) {
        if (parts.size >= CloudflareMultipartBuilder.PART_LIMIT) {
            error = "Multipart requests support up to ${CloudflareMultipartBuilder.PART_LIMIT} fields."
        } else {
            parts += CloudflareMultipartPart(name = "", isFile = isFile)
        }
    }
    SheetPage(
        "Multipart body",
        onDismiss = onDismiss,
        supporting = "Files are read on this device, encoded into the request and never stored by the app.",
        testTag = "cloudflare.explorer.composer",
        footer = {
            PrimaryButton(
                text = "Use multipart body",
                onClick = {
                    try {
                        onCompose(CloudflareMultipartBuilder.compose(parts.toList()))
                    } catch (failure: CloudflareToolsException) {
                        error = failure.message
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "cloudflare.composer.use",
            )
        },
    ) {
        error?.let { Banner(it, tone = StatusTone.DANGER, isAssertive = true) }
        if (parts.isNotEmpty()) {
            RowGroup {
                parts.forEachIndexed { index, part ->
                    key(part.id) {
                        FormPartFields(
                            name = part.name,
                            onNameChange = { parts[index] = part.copy(name = it) },
                            isRequired = part.isRequired,
                            onRemove = { parts.removeAt(index) },
                            tag = { "cloudflare.composer.$it.$index" },
                            isFile = part.isFile,
                            file = part.fileName?.let { name -> listOfNotNull(name, part.fileSize?.let(::formatBytes)).joinToString(", ") },
                            onChooseFile = {
                                importingPartId = part.id
                                fileLauncher.launch(arrayOf("*/*"))
                            },
                            value = part.value,
                            onValueChange = { parts[index] = part.copy(value = it) },
                        )
                    }
                }
            }
        }
        ActionFlow {
            SecondaryButton("Add text field", { add(isFile = false) }, enabled = parts.size < CloudflareMultipartBuilder.PART_LIMIT)
            SecondaryButton("Add file field", { add(isFile = true) }, enabled = parts.size < CloudflareMultipartBuilder.PART_LIMIT)
        }
    }
}

private class DocumentTooLargeException : Exception()

private fun importErrorMessage(error: Exception, multipart: Boolean = false): String = when (error) {
    is DocumentTooLargeException -> if (multipart) {
        "The combined multipart body must be 25 MB or smaller."
    } else {
        "Request body files must be 25 MB or smaller."
    }
    is SecurityException -> "The app no longer has permission to read that file."
    else -> "The file could not be read."
}

/** Reads a picked document on the IO dispatcher, refusing anything larger than [limit] bytes. */
private suspend fun readBoundedDocument(context: Context, uri: Uri, limit: Int): Pair<ByteArray, String> =
    withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var name = "upload.bin"
        var declaredSize: Long? = null
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0 && !cursor.isNull(nameIndex)) name = cursor.getString(nameIndex)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) declaredSize = cursor.getLong(sizeIndex)
            }
        }
        if ((declaredSize ?: 0L) > limit) throw DocumentTooLargeException()
        val bytes = resolver.openInputStream(uri)?.use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > limit) throw DocumentTooLargeException()
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: throw java.io.IOException("The document could not be opened.")
        bytes to name.replace("\r", "").replace("\n", "")
    }
