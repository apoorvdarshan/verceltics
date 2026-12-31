package com.apoorvdarshan.verceltics.ui.cloudflare.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareAccountAuditEvent
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareAccountDetail
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareAccountMember
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareAccountRole
import com.apoorvdarshan.verceltics.data.cloudflare.tools.CloudflareToolsFormat
import com.apoorvdarshan.verceltics.data.network.ProviderJsonValue
import com.apoorvdarshan.verceltics.ui.components.SheetPage
import com.apoorvdarshan.verceltics.ui.components.lines.Banner
import com.apoorvdarshan.verceltics.ui.components.lines.DetailHeader
import com.apoorvdarshan.verceltics.ui.components.lines.GroupBlock
import com.apoorvdarshan.verceltics.ui.components.lines.GroupLoading
import com.apoorvdarshan.verceltics.ui.components.lines.GroupNote
import com.apoorvdarshan.verceltics.ui.components.lines.GroupRow
import com.apoorvdarshan.verceltics.ui.components.lines.Metric
import com.apoorvdarshan.verceltics.ui.components.lines.RowGroup
import com.apoorvdarshan.verceltics.ui.components.lines.RowSection
import com.apoorvdarshan.verceltics.ui.components.lines.StatusText
import com.apoorvdarshan.verceltics.ui.components.lines.StatusTone
import com.apoorvdarshan.verceltics.ui.components.lines.ValueRow
import com.apoorvdarshan.verceltics.ui.components.lines.sentenceCase
import com.apoorvdarshan.verceltics.ui.hosting.ProviderListPage
import com.apoorvdarshan.verceltics.ui.theme.Lines

/** Port of iOS `CloudflareAccountDetailView`. Settings come from a live `/accounts/{id}` read. */
@Composable
internal fun CloudflareAccountDetailScreen(
    context: CloudflareToolsContext,
    detail: CloudflareToolLoad<CloudflareAccountDetail>,
    onRetry: () -> Unit,
    onOpenOperations: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loaded = (detail as? CloudflareToolLoad.Loaded)?.value
    ProviderListPage(
        "cloudflare.account",
        modifier,
    ) { _ ->
        item("header") {
            DetailHeader(
                listOf(context.accountName, context.credentialLabel).joinToString(", "),
                status = "Connected",
                metrics = listOf(
                    Metric("Zones", CloudflareToolsFormat.count(context.zoneCount)),
                    Metric("Pages", CloudflareToolsFormat.count(context.pagesCount)),
                    Metric("Workers", CloudflareToolsFormat.count(context.workerCount)),
                ),
                testTag = "cloudflare.account.header",
            )
        }
        item("operations") {
            RowGroup {
                GroupRow(
                    "Account operations",
                    subtitle = "Members, roles, policies and the audit log",
                    showsChevron = true,
                    testTag = "cloudflare.account.operations",
                    onClick = onOpenOperations,
                )
            }
        }
        if (detail is CloudflareToolLoad.Failed) {
            item("error") {
                Banner(
                    "Account settings: ${detail.message}",
                    tone = StatusTone.DANGER,
                    actionText = "Try again",
                    onAction = onRetry,
                    testTag = "cloudflare.account.error",
                    isAssertive = true,
                )
            }
        }
        item("identity") {
            RowSection("Identity") {
                ValueRow("Account ID", context.accountId, isCode = true)
                ValueRow("Name", loaded?.name ?: context.accountName)
                ValueRow("Type", (loaded?.type ?: context.accountType)?.let(CloudflareToolsFormat::titleCase) ?: "Standard")
                ValueRow("Credential", context.credentialLabel)
                CloudflareToolsFormat.dateTime(loaded?.createdOn)?.let { ValueRow("Created", it) }
            }
        }
        item("security") {
            RowSection("Security policy", testTag = "cloudflare.account.security") {
                when (detail) {
                    CloudflareToolLoad.Idle, CloudflareToolLoad.Loading -> GroupLoading("Reading account settings", rows = 2)
                    else -> {
                        ValueRow(
                            "Two-factor sign-in",
                            when (loaded?.enforceTwoFactor) {
                                null -> "Not returned"
                                true -> "Required"
                                false -> "Not required"
                            },
                            valueColor = if (loaded?.enforceTwoFactor == true) {
                                Lines.colors.success
                            } else {
                                Lines.colors.textPrimary
                            },
                        )
                        ValueRow("Abuse contact", loaded?.abuseContactEmail ?: "Not returned")
                    }
                }
            }
        }
    }
}

