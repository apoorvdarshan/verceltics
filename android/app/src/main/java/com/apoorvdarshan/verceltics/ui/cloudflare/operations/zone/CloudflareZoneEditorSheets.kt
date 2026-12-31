package com.apoorvdarshan.verceltics.ui.cloudflare.operations.zone

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareDates
import com.apoorvdarshan.verceltics.data.cloudflare.operations.cloudflareDisplayText
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CloudflareCachePurgeKind
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CloudflareDnsRecord
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CloudflareDnsRecordDraft
import com.apoorvdarshan.verceltics.data.network.ProviderJsonValue
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionResultBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareWriteNotice
import com.apoorvdarshan.verceltics.ui.components.SheetPage
import com.apoorvdarshan.verceltics.ui.components.ThemedActionButton
import com.apoorvdarshan.verceltics.ui.components.ThemedActionTone
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.DisclosureRow
import com.apoorvdarshan.verceltics.ui.components.lines.FormField
import com.apoorvdarshan.verceltics.ui.components.lines.GroupBlock
import com.apoorvdarshan.verceltics.ui.components.lines.MenuField
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.SelectableRow
import com.apoorvdarshan.verceltics.ui.components.lines.ToggleRow
import com.apoorvdarshan.verceltics.ui.components.lines.ValueRow
import com.apoorvdarshan.verceltics.ui.theme.Lines

