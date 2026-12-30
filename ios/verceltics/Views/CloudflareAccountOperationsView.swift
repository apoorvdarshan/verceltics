import SwiftUI

@Observable
@MainActor
final class CloudflareAccountOperationsViewModel {
    private struct CacheEntry {
        let account: CloudflareAccountSummary
        let members: [CloudflareAccountMember]
        let roles: [CloudflareAccountRole]
        let auditEvents: [CloudflareAccountAuditEvent]
        let membersError: String?
        let rolesError: String?
        let auditError: String?
        let accountError: String?
        let updatedAt: Date
    }

    @ResettableMemoryCache private static var cache: [String: CacheEntry] = [:]
    private static let cacheLifetime: TimeInterval = 300

    let api: CloudflareAPI
    var account: CloudflareAccountSummary

    var members: [CloudflareAccountMember] = []
    var roles: [CloudflareAccountRole] = []
    var auditEvents: [CloudflareAccountAuditEvent] = []
    var membersError: String?
    var rolesError: String?
    var auditError: String?
    var accountError: String?
    var isLoading = true
    private var loadGeneration = 0

    init(api: CloudflareAPI, account: CloudflareAccountSummary) {
        self.api = api
        self.account = account
        let key = "\(api.cacheScope)|account-operations|\(account.id)"
        if let cached = Self.cache[key] {
            self.account = cached.account
            members = cached.members
            roles = cached.roles
            auditEvents = cached.auditEvents
            membersError = cached.membersError
            rolesError = cached.rolesError
            auditError = cached.auditError
            accountError = cached.accountError
            isLoading = false
        }
    }

    private var cacheKey: String { "\(api.cacheScope)|account-operations|\(account.id)" }

    func load(forceRefresh: Bool = false) async {
        var hydratedCache = false
        if let cached = Self.cache[cacheKey] {
            account = cached.account
            members = cached.members
            roles = cached.roles
            auditEvents = cached.auditEvents
            hydratedCache = true
            isLoading = false
            membersError = cached.membersError
            rolesError = cached.rolesError
            auditError = cached.auditError
            accountError = cached.accountError
            if !forceRefresh,
               Date.now.timeIntervalSince(cached.updatedAt) < Self.cacheLifetime {
                return
            }
        }

        loadGeneration += 1
        let generation = loadGeneration
        isLoading = !hydratedCache

        let before = Date()
        let since = Calendar.current.date(byAdding: .day, value: -7, to: before) ?? before.addingTimeInterval(-604_800)
        async let accountResult = capture { try await api.fetchAccountOperationsDetail(accountID: account.id) }
        async let memberResult = capture { try await api.fetchAccountMembers(accountID: account.id) }
        async let roleResult = capture { try await api.fetchAccountRoles(accountID: account.id) }
        async let auditResult = capture {
            try await api.fetchAccountAuditEvents(accountID: account.id, since: since, before: before)
        }

        let results = await (accountResult, memberResult, roleResult, auditResult)
        if Task.isCancelled { return }
        guard generation == loadGeneration else { return }

        membersError = nil
        rolesError = nil
        auditError = nil
        accountError = nil
        var allSucceeded = true

        switch results.0 {
        case .success(let refreshed):
            account = refreshed
        case .failure(let error):
            allSucceeded = false
            accountError = error.localizedDescription
        }
        switch results.1 {
        case .success(let value):
            members = value.sorted { $0.displayName.localizedCaseInsensitiveCompare($1.displayName) == .orderedAscending }
        case .failure(let error):
            allSucceeded = false
            membersError = error.localizedDescription
        }
        switch results.2 {
        case .success(let value):
            roles = value.sorted { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
        case .failure(let error):
            allSucceeded = false
            rolesError = error.localizedDescription
        }
        switch results.3 {
        case .success(let value):
            auditEvents = value
        case .failure(let error):
            allSucceeded = false
            auditError = error.localizedDescription
        }

        Self.cache[cacheKey] = CacheEntry(
            account: account,
            members: members,
            roles: roles,
            auditEvents: auditEvents,
            membersError: membersError,
            rolesError: rolesError,
            auditError: auditError,
            accountError: accountError,
            updatedAt: allSucceeded ? .now : .distantPast
        )
        isLoading = false
    }

    private func capture<Value>(_ operation: () async throws -> Value) async -> Result<Value, Error> {
        do { return .success(try await operation()) }
        catch { return .failure(error) }
    }
}

struct CloudflareAccountOperationsView: View {
    let api: CloudflareAPI
    let email: String

    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @State private var viewModel: CloudflareAccountOperationsViewModel
    @State private var selectedAuditEvent: CloudflareAccountAuditEvent?
    @State private var selectedMember: CloudflareAccountMember?
    @State private var selectedRole: CloudflareAccountRole?