/** Port of iOS `CloudflareAccountOperationsView`. */
@Composable
internal fun CloudflareAccountOperationsScreen(
    context: CloudflareToolsContext,
    state: CloudflareAccountOperationsUiState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshot = state.snapshot
    val account = snapshot?.account
    var selectedMember by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedRole by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedAudit by rememberSaveable { mutableStateOf<String?>(null) }

    snapshot?.members?.firstOrNull { it.id == selectedMember }?.let { member ->
        MemberSheet(member) { selectedMember = null }
    }
    snapshot?.roles?.firstOrNull { it.id == selectedRole }?.let { role ->
        RoleSheet(role) { selectedRole = null }
    }
    snapshot?.auditEvents?.firstOrNull { it.id == selectedAudit }?.let { event ->
        AuditSheet(event) { selectedAudit = null }
    }

    ProviderListPage(
        "cloudflare.accountOperations",
        modifier,
        isRefreshing = state.isLoading,
        onRefresh = onRetry,
    ) { _ ->
        item("header") {
            DetailHeader(listOf(account?.name ?: context.accountName, context.credentialLabel).joinToString(", "))
        }
        state.error?.let { error ->
            item("load-error") {
                Banner(
                    error,
                    tone = StatusTone.DANGER,
                    actionText = "Try again",
                    onAction = onRetry,
                    testTag = "cloudflare.accountOperations.error",
                    isAssertive = true,
                )
            }
        }
        snapshot?.accountError?.let { error ->
            item("account-error") { Banner("Account refresh: $error", tone = StatusTone.DANGER, isAssertive = true) }
        }
        item("metadata") {
            RowSection("Details") {
                ValueRow("Account ID", account?.id ?: context.accountId, isCode = true)
                ValueRow("Name", account?.name ?: context.accountName)
                ValueRow("Type", account?.type?.let(CloudflareToolsFormat::titleCase) ?: "Not returned")
                ValueRow("API user", context.credentialLabel)
                CloudflareToolsFormat.dateTime(account?.createdOn)?.let { ValueRow("Created", it) }
                ValueRow(
                    "Two-factor sign-in",
                    when (account?.enforceTwoFactor) {
                        null -> "Not returned"
                        true -> "Required"
                        false -> "Not required"
                    },
                    valueColor = if (account?.enforceTwoFactor == true) Lines.colors.success else Lines.colors.textPrimary,
                )
                ValueRow("Abuse contact", account?.abuseContactEmail ?: "Not returned")
            }
        }
        if (account?.isManaged == true) {
            item("managed") {
                RowSection("Managed by") {
                    ValueRow("Parent organization", account.managedByParentOrganizationName ?: "Name not returned")
                    ValueRow("Parent organization ID", account.managedByParentOrganizationId ?: "Not returned", isCode = true)
                }
            }
        }
        sectionPanel(
            key = "members",
            title = "Members",
            items = snapshot?.members.orEmpty(),
            isLoading = state.isLoading,
            error = snapshot?.membersError,
            unavailableTitle = "Members unavailable",
            emptyTitle = "No members returned",
            emptyMessage = "Cloudflare did not return any memberships for this account.",
        ) { member -> MemberRow(member) { selectedMember = member.id } }
        sectionPanel(
            key = "roles",
            title = "Available roles",
            items = snapshot?.roles.orEmpty(),
            isLoading = state.isLoading,
            error = snapshot?.rolesError,
            unavailableTitle = "Roles unavailable",
            emptyTitle = "No roles returned",
            emptyMessage = "No account roles were available to this Cloudflare credential.",
        ) { role -> RoleRow(role) { selectedRole = role.id } }
        sectionPanel(
            key = "audit",
            title = "Audit log, last 7 days",
            items = snapshot?.auditEvents.orEmpty(),
            isLoading = state.isLoading,
            error = snapshot?.auditError,
            unavailableTitle = "Audit log unavailable",
            emptyTitle = "No recent activity",
            emptyMessage = "No account audit events were returned for the last seven days.",
        ) { event -> AuditRow(event) { selectedAudit = event.id } }
    }
}

