package com.apoorvdarshan.verceltics.ui.apiexplorer

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.data.apicatalog.ProviderApiMethods
import com.apoorvdarshan.verceltics.data.apicatalog.ProviderApiMultipart
import com.apoorvdarshan.verceltics.ui.components.ThemedActionTone
import com.apoorvdarshan.verceltics.ui.components.ThemedAlertDialog
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.Choice
import com.apoorvdarshan.verceltics.ui.components.lines.ChoiceChips
import com.apoorvdarshan.verceltics.ui.components.lines.FormField
import com.apoorvdarshan.verceltics.ui.components.lines.FormPartFields
import com.apoorvdarshan.verceltics.ui.components.lines.GroupNote
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.PrimaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.Rail
import com.apoorvdarshan.verceltics.ui.components.lines.ResponseSection
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.RowIconAction
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.TextAction
import com.apoorvdarshan.verceltics.ui.hosting.ProviderAdaptivePage
import com.apoorvdarshan.verceltics.ui.hosting.ProviderContentMetrics
import com.apoorvdarshan.verceltics.ui.hosting.ProviderLayout
import com.apoorvdarshan.verceltics.ui.theme.Lines
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Callbacks for [ProviderApiExplorerScreen]; defaults keep tests and previews short. */
class ProviderApiExplorerCallbacks(
    val onMethodChange: (String) -> Unit = {},
    val onPathChange: (String) -> Unit = {},
    val onBodyChange: (String) -> Unit = {},
    val onHeadersChange: (String) -> Unit = {},
    val onContentTypeChange: (String) -> Unit = {},
    val onShowOptionalBody: (Boolean) -> Unit = {},
    val onSend: () -> Unit = {},
    val onConfirmSend: () -> Unit = {},
    val onDismissConfirmation: () -> Unit = {},
    val onBuildMultipart: () -> Unit = {},
    val onFilePicked: (name: String, bytes: ByteArray) -> Unit = { _, _ -> },
    val onFileError: (String) -> Unit = {},
    val onRemoveAttachment: () -> Unit = {},
)

/**
 * iOS `HostingAPIExplorerView` / `RegistrarAPIExplorerView`: method, provider-relative path, body,
 * content type and custom headers, a confirmation before likely writes, and the response viewer.
 */
