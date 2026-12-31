package com.apoorvdarshan.verceltics.ui.cloudflare.storage

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareFormat
import com.apoorvdarshan.verceltics.data.cloudflare.storage.CloudflareMultipartBody
import com.apoorvdarshan.verceltics.data.cloudflare.storage.CloudflareMultipartComposer
import com.apoorvdarshan.verceltics.data.cloudflare.storage.CloudflareMultipartException
import com.apoorvdarshan.verceltics.data.cloudflare.storage.CloudflareMultipartField
import com.apoorvdarshan.verceltics.data.cloudflare.storage.CloudflareMultipartPart
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionResultBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.cloudflareUserMessage
import com.apoorvdarshan.verceltics.ui.components.SheetPage
import com.apoorvdarshan.verceltics.ui.components.ThemedActionButton
import com.apoorvdarshan.verceltics.ui.components.lines.FormPartFields
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.theme.Lines
import kotlinx.coroutines.launch

/**
 * Port of iOS `CloudflareMultipartComposerView`: builds a multipart/form-data body on the device.
 * Files are read through the Storage Access Framework, encoded into the body, and never stored.
 * [onCompose] receives the body (iOS passes it Base64-encoded; use [CloudflareMultipartBody.base64]).
 */
@Composable
fun CloudflareMultipartComposerSheet(
    schemaFields: List<CloudflareMultipartField>,
    onCompose: (CloudflareMultipartBody) -> Unit,
    onDismiss: () -> Unit,
    files: CloudflareStorageFiles = rememberStorageFiles(),
) {
    var parts by remember(schemaFields) { mutableStateOf(CloudflareMultipartComposer.initialParts(schemaFields)) }
    var error by remember { mutableStateOf<String?>(null) }
    var importingIndex by remember { mutableIntStateOf(-1) }
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val index = importingIndex
        importingIndex = -1
        if (uri == null || index !in parts.indices) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val file = files.read(uri.toString(), CloudflareMultipartComposer.remainingBytes(parts, index))
                parts = parts.toMutableList().also {
                    it[index] = it[index].copy(fileName = file.name, mimeType = file.mimeType ?: "application/octet-stream", fileData = file.data())
                }
                error = null
            } catch (failure: Exception) {
                error = "Could not read that file: ${cloudflareUserMessage(failure)}"
            }
        }
    }

    SheetPage("Multipart body", onDismiss = onDismiss, testTag = "cloudflare.multipart.sheet") {
        Text(
            "Files are read on this device, encoded into the request and never stored by the app.",
            style = Lines.type.supporting,
            color = Lines.colors.textSecondary,
        )
        error?.let { CloudflareActionResultBanner(CloudflareActionBanner(it, isError = true)) }
        SectionTitle("Form fields", Modifier.padding(top = 12.dp), count = parts.size.toString())
        if (parts.isNotEmpty()) {
            RowGroup {
                parts.forEachIndexed { index, part ->
                    fun update(updated: CloudflareMultipartPart) {
                        parts = parts.toMutableList().also { it[index] = updated }
                    }
                    FormPartFields(
                        name = part.name,
                        onNameChange = { update(part.copy(name = it)) },
                        isRequired = part.isRequired,
                        onRemove = { parts = parts.toMutableList().also { it.removeAt(index) } },
                        tag = { "cloudflare.multipart.$it.$index" },
                        isFile = part.isFile,
                        file = part.fileName?.let { name -> "$name, ${CloudflareFormat.bytes((part.fileSize ?: 0).toLong())}" },
                        onChooseFile = {
                            importingIndex = index
                            picker.launch(arrayOf("*/*"))
                        },
                        value = part.value,
                        onValueChange = { update(part.copy(value = it)) },
                    )
                }
            }
        }
        SecondaryButton(
            "Add custom field",
            onClick = {
                if (parts.size >= CloudflareMultipartComposer.PART_LIMIT) {
                    error = CloudflareMultipartComposer.PART_LIMIT_MESSAGE
                } else {
                    parts = parts + CloudflareMultipartPart(name = "")
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = parts.size < CloudflareMultipartComposer.PART_LIMIT,
            testTag = "cloudflare.multipart.addField",
        )
        ThemedActionButton(
            text = "Use multipart body",
            onClick = {
                try {
                    onCompose(CloudflareMultipartComposer.compose(parts))
                } catch (failure: CloudflareMultipartException) {
                    error = failure.message
                }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            testTag = "cloudflare.multipart.compose",
        )
    }
}