private fun <T> LazyListScope.sectionPanel(
    key: String,
    title: String,
    items: List<T>,
    isLoading: Boolean,
    error: String?,
    unavailableTitle: String,
    emptyTitle: String,
    emptyMessage: String,
    row: @Composable (T) -> Unit,
) {
    item("$key-panel") {
        RowSection(title, count = items.size, testTag = "cloudflare.accountOperations.$key") {
            when {
                isLoading && items.isEmpty() -> GroupLoading("Loading ${title.replaceFirstChar(Char::lowercase)}")
                error != null -> GroupNote(unavailableTitle, error)
                items.isEmpty() -> GroupNote(emptyTitle, emptyMessage)
                else -> items.forEach { value ->
                    row(value)
                }
            }
        }
    }
}

@Composable
private fun MemberRow(member: CloudflareAccountMember, onClick: () -> Unit) {
    val access = if (member.roles.isEmpty()) "Policy-based access" else member.roles.joinToString(", ") { it.name }
    GroupRow(
        member.displayName,
        subtitle = listOfNotNull(
            member.resolvedEmail.takeIf { it != member.displayName },
            access,
            "Two-factor sign-in is off".takeUnless { member.twoFactorEnabled },
        ).joinToString("\n"),
        showsChevron = true,
        testTag = "cloudflare.accountOperations.member.${member.id}",
        trailing = if (member.status == "accepted") {
            null
        } else {
            { StatusText(member.status?.sentenceCase() ?: "Unknown", Lines.colors.warning) }
        },
        onClick = onClick,
    )
}

@Composable
private fun RoleRow(role: CloudflareAccountRole, onClick: () -> Unit) {
    GroupRow(
        role.name,
        subtitle = role.description?.takeIf(String::isNotEmpty) ?: role.permissionSummary,
        subtitleLines = 2,
        showsChevron = true,
        testTag = "cloudflare.accountOperations.role.${role.id}",
        trailing = {
            Text(
                if (role.permissions.size == 1) "1 grant" else "${role.permissions.size} grants",
                style = Lines.type.small,
                color = Lines.colors.textSecondary,
            )
        },
        onClick = onClick,
    )
}

@Composable
private fun AuditRow(event: CloudflareAccountAuditEvent, onClick: () -> Unit) {
    GroupRow(
        event.title,
        subtitle = "${event.actorEmail ?: event.actorType ?: "Unknown actor"}, ${CloudflareToolsFormat.dateTime(event.actionTime) ?: "Unknown time"}",
        showsChevron = true,
        testTag = "cloudflare.accountOperations.audit.${event.id}",
        trailing = if (event.isFailure) ({ StatusText("Failed", Lines.colors.danger) }) else null,
        onClick = onClick,
    )
}

/** iOS `CloudflareAccountMemberDetailView`. */
@Composable
private fun MemberSheet(member: CloudflareAccountMember, onDismiss: () -> Unit) {
    SheetPage("Member access", onDismiss = onDismiss, testTag = "cloudflare.accountOperations.memberSheet") {
        RowSection("Member") {
            ValueRow("Name", member.displayName)
            ValueRow("Email", member.resolvedEmail)
            ValueRow("Membership ID", member.id, isCode = true)
            member.user?.id?.let { ValueRow("User ID", it, isCode = true) }
            ValueRow("Status", member.status?.let(CloudflareToolsFormat::titleCase) ?: "Not returned")
            ValueRow(
                "Two-factor authentication",
                if (member.twoFactorEnabled) "Enabled" else "Not enabled",
                valueColor = if (member.twoFactorEnabled) Lines.colors.success else Lines.colors.warning,
            )
        }
        RowSection("Assigned roles", count = member.roles.size) {
            if (member.roles.isEmpty()) {
                GroupNote("None returned", "This membership has no legacy roles. Access may be policy based.")
            } else {
                member.roles.forEach { ValueRow(it.name, it.description ?: it.id) }
            }
        }
        RowSection("Policies", count = member.policies.size) {
            if (member.policies.isEmpty()) {
                GroupNote("No policies returned", "This membership may use legacy account roles instead.")
            } else {
                member.policies.forEach { policy ->
                    GroupBlock(spacing = 8.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            StatusText(
                                policy.access?.sentenceCase() ?: "Policy",
                                if (policy.access == "deny") Lines.colors.danger else Lines.colors.success,
                            )
                            Text(
                                policy.id,
                                Modifier.weight(1f),
                                style = Lines.type.code,
                                color = Lines.colors.textTertiary,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                overflow = TextOverflow.MiddleEllipsis,
                            )
                        }
                        if (policy.permissionGroups.isNotEmpty()) PolicyValue("Permission groups", ProviderJsonValue.Arr(policy.permissionGroups))
                        if (policy.resourceGroups.isNotEmpty()) PolicyValue("Resource groups", ProviderJsonValue.Arr(policy.resourceGroups))
                    }
                }
            }
        }
    }
}

