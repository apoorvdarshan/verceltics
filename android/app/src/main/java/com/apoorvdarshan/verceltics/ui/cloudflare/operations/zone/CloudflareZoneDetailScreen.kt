package com.apoorvdarshan.verceltics.ui.cloudflare.operations.zone

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apoorvdarshan.verceltics.data.cloudflare.operations.CloudflareFormat
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CloudflareAnalyticsBreakdownItem
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CloudflareAnalyticsRange
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CloudflareDnsRecord
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CloudflareZoneAnalyticsBreakdowns
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CloudflareZoneAnalyticsSummary
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CloudflareZoneResourceIds
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.cloudflare.CloudflareZoneUi
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionResultBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareConfirmationHost
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareOperationsContext
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareWriteNotice
import com.apoorvdarshan.verceltics.ui.components.ControlSearchField
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.ButtonPair
import com.apoorvdarshan.verceltics.ui.components.lines.Choice
import com.apoorvdarshan.verceltics.ui.components.lines.ChoiceChips
import com.apoorvdarshan.verceltics.ui.components.lines.DetailHeader
import com.apoorvdarshan.verceltics.ui.components.lines.GroupLoading
import com.apoorvdarshan.verceltics.ui.components.lines.GroupNote
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.LineProgress
import com.apoorvdarshan.verceltics.ui.components.lines.LoadingRail
import com.apoorvdarshan.verceltics.ui.components.lines.Metric
import com.apoorvdarshan.verceltics.ui.components.lines.MetricTrio
import com.apoorvdarshan.verceltics.ui.components.lines.RowAction
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.RowMenu
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.SecondaryButton
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.Share
import com.apoorvdarshan.verceltics.ui.components.lines.ShareRows
import com.apoorvdarshan.verceltics.ui.components.lines.TextAction
import com.apoorvdarshan.verceltics.ui.components.lines.ValueRow
import com.apoorvdarshan.verceltics.ui.components.lines.groupItems
import com.apoorvdarshan.verceltics.ui.components.lines.sentenceCase
import com.apoorvdarshan.verceltics.ui.hosting.ProviderGridRow
import com.apoorvdarshan.verceltics.ui.hosting.ProviderListPage
import com.apoorvdarshan.verceltics.ui.hosting.adaptiveRows
import com.apoorvdarshan.verceltics.ui.pagespeed.matches
import com.apoorvdarshan.verceltics.ui.theme.Lines
import kotlinx.coroutines.launch

