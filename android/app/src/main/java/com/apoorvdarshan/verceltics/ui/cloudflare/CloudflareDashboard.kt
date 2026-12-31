package com.apoorvdarshan.verceltics.ui.cloudflare

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.data.cloudflare.CloudflareAuthMode
import com.apoorvdarshan.verceltics.ui.cloudflare.tools.CloudflareAdvancedSection
import com.apoorvdarshan.verceltics.ui.cloudflare.tools.CloudflareAdvancedToolsUi
import com.apoorvdarshan.verceltics.ui.components.AppPullToRefresh
import com.apoorvdarshan.verceltics.ui.components.ControlSearchField
import com.apoorvdarshan.verceltics.ui.components.SheetFrame
import com.apoorvdarshan.verceltics.ui.components.focusSearch
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.Chevron
import com.apoorvdarshan.verceltics.ui.components.lines.DotRailRow
import com.apoorvdarshan.verceltics.ui.components.lines.EmptyState
import com.apoorvdarshan.verceltics.ui.components.lines.MenuChip
import com.apoorvdarshan.verceltics.ui.components.lines.Metric
import com.apoorvdarshan.verceltics.ui.components.lines.MetricTrio
import com.apoorvdarshan.verceltics.ui.components.lines.ProviderStop
import com.apoorvdarshan.verceltics.ui.components.lines.Rail
import com.apoorvdarshan.verceltics.ui.components.lines.RailPosition
import com.apoorvdarshan.verceltics.ui.components.lines.RailRow
import com.apoorvdarshan.verceltics.ui.components.lines.RailTitle
import com.apoorvdarshan.verceltics.ui.components.lines.SectionGap
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.StatusText
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.SupportingText
import com.apoorvdarshan.verceltics.ui.components.lines.TextAction
import com.apoorvdarshan.verceltics.ui.components.lines.pressableRow
import com.apoorvdarshan.verceltics.ui.components.lines.railItems
import com.apoorvdarshan.verceltics.ui.components.lines.sentenceCase
import com.apoorvdarshan.verceltics.ui.hosting.ProviderContentMetrics
import com.apoorvdarshan.verceltics.ui.theme.Lines
import com.apoorvdarshan.verceltics.ui.vercel.VercelProjectIcon
import java.text.NumberFormat