/** iOS `CloudflareDNSRecordEditor` as a sheet. Saving asks for confirmation before any request. */
@Composable
fun CloudflareDnsRecordEditorSheet(
    zoneName: String,
    record: CloudflareDnsRecord?,
    error: String?,
    isSaving: Boolean,
    onSave: (CloudflareDnsRecordDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(record?.id) { mutableStateOf(CloudflareDnsRecordDraft.from(record)) }
    var showingAdvanced by rememberSaveable(record?.id) { mutableStateOf(record?.data != null || record?.settings != null) }
    val isLocked = record?.locked == true
    val canProxy = draft.canProxy(record)
    SheetPage(
        if (record == null) "Add DNS record" else "Edit DNS record",
        onDismiss = onDismiss,
        testTag = "cloudflare.zone.dnsEditor",
    ) {
        if (isLocked) {
            Banner("Cloudflare manages this record. Its fields are shown for reference and cannot be changed here.")
        }

        RowSection("Record") {
            GroupBlock {
                MenuField(
                    label = "Type",
                    options = CloudflareDnsRecordDraft.RECORD_TYPES,
                    selected = draft.type,
                    optionLabel = { it },
                    onSelect = { draft = draft.withType(it, record) },
                    enabled = record == null && !isLocked,
                    testTag = "cloudflare.zone.dnsEditor.type",
                )
                FormField(
                    value = draft.name,
                    onValueChange = { draft = draft.copy(name = it) },
                    label = "Name",
                    placeholder = "@ or host.$zoneName",
                    enabled = !isLocked,
                    testTag = "cloudflare.zone.dnsEditor.name",
                )
                FormField(
                    value = draft.content,
                    onValueChange = { draft = draft.copy(content = it) },
                    label = "Content",
                    singleLine = false,
                    minLines = 3,
                    isCode = true,
                    enabled = !isLocked,
                    testTag = "cloudflare.zone.dnsEditor.content",
                )
            }
        }

        RowSection("Routing") {
            GroupBlock {
                MenuField(
                    label = "TTL",
                    options = CloudflareDnsRecordDraft.TTL_OPTIONS.map { it.second }.let { if (draft.ttl in it) it else it + draft.ttl },
                    selected = draft.ttl,
                    optionLabel = CloudflareDnsRecordDraft::ttlLabel,
                    onSelect = { draft = draft.copy(ttl = it) },
                    enabled = !isLocked,
                    testTag = "cloudflare.zone.dnsEditor.ttl",
                )
            }
            if (canProxy) {
                ToggleRow(
                    title = "Proxy through Cloudflare",
                    subtitle = if (draft.proxied) "Traffic uses Cloudflare’s edge" else "DNS only",
                    checked = draft.proxied,
                    onCheckedChange = { draft = draft.copy(proxied = it) },
                    enabled = !isLocked,
                    testTag = "cloudflare.zone.dnsEditor.proxied",
                )
            }
            if (draft.showsPriority) {
                GroupBlock {
                    FormField(
                        value = draft.priority,
                        onValueChange = { draft = draft.copy(priority = it) },
                        label = "Priority",
                        placeholder = "0",
                        keyboardType = KeyboardType.Number,
                        enabled = !isLocked,
                        testTag = "cloudflare.zone.dnsEditor.priority",
                    )
                }
            }
        }

        RowSection("Metadata") {
            GroupBlock {
                FormField(
                    value = draft.comment,
                    onValueChange = { draft = draft.copy(comment = it) },
                    label = "Comment",
                    placeholder = "Optional",
                    enabled = !isLocked,
                    testTag = "cloudflare.zone.dnsEditor.comment",
                )
                FormField(
                    value = draft.tags,
                    onValueChange = { draft = draft.copy(tags = it) },
                    label = "Tags",
                    placeholder = "tag:value, owner:team",
                    enabled = !isLocked,
                    testTag = "cloudflare.zone.dnsEditor.tags",
                )
            }
        }

        if (record != null) {
            RowSection("Returned metadata") {
                ValueRow("Record ID", record.id, isCode = true, isCopyable = true)
                ValueRow("Can be proxied", yesNo(record.proxiable))
                ValueRow("Managed by Cloudflare", yesNo(record.locked))
                record.createdDate?.let { ValueRow("Created", CloudflareDates.formatDateTime(it)) }
                record.modifiedDate?.let { ValueRow("Modified", CloudflareDates.formatDateTime(it)) }
                record.commentModifiedDate?.let { ValueRow("Comment modified", CloudflareDates.formatDateTime(it)) }
                record.tagsModifiedDate?.let { ValueRow("Tags modified", CloudflareDates.formatDateTime(it)) }
                if (record.meta.isNotEmpty()) {
                    ValueRow("Metadata", ProviderJsonValue.Obj(record.meta).cloudflareDisplayText)
                }
            }
        }

        RowGroup {
            DisclosureRow(
                "Advanced JSON",
                showingAdvanced,
                { showingAdvanced = !showingAdvanced },
                Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                testTag = "cloudflare.zone.dnsEditor.advanced",
            )
            if (showingAdvanced) {
                if (draft.supportsPrivateRouting) {
                    ToggleRow(
                        title = "Private routing",
                        checked = draft.privateRouting,
                        onCheckedChange = { draft = draft.copy(privateRouting = it) },
                        enabled = !isLocked,
                    )
                }
                GroupBlock {
                    FormField(
                        value = draft.dataJson,
                        onValueChange = { draft = draft.copy(dataJson = it) },
                        label = "Structured data",
                        singleLine = false,
                        minLines = 4,
                        isCode = true,
                        enabled = !isLocked,
                        testTag = "cloudflare.zone.dnsEditor.data",
                    )
                    FormField(
                        value = draft.settingsJson,
                        onValueChange = { draft = draft.copy(settingsJson = it) },
                        label = "Settings",
                        singleLine = false,
                        minLines = 4,
                        isCode = true,
                        enabled = !isLocked,
                        testTag = "cloudflare.zone.dnsEditor.settings",
                    )
                }
            }
        }

        error?.let { CloudflareActionResultBanner(CloudflareActionBanner(it, isError = true)) }
        CloudflareWriteNotice()
        ThemedActionButton(
            text = if (record == null) "Create record" else "Save changes",
            onClick = { onSave(draft) },
            enabled = !isLocked,
            isBusy = isSaving,
            modifier = Modifier.fillMaxWidth(),
            testTag = "cloudflare.zone.dnsEditor.save",
        )
    }
}

/** iOS `CloudflareCachePurgeView` as a sheet. "Everything" requires typing the zone name. */
@Composable
fun CloudflareCachePurgeSheet(
    zoneName: String,
    error: String?,
    isPurging: Boolean,
    onContinue: (CloudflareCachePurgeKind, String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var kind by rememberSaveable { mutableStateOf(CloudflareCachePurgeKind.FILES) }
    var values by rememberSaveable { mutableStateOf("") }
    var confirmationText by rememberSaveable { mutableStateOf("") }
    SheetPage("Purge cache", onDismiss = onDismiss, testTag = "cloudflare.zone.purgeSheet") {
        Text(
            "Purging removes matching objects from Cloudflare’s edge. New requests refill the cache from your origin, which may briefly see more load.",
            style = Lines.type.supporting,
            color = Lines.colors.textSecondary,
        )
        RowSection("What to purge") {
            CloudflareCachePurgeKind.entries.forEach { option ->
                SelectableRow(
                    option.title,
                    isSelected = option == kind,
                    onClick = { kind = option },
                    subtitle = option.subtitle,
                    testTag = "cloudflare.zone.purgeSheet.kind.${option.name}",
                )
            }
        }
        if (kind != CloudflareCachePurgeKind.EVERYTHING) {
            FormField(
                value = values,
                onValueChange = { values = it },
                label = kind.inputLabel,
                singleLine = false,
                minLines = 4,
                isCode = true,
                supportingText = "Enter one value per line or separate values with commas.",
                testTag = "cloudflare.zone.purgeSheet.values",
            )
        } else {
            Text("Type $zoneName to continue.", style = Lines.type.body, color = Lines.colors.textPrimary)
            FormField(
                value = confirmationText,
                onValueChange = { confirmationText = it },
                label = "Zone name",
                placeholder = zoneName,
                isCode = true,
                isError = confirmationText.isNotEmpty() && confirmationText != zoneName,
                testTag = "cloudflare.zone.purgeSheet.confirmation",
            )
        }
        error?.let { CloudflareActionResultBanner(CloudflareActionBanner(it, isError = true)) }
        ThemedActionButton(
            text = "Continue",
            onClick = { onContinue(kind, values, confirmationText) },
            enabled = kind != CloudflareCachePurgeKind.EVERYTHING || confirmationText == zoneName,
            isBusy = isPurging,
            tone = if (kind == CloudflareCachePurgeKind.EVERYTHING) ThemedActionTone.DESTRUCTIVE else ThemedActionTone.PRIMARY,
            modifier = Modifier.fillMaxWidth(),
            testTag = "cloudflare.zone.purgeSheet.continue",
        )
    }
}

internal fun yesNo(value: Boolean?): String = when (value) {
    null -> "Not returned"
    true -> "Yes"
    false -> "No"
}