/** Port of iOS `CloudflareZoneDetailView`. */
@Composable
internal fun CloudflareZoneDetailScreen(
    zone: CloudflareZoneUi,
    viewModel: CloudflareZoneDetailViewModel,
    context: CloudflareOperationsContext,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val banner by viewModel.banner.collectAsStateWithLifecycle()
    val working by viewModel.working.collectAsStateWithLifecycle()
    val proAccess = LocalProAccess.current
    var search by rememberSaveable { mutableStateOf("") }
    var showingCustomRange by rememberSaveable { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(context.refreshSignal) { viewModel.onRefreshSignal(context.refreshSignal) }
    // iOS `onZoneChange`: let the dashboard reconcile a zone whose status or plan changed.
    LaunchedEffect(state.zone) {
        val loaded = state.zone ?: return@LaunchedEffect
        val differs = loaded.name != zone.name || loaded.status != zone.status || loaded.paused != zone.paused ||
            (loaded.plan?.name != null && loaded.plan.name != zone.planName)
        if (differs && !viewModel.inventoryReconciled) {
            viewModel.inventoryReconciled = true
            context.inventoryChanged()
        }
    }

    CloudflareConfirmationHost(viewModel)
    state.dnsEditor?.let { target ->
        CloudflareDnsRecordEditorSheet(
            zoneName = viewModel.zoneDisplayName,
            record = target.record,
            error = state.editorError,
            isSaving = (target.record?.id ?: CloudflareZoneResourceIds.NEW_DNS_RECORD) in working,
            onSave = viewModel::requestSaveRecord,
            onDismiss = viewModel::dismissEditor,
        )
    }
    if (state.showingPurge) {
        CloudflareCachePurgeSheet(
            zoneName = viewModel.zoneDisplayName,
            error = state.purgeError,
            isPurging = CloudflareZoneResourceIds.CACHE_PURGE in working,
            onContinue = viewModel::requestPurge,
            onDismiss = viewModel::dismissPurge,
        )
    }
    if (showingCustomRange) {
        CloudflareCustomRangeDialog(
            initialFrom = state.customFrom,
            initialTo = state.customTo,
            onApply = { from, to -> viewModel.selectCustomRange(from, to).also { if (it == null) showingCustomRange = false } },
            onDismiss = { showingCustomRange = false },
        )
    }

    val loaded = state.zone
    val name = loaded?.name ?: zone.name
    val accountId = loaded?.accountId ?: context.accountId
    val isActive = loaded?.isActive ?: zone.isActive
    val paused = loaded?.paused ?: zone.paused
    val status = loaded?.status ?: zone.status
    val filtered = state.dnsRecords.filter { it.matches(search) }

    ProviderListPage(
        "cloudflare.zoneDetail",
        modifier,
        isRefreshing = state.isZoneLoading || state.isAnalyticsLoading || state.isDnsLoading,
        onRefresh = { viewModel.load(force = true) },
    ) { page ->
        item("hero") {
            DetailHeader(
                loaded?.plan?.name ?: zone.planName ?: (loaded?.type ?: zone.type)?.replaceFirstChar { it.uppercase() }
                ?: "Cloudflare zone",
                status = if (paused == true) "Paused" else status?.sentenceCase() ?: "Unknown",
                statusColor = if (isActive) Lines.colors.success else Lines.colors.warning,
                testTag = "cloudflare.zone.hero",
            ) {
                ButtonPair(Modifier.widthIn(max = 560.dp)) { button ->
                    SecondaryButton(
                        "Open site",
                        onClick = { runCatching { uriHandler.openUri("https://$name") } },
                        modifier = button,
                        isCompact = true,
                        testTag = "cloudflare.zone.openSite",
                    )
                    if (!accountId.isNullOrEmpty()) {
                        SecondaryButton(
                            "Dashboard",
                            onClick = { runCatching { uriHandler.openUri("https://dash.cloudflare.com/$accountId/$name") } },
                            modifier = button,
                            isCompact = true,
                            testTag = "cloudflare.zone.dashboard",
                        )
                    }
                    SecondaryButton(
                        "Purge cache",
                        onClick = { proAccess.requestPro(viewModel::openPurge) },
                        modifier = button,
                        isBusy = CloudflareZoneResourceIds.CACHE_PURGE in working,
                        isCompact = true,
                        testTag = "cloudflare.zone.purge",
                    )
                }
            }
        }
        state.zoneError?.let { error ->
            item("zone-error") { Banner(error, title = "Zone details could not refresh") }
        }
        item("range") {
            Column(Modifier.padding(top = 18.dp)) {
                SectionTitle("Traffic", trailing = if (state.isAnalyticsLoading) ({ LineProgress(color = Lines.colors.lineHosting) }) else null)
                ChoiceChips(
                    choices = CloudflareAnalyticsRange.entries.map { Choice(it, it.displayName, testTag = "cloudflare.zone.range.${it.displayName}") },
                    selected = state.range,
                    onSelected = { range -> if (range == CloudflareAnalyticsRange.CUSTOM) showingCustomRange = true else viewModel.selectRange(range) },
                    modifier = Modifier.testTag("cloudflare.zone.rangeRail"),
                )
            }
        }
        val analytics = state.analytics
        if (analytics != null) {
            item("analytics") { AnalyticsSection(analytics, state.breakdowns?.encryptedBytes ?: 0) }
            val sections = state.breakdowns?.let(::breakdownSections).orEmpty()
            val columns = page.columns(minimumCellWidth = 360.dp, spacing = 40.dp, maximumColumns = 3)
            items(sections.adaptiveRows(columns), key = { row -> "breakdown-${row.first().title}" }) { row ->
                ProviderGridRow(row, columns, spacing = 40.dp) { section -> BreakdownPanel(section) }
            }
            state.breakdownError?.takeIf { state.breakdowns == null }?.let { error ->
                item("breakdown-error") { Banner(error, title = "Breakdowns didn’t load") }
            }
        } else if (state.analyticsError != null) {
            item("analytics-error") { Banner(state.analyticsError.orEmpty(), title = "Traffic didn’t load") }
        } else if (state.isAnalyticsLoading) {
            item("analytics-loading") { LoadingRail(rows = 3, contentDescription = "Loading traffic") }
        }
        item("links") {
            RowGroup(Modifier.padding(top = 18.dp)) {
                GroupRow(
                    "Zone and DNS settings",
                    subtitle = "DNSSEC, zone settings, quotas and DNS queries",
                    icon = Icons.Rounded.Tune,
                    showsChevron = true,
                    testTag = "cloudflare.zone.operationsLink",
                    onClick = { context.navigate(CloudflareZoneRoutes.operations(zone.id, name)) },
                )
                GroupRow(
                    "Security",
                    subtitle = "Firewall, rate limits, certificates and bots",
                    icon = Icons.Rounded.Shield,
                    showsChevron = true,
                    testTag = "cloudflare.zone.securityLink",
                    onClick = { context.navigate(CloudflareZoneRoutes.security(zone.id, name)) },
                )
            }
        }
        item("details") {
            RowSection("Zone") {
                ValueRow("Zone ID", zone.id, isCode = true, isCopyable = true)
                ValueRow("Account", loaded?.accountName ?: zone.accountName ?: "Unknown")
                ValueRow("Registrar", loaded?.originalRegistrar ?: "Unknown")
                ValueRow("Name servers", loaded?.nameServers?.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: "None returned")
                ValueRow("Development mode", if ((loaded?.developmentMode ?: 0) > 0) "Active" else "Off")
            }
        }
        item("write-notice") { CloudflareWriteNotice() }
        banner?.let { value -> item("banner") { CloudflareActionResultBanner(value, viewModel::dismissBanner) } }
        item("dns-header") {
            Column(Modifier.padding(top = 18.dp).testTag("cloudflare.zone.dnsSection")) {
                SectionTitle(
                    "DNS records",
                    count = filtered.size.takeIf { it > 0 }?.toString(),
                    trailing = { TextAction("Add record", { proAccess.requestPro(viewModel::openNewRecord) }, testTag = "cloudflare.zone.dns.add") },
                )
                ControlSearchField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = "Search DNS records",
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "cloudflare.zone.dnsSearch",
                )
            }
        }
        if (filtered.isEmpty() || state.isDnsLoading) {
            item("dns-empty") {
                RowGroup {
                    when {
                        state.isDnsLoading -> GroupLoading("Loading DNS records")
                        state.dnsError != null && state.dnsRecords.isEmpty() -> GroupNote("DNS unavailable", state.dnsError)
                        search.isEmpty() -> GroupNote("No DNS records", "Create a DNS record to begin routing this zone.")
                        else -> GroupNote("No matches", "No DNS records match “$search”.")
                    }
                }
            }
        } else {
            groupItems(filtered, key = { "dns-${it.id}" }) { record ->
                DnsRecordRow(
                    record = record,
                    working = record.id in working,
                    onEdit = { proAccess.requestPro { viewModel.openEditRecord(record) } },
                    onCopy = {
                        val value = record.content ?: record.name
                        scope.launch { runCatching { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("DNS record", value))) } }
                    },
                    onDelete = { proAccess.requestPro { viewModel.requestDeleteRecord(record) } },
                )
            }
        }
    }
}

