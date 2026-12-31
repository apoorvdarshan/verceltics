package com.apoorvdarshan.verceltics.ui.cloudflare.operations.zone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CLOUDFLARE_ACCESS_RULE_MODES
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CLOUDFLARE_ACCESS_RULE_TARGETS
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CLOUDFLARE_SECURITY_LEVELS
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CloudflareAccessRuleDraft
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CloudflarePrettyJson
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.CloudflareSecurityItem
import com.apoorvdarshan.verceltics.data.cloudflare.operations.zone.cloudflareHumanize
import com.apoorvdarshan.verceltics.ui.billing.LocalProAccess
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareActionResultBanner
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareConfirmationHost
import com.apoorvdarshan.verceltics.ui.cloudflare.operations.CloudflareOperationsContext
import com.apoorvdarshan.verceltics.ui.components.AppMenu
import com.apoorvdarshan.verceltics.ui.components.AppMenuItem
import com.apoorvdarshan.verceltics.ui.components.SheetPage
import com.apoorvdarshan.verceltics.ui.components.ThemedActionButton
import com.apoorvdarshan.verceltics.ui.components.lines.Choice
import com.apoorvdarshan.verceltics.ui.components.lines.ChoiceChips
import com.apoorvdarshan.verceltics.ui.components.lines.CodeBlock
import com.apoorvdarshan.verceltics.ui.components.lines.DetailHeader
import com.apoorvdarshan.verceltics.ui.components.lines.DisclosureRow
import com.apoorvdarshan.verceltics.ui.components.lines.FormField
import com.apoorvdarshan.verceltics.ui.components.lines.GroupLoading
import com.apoorvdarshan.verceltics.ui.components.lines.GroupNote
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.LineProgress
import com.apoorvdarshan.verceltics.ui.components.lines.Metric
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.RowIconAction
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.SectionTitle
import com.apoorvdarshan.verceltics.ui.components.lines.TextAction
import com.apoorvdarshan.verceltics.ui.components.lines.ValueRow
import com.apoorvdarshan.verceltics.ui.components.lines.sentenceCase
import com.apoorvdarshan.verceltics.ui.hosting.ProviderListPage
import com.apoorvdarshan.verceltics.ui.theme.Lines

/** Port of iOS `CloudflareSecurityCenterView`. */
@Composable
internal fun CloudflareSecurityCenterScreen(
    viewModel: CloudflareSecurityCenterViewModel,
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
    if (state.showingAccessRuleEditor) {
        CloudflareAccessRuleEditorSheet(
            error = state.accessRuleEditorError,
            isSaving = CloudflareSecurityCenterViewModel.WORKING_ACCESS_ADD in working,
            onSave = viewModel::requestCreateAccessRule,
            onDismiss = viewModel::dismissAccessRuleEditor,
        )
    }
    state.selectedItem?.let { item -> CloudflareSecurityItemSheet(item, onDismiss = viewModel::dismissItem) }

    val snapshot = state.snapshot
    ProviderListPage(
        "cloudflare.securityCenter",
        modifier,
        isRefreshing = state.isLoading || state.isRefreshing,
        onRefresh = { viewModel.load(force = true) },
    ) {
        item("posture") {
            DetailHeader(
                "Firewall, rate limits, certificates and bots",
                metrics = listOf(
                    Metric("WAF", snapshot.rulesets.size.toString()),
                    Metric("Access", snapshot.accessRules.size.toString()),
                    Metric("Rate limits", snapshot.rateLimits.size.toString()),
                ),
            )
        }
        item("security-level") {
            SecurityLevelPanel(
                level = snapshot.securityLevel,
                working = CloudflareSecurityCenterViewModel.WORKING_SECURITY_LEVEL in working,
                onChange = viewModel::requestSecurityLevel,
            )
        }
        banner?.let { value -> item("banner") { CloudflareActionResultBanner(value, viewModel::dismissBanner) } }
        if (snapshot.warnings.isNotEmpty()) item("warnings") { WarningsPanel(snapshot.warnings) }
        item("waf") {
            SecurityPanel(
                "WAF rulesets",
                snapshot.rulesets,
                "No WAF rulesets were returned for this zone.",
                testTag = "cloudflare.security.waf",
            ) { item -> context.navigate(CloudflareZoneRoutes.ruleset(viewModel.zoneId, item)) }
        }
        item("access") {
            AccessRulesPanel(
                rules = snapshot.accessRules,
                working = working,
                onAdd = { proAccess.requestPro(viewModel::openAccessRuleEditor) },
                onDelete = { rule -> proAccess.requestPro { viewModel.requestDeleteAccessRule(rule) } },
            )
        }
        item("rate") {
            SecurityPanel(
                "Rate limits",
                snapshot.rateLimits,
                "No legacy rate limits were returned. Ruleset-based rate limiting may appear under WAF.",
                onOpen = viewModel::showItem,
            )
        }
        item("certificates") {
            SecurityPanel("Certificates", snapshot.certificates, "No edge or custom certificate packs were returned.", onOpen = viewModel::showItem)
        }
        item("page-shield") {
            SecurityPanel("Page Shield", snapshot.pageShield, "Page Shield policies are unavailable or not configured.", onOpen = viewModel::showItem)
        }
        item("bots") {
            SecurityPanel("Bot management", snapshot.botManagement, "Bot management configuration is unavailable on this plan.", onOpen = viewModel::showItem)
        }
        item("api-shield") {
            SecurityPanel("API Shield", snapshot.apiShield, "API Shield configuration is unavailable or not configured.", onOpen = viewModel::showItem)
        }
    }
}