@Composable
internal fun CloudflareDashboard(
    state: CloudflareUiState,
    metrics: ProviderContentMetrics,
    onSelectAccount: (String) -> Unit,
    onOpenResource: (CloudflareResourceKind, String) -> Unit,
    onDisconnect: () -> Unit,
    searchRequestId: Int,
    advancedTools: CloudflareAdvancedToolsUi?,
    onRefresh: () -> Unit,
) {
    val dashboard = requireNotNull(state.dashboard)
    val inventory = dashboard.inventory
    var query by rememberSaveable(dashboard.selectedAccountId) { mutableStateOf("") }
    var showsAccountPicker by rememberSaveable { mutableStateOf(false) }
    var lastHandledSearchRequestId by rememberSaveable(dashboard.selectedAccountId) { mutableIntStateOf(0) }
    val haptic = LocalHapticFeedback.current
    val searchFocusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(searchRequestId) {
        if (searchRequestId > 0 && searchRequestId != lastHandledSearchRequestId) {
            lastHandledSearchRequestId = searchRequestId
            listState.focusSearch(searchFocusRequester, keyboard)
        }
    }

    if (showsAccountPicker) {
        CloudflareAccountPicker(
            dashboard = dashboard,
            enabled = !state.isBusy,
            onDismiss = { showsAccountPicker = false },
            onSelect = {
                showsAccountPicker = false
                onSelectAccount(it)
            },
        )
    }

    val sections = remember(inventory, query) { inventory?.let { cloudflareSections(it, query) } }

    AppPullToRefresh(
        isRefreshing = state.operation == CloudflareOperation.REFRESHING,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
        enabled = state.operation == null || state.operation == CloudflareOperation.REFRESHING,
        testTag = "cloudflare.dashboardRefresh",
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().testTag("cloudflare.dashboard"),
            contentPadding = metrics.contentPadding(top = 0.dp, bottom = 40.dp),
        ) {
            item("summary") { AccountSummary(dashboard, advancedTools?.onOpenAccount) }
            if (dashboard.accounts.size > 1) {
                item("account-picker") {
                    MenuChip(
                        "Switch Cloudflare account",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            showsAccountPicker = true
                        },
                        enabled = !state.isBusy,
                        modifier = Modifier.padding(top = 14.dp),
                        testTag = "cloudflare.accountPicker",
                    )
                }
            }
            state.error?.let {
                item("error") {
                    Banner(
                        it,
                        Modifier.padding(top = 20.dp),
                        title = "Couldn’t refresh Cloudflare",
                        tone = StatusTone.DANGER,
                        actionText = "Try again",
                        onAction = onRefresh,
                        isAssertive = true,
                    )
                }
            }
            state.notice?.let { item("notice") { Banner(it, Modifier.padding(top = 20.dp), tone = StatusTone.NEUTRAL) } }
            if (dashboard.isPartial || dashboard.warnings.isNotEmpty() || inventory?.warnings?.isNotEmpty() == true) {
                item("warning") {
                    Banner(inventoryDisclosure(dashboard), Modifier.padding(top = 20.dp), title = "Some of this account didn’t load")
                }
            }
            if (sections == null) {
                item("no-account") {
                    Banner(
                        "This credential opens no Cloudflare account. Check its permissions, then try again.",
                        Modifier.padding(top = 20.dp),
                        title = "Nothing to show",
                    )
                }
            } else {
                item("search") {
                    ControlSearchField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = "Search Cloudflare",
                        modifier = Modifier.fillMaxWidth().padding(top = 26.dp),
                        testTag = "cloudflare.search",
                        focusRequester = searchFocusRequester,
                    )
                }
                if (query.isNotBlank() && sections.all { it.resources.isEmpty() }) {
                    item("no-matches") {
                        EmptyState(
                            title = "No matches",
                            message = "Nothing in this Cloudflare account matches “${query.trim()}”.",
                            actionText = "Clear search",
                            onAction = { query = "" },
                            testTag = "cloudflare.noMatches",
                        )
                    }
                } else {
                    resourceSections(sections, isSearching = query.isNotBlank(), columns = if (metrics.isRegular) 2 else 1, onOpenResource)
                }
            }
            advancedTools?.let { item("advanced") { CloudflareAdvancedSection(it, Modifier.padding(top = 14.dp)) } }
            item("disconnect") {
                TextAction(
                    cloudflareRemoveLabel(state),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onDisconnect()
                    },
                    color = Lines.colors.danger,
                    modifier = Modifier.padding(top = 14.dp),
                    testTag = "cloudflare.disconnect",
                )
            }
        }
    }
}

@Composable
private fun AccountSummary(dashboard: CloudflareDashboardUi, onOpen: (() -> Unit)?) {
    val haptic = LocalHapticFeedback.current
    val inventory = dashboard.inventory
    Column(
        if (onOpen == null) {
            Modifier
        } else {
            Modifier
                .testTag("cloudflare.summary.openAccount")
                .pressableRow(onClickLabel = "Open account details") {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onOpen()
                }
        },
    ) {
        RailRow(
            position = RailPosition.ONLY,
            lineColor = Lines.colors.lineHosting,
            stop = { ProviderStop(cloudflareProvider()) },
            modifier = Modifier.testTag("cloudflare.summary"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    RailTitle(dashboard.selectedAccount?.name ?: dashboard.profile.displayName, maxLines = 2)
                    SupportingText(cloudflareCredentialSubtitle(dashboard.profile))
                }
                if (onOpen != null) Chevron()
            }
        }
        MetricTrio(
            listOf(
                Metric("Zones", (inventory?.loadedZoneCount ?: 0).grouped()),
                Metric("Pages", (inventory?.loadedPagesProjectCount ?: 0).grouped()),
                Metric("Workers", (inventory?.loadedWorkerCount ?: 0).grouped()),
            ),
            modifier = Modifier.padding(top = 10.dp, bottom = 10.dp),
        )
    }
}

private fun Int.grouped(): String = NumberFormat.getIntegerInstance().format(this)