@Composable
private fun AnalyticsSection(analytics: CloudflareZoneAnalyticsSummary, encryptedBytes: Long) {
    val totals = analytics.totals
    Column(Modifier.testTag("cloudflare.zone.analytics").padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        if (analytics.isWindowLimited) {
            Text(
                "This plan keeps less history, so these figures cover the ${analytics.windowLabel}.",
                style = Lines.type.supporting,
                color = Lines.colors.textSecondary,
            )
        }
        MetricTrio(
            listOf(
                Metric("Requests", CloudflareFormat.compact(totals.requests)),
                Metric("Visitors", CloudflareFormat.compact(totals.uniqueVisitors)),
                Metric("Cache hit", totals.cacheHitRate?.let { CloudflareFormat.percent(it) } ?: "None"),
            ),
        )
        CloudflareZoneTrafficChart(analytics.series, analytics.granularity)
        RowGroup {
            ValueRow("Bandwidth", CloudflareFormat.bytes(totals.bytes))
            ValueRow("Served from cache", CloudflareFormat.bytes(totals.cachedBytes))
            ValueRow("Page views", CloudflareFormat.grouped(totals.pageViews))
            ValueRow("HTTPS requests", totals.encryptedRequestRate?.let { CloudflareFormat.percent(it) } ?: "None")
            if (encryptedBytes > 0) ValueRow("Encrypted traffic", CloudflareFormat.bytes(encryptedBytes))
            ValueRow("Threats", CloudflareFormat.grouped(totals.threats))
        }
    }
}