    init(api: CloudflareAPI, account: CloudflareAccountSummary, email: String) {
        self.api = api
        self.email = email
        _viewModel = State(wrappedValue: CloudflareAccountOperationsViewModel(api: api, account: account))
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()

            ScrollView {
                VStack(alignment: .leading, spacing: 28) {
                    accountHeader

                    if let error = viewModel.accountError {
                        CloudflareActionResultBanner(message: "Account refresh: \(error)", isError: true)
                    }

                    identityPanel
                    managementPanel
                    membersPanel
                    rolesPanel
                    auditPanel
                }
                .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
                .padding(.top, 2)
                .padding(.bottom, 32)
                .frame(maxWidth: horizontalSizeClass == .regular ? 820 : .infinity)
                .frame(maxWidth: .infinity)
            }
        }
        .navigationTitle("Account")
        .navigationBarTitleDisplayMode(.large)
        .task { await viewModel.load() }
        .refreshable { await viewModel.load(forceRefresh: true) }
        .sheet(item: $selectedAuditEvent) { event in
            NavigationStack {
                CloudflareAuditEventDetailView(event: event)
            }
        }
        .sheet(item: $selectedMember) { member in
            NavigationStack {
                CloudflareAccountMemberDetailView(member: member)
            }
        }
        .sheet(item: $selectedRole) { role in
            NavigationStack {
                CloudflareAccountRoleDetailView(role: role)
            }
        }
        .tint(AppTheme.lineHosting)
    }

    private var accountHeader: some View {
        CloudflareDetailHeader(
            subtitle: "\(viewModel.account.name), \(email)",
            isLoading: viewModel.isLoading
        )
    }

    private var identityPanel: some View {
        CloudflareGroup(title: "Details") {
            CloudflareDetailRow(icon: "number", title: "Account ID", value: viewModel.account.id)
            CloudflareDetailRow(icon: "building.2", title: "Name", value: viewModel.account.name)
            CloudflareDetailRow(icon: "person.text.rectangle", title: "Type", value: viewModel.account.type?.capitalized ?? "Not returned")
            CloudflareDetailRow(icon: "envelope.fill", title: "API user", value: email)
            if let date = viewModel.account.createdDate {
                CloudflareDetailRow(icon: "calendar", title: "Created", value: date.formatted(date: .abbreviated, time: .shortened))
            }
            CloudflareDetailRow(
                icon: "lock.shield.fill",
                title: "Two-factor requirement",
                value: booleanText(viewModel.account.settings?.enforceTwoFactor, trueText: "Required", falseText: "Not required"),
                valueColor: viewModel.account.settings?.enforceTwoFactor == true ? CloudflareStyle.green : AppTheme.textPrimary
            )
            CloudflareDetailRow(
                icon: "exclamationmark.bubble.fill",
                title: "Abuse contact",
                value: viewModel.account.settings?.abuseContactEmail ?? "Not returned"
            )
        }
    }

    @ViewBuilder
    private var managementPanel: some View {
        if viewModel.account.managedBy != nil {
            CloudflareGroup(title: "Managed by") {
                CloudflareDetailRow(
                    icon: "building.columns.fill",
                    title: "Parent organization",
                    value: viewModel.account.managedBy?.parentOrganizationName ?? "Name not returned"
                )
                CloudflareDetailRow(
                    icon: "number",
                    title: "Parent organization ID",
                    value: viewModel.account.managedBy?.parentOrganizationID ?? "Not returned"
                )
            }
        }
    }