/** The login behind an account; a token that is no longer active says so. */
internal fun cloudflareCredentialSubtitle(profile: CloudflareProfileUi): String = when {
    profile.authMode == CloudflareAuthMode.GLOBAL_API_KEY || profile.tokenStatus.equals("active", ignoreCase = true) -> profile.credentialLabel
    else -> "Scoped API token, ${profile.tokenStatus.lowercase()}"
}

/** One zone, Pages project or Worker as a stop on its section's line. */
internal class CloudflareResourceUi(
    val kind: CloudflareResourceKind,
    val id: String,
    val title: String,
    val subtitle: String,
    val domain: String?,
    /** What is wrong with it, or null when nothing is. */
    val problem: String?,
    val testTag: String,
)

internal class CloudflareSectionUi(
    val title: String,
    val testTag: String,
    val loadedCount: Int,
    val emptyText: String,
    val resources: List<CloudflareResourceUi>,
)

internal fun cloudflareSections(inventory: CloudflareInventoryUi, query: String): List<CloudflareSectionUi> = listOf(
    CloudflareSectionUi(
        title = "Zones",
        testTag = "cloudflare.section.zones",
        loadedCount = inventory.loadedZoneCount,
        emptyText = "This account has no zones.",
        resources = inventory.zones.filter { it.matches(query) }.map { zone ->
            CloudflareResourceUi(
                kind = CloudflareResourceKind.ZONE,
                id = zone.id,
                title = zone.name,
                subtitle = listOfNotNull(zone.planName, zone.type?.let { "$it setup" }).joinToString(", ").ifBlank { "Cloudflare zone" },
                domain = zone.name,
                problem = if (zone.isActive) null else if (zone.paused == true) "Paused" else zone.status?.sentenceCase(),
                testTag = "cloudflare.zone.${zone.id}",
            )
        },
    ),
    CloudflareSectionUi(
        title = "Pages",
        testTag = "cloudflare.section.pages",
        loadedCount = inventory.loadedPagesProjectCount,
        emptyText = "This account has no Pages projects.",
        resources = inventory.pagesProjects.filter { it.matches(query) }.map { project ->
            val address = project.domains.firstOrNull() ?: project.subdomain
            CloudflareResourceUi(
                kind = CloudflareResourceKind.PAGES,
                id = project.id,
                title = project.name,
                subtitle = address ?: project.productionBranch?.let { "Production from $it" } ?: "Pages project",
                domain = address,
                problem = project.latestDeploymentStatus
                    ?.takeIf { it.lowercase() in setOf("failed", "failure", "error", "canceled", "cancelled") }
                    ?.let { "Latest deployment ${if (it.lowercase().startsWith("cancel")) "was canceled" else "failed"}" },
                testTag = "cloudflare.pages.${project.id}",
            )
        },
    ),
    CloudflareSectionUi(
        title = "Workers",
        testTag = "cloudflare.section.workers",
        loadedCount = inventory.loadedWorkerCount,
        emptyText = "This account has no Worker scripts.",
        resources = inventory.workers.filter { it.matches(query) }.map { worker ->
            CloudflareResourceUi(
                kind = CloudflareResourceKind.WORKER,
                id = worker.id,
                title = worker.id,
                subtitle = listOfNotNull(
                    worker.handlers.joinToString(", ").ifBlank { null }?.let { "Handles $it" },
                    worker.routes.size.takeIf { it > 0 }?.let { if (it == 1) "1 route" else "$it routes" },
                ).joinToString(", ").ifBlank { "Worker script" },
                domain = null,
                problem = null,
                testTag = "cloudflare.worker.${worker.id}",
            )
        },
    ),
)

private fun LazyListScope.resourceSections(
    sections: List<CloudflareSectionUi>,
    isSearching: Boolean,
    columns: Int,
    onOpen: (CloudflareResourceKind, String) -> Unit,
) {
    sections.filter { !isSearching || it.resources.isNotEmpty() }.forEach { section ->
        item(section.testTag) {
            SectionTitle(
                section.title,
                Modifier.padding(top = SectionGap).testTag(section.testTag),
                count = section.resources.size.let { if (it == section.loadedCount) it.grouped() else "$it of ${section.loadedCount}" },
            )
        }
        if (section.resources.isEmpty()) {
            item("${section.testTag}.empty") { SupportingText(section.emptyText) }
        }
        railItems(section.resources, key = { "${it.kind}-${it.id}" }, columns = columns) { resource, position, modifier ->
            ResourceRow(resource, position, modifier) { onOpen(resource.kind, resource.id) }
        }
    }
}