@Composable
fun ProviderApiExplorerScreen(
    profile: ProviderApiProfile,
    explorer: ProviderApiExplorerDraft,
    isSending: Boolean,
    showWriteConfirmation: Boolean,
    response: ProviderApiResponseUi?,
    requestError: String?,
    callbacks: ProviderApiExplorerCallbacks,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val method = explorer.method
    val requiresConfirmation = profile.requiresConfirmation(method, explorer.path, explorer.body)
    val isDelete = method == "DELETE" || (profile.kind == ProviderApiKind.REGISTRAR && "delete" in explorer.path.lowercase(Locale.ROOT))

    if (showWriteConfirmation) {
        ThemedAlertDialog(
            title = if (profile.kind == ProviderApiKind.REGISTRAR) "Send this registrar request?" else "Send $method request?",
            message = if (profile.kind == ProviderApiKind.REGISTRAR) {
                "This command can change a domain, create a purchase, or affect DNS. Confirm the path and request body first."
            } else {
                "This is a real write request to ${profile.displayName}. Confirm the path and JSON body first."
            },
            confirmText = "Send $method",
            confirmTone = if (isDelete) ThemedActionTone.DESTRUCTIVE else ThemedActionTone.PRIMARY,
            dismissText = "Cancel",
            onConfirm = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                callbacks.onConfirmSend()
            },
            onDismissRequest = callbacks.onDismissConfirmation,
            testTag = "providerApi.confirmDialog",
        )
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val page = ProviderContentMetrics.of(maxWidth, ProviderLayout.DetailMaxWidth, Rail.PageMargin)
        val twoPane = page.isExpanded
        val composer: @Composable (Modifier) -> Unit = { paneModifier ->
            RequestComposer(profile, explorer, isSending, requiresConfirmation, callbacks, paneModifier)
        }
        val result: @Composable (Modifier) -> Unit = { paneModifier ->
            ResultPane(response, requestError, showPlaceholder = twoPane, paneModifier)
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(page.contentPadding(top = 4.dp, bottom = 40.dp))
                .testTag("providerApi.explorer"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                if (profile.kind == ProviderApiKind.REGISTRAR) {
                    "Your credential is added for you. Paths can’t leave ${profile.displayName}’s API host, and anything that writes " +
                        "or buys asks you to confirm first."
                } else {
                    "Your credential is added for you. Paths can’t leave ${profile.displayName}’s API host, and writes ask you to confirm first."
                },
                modifier = Modifier.testTag("providerApi.safety"),
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
            )
            if (twoPane) {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.Top) {
                    composer(Modifier.weight(1f))
                    result(Modifier.weight(1f))
                }
            } else {
                composer(Modifier.fillMaxWidth())
                result(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun RequestComposer(
    profile: ProviderApiProfile,
    explorer: ProviderApiExplorerDraft,
    isSending: Boolean,
    requiresConfirmation: Boolean,
    callbacks: ProviderApiExplorerCallbacks,
    modifier: Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val method = explorer.method
    val bodyAllowed = profile.allowsBody(method)
    val hasBody = explorer.body.isNotBlank()
    val showsBodyEditor = explorer.attachment == null &&
        ((bodyAllowed && (!profile.bodyIsOptional(method) || hasBody || explorer.showOptionalBody)) || (!bodyAllowed && hasBody))
    val contentType = explorer.contentType.lowercase(Locale.ROOT)
    val isMultipart = "multipart/form-data" in contentType
    val isOctetStream = "application/octet-stream" in contentType
    val canSend = explorer.path.isNotBlank() && !isSending
    val pickFile = rememberApiFilePicker(onPicked = { file -> callbacks.onFilePicked(file.name, file.bytes) }, onError = callbacks.onFileError)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ChoiceChips(
            choices = (profile.forcedMethod?.let(::listOf) ?: ProviderApiMethods.ALL)
                .map { Choice(it, it, testTag = "providerApi.method.$it") },
            selected = profile.forcedMethod ?: method,
            onSelected = callbacks.onMethodChange,
            enabled = profile.forcedMethod == null,
        )
        if (profile.forcedMethod != null) {
            Text(
                "${profile.displayName}’s GraphQL API is always called with POST.",
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
            )
        }
        FormField(
            value = explorer.path,
            onValueChange = callbacks.onPathChange,
            label = "Path",
            placeholder = profile.pathPlaceholder,
            singleLine = false,
            maxLines = 4,
            isCode = true,
            keyboardType = KeyboardType.Uri,
            testTag = "providerApi.path",
        )

        when {
            explorer.attachment != null -> RowGroup(testTag = "providerApi.attachment") {
                GroupRow(
                    explorer.attachment.name,
                    subtitle = listOf(
                        if (explorer.attachment.isMultipart) "Encoded multipart body" else "Binary request body",
                        formatBytes(explorer.attachment.byteCount),
                    ).joinToString(", "),
                    trailing = {
                        RowIconAction(
                            Icons.Rounded.Delete,
                            "Remove binary body",
                            callbacks.onRemoveAttachment,
                            testTag = "providerApi.removeAttachment",
                        )
                    },
                )
            }
            showsBodyEditor -> Column(Modifier.testTag("providerApi.bodyPanel")) {
                FormField(
                    value = explorer.body,
                    onValueChange = callbacks.onBodyChange,
                    label = if (profile.isGraphQL) "GraphQL JSON body" else "Request body",
                    singleLine = false,
                    minLines = 5,
                    maxLines = 18,
                    isCode = true,
                    isError = !bodyAllowed,
                    supportingText = if (bodyAllowed) null else "$method requests can’t include a body on Android. Clear it or choose another method.",
                    testTag = "providerApi.body",
                )
                if (bodyAllowed && profile.bodyIsOptional(method) && !hasBody) {
                    TextAction("Remove body", { callbacks.onShowOptionalBody(false) }, testTag = "providerApi.hideBody")
                }
            }
            bodyAllowed -> TextAction("Add a request body", { callbacks.onShowOptionalBody(true) }, testTag = "providerApi.addBody")
        }

        if (bodyAllowed && isMultipart && (showsBodyEditor || explorer.attachment != null)) {
            SecondaryButton(
                if (explorer.attachment?.isMultipart == true) "Edit encoded multipart upload" else "Build multipart upload",
                onClick = callbacks.onBuildMultipart,
                modifier = Modifier.fillMaxWidth(),
                testTag = "providerApi.buildMultipart",
            )
        }
        if (bodyAllowed && isOctetStream && (showsBodyEditor || explorer.attachment != null)) {
            SecondaryButton(
                if (explorer.attachment != null) "Replace binary file" else "Choose binary file",
                onClick = pickFile,
                modifier = Modifier.fillMaxWidth(),
                testTag = "providerApi.chooseFile",
            )
        }

        Column(Modifier.testTag("providerApi.headersPanel"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            FormField(
                value = explorer.contentType,
                onValueChange = callbacks.onContentTypeChange,
                label = "Content type",
                placeholder = "application/json",
                isCode = true,
                testTag = "providerApi.contentTypeField",
            )
            FormField(
                value = explorer.headersText,
                onValueChange = callbacks.onHeadersChange,
                label = "Custom headers, as a JSON object",
                singleLine = false,
                minLines = 3,
                maxLines = 10,
                isCode = true,
                supportingText = "Authentication, Host, Content-Length and Content-Type are set for you.",
                testTag = "providerApi.headers",
            )
        }

        PrimaryButton(
            text = when {
                !requiresConfirmation -> "Send request"
                profile.kind == ProviderApiKind.REGISTRAR -> "Review request"
                else -> "Review write request"
            },
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                callbacks.onSend()
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = canSend,
            isBusy = isSending,
            testTag = "providerApi.send",
        )
    }
}

@Composable
private fun ResultPane(response: ProviderApiResponseUi?, requestError: String?, showPlaceholder: Boolean, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        requestError?.let {
            Banner(it, title = "Request failed", tone = StatusTone.DANGER, testTag = "providerApi.requestError", isAssertive = true)
        }
        when {
            response != null -> ProviderApiResponsePane(response)
            requestError == null && showPlaceholder -> Text(
                "The response appears here. It is never saved.",
                style = Lines.type.supporting,
                color = Lines.colors.textTertiary,
            )
        }
    }
}

@Composable
fun ProviderApiResponsePane(response: ProviderApiResponseUi, modifier: Modifier = Modifier) {
    ResponseSection(
        statusCode = response.statusCode,
        isSuccess = response.isSuccess,
        body = response.bodyText,
        headers = if (response.headerCount > 0) response.headersText else "",
        tag = "providerApi",
        modifier = modifier,
        detail = formatBytes(response.byteCount),
        bodyNote = when {
            response.bodyTruncated ->
                "Showing the first ${formatCount(response.bodyText.length)} characters of ${formatBytes(response.byteCount)}."
            response.isBinary -> "Binary response, shown as Base64."
            else -> null
        },
    )
}

// region Multipart composer

/** iOS `CloudflareMultipartComposerView`, reused for provider operations with form uploads. */
@Composable
fun ProviderApiMultipartScreen(
    draft: ProviderApiMultipartDraft,
    onNameChange: (partId: String, name: String) -> Unit,
    onValueChange: (partId: String, value: String) -> Unit,
    onFilePicked: (partId: String, name: String, mimeType: String?, bytes: ByteArray) -> Unit,
    onFileError: (String) -> Unit,
    onRemove: (partId: String) -> Unit,
    onAddField: () -> Unit,
    onCompose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pickingPartId by rememberSaveable { mutableStateOf<String?>(null) }
    val pickFile = rememberApiFilePicker(
        onPicked = { file -> pickingPartId?.let { onFilePicked(it, file.name, file.mimeType, file.bytes) } },
        onError = onFileError,
    )
    ProviderAdaptivePage(maximumContentWidth = ProviderLayout.DetailMaxWidth, modifier = modifier.fillMaxSize()) { page ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(page.contentPadding(top = 4.dp, bottom = 40.dp))
                .testTag("providerApi.multipart"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "Files are read on this device, encoded into the request and never stored by the app.",
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
            )
            draft.error?.let { Banner(it, tone = StatusTone.DANGER, testTag = "providerApi.multipart.error", isAssertive = true) }
            RowSection("Fields", count = draft.parts.size) {
                if (draft.parts.isEmpty()) GroupNote(null, "Add a field to start the form.")
                draft.parts.forEachIndexed { index, part ->
                    FormPartFields(
                        name = part.name,
                        onNameChange = { onNameChange(part.id, it) },
                        isRequired = part.isRequired,
                        onRemove = { onRemove(part.id) },
                        tag = { "providerApi.multipart.$it.$index" },
                        isFile = part.isFile,
                        file = part.fileName?.let { name -> listOfNotNull(name, part.fileByteCount?.let(::formatBytes)).joinToString(", ") },
                        onChooseFile = {
                            pickingPartId = part.id
                            pickFile()
                        },
                        value = part.value,
                        onValueChange = { onValueChange(part.id, it) },
                    )
                }
            }
            SecondaryButton(
                "Add a field",
                onClick = onAddField,
                modifier = Modifier.fillMaxWidth(),
                enabled = draft.parts.size < ProviderApiMultipart.PART_LIMIT,
                testTag = "providerApi.multipart.add",
            )
            PrimaryButton(
                "Use multipart body",
                onClick = onCompose,
                modifier = Modifier.fillMaxWidth(),
                testTag = "providerApi.multipart.compose",
            )
        }
    }
}

// endregion

// region Files

internal class PickedApiFile(val name: String, val mimeType: String?, val bytes: ByteArray)

/** Storage Access Framework picker; files are read on IO, size-checked, and never persisted. */
@Composable
internal fun rememberApiFilePicker(onPicked: (PickedApiFile) -> Unit, onError: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestOnPicked by rememberUpdatedState(onPicked)
    val latestOnError by rememberUpdatedState(onError)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val resolver = context.applicationContext.contentResolver
        scope.launch {
            val result = withContext(Dispatchers.IO) { readPickedFile(resolver, uri, ProviderApiMultipart.UPLOAD_LIMIT_BYTES) }
            result.fold(onSuccess = { latestOnPicked(it) }, onFailure = { latestOnError(it.message ?: "Could not read that file.") })
        }
    }
    return { runCatching { launcher.launch(arrayOf("*/*")) }.onFailure { latestOnError("No file picker is available on this device.") } }
}