    private var membersPanel: some View {
        CloudflareGroup(title: "Members", count: viewModel.members.count) {
            if viewModel.isLoading && viewModel.members.isEmpty {
                sectionLoading
            } else if let error = viewModel.membersError {
                sectionError(title: "Members unavailable", message: error)
            } else if viewModel.members.isEmpty {
                CloudflareEmptySection(icon: "person.2.slash", title: "No members returned", message: "Cloudflare did not return any memberships for this account.")
            } else {
                ForEach(Array(viewModel.members.enumerated()), id: \.element.id) { index, member in
                    Button { selectedMember = member } label: {
                        VStack(alignment: .leading, spacing: 9) {
                            HStack(alignment: .top, spacing: 11) {
                                Image(systemName: member.user?.twoFactorAuthenticationEnabled == true ? "person.badge.shield.checkmark.fill" : "person.crop.circle.fill")
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(member.user?.twoFactorAuthenticationEnabled == true ? CloudflareStyle.green : AppTheme.lineHosting)
                                    .frame(width: 28, height: 36)

                                VStack(alignment: .leading, spacing: 3) {
                                    Text(member.displayName)
                                        .font(.headline)
                                        .foregroundStyle(AppTheme.textPrimary)
                                    Text(member.resolvedEmail)
                                        .font(.footnote)
                                        .foregroundStyle(AppTheme.textSecondary)
                                    Text(member.roles.isEmpty ? "Policy-based access" : member.roles.map(\.name).joined(separator: ", "))
                                        .font(.footnote.weight(.semibold))
                                        .foregroundStyle(AppTheme.textSecondary)
                                        .lineLimit(2)
                                }
                                Spacer(minLength: 6)
                                CloudflareStatusPill(
                                    text: member.status?.sentenceCased ?? "Unknown",
                                    color: member.status == "accepted" ? CloudflareStyle.green : AppTheme.lineHosting
                                )
                            }

                            if member.user?.twoFactorAuthenticationEnabled != true {
                                Text("Two-factor sign-in is off")
                                    .font(.footnote)
                                    .foregroundStyle(AppTheme.warning)
                            }
                        }
                        .padding(.horizontal, 16)
                        .padding(.vertical, 13)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    if index < viewModel.members.count - 1 { insetDivider }
                }
            }
        }
    }

    private var rolesPanel: some View {
        CloudflareGroup(title: "Available roles", count: viewModel.roles.count) {
            if viewModel.isLoading && viewModel.roles.isEmpty {
                sectionLoading
            } else if let error = viewModel.rolesError {
                sectionError(title: "Roles unavailable", message: error)
            } else if viewModel.roles.isEmpty {
                CloudflareEmptySection(icon: "key.slash", title: "No roles returned", message: "No account roles were available to this API user.")
            } else {
                ForEach(Array(viewModel.roles.enumerated()), id: \.element.id) { index, role in
                    Button { selectedRole = role } label: {
                        VStack(alignment: .leading, spacing: 6) {
                            HStack {
                                Text(role.name)
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(AppTheme.textPrimary)
                                Spacer()
                                Text("\(role.permissions.count) grants")
                                    .font(.caption.weight(.semibold))
                                    .foregroundStyle(AppTheme.textSecondary)
                                CloudflareChevron()
                            }
                            if let description = role.description, !description.isEmpty {
                                Text(description)
                                    .font(.footnote)
                                    .foregroundStyle(AppTheme.textSecondary)
                                    .fixedSize(horizontal: false, vertical: true)
                            }
                            if !role.permissions.isEmpty {
                                Text(permissionSummary(role))
                                    .font(.mono(weight: .semibold))
                                    .foregroundStyle(AppTheme.textSecondary)
                                    .lineLimit(3)
                            }
                        }
                        .padding(.horizontal, 16)
                        .padding(.vertical, 12)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    if index < viewModel.roles.count - 1 { insetDivider }
                }
            }
        }
    }

    private var auditPanel: some View {
        CloudflareGroup(title: "Audit log, last 7 days", count: viewModel.auditEvents.count) {
            if viewModel.isLoading && viewModel.auditEvents.isEmpty {
                sectionLoading
            } else if let error = viewModel.auditError {
                sectionError(title: "Audit log unavailable", message: error)
            } else if viewModel.auditEvents.isEmpty {
                CloudflareEmptySection(icon: "checkmark.shield.fill", title: "No recent activity", message: "No account audit events were returned for the last seven days.")
            } else {
                ForEach(Array(viewModel.auditEvents.enumerated()), id: \.element.id) { index, event in
                    Button { selectedAuditEvent = event } label: {
                        HStack(spacing: 11) {
                            Image(systemName: auditIcon(event.action?.type))
                                .font(.subheadline.weight(.semibold))
                                .foregroundStyle(auditColor(event.action?.result))
                                .frame(width: 28, height: 34)
                            VStack(alignment: .leading, spacing: 3) {
                                Text(event.action?.description ?? event.action?.type?.capitalized ?? "Cloudflare activity")
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(AppTheme.textPrimary)
                                    .lineLimit(2)
                                Text(auditSubtitle(event))
                                    .font(.footnote)
                                    .foregroundStyle(AppTheme.textSecondary)
                                    .lineLimit(1)
                            }
                            Spacer(minLength: 7)
                            CloudflareChevron()
                        }
                        .padding(.horizontal, 16)
                        .padding(.vertical, 11)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    if index < viewModel.auditEvents.count - 1 { insetDivider }
                }
            }
        }
    }

    private var panelDivider: some View {
        Divider().overlay(AppTheme.divider)
    }

    private var insetDivider: some View {
        Divider().overlay(AppTheme.divider).padding(.leading, 63)
    }

    private var sectionLoading: some View {
        ProgressView()
            .tint(AppTheme.lineHosting)
            .frame(maxWidth: .infinity)
            .padding(.vertical, 26)
    }

    private func sectionError(title: String, message: String) -> some View {
        CloudflareEmptySection(icon: "exclamationmark.triangle.fill", title: title, message: message)
    }


    private func booleanText(_ value: Bool?, trueText: String = "On", falseText: String = "Off") -> String {
        guard let value else { return "Not returned" }
        return value ? trueText : falseText
    }

    private func permissionSummary(_ role: CloudflareAccountRole) -> String {
        role.permissions
            .sorted { $0.key < $1.key }
            .map { key, grant in
                let mode = grant.write == true ? "read/write" : grant.read == true ? "read" : "none"
                return "\(key.replacingOccurrences(of: "_", with: " ")): \(mode)"
            }
            .joined(separator: ", ")
    }

    private func auditIcon(_ type: String?) -> String {
        switch type?.lowercased() {
        case "create": "plus.circle.fill"
        case "delete": "trash.fill"
        case "update": "pencil.circle.fill"
        default: "eye.fill"
        }
    }

    private func auditColor(_ result: String?) -> Color {
        result?.lowercased() == "failure" ? CloudflareStyle.red : CloudflareStyle.green
    }

    private func auditSubtitle(_ event: CloudflareAccountAuditEvent) -> String {
        let actor = event.actor?.email ?? event.actor?.type ?? "Unknown actor"
        let date = event.date?.formatted(date: .abbreviated, time: .shortened) ?? "Unknown time"
        return "\(actor), \(date)"
    }
}

private struct CloudflareAccountMemberDetailView: View {
    let member: CloudflareAccountMember

    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 28) {
                    CloudflareGroup(title: "Member") {
                        CloudflareDetailRow(icon: "person.fill", title: "Name", value: member.displayName)
                        CloudflareDetailRow(icon: "envelope.fill", title: "Email", value: member.resolvedEmail)
                        CloudflareDetailRow(icon: "number", title: "Membership ID", value: member.id)
                        if let userID = member.user?.id {
                            CloudflareDetailRow(icon: "number", title: "User ID", value: userID)
                        }
                        CloudflareDetailRow(icon: "checkmark.circle.fill", title: "Status", value: member.status?.capitalized ?? "Not returned")
                        CloudflareDetailRow(
                            icon: "lock.shield.fill",
                            title: "Two-factor authentication",
                            value: member.user?.twoFactorAuthenticationEnabled == true ? "Enabled" : "Not enabled",
                            valueColor: member.user?.twoFactorAuthenticationEnabled == true ? CloudflareStyle.green : AppTheme.lineHosting
                        )
                    }

                    collectionPanel(
                        title: "Assigned roles",
                        icon: "person.badge.key.fill",
                        values: member.roles.map { role in
                            (role.name, role.description ?? role.id)
                        },
                        emptyMessage: "This membership has no legacy roles. Access may be policy based."
                    )

                    CloudflareGroup(title: "Policies", count: member.policies.count) {
                        if member.policies.isEmpty {
                            CloudflareEmptySection(icon: "checklist", title: "No policies returned", message: "This membership may use legacy account roles instead.")
                        } else {
                            ForEach(Array(member.policies.enumerated()), id: \.offset) { index, policy in
                                VStack(alignment: .leading, spacing: 7) {
                                    HStack {
                                        Text(policy.access?.sentenceCased ?? "Policy")
                                            .font(.footnote.weight(.semibold))
                                            .foregroundStyle(policy.access == "deny" ? CloudflareStyle.red : CloudflareStyle.green)
                                        Spacer()
                                        Text(policy.id)
                                            .font(.mono(size: 12, weight: .semibold))
                                            .foregroundStyle(AppTheme.textTertiary)
                                            .lineLimit(1)
                                            .truncationMode(.middle)
                                    }
                                    if !policy.permissionGroups.isEmpty {
                                        policyValue("Permission groups", value: .array(policy.permissionGroups))
                                    }
                                    if !policy.resourceGroups.isEmpty {
                                        policyValue("Resource groups", value: .array(policy.resourceGroups))
                                    }
                                }
                                .padding(.horizontal, 16)
                                .padding(.vertical, 12)
                                if index < member.policies.count - 1 {
                                    Divider().overlay(AppTheme.divider).padding(.leading, 16)
                                }
                            }
                        }
                    }
                }
                .padding()
                .frame(maxWidth: 720)
                .frame(maxWidth: .infinity)
            }
        }
        .navigationTitle("Member access")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar { ToolbarItem(placement: .topBarTrailing) { Button("Done") { dismiss() } } }
        .tint(AppTheme.lineHosting)
    }

    private func collectionPanel(
        title: String,
        icon: String,
        values: [(String, String)],
        emptyMessage: String
    ) -> some View {
        CloudflareGroup(title: title, count: values.count) {
            if values.isEmpty {
                CloudflareEmptySection(icon: icon, title: "None returned", message: emptyMessage)
            } else {
                ForEach(Array(values.enumerated()), id: \.offset) { _, value in
                    CloudflareDetailRow(icon: "key.fill", title: value.0, value: value.1)
                }
            }
        }
    }

    private func policyValue(_ title: String, value: CloudflareJSONValue) -> some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(title)
                .font(.caption.weight(.semibold))
                .foregroundStyle(AppTheme.textSecondary)
            Text(value.operationsDisplayText)
                .font(.footnote)
                .foregroundStyle(AppTheme.textSecondary)
                .fixedSize(horizontal: false, vertical: true)
                .textSelection(.enabled)
        }
    }
}