@Composable
private fun SecurityLevelPanel(level: String?, working: Boolean, onChange: (String) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    val proAccess = LocalProAccess.current
    RowGroup(testTag = "cloudflare.security.level") {
        GroupRow(
            "Security level",
            subtitle = cloudflareHumanize(level ?: "Not returned"),
            trailing = {
                if (working) {
                    LineProgress(color = Lines.colors.lineHosting, contentDescription = "Working")
                } else {
                    Box {
                        TextAction("Change", { proAccess.requestPro { isOpen = true } }, testTag = "cloudflare.security.level.change")
                        AppMenu(isOpen, onDismissRequest = { isOpen = false }) {
                            CLOUDFLARE_SECURITY_LEVELS.forEach { option ->
                                AppMenuItem(
                                    cloudflareHumanize(option),
                                    onClick = {
                                        isOpen = false
                                        onChange(option)
                                    },
                                    isSelected = option == level,
                                    testTag = "cloudflare.security.level.$option",
                                )
                            }
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun WarningsPanel(warnings: List<String>) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    RowGroup {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
            DisclosureRow("Not included in this plan", isExpanded, { isExpanded = !isExpanded }, supporting = warnings.size.toString())
            if (isExpanded) {
                Column(Modifier.padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    warnings.forEach { Text(it, style = Lines.type.supporting, color = Lines.colors.textSecondary) }
                }
            }
        }
    }
}

@Composable
private fun SecurityPanel(
    title: String,
    items: List<CloudflareSecurityItem>,
    emptyMessage: String,
    testTag: String? = null,
    onOpen: (CloudflareSecurityItem) -> Unit,
) {
    RowSection(title, count = items.size, testTag = testTag) {
        if (items.isEmpty()) {
            GroupNote("Nothing returned", emptyMessage)
        } else {
            items.forEach { item ->
                GroupRow(
                    item.title,
                    subtitle = item.rowSubtitle,
                    showsChevron = true,
                    testTag = "cloudflare.security.item.${item.id}",
                    onClick = { onOpen(item) },
                )
            }
        }
    }
}

@Composable
private fun AccessRulesPanel(
    rules: List<CloudflareSecurityItem>,
    working: Set<String>,
    onAdd: () -> Unit,
    onDelete: (CloudflareSecurityItem) -> Unit,
) {
    RowSection(
        "IP access rules",
        count = rules.size,
        actionText = "Add",
        onAction = onAdd,
        actionTestTag = "cloudflare.security.access.add",
        testTag = "cloudflare.security.access",
    ) {
        if (rules.isEmpty()) {
            GroupNote("No IP access rules", "Create a rule for an IP, network, ASN or country.")
        } else {
            rules.forEach { rule ->
                GroupRow(
                    rule.title,
                    subtitle = rule.rowSubtitle,
                    testTag = "cloudflare.security.access.${rule.id}",
                    trailing = {
                        RowIconAction(
                            Icons.Rounded.Delete,
                            "Delete ${rule.title}",
                            onClick = { onDelete(rule) },
                            isWorking = CloudflareSecurityCenterViewModel.accessWorkingId(rule.id) in working,
                            color = Lines.colors.danger,
                            testTag = "cloudflare.security.access.${rule.id}.delete",
                        )
                    },
                )
            }
        }
    }
}

/** iOS `CloudflareSecurityItemDetailView`: the item plus its raw returned configuration. */
@Composable
internal fun CloudflareSecurityItemSheet(item: CloudflareSecurityItem, onDismiss: () -> Unit) {
    SheetPage(item.title, onDismiss = onDismiss, supporting = item.subtitle?.takeIf(String::isNotBlank), testTag = "cloudflare.security.itemSheet") {
        RowGroup {
            item.status?.takeIf(String::isNotEmpty)?.let { ValueRow("Status", it.sentenceCase()) }
            ValueRow("ID", item.id, isCode = true, isCopyable = true)
        }
        SectionTitle("Returned configuration", Modifier.padding(top = 12.dp))
        CodeBlock(CloudflarePrettyJson.write(item.raw), testTag = "cloudflare.security.itemSheet.raw")
    }
}

/** iOS `CloudflareAccessRuleEditor`. */
@Composable
private fun CloudflareAccessRuleEditorSheet(
    error: String?,
    isSaving: Boolean,
    onSave: (CloudflareAccessRuleDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf(CloudflareAccessRuleDraft()) }
    SheetPage("Add IP access rule", onDismiss = onDismiss, testTag = "cloudflare.security.accessEditor") {
        Text(
            "The action applies immediately to matching requests for this zone.",
            style = Lines.type.supporting,
            color = Lines.colors.textSecondary,
        )
        Text("Target", style = Lines.type.button, color = Lines.colors.textPrimary)
        ChoiceChips(
            choices = CLOUDFLARE_ACCESS_RULE_TARGETS.map { Choice(it, cloudflareHumanize(it), testTag = "cloudflare.security.accessEditor.target.${cloudflareHumanize(it)}") },
            selected = draft.target,
            onSelected = { draft = draft.copy(target = it) },
        )
        FormField(
            value = draft.value,
            onValueChange = { draft = draft.copy(value = it) },
            label = "Value",
            placeholder = draft.valuePlaceholder,
            isCode = true,
            keyboardType = if (draft.target == "asn") KeyboardType.Number else KeyboardType.Ascii,
            testTag = "cloudflare.security.accessEditor.value",
        )
        Text("Action", style = Lines.type.button, color = Lines.colors.textPrimary)
        ChoiceChips(
            choices = CLOUDFLARE_ACCESS_RULE_MODES.map { Choice(it, cloudflareHumanize(it), testTag = "cloudflare.security.accessEditor.mode.${cloudflareHumanize(it)}") },
            selected = draft.mode,
            onSelected = { draft = draft.copy(mode = it) },
        )
        FormField(
            value = draft.notes,
            onValueChange = { draft = draft.copy(notes = it) },
            label = "Optional note",
            testTag = "cloudflare.security.accessEditor.notes",
        )
        error?.let { CloudflareActionResultBanner(CloudflareActionBanner(it, isError = true)) }
        ThemedActionButton(
            text = "Create rule",
            onClick = { onSave(draft) },
            enabled = draft.canSubmit,
            isBusy = isSaving,
            modifier = Modifier.fillMaxWidth(),
            testTag = "cloudflare.security.accessEditor.create",
        )
    }
}

/** Port of iOS `CloudflareRulesetDetailView`. */
@Composable
internal fun CloudflareRulesetDetailScreen(
    viewModel: CloudflareRulesetDetailViewModel,
    rulesetId: String,
    title: String,
    subtitle: String?,
    status: String?,
    context: CloudflareOperationsContext,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(context.refreshSignal) { viewModel.onRefreshSignal(context.refreshSignal) }
    state.selectedItem?.let { item -> CloudflareSecurityItemSheet(item, onDismiss = viewModel::dismissItem) }
    ProviderListPage(
        "cloudflare.rulesetDetail",
        modifier,
        isRefreshing = state.isLoading || state.isRefreshing,
        onRefresh = { viewModel.load(force = true) },
    ) {
        item("card") {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                DetailHeader(subtitle?.takeIf(String::isNotBlank) ?: "Ruleset", status = status?.takeIf(String::isNotEmpty)?.sentenceCase())
                RowGroup { ValueRow("Ruleset ID", rulesetId, isCode = true, isCopyable = true) }
            }
        }
        item("rules") {
            RowSection("Rules", count = state.rules.size) {
                when {
                    state.isLoading && state.rules.isEmpty() -> GroupLoading("Loading rules")
                    state.error != null && state.rules.isEmpty() ->
                        GroupNote("Rules unavailable", state.error.orEmpty())
                    state.rules.isEmpty() ->
                        GroupNote("No rules", "This ruleset did not return individual rules.")
                    else -> state.rules.forEach { rule ->
                        GroupRow(
                            rule.title,
                            subtitle = rule.rowSubtitle,
                            showsChevron = true,
                            testTag = "cloudflare.ruleset.rule.${rule.id}",
                            onClick = { viewModel.showItem(rule) },
                        )
                    }
                }
            }
        }
    }
}