@Composable
private fun PolicyValue(title: String, value: ProviderJsonValue) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = Lines.type.small, color = Lines.colors.textSecondary)
        SelectionContainer {
            Text(CloudflareToolsFormat.displayText(value), style = Lines.type.supporting)
        }
    }
}

/** iOS `CloudflareAccountRoleDetailView`. */
@Composable
private fun RoleSheet(role: CloudflareAccountRole, onDismiss: () -> Unit) {
    SheetPage("Role details", onDismiss = onDismiss, testTag = "cloudflare.accountOperations.roleSheet") {
        RowSection("Role") {
            ValueRow("Name", role.name)
            ValueRow("Role ID", role.id, isCode = true)
            role.description?.let { ValueRow("Description", it) }
        }
        RowSection("Permission grants", count = role.permissions.size) {
            if (role.permissions.isEmpty()) {
                GroupNote("No grants returned", "Cloudflare did not include permission grants for this role.")
            } else {
                val entries = role.permissions.entries.sortedBy { it.key }
                entries.forEach { (key, grant) ->
                    ValueRow(
                        CloudflareToolsFormat.titleCase(key),
                        when {
                            grant.write == true -> "Read and write"
                            grant.read == true -> "Read"
                            else -> "None"
                        },
                    )
                }
            }
        }
    }
}

/** iOS `CloudflareAuditEventDetailView`. */
@Composable
private fun AuditSheet(event: CloudflareAccountAuditEvent, onDismiss: () -> Unit) {
    SheetPage("Audit event", onDismiss = onDismiss, testTag = "cloudflare.accountOperations.auditSheet") {
        AuditFacts("Action", listOf(
            "Description" to event.actionDescription,
            "Type" to event.actionType,
            "Result" to event.actionResult,
            "Time" to CloudflareToolsFormat.dateTime(event.actionTime),
            "Event ID" to event.eventId,
        ))
        AuditFacts("Actor", listOf(
            "Email" to event.actorEmail,
            "Actor ID" to event.actorId,
            "Type" to event.actorType,
            "Context" to event.actorContext,
            "IP address" to event.actorIpAddress,
            "Token name" to event.actorTokenName,
            "Token ID" to event.actorTokenId,
        ))
        AuditFacts("Request", listOf(
            "Method" to event.rawMethod,
            "Status code" to event.rawStatusCode?.toString(),
            "URI" to event.rawUri,
            "Ray ID" to event.rawCfRayId,
            "User agent" to event.rawUserAgent,
        ))
        AuditFacts("Resource", listOf(
            "Product" to event.resourceProduct,
            "Type" to event.resourceType,
            "Resource ID" to event.resourceId,
            "Scope" to event.resourceScope?.let(CloudflareToolsFormat::displayText),
            "Zone" to event.zoneName,
            "Zone ID" to event.zoneId,
        ))
    }
}

@Composable
private fun AuditFacts(title: String, rows: List<Pair<String, String?>>) {
    val populated = rows.filter { !it.second.isNullOrEmpty() }
    RowSection(title) {
        if (populated.isEmpty()) {
            GroupNote("Nothing returned", "Cloudflare did not include ${title.lowercase()} details for this event.")
        } else {
            populated.forEach { (label, value) -> ValueRow(label, value.orEmpty()) }
        }
    }
}