private struct CloudflareAccountRoleDetailView: View {
    let role: CloudflareAccountRole

    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 28) {
                    CloudflareGroup(title: "Role") {
                        CloudflareDetailRow(icon: "tag.fill", title: "Name", value: role.name)
                        CloudflareDetailRow(icon: "number", title: "Role ID", value: role.id)
                        if let description = role.description {
                            CloudflareDetailRow(icon: "text.alignleft", title: "Description", value: description)
                        }
                    }

                    CloudflareGroup(title: "Permission grants", count: role.permissions.count) {
                        if role.permissions.isEmpty {
                            CloudflareEmptySection(icon: "lock.slash", title: "No grants returned", message: "Cloudflare did not include permission grants for this role.")
                        } else {
                            ForEach(Array(role.permissions.sorted { $0.key < $1.key }.enumerated()), id: \.element.key) { index, entry in
                                HStack(spacing: 11) {
                                    Image(systemName: entry.value.write == true ? "pencil.and.list.clipboard" : "eye.fill")
                                        .font(.footnote.weight(.semibold))
                                        .foregroundStyle(entry.value.write == true ? AppTheme.lineHosting : CloudflareStyle.green)
                                        .frame(width: 28, height: 34)
                                    Text(entry.key.replacingOccurrences(of: "_", with: " ").capitalized)
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundStyle(AppTheme.textPrimary)
                                    Spacer()
                                    CloudflareStatusPill(
                                        text: entry.value.write == true ? "READ / WRITE" : entry.value.read == true ? "READ" : "NONE",
                                        color: entry.value.write == true ? AppTheme.lineHosting : entry.value.read == true ? CloudflareStyle.green : AppTheme.textTertiary
                                    )
                                }
                                .padding(.horizontal, 16)
                                .padding(.vertical, 10)
                                if index < role.permissions.count - 1 {
                                    Divider().overlay(AppTheme.divider).padding(.leading, 61)
                                }
                            }
                        }
                    }
                }
                .padding()
                .frame(maxWidth: 680)
                .frame(maxWidth: .infinity)
            }
        }
        .navigationTitle("Role details")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar { ToolbarItem(placement: .topBarTrailing) { Button("Done") { dismiss() } } }
        .tint(AppTheme.lineHosting)
    }
}

