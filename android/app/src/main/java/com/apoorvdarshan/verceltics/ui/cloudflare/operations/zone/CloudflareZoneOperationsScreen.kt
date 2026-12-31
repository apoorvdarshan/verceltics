package com.apoorvdarshan.verceltics.ui.cloudflare.operations.zone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareDates
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareFormat
import com.apoorvdarshan.verceltics.data.cloudflare.operations.cloudflareDisplayText
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CloudflareDnssecStatus
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CloudflareZoneDetail
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CloudflareZoneDnsSettings
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CloudflareZoneDnsSettingsDraft
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CloudflareZoneSetting
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CloudflareZoneSettingEditing
import com.apoorvdarshan.verceltics.data.network.ProviderJsonValue
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionResultBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareConfirmationHost
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareOperationsContext
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareWriteNotice
import com.apoorvdarshan.verceltics.ui.components.SheetPage
import com.apoorvdarshan.verceltics.ui.components.ThemedActionButton
import com.apoorvdarshan.verceltics.ui.components.lines.Choice
import com.apoorvdarshan.verceltics.ui.components.lines.ChoiceChips
import com.apoorvdarshan.verceltics.ui.components.lines.DetailHeader
import com.apoorvdarshan.verceltics.ui.components.lines.FormField
import com.apoorvdarshan.verceltics.ui.components.lines.GroupBlock
import com.apoorvdarshan.verceltics.ui.components.lines.GroupLoading
import com.apoorvdarshan.verceltics.ui.components.lines.GroupNote
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.LineProgress
import com.apoorvdarshan.verceltics.ui.components.lines.MenuField
import com.apoorvdarshan.verceltics.ui.components.lines.Metric
import com.apoorvdarshan.verceltics.ui.components.lines.MetricGrid
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.StatusText
import com.apoorvdarshan.verceltics.ui.components.lines.ToggleRow
import com.apoorvdarshan.verceltics.ui.components.lines.ValueRow
import com.apoorvdarshan.verceltics.ui.components.lines.sentenceCase
import com.apoorvdarshan.verceltics.ui.hosting.ProviderListPage
import com.apoorvdarshan.verceltics.ui.theme.Lines
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/** Port of iOS `CloudflareZoneOperationsView`. */
@Composable
internal fun CloudflareZoneOperationsScreen(
    viewModel: CloudflareZoneOperationsViewModel,
    zoneName: String,
    context: CloudflareOperationsContext,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val banner by viewModel.banner.collectAsStateWithLifecycle()
    val working by viewModel.working.collectAsStateWithLifecycle()
    val proAccess = LocalProAccess.current
    LaunchedEffect(context.refreshSignal) { viewModel.onRefreshSignal(context.refreshSignal) }

    CloudflareConfirmationHost(viewModel)
    state.editingSetting?.let { setting ->
        CloudflareZoneSettingEditorSheet(
            setting = setting,
            error = state.settingEditorError,
            isSaving = CloudflareZoneOperationsViewModel.settingWorkingId(setting.id) in working,
            onSave = { proposed -> viewModel.requestSaveSetting(setting, proposed) },
            onDismiss = viewModel::dismissSettingEditor,
        )
    }
    val dnsSettings = state.dnsSettings
    if (state.showingDnsSettingsEditor && dnsSettings != null) {
        CloudflareZoneDnsSettingsEditorSheet(
            settings = dnsSettings,
            error = state.dnsSettingsEditorError,
            isSaving = CloudflareZoneOperationsViewModel.WORKING_DNS_SETTINGS in working,
            onSave = viewModel::requestSaveDnsSettings,
            onDismiss = viewModel::dismissDnsSettingsEditor,
        )
    }

    val zone = state.zone
    ProviderListPage(
        "cloudflare.zoneOperations",
        modifier,
        isRefreshing = state.isLoading || state.isRefreshing,
        onRefresh = { viewModel.load(force = true) },
    ) {
        item("header") {
            DetailHeader(
                zone?.accountName ?: "Cloudflare zone",
                status = when {
                    zone == null -> null
                    zone.paused == true -> "Paused"
                    else -> zone.status?.sentenceCase() ?: "Unknown"
                },
                statusColor = if (zone?.isActive == true) Lines.colors.success else Lines.colors.warning,
            ) {
                SecondaryButton(
                    "Activation check",
                    onClick = { proAccess.requestPro(viewModel::requestActivationCheck) },
                    isBusy = CloudflareZoneOperationsViewModel.WORKING_ACTIVATION in working,
                    testTag = "cloudflare.zoneOps.activation",
                )
            }
        }
        state.zoneError?.let { error ->
            item("zone-error") { CloudflareActionResultBanner(CloudflareActionBanner("Zone refresh: $error", isError = true)) }
        }
        banner?.let { value -> item("banner") { CloudflareActionResultBanner(value, viewModel::dismissBanner) } }
        item("write-notice") { CloudflareWriteNotice() }
        item("dns-overview") { DnsOverview(state.isLoading, state) }
        item("dnssec") {
            DnssecPanel(
                dnssec = state.dnssec,
                isLoading = state.isLoading,
                error = state.dnssecError,
                working = CloudflareZoneOperationsViewModel.WORKING_DNSSEC in working,
                onToggle = { enabled -> proAccess.requestPro { viewModel.requestDnssec(enabled) } },
            )
        }
        item("dns-settings") {
            DnsSettingsPanel(
                state.dnsSettings,
                state.isLoading,
                state.dnsSettingsError,
                onEdit = { proAccess.requestPro(viewModel::openDnsSettingsEditor) },
            )
        }
        item("zone-settings") {
            ZoneSettingsPanel(
                state.settings,
                state.isLoading,
                state.settingsError,
                working,
                onEdit = { setting -> proAccess.requestPro { viewModel.openSettingEditor(setting) } },
            )
        }
        if (zone != null) {
            item("identity") { MetadataPanel("Identity and ownership", identityRows(zone)) }
            item("lifecycle") { MetadataPanel("Lifecycle", lifecycleRows(zone)) }
            item("nameservers") { MetadataPanel("Nameservers", nameserverRows(zone)) }
            zone.plan?.let { plan ->
                item("plan") {
                    MetadataPanel(
                        "Plan",
                        listOf(
                            "Plan ID" to plan.id,
                            "Name" to plan.name,
                            "Currency" to plan.currency,
                            "Billing frequency" to plan.frequency,
                            "Price" to plan.price?.let { planPrice(it, plan.currency, plan.frequency) },
                            "Subscribed" to onOff(plan.isSubscribed),
                            "Can subscribe" to onOff(plan.canSubscribe),
                            "Externally managed" to onOff(plan.externallyManaged),
                            "Legacy discount" to onOff(plan.legacyDiscount),
                            "Legacy plan ID" to plan.legacyId,
                        ),
                    )
                }
            }
            if (zone.meta.isNotEmpty()) {
                item("meta") {
                    RowSection("Zone metadata", count = zone.meta.size) {
                        zone.meta.entries.sortedBy { it.key }.forEach { (key, value) ->
                            ValueRow(key.replace('_', ' '), value.cloudflareDisplayText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DnsOverview(isLoading: Boolean, state: CloudflareZoneOperationsUiState) {
    val analytics = state.dnsAnalytics
    Column(Modifier.padding(top = 18.dp)) {
        SectionTitle(
            "DNS queries",
            supporting = listOfNotNull("Last 24 hours", analytics?.let { "${it.dataLag.toInt()} sec behind" }).joinToString(", "),
        )
        when {
            analytics != null -> MetricGrid(
                listOf(
                    Metric("Queries", metricText(analytics.total("queryCount"))),
                    Metric("Uncached", metricText(analytics.total("uncachedCount"))),
                    Metric("Stale", metricText(analytics.total("staleCount"))),
                    Metric("Rows", CloudflareFormat.grouped(analytics.rows.toLong())),
                ),
            )
            isLoading -> GroupLoading("Loading DNS queries", rows = 1)
            state.dnsAnalyticsError != null -> RowGroup { GroupNote("DNS analytics unavailable", state.dnsAnalyticsError) }
        }
        val usage = state.dnsUsage
        if (usage != null || state.dnsUsageError != null) {
            RowGroup(Modifier.padding(top = 22.dp)) {
                if (usage == null) {
                    GroupNote("DNS quota unavailable", state.dnsUsageError)
                } else {
                    ValueRow("Records used", CloudflareFormat.grouped(usage.recordUsage.toLong()))
                    ValueRow("Quota", usage.recordQuota?.let { CloudflareFormat.grouped(it.toLong()) } ?: "Set on the account")
                }
            }
        }
    }
}

@Composable
private fun DnssecPanel(
    dnssec: CloudflareDnssecStatus?,
    isLoading: Boolean,
    error: String?,
    working: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    RowSection("DNSSEC", testTag = "cloudflare.zoneOps.dnssec") {
        when {
            dnssec != null -> {
                GroupRow(
                    if (dnssec.isActive) "Zone signing is active" else "Zone signing is off",
                    subtitle = if (dnssec.isActive) {
                        "Verify the DS record remains published at your registrar."
                    } else {
                        "Enable DNSSEC to protect DNS responses from tampering."
                    },
                    trailing = {
                        StatusText(
                            dnssec.status?.sentenceCase() ?: "Unknown",
                            if (dnssec.isActive) Lines.colors.success else Lines.colors.warning,
                        )
                    },
                )
                dnssec.keyTag?.let { ValueRow("Key tag", it.toString()) }
                dnssec.algorithm?.let { ValueRow("Algorithm", it) }
                dnssec.digestType?.let { ValueRow("Digest type", it) }
                dnssec.ds?.let { ValueRow("DS record", it, isCode = true, isCopyable = true) }
                dnssec.digest?.let { ValueRow("Digest", it, isCode = true, isCopyable = true) }
                dnssec.publicKey?.let { ValueRow("Public key", it, isCode = true, isCopyable = true) }
                ValueRow("Multi-signer", onOff(dnssec.multiSigner))
                ValueRow("Pre-signed", onOff(dnssec.presigned))
                ValueRow("NSEC3", onOff(dnssec.useNsec3))
                dnssec.modifiedDate?.let { ValueRow("Modified", CloudflareDates.formatDateTime(it)) }
                GroupBlock {
                    SecondaryButton(
                        if (dnssec.isActive) "Disable DNSSEC" else "Enable DNSSEC",
                        onClick = { onToggle(!dnssec.isActive) },
                        isBusy = working,
                        isDestructive = dnssec.isActive,
                        testTag = "cloudflare.zoneOps.dnssecToggle",
                    )
                }
            }
            isLoading -> GroupLoading("Loading")
            else -> GroupNote("DNSSEC unavailable", error ?: "No DNSSEC status was returned.")
        }
    }
}

@Composable
private fun DnsSettingsPanel(settings: CloudflareZoneDnsSettings?, isLoading: Boolean, error: String?, onEdit: () -> Unit) {
    RowSection(
        "DNS configuration",
        actionText = if (settings == null) null else "Edit",
        onAction = onEdit,
        actionTestTag = "cloudflare.zoneOps.dnsSettings.edit",
        testTag = "cloudflare.zoneOps.dnsSettings",
    ) {
        when {
            settings != null -> {
                ValueRow("Flatten all CNAMEs", onOff(settings.flattenAllCnames))
                ValueRow("Foundation DNS", onOff(settings.foundationDns))
                ValueRow("Multi-provider DNS", onOff(settings.multiProvider))
                ValueRow("Secondary overrides", onOff(settings.secondaryOverrides))
                ValueRow(
                    "Zone mode",
                    settings.zoneMode?.let { mode -> mode.replace('_', ' ').split(' ').joinToString(" ") { it.replaceFirstChar(Char::uppercase) } }
                    ?: "Not returned",
                )
                settings.nameServerTtl?.let { ValueRow("Nameserver TTL", durationText(it)) }
                ValueRow("Nameserver type", settings.nameserversType ?: "Not returned")
                settings.nameserversSet?.let { ValueRow("Nameserver set", it.toString()) }
                settings.internalReferenceZoneId?.let { ValueRow("Internal fallback zone", it, isCode = true) }
                settings.soa?.let { soa ->
                    ValueRow("SOA primary", soa.primaryNameServer ?: "Cloudflare assigned")
                    ValueRow("SOA administrator", soa.responsibleName ?: "Not returned")
                    ValueRow("SOA refresh / retry", "${durationText(soa.refresh)} / ${durationText(soa.retry)}")
                    ValueRow("SOA expire / negative TTL", "${durationText(soa.expire)} / ${durationText(soa.minimumTtl)}")
                    ValueRow("SOA TTL", durationText(soa.ttl))
                }
            }
            isLoading -> GroupLoading("Loading")
            else -> GroupNote("DNS settings unavailable", error ?: "No DNS settings were returned.")
        }
    }
}

@Composable
private fun ZoneSettingsPanel(
    settings: List<CloudflareZoneSetting>,
    isLoading: Boolean,
    error: String?,
    working: Set<String>,
    onEdit: (CloudflareZoneSetting) -> Unit,
) {
    RowSection("Zone settings", count = settings.size, testTag = "cloudflare.zoneOps.settings") {
        when {
            isLoading && settings.isEmpty() -> GroupLoading("Loading")
            error != null -> GroupNote("Zone settings unavailable", error)
            settings.isEmpty() -> GroupNote("No settings returned", "Cloudflare returned an empty settings collection for this zone.")
            else -> settings.forEach { setting ->
                val editable = setting.editable && setting.isScalar
                val isWorking = CloudflareZoneOperationsViewModel.settingWorkingId(setting.id) in working
                GroupRow(
                    CloudflareZoneSetting.displayName(setting.id),
                    subtitle = setting.value.cloudflareDisplayText,
                    testTag = "cloudflare.zoneOps.setting.${setting.id}",
                    trailing = {
                        when {
                            isWorking -> LineProgress(color = Lines.colors.lineHosting, contentDescription = "Working")
                            editable -> Text("Edit", style = Lines.type.button, color = Lines.colors.lineHosting)
                            else -> Text(
                                if (setting.editable) "Advanced" else "Read only",
                                style = Lines.type.small,
                                color = Lines.colors.textTertiary,
                            )
                        }
                    },
                    onClick = if (editable && working.isEmpty()) ({ onEdit(setting) }) else null,
                )
            }
        }
    }
}

@Composable
private fun MetadataPanel(title: String, rows: List<Pair<String, String?>>) {
    val populated = rows.filter { !it.second.isNullOrEmpty() }
    RowSection(title) {
        populated.forEach { (label, value) -> ValueRow(label, value.orEmpty()) }
    }
}

private fun identityRows(zone: CloudflareZoneDetail) = listOf(
    "Zone ID" to zone.id,
    "Account" to zone.accountName,
    "Account ID" to zone.accountId,
    "Owner" to objectSummary(zone.owner),
    "Tenant" to objectSummary(zone.tenant),
    "Tenant unit" to objectSummary(zone.tenantUnit),
    "Verification key" to zone.verificationKey,
    "Permissions" to zone.permissions.takeIf { it.isNotEmpty() }?.joinToString(", "),
)

private fun lifecycleRows(zone: CloudflareZoneDetail) = listOf(
    "Status" to zone.status,
    "Paused" to onOff(zone.paused),
    "Type" to zone.type,
    "Development mode" to if ((zone.developmentMode ?: 0) > 0) "Active" else "Off",
    "Created" to zone.createdDate?.let(CloudflareDates::formatDateTime),
    "Modified" to zone.modifiedDate?.let(CloudflareDates::formatDateTime),
    "Activated" to zone.activatedDate?.let(CloudflareDates::formatDateTime),
    "Original registrar" to zone.originalRegistrar,
    "Original DNS host" to zone.originalDnsHost,
    "CNAME suffix" to zone.cnameSuffix,
)

private fun nameserverRows(zone: CloudflareZoneDetail) = listOf(
    "Assigned" to zone.nameServers.takeIf { it.isNotEmpty() }?.joinToString(", "),
    "Original" to zone.originalNameServers.takeIf { it.isNotEmpty() }?.joinToString(", "),
    "Vanity" to zone.vanityNameServers.takeIf { it.isNotEmpty() }?.joinToString(", "),
)

private fun objectSummary(value: Map<String, ProviderJsonValue>?): String? =
    value?.takeIf { it.isNotEmpty() }?.let { ProviderJsonValue.Obj(it).cloudflareDisplayText }

internal fun onOff(value: Boolean?): String = when (value) {
    null -> "Not returned"
    true -> "On"
    false -> "Off"
}

private fun metricText(value: Double?): String = value?.let { CloudflareFormat.compact(it.toLong()) } ?: "None"

/** iOS `Duration.formatted(.units([.hours, .minutes, .seconds], width: .abbreviated))`. */
internal fun durationText(value: Double?): String {
    value ?: return "Not returned"
    val total = value.toLong().coerceAtLeast(0)
    val parts = buildList {
        val hours = total / 3_600
        val minutes = total % 3_600 / 60
        val seconds = total % 60
        if (hours > 0) add("$hours hr")
        if (minutes > 0) add("$minutes min")
        if (seconds > 0 || isEmpty()) add("$seconds sec")
    }
    return parts.joinToString(", ")
}

private fun planPrice(price: Double, currency: String?, frequency: String?): String {
    val amount = runCatching {
        NumberFormat.getCurrencyInstance(Locale.getDefault()).apply { this.currency = Currency.getInstance(currency ?: "USD") }.format(price)
    }.getOrElse { String.format(Locale.US, "%.2f %s", price, currency ?: "USD") }
    return frequency?.let { "$amount / $it" } ?: amount
}

/** iOS `CloudflareZoneSettingEditor`. */
@Composable
private fun CloudflareZoneSettingEditorSheet(
    setting: CloudflareZoneSetting,
    error: String?,
    isSaving: Boolean,
    onSave: (ProviderJsonValue?) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(setting.id) { mutableStateOf(CloudflareZoneSettingEditing.initialText(setting.value)) }
    var toggle by remember(setting.id) { mutableStateOf(CloudflareZoneSettingEditing.initialToggle(setting.value)) }
    val displayName = CloudflareZoneSetting.displayName(setting.id)
    val options = CloudflareZoneSettingEditing.options(setting.id)
    val proposed = CloudflareZoneSettingEditing.proposedValue(setting.value, text, toggle)
    SheetPage(
        displayName,
        onDismiss = onDismiss,
        supporting = "Now ${setting.value.cloudflareDisplayText}",
        testTag = "cloudflare.zoneOps.settingEditor",
    ) {
        when {
            CloudflareZoneSettingEditing.isOnOffString(setting.value) || setting.value is ProviderJsonValue.Bool ->
                RowGroup { ToggleRow("Enabled", toggle, { toggle = it }, testTag = "cloudflare.zoneOps.settingEditor.toggle") }
            options.isNotEmpty() -> MenuField(
                label = "Value",
                options = if (text in options) options else options + text,
                selected = text,
                optionLabel = { it.sentenceCase() },
                onSelect = { text = it },
                testTag = "cloudflare.zoneOps.settingEditor.value",
            )
            else -> FormField(
                value = text,
                onValueChange = { text = it },
                label = "Value",
                isCode = CloudflareZoneSettingEditing.isNumeric(setting.value),
                keyboardType = if (CloudflareZoneSettingEditing.isNumeric(setting.value)) KeyboardType.Decimal else KeyboardType.Text,
                isError = proposed == null,
                testTag = "cloudflare.zoneOps.settingEditor.value",
            )
        }
        Text(
            "Cloudflare validates plan availability and allowed values when you save.",
            style = Lines.type.supporting,
            color = Lines.colors.textSecondary,
        )
        error?.let { CloudflareActionResultBanner(CloudflareActionBanner(it, isError = true)) }
        ThemedActionButton(
            text = "Save setting",
            onClick = { onSave(proposed) },
            enabled = proposed != null,
            isBusy = isSaving,
            modifier = Modifier.fillMaxWidth(),
            testTag = "cloudflare.zoneOps.settingEditor.save",
        )
    }
}

/** iOS `CloudflareZoneDNSSettingsEditor`. */
@Composable
private fun CloudflareZoneDnsSettingsEditorSheet(
    settings: CloudflareZoneDnsSettings,
    error: String?,
    isSaving: Boolean,
    onSave: (CloudflareZoneDnsSettingsDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(settings) { mutableStateOf(CloudflareZoneDnsSettingsDraft.from(settings)) }
    SheetPage("DNS settings", onDismiss = onDismiss, testTag = "cloudflare.zoneOps.dnsSettingsEditor") {
        CloudflareWriteNotice()
        RowSection("Resolution") {
            ToggleRow(
                "Flatten all CNAMEs",
                draft.flattenAllCnames,
                { draft = draft.copy(flattenAllCnames = it) },
                subtitle = "Flatten CNAME records throughout this zone.",
                testTag = "cloudflare.zoneOps.dnsSettingsEditor.flatten",
            )
            ToggleRow(
                "Multi-provider DNS",
                draft.multiProvider,
                { draft = draft.copy(multiProvider = it) },
                subtitle = "Respect other providers’ apex NS records.",
            )
            ToggleRow(
                "Secondary overrides",
                draft.secondaryOverrides,
                { draft = draft.copy(secondaryOverrides = it) },
                subtitle = "Allow proxied overrides for Secondary DNS.",
            )
            ToggleRow(
                "Foundation DNS",
                draft.foundationDns,
                { draft = draft.copy(foundationDns = it) },
                subtitle = "Use Advanced Nameservers when the plan supports it.",
            )
        }
        Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle("Zone mode and TTL")
            ChoiceChips(
                choices = CloudflareZoneDnsSettingsDraft.ZONE_MODES.map { (value, label) ->
                    Choice(value, label, testTag = "cloudflare.zoneOps.dnsSettingsEditor.mode.$label")
                },
                selected = draft.zoneMode,
                onSelected = { draft = draft.copy(zoneMode = it) },
            )
            FormField(
                value = draft.nameServerTtl,
                onValueChange = { draft = draft.copy(nameServerTtl = it) },
                label = "Nameserver TTL, 30 to 86,400 seconds",
                placeholder = "86400",
                isCode = true,
                keyboardType = KeyboardType.Number,
                testTag = "cloudflare.zoneOps.dnsSettingsEditor.ttl",
            )
        }
        error?.let { CloudflareActionResultBanner(CloudflareActionBanner(it, isError = true)) }
        ThemedActionButton(
            text = "Save DNS settings",
            onClick = { onSave(draft) },
            isBusy = isSaving,
            modifier = Modifier.fillMaxWidth(),
            testTag = "cloudflare.zoneOps.dnsSettingsEditor.save",
        )
    }
}