private fun readPickedFile(resolver: ContentResolver, uri: Uri, limit: Int): Result<PickedApiFile> = try {
    var name = "upload.bin"
    var declaredSize = -1L
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { index ->
                cursor.getString(index)?.takeIf(String::isNotBlank)?.let { name = it }
            }
            cursor.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !cursor.isNull(it) }?.let { declaredSize = cursor.getLong(it) }
        }
    }
    if (declaredSize > limit) throw IOException("Choose a file smaller than 25 MB.")
    val bytes = resolver.openInputStream(uri)?.use { input ->
        val output = ByteArrayOutputStream(if (declaredSize in 1..limit.toLong()) declaredSize.toInt() else 64 * 1_024)
        val buffer = ByteArray(64 * 1_024)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > limit) throw IOException("Choose a file smaller than 25 MB.")
            output.write(buffer, 0, count)
        }
        output.toByteArray()
    } ?: throw IOException("Could not read that file.")
    Result.success(PickedApiFile(name.replace("\r", "").replace("\n", ""), resolver.getType(uri), bytes))
} catch (error: IOException) {
    Result.failure(IOException("Could not read that file: ${error.message ?: "unknown error"}"))
} catch (_: SecurityException) {
    Result.failure(IOException("Could not read that file: permission denied."))
}

internal fun formatBytes(count: Int): String = when {
    count < 1_024 -> "$count bytes"
    count < 1_024 * 1_024 -> String.format(Locale.getDefault(), "%.1f KB", count / 1_024.0)
    else -> String.format(Locale.getDefault(), "%.1f MB", count / (1_024.0 * 1_024.0))
}

// endregion