@Composable
private fun ResourceRow(resource: CloudflareResourceUi, position: RailPosition, modifier: Modifier, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    RailRow(
        position = position,
        lineColor = Lines.colors.lineHosting,
        stop = { VercelProjectIcon(domain = resource.domain, name = resource.title) },
        modifier = modifier
            .testTag(resource.testTag)
            .pressableRow(onClickLabel = "Open ${resource.title}") {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onClick()
            },
    ) {
        RailTitle(resource.title, overflow = TextOverflow.MiddleEllipsis)
        SupportingText(resource.subtitle)
        resource.problem?.let { StatusText(it, StatusTone.WARNING, Modifier.padding(top = 5.dp)) }
    }
}

@Composable
private fun CloudflareAccountPicker(
    dashboard: CloudflareDashboardUi,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    SheetFrame(
        "Cloudflare accounts",
        onDismiss = onDismiss,
        supporting = if (dashboard.accountsTruncatedForDisplay) {
            "Showing ${dashboard.accounts.size} of ${dashboard.loadedAccountCount} accounts"
        } else {
            null
        },
        testTag = "cloudflare.accountSheet",
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f, fill = false).testTag("cloudflare.accountList"),
            contentPadding = PaddingValues(start = Rail.PageMargin, end = Rail.PageMargin, bottom = 28.dp),
        ) {
            railItems(dashboard.accounts, key = CloudflareAccountUi::id) { account, position, modifier ->
                val isSelected = account.id == dashboard.selectedAccountId
                DotRailRow(
                    position = position,
                    lineColor = Lines.colors.lineHosting,
                    modifier = modifier
                        .testTag("cloudflare.account.${account.id}")
                        .semantics { selected = isSelected }
                        .pressableRow(enabled = enabled, role = Role.RadioButton) {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onSelect(account.id)
                        },
                ) {
                    RailTitle(
                        account.name,
                        maxLines = 2,
                        value = if (isSelected) "Current" else null,
                    )
                    account.type?.let { SupportingText("${it.sentenceCase()} account") }
                }
            }
        }
    }
}

private fun CloudflareZoneUi.matches(query: String): Boolean = query.isBlank() ||
    name.contains(query, ignoreCase = true) ||
    planName?.contains(query, ignoreCase = true) == true ||
    status?.contains(query, ignoreCase = true) == true

private fun CloudflarePagesProjectUi.matches(query: String): Boolean = query.isBlank() ||
    name.contains(query, ignoreCase = true) ||
    subdomain?.contains(query, ignoreCase = true) == true ||
    domains.any { it.contains(query, ignoreCase = true) }

private fun inventoryDisclosure(dashboard: CloudflareDashboardUi): String = buildList {
    if (!dashboard.accountsComplete) add("The account list is incomplete.")
    if (dashboard.accountsTruncatedForDisplay) {
        add("Showing ${dashboard.accounts.size} of ${dashboard.loadedAccountCount} accounts.")
    }
    dashboard.inventory?.let { inventory ->
        if (!inventory.zonesComplete) add("Zone inventory is incomplete.")
        if (!inventory.pagesComplete) add("Pages inventory is incomplete.")
        if (!inventory.workersComplete) add("Worker inventory is incomplete.")
        if (inventory.zonesTruncatedForDisplay) add("Showing ${inventory.zones.size} of ${inventory.loadedZoneCount} zones.")
        if (inventory.pagesTruncatedForDisplay) add("Showing ${inventory.pagesProjects.size} of ${inventory.loadedPagesProjectCount} Pages projects.")
        if (inventory.workersTruncatedForDisplay) add("Showing ${inventory.workers.size} of ${inventory.loadedWorkerCount} Workers.")
        addAll(inventory.warnings)
    }
    addAll(dashboard.warnings)
}.distinct().joinToString(" ").ifBlank { "Some Cloudflare inventory may be incomplete." }