private struct CloudflareAuditEventDetailView: View {
    let event: CloudflareAccountAuditEvent

    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 28) {
                    detailPanel(title: "Action", icon: "bolt.fill", rows: [
                        ("Description", event.action?.description),
                        ("Type", event.action?.type),
                        ("Result", event.action?.result),
                        ("Time", event.date?.formatted(date: .complete, time: .standard)),
                        ("Event ID", event.eventID)
                    ])
                    detailPanel(title: "Actor", icon: "person.fill", rows: [
                        ("Email", event.actor?.email),
                        ("Actor ID", event.actor?.id),
                        ("Type", event.actor?.type),
                        ("Context", event.actor?.context),
                        ("IP address", event.actor?.ipAddress),
                        ("Token name", event.actor?.tokenName),
                        ("Token ID", event.actor?.tokenID)
                    ])
                    detailPanel(title: "Request", icon: "network", rows: [
                        ("Method", event.raw?.method),
                        ("Status code", event.raw?.statusCode.map(String.init)),
                        ("URI", event.raw?.uri),
                        ("Ray ID", event.raw?.cfRayID),
                        ("User agent", event.raw?.userAgent)
                    ])
                    detailPanel(title: "Resource", icon: "cube.fill", rows: [
                        ("Product", event.resource?.product),
                        ("Type", event.resource?.type),
                        ("Resource ID", event.resource?.id),
                        ("Scope", event.resource?.scope?.operationsDisplayText),
                        ("Zone", event.zone?.name),
                        ("Zone ID", event.zone?.id)
                    ])
                }
                .padding()
                .frame(maxWidth: 760)
                .frame(maxWidth: .infinity)
            }
        }
        .navigationTitle("Audit event")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button("Done") { dismiss() }
                    .font(.subheadline.weight(.semibold))
            }
        }
        .tint(AppTheme.lineHosting)
    }

    private func detailPanel(title: String, icon: String, rows: [(String, String?)]) -> some View {
        let populated = rows.filter { $0.1?.isEmpty == false }
        return CloudflareGroup(title: title) {
            ForEach(Array(populated.enumerated()), id: \.offset) { _, row in
                CloudflareDetailRow(icon: "circle.fill", title: row.0, value: row.1 ?? "")
            }
        }
    }
}