private data class BreakdownSection(val title: String, val items: List<CloudflareAnalyticsBreakdownItem>)

private fun breakdownSections(breakdowns: CloudflareZoneAnalyticsBreakdowns): List<BreakdownSection> = listOf(
    BreakdownSection("Countries", breakdowns.countries),
    BreakdownSection("Status codes", breakdowns.statusCodes),
    BreakdownSection("Content types", breakdowns.contentTypes),
    BreakdownSection("Browsers", breakdowns.browsers),
    BreakdownSection("TLS versions", breakdowns.tlsProtocols),
    BreakdownSection("IP classes", breakdowns.ipClasses),
    BreakdownSection("Threat paths", breakdowns.threatTypes),
).filter { it.items.isNotEmpty() }

@Composable
private fun BreakdownPanel(section: BreakdownSection) {
    fun count(item: CloudflareAnalyticsBreakdownItem) = if (item.requests > 0) item.requests else item.pageViews
    val largest = section.items.maxOf(::count).coerceAtLeast(1)
    Column(Modifier.padding(top = 18.dp).testTag("cloudflare.zone.breakdown.${section.title}")) {
        SectionTitle(section.title)
        ShareRows(
            section.items.map { item ->
                Share(
                    item.label,
                    CloudflareFormat.compact(count(item)),
                    count(item) / largest.toFloat(),
                    contentDescription = listOfNotNull(item.label, "${CloudflareFormat.grouped(count(item))} requests", breakdownSubtitle(item))
                        .joinToString(", "),
                )
            },
            color = Lines.colors.lineHosting,
            key = section.title,
        )
    }
}

private fun breakdownSubtitle(item: CloudflareAnalyticsBreakdownItem): String? = buildList {
    if (item.bytes > 0) add(CloudflareFormat.bytes(item.bytes))
    if (item.threats > 0) add("${CloudflareFormat.grouped(item.threats)} threats")
    if (item.pageViews > 0) add("${CloudflareFormat.grouped(item.pageViews)} page views")
}.takeIf { it.isNotEmpty() }?.joinToString(", ")

@Composable
private fun DnsRecordRow(
    record: CloudflareDnsRecord,
    working: Boolean,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
) {
    val tag = "cloudflare.zone.dns.${record.id}"
    val isProxied = record.proxied == true
    Row(
        Modifier.fillMaxWidth().testTag(tag).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            record.type,
            modifier = Modifier.widthIn(min = 52.dp).align(Alignment.Top).padding(top = 1.dp),
            style = Lines.type.code.copy(fontWeight = FontWeight.SemiBold),
            color = if (isProxied) Lines.colors.lineHosting else Lines.colors.textSecondary,
            maxLines = 1,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    record.name,
                    modifier = Modifier.weight(1f, fill = false),
                    style = Lines.type.body,
                    color = Lines.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                )
                if (record.locked == true) {
                    Icon(Icons.Rounded.Lock, "Managed by Cloudflare", Modifier.size(14.dp), tint = Lines.colors.textTertiary)
                }
            }
            Text(
                record.content ?: "Structured record data",
                style = Lines.type.code,
                color = Lines.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
            if (isProxied) Text("Proxied", style = Lines.type.small, color = Lines.colors.textSecondary)
        }
        RowMenu(
            contentDescription = "Actions for ${record.name}",
            actions = listOfNotNull(
                RowAction("Edit record", Icons.Rounded.Edit, testTag = "$tag.edit", onClick = onEdit),
                RowAction("Copy value", Icons.Rounded.ContentCopy, testTag = "$tag.copy", onClick = onCopy),
                RowAction("Delete record", Icons.Rounded.Delete, isDestructive = true, testTag = "$tag.delete", onClick = onDelete)
                    .takeIf { record.locked != true },
            ),
            isWorking = working,
            testTag = "$tag.menu",
        )
    }
}
