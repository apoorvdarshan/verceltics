import SwiftUI

@Observable
@MainActor
final class CloudflareSecurityCenterViewModel {
    private struct CacheEntry {
        let snapshot: CloudflareSecuritySnapshot
        let updatedAt: Date
    }

    @ResettableMemoryCache private static var cache: [String: CacheEntry] = [:]
    private static let cacheLifetime: TimeInterval = 180

    let api: CloudflareAPI
    let zone: CloudflareZone

    var snapshot = CloudflareSecuritySnapshot()
    var isLoading = true
    var workingAction: String?
    var actionMessage: String?
    var actionFailed = false
    private var loadGeneration = 0

    init(api: CloudflareAPI, zone: CloudflareZone) {
        self.api = api
        self.zone = zone
        let key = "\(api.cacheScope)|security|\(zone.id)"
        if let cached = Self.cache[key] {
            snapshot = cached.snapshot
            isLoading = false
        }
    }

    private var cacheKey: String { "\(api.cacheScope)|security|\(zone.id)" }

    func load(forceRefresh: Bool = false) async {
        var hydratedCache = false
        if let cached = Self.cache[cacheKey] {
            snapshot = cached.snapshot
            hydratedCache = true
            isLoading = false
            if !forceRefresh,
               Date.now.timeIntervalSince(cached.updatedAt) < Self.cacheLifetime {
                return
            }
        }

        loadGeneration += 1
        let generation = loadGeneration
        isLoading = !hydratedCache

        async let securityLevelResult = capture { try await api.fetchZoneSecurityLevel(zoneID: zone.id) }
        async let wafResult = capture { try await api.fetchZoneSecurityItems(zoneID: zone.id, category: .wafRulesets) }
        async let accessResult = capture { try await api.fetchZoneSecurityItems(zoneID: zone.id, category: .accessRules) }
        async let ratesResult = capture { try await api.fetchZoneSecurityItems(zoneID: zone.id, category: .rateLimits) }
        async let certificatesResult = capture { try await api.fetchZoneSecurityItems(zoneID: zone.id, category: .certificates) }
        async let pageShieldResult = capture { try await api.fetchZoneSecurityItems(zoneID: zone.id, category: .pageShield) }
        async let botResult = capture { try await api.fetchZoneSecurityItems(zoneID: zone.id, category: .botManagement) }
        async let apiShieldResult = capture { try await api.fetchZoneSecurityItems(zoneID: zone.id, category: .apiShield) }

        let results = await (
            securityLevelResult, wafResult, accessResult, ratesResult,
            certificatesResult, pageShieldResult, botResult, apiShieldResult
        )
        if Task.isCancelled { return }
        guard generation == loadGeneration else { return }

        var refreshed = snapshot
        refreshed.warnings = []
        switch results.0 {
        case .success(let value): refreshed.securityLevel = value
        case .failure(let error): refreshed.warnings.append("Security level: \(error.localizedDescription)")
        }
        switch results.1 {
        case .success(let value): refreshed.rulesets = value
        case .failure(let error): refreshed.warnings.append("WAF rulesets: \(error.localizedDescription)")
        }
        switch results.2 {
        case .success(let value): refreshed.accessRules = value
        case .failure(let error): refreshed.warnings.append("IP access rules: \(error.localizedDescription)")
        }
        switch results.3 {
        case .success(let value): refreshed.rateLimits = value
        case .failure(let error): refreshed.warnings.append("Rate limits: \(error.localizedDescription)")
        }
        switch results.4 {
        case .success(let value): refreshed.certificates = value
        case .failure(let error): refreshed.warnings.append("Certificates: \(error.localizedDescription)")
        }
        switch results.5 {
        case .success(let value): refreshed.pageShield = value
        case .failure(let error): refreshed.warnings.append("Page Shield: \(error.localizedDescription)")
        }
        switch results.6 {
        case .success(let value): refreshed.botManagement = value
        case .failure(let error): refreshed.warnings.append("Bot management: \(error.localizedDescription)")
        }
        switch results.7 {
        case .success(let value): refreshed.apiShield = value
        case .failure(let error): refreshed.warnings.append("API Shield: \(error.localizedDescription)")
        }
        snapshot = refreshed
        updateCache()
        isLoading = false
    }

    func updateSecurityLevel(_ level: String, confirmation: CloudflareMutationConfirmation) async {
        await perform("security-level", success: "Security level updated to \(level.replacingOccurrences(of: "_", with: " ")).") {
            snapshot.securityLevel = try await api.updateZoneSecurityLevel(
                zoneID: zone.id,
                level: level,
                confirmation: confirmation
            )
        }
    }

    func createAccessRule(
        target: String,
        value: String,
        mode: String,
        notes: String?,
        confirmation: CloudflareMutationConfirmation
    ) async {
        await perform("access-add", success: "IP access rule created.") {
            _ = try await api.createZoneAccessRule(
                zoneID: zone.id,
                target: target,
                value: value,
                mode: mode,
                notes: notes,
                confirmation: confirmation
            )
            await load(.accessRules)
        }
    }

    func deleteAccessRule(
        _ rule: CloudflareSecurityItem,
        confirmation: CloudflareMutationConfirmation
    ) async {
        await perform("access-\(rule.id)", success: "IP access rule deleted.") {
            try await api.deleteZoneAccessRule(
                zoneID: zone.id,
                ruleID: rule.id,
                confirmation: confirmation
            )
            snapshot.accessRules.removeAll { $0.id == rule.id }
            updateCache()
        }
    }

    private func load(_ category: CloudflareSecurityCategory) async {
        do {
            let values = try await api.fetchZoneSecurityItems(zoneID: zone.id, category: category)
            switch category {
            case .wafRulesets: snapshot.rulesets = values
            case .accessRules: snapshot.accessRules = values
            case .rateLimits: snapshot.rateLimits = values
            case .certificates: snapshot.certificates = values
            case .pageShield: snapshot.pageShield = values
            case .botManagement: snapshot.botManagement = values
            case .apiShield: snapshot.apiShield = values
            }
            updateCache()
        } catch {
            addWarning(category.rawValue, error)
        }
    }

    private func perform(_ id: String, success: String, operation: () async throws -> Void) async {
        workingAction = id
        actionMessage = nil
        do {
            try await operation()
            actionMessage = success
            actionFailed = false
            updateCache()
        } catch {
            actionMessage = error.localizedDescription
            actionFailed = true
        }
        workingAction = nil
    }

    private func addWarning(_ section: String, _ error: Error) {
        snapshot.warnings.append("\(section): \(error.localizedDescription)")
        updateCache()
    }

    private func capture<Value>(_ operation: () async throws -> Value) async -> Result<Value, Error> {
        do { return .success(try await operation()) }
        catch { return .failure(error) }
    }

    private func updateCache() {
        Self.cache[cacheKey] = CacheEntry(
            snapshot: snapshot,
            updatedAt: snapshot.warnings.isEmpty ? .now : .distantPast
        )
    }
}

struct CloudflareSecurityCenterView: View {
    let api: CloudflareAPI
    let zone: CloudflareZone

    @Environment(ProActions.self) private var pro
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @State private var viewModel: CloudflareSecurityCenterViewModel
    @State private var showingAccessRuleEditor = false
    @State private var deletingAccessRule: CloudflareSecurityItem?
    @State private var pendingSecurityLevel: String?

    init(api: CloudflareAPI, zone: CloudflareZone) {
        self.api = api
        self.zone = zone
        _viewModel = State(wrappedValue: CloudflareSecurityCenterViewModel(api: api, zone: zone))
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 28) {
                    postureRail
                    securityLevelPanel

                    if let message = viewModel.actionMessage {
                        CloudflareActionResultBanner(message: message, isError: viewModel.actionFailed)
                    }
                    if !viewModel.snapshot.warnings.isEmpty {
                        warningPanel
                    }

                    securityPanel(
                        title: "WAF rulesets",
                        icon: "shield.checkered",
                        items: viewModel.snapshot.rulesets,
                        emptyMessage: "No WAF rulesets were returned for this zone."
                    ) { item in
                        CloudflareRulesetDetailView(api: api, zoneID: zone.id, ruleset: item)
                    }

                    accessRulesPanel

                    securityPanel(
                        title: "Rate limits",
                        icon: "speedometer",
                        items: viewModel.snapshot.rateLimits,
                        emptyMessage: "No legacy rate limits were returned. Ruleset-based rate limiting may appear under WAF."
                    ) { item in
                        CloudflareSecurityItemDetailView(title: item.title, item: item)
                    }

                    securityPanel(
                        title: "Certificates",
                        icon: "checkmark.seal.fill",
                        items: viewModel.snapshot.certificates,
                        emptyMessage: "No edge or custom certificate packs were returned."
                    ) { item in
                        CloudflareSecurityItemDetailView(title: item.title, item: item)
                    }

                    securityPanel(
                        title: "Page Shield",
                        icon: "doc.text.magnifyingglass",
                        items: viewModel.snapshot.pageShield,
                        emptyMessage: "Page Shield policies are unavailable or not configured."
                    ) { item in
                        CloudflareSecurityItemDetailView(title: item.title, item: item)
                    }

                    securityPanel(
                        title: "Bot management",
                        icon: "ant.fill",
                        items: viewModel.snapshot.botManagement,
                        emptyMessage: "Bot management configuration is unavailable on this plan."
                    ) { item in
                        CloudflareSecurityItemDetailView(title: item.title, item: item)
                    }

                    securityPanel(
                        title: "API Shield",
                        icon: "server.rack",
                        items: viewModel.snapshot.apiShield,
                        emptyMessage: "API Shield configuration is unavailable or not configured."
                    ) { item in
                        CloudflareSecurityItemDetailView(title: item.title, item: item)
                    }
                }
                .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
                .padding(.top, 2)
                .padding(.bottom, 32)
                .frame(maxWidth: horizontalSizeClass == .regular ? 900 : .infinity)
                .frame(maxWidth: .infinity)
            }
        }
        .navigationTitle("Security")
        .navigationBarTitleDisplayMode(.large)
        .task { await viewModel.load() }
        .refreshable { await viewModel.load(forceRefresh: true) }
        .sheet(isPresented: $showingAccessRuleEditor) {
            CloudflareAccessRuleEditor { target, value, mode, notes in
                let path = "/zones/\(zone.id)/firewall/access_rules/rules"
                Task {
                    await viewModel.createAccessRule(
                        target: target,
                        value: value,
                        mode: mode,
                        notes: notes,
                        confirmation: CloudflareMutationConfirmation(confirmingResourceID: path)
                    )
                }
            }
        }
        .confirmationDialog(
            "Change the zone security level?",
            isPresented: Binding(
                get: { pendingSecurityLevel != nil },
                set: { if !$0 { pendingSecurityLevel = nil } }
            ),
            titleVisibility: .visible
        ) {
            Button("Apply Security Level") {
                guard let level = pendingSecurityLevel else { return }
                pendingSecurityLevel = nil
                let path = "/zones/\(zone.id)/settings/security_level"
                Task {
                    await viewModel.updateSecurityLevel(
                        level,
                        confirmation: CloudflareMutationConfirmation(confirmingResourceID: path)
                    )
                }
            }
            Button("Cancel", role: .cancel) { pendingSecurityLevel = nil }
        } message: {
            Text("This immediately changes how Cloudflare challenges or blocks requests for \(zone.name).")
        }
        .confirmationDialog(
            "Delete this IP access rule?",
            isPresented: Binding(
                get: { deletingAccessRule != nil },
                set: { if !$0 { deletingAccessRule = nil } }
            ),
            titleVisibility: .visible
        ) {
            Button("Delete Rule", role: .destructive) {
                guard let rule = deletingAccessRule else { return }
                deletingAccessRule = nil
                let path = "/zones/\(zone.id)/firewall/access_rules/rules/\(rule.id)"
                Task {
                    await viewModel.deleteAccessRule(
                        rule,
                        confirmation: CloudflareMutationConfirmation(confirmingResourceID: path)
                    )
                }
            }
            Button("Cancel", role: .cancel) { deletingAccessRule = nil }
        } message: {
            Text("Traffic matching this rule will immediately stop using its current action.")
        }
        .tint(AppTheme.lineHosting)
    }

    private var postureRail: some View {
        CloudflareDetailHeader(
            subtitle: zone.name,
            isLoading: viewModel.isLoading,
            metrics: [
                LineMetric(title: "WAF", value: viewModel.snapshot.rulesets.count.formatted(), color: AppTheme.lineHosting),
                LineMetric(title: "IP rules", value: viewModel.snapshot.accessRules.count.formatted(), color: AppTheme.lineRegistrars),
                LineMetric(title: "Rate limits", value: viewModel.snapshot.rateLimits.count.formatted(), color: AppTheme.lineSites),
                LineMetric(title: "Certificates", value: viewModel.snapshot.certificates.count.formatted(), color: AppTheme.success),
            ]
        )
    }


    private var securityLevelPanel: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 3) {
                Text("Security level")
                    .font(.headline)
                    .foregroundStyle(AppTheme.textPrimary)
                Text((viewModel.snapshot.securityLevel ?? "Not returned").replacingOccurrences(of: "_", with: " ").capitalizedFirst)
                    .font(.subheadline)
                    .foregroundStyle(AppTheme.textSecondary)
            }
            Spacer(minLength: 8)
            if viewModel.workingAction == "security-level" {
                ProgressView().controlSize(.small)
            } else {
                Menu {
                    ForEach(["essentially_off", "low", "medium", "high", "under_attack"], id: \.self) { level in
                        Button(level.replacingOccurrences(of: "_", with: " ").capitalizedFirst) {
                            pro.require { pendingSecurityLevel = level }
                        }
                    }
                } label: {
                    Text("Change")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(AppTheme.signal)
                        .frame(minHeight: 44)
                        .contentShape(Rectangle())
                }
                .accessibilityLabel("Change security level")
            }
        }
        .padding(.horizontal, 18)
        .padding(.vertical, 12)
        .appSurface()
    }

    private var accessRulesPanel: some View {
        CloudflareGroup(title: "IP access rules", count: viewModel.snapshot.accessRules.count, actionTitle: "Add", action: { pro.require { showingAccessRuleEditor = true } }) {
            if viewModel.snapshot.accessRules.isEmpty {
                CloudflareEmptySection(
                    icon: "hand.raised",
                    title: "No IP access rules",
                    message: "Create a rule for an IP, network, ASN or country."
                )
            } else {
                ForEach(viewModel.snapshot.accessRules) { item in
                    CloudflareResourceRow(
                        icon: "hand.raised.fill",
                        title: item.title,
                        subtitle: [item.status, item.subtitle].compactMap { $0 }.joined(separator: ", "),
                        tint: securityTint(item.status)
                    ) {
                        if viewModel.workingAction == "access-\(item.id)" {
                            ProgressView().controlSize(.small).tint(AppTheme.lineHosting)
                        } else {
                            Button(role: .destructive) { pro.require { deletingAccessRule = item } } label: {
                                Image(systemName: "trash")
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(CloudflareStyle.red.opacity(0.82))
                                    .frame(width: 44, height: 44)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
        }
    }

    private func securityPanel<Destination: View>(
        title: String,
        icon: String,
        items: [CloudflareSecurityItem],
        emptyMessage: String,
        @ViewBuilder destination: @escaping (CloudflareSecurityItem) -> Destination
    ) -> some View {
        CloudflareGroup(title: title, count: items.count) {
            if items.isEmpty {
                CloudflareEmptySection(icon: icon, title: "Nothing returned", message: emptyMessage)
            } else {
                ForEach(items) { item in
                    NavigationLink { destination(item) } label: {
                        CloudflareResourceRow(
                            icon: icon,
                            title: item.title,
                            subtitle: [item.status, item.subtitle].compactMap { $0 }.joined(separator: ", "),
                            tint: securityTint(item.status)
                        )
                    }
                    .buttonStyle(.plain)
                }
            }
        }
    }

    private var warningPanel: some View {
        DisclosureGroup {
            VStack(alignment: .leading, spacing: 8) {
                ForEach(viewModel.snapshot.warnings, id: \.self) { warning in
                    Text(warning)
                        .font(.footnote)
                        .foregroundStyle(AppTheme.textSecondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.top, 12)
        } label: {
            Text("Not included in this plan")
                .font(.headline)
                .foregroundStyle(AppTheme.textPrimary)
        }
        .tint(AppTheme.textSecondary)
        .padding(18)
        .appSurface()
    }

    private func securityTint(_ status: String?) -> Color {
        switch status?.lowercased() {
        case "active", "enabled", "allow", "whitelist": CloudflareStyle.green
        case "block", "challenge", "js_challenge", "under_attack": CloudflareStyle.red
        default: AppTheme.textSecondary
        }
    }
}

@Observable
@MainActor
private final class CloudflareRulesetDetailViewModel {
    private struct CacheEntry {
        let rules: [CloudflareSecurityItem]
        let updatedAt: Date
    }

    @ResettableMemoryCache private static var cache: [String: CacheEntry] = [:]
    private static let cacheLifetime: TimeInterval = 180

    let api: CloudflareAPI
    let zoneID: String
    let ruleset: CloudflareSecurityItem

    var rules: [CloudflareSecurityItem] = []
    var isLoading = true
    var isRefreshing = false
    var error: String?
    private var loadGeneration = 0

    init(api: CloudflareAPI, zoneID: String, ruleset: CloudflareSecurityItem) {
        self.api = api
        self.zoneID = zoneID
        self.ruleset = ruleset

        if let cached = Self.cache[Self.cacheKey(api: api, zoneID: zoneID, rulesetID: ruleset.id)] {
            rules = cached.rules
            isLoading = false
        }
    }

    func load(forceRefresh: Bool = false) async {
        let key = Self.cacheKey(api: api, zoneID: zoneID, rulesetID: ruleset.id)
        if let cached = Self.cache[key] {
            rules = cached.rules
            isLoading = false
            if !forceRefresh, Date.now.timeIntervalSince(cached.updatedAt) < Self.cacheLifetime {
                return
            }
        }

        guard !isRefreshing else { return }
        loadGeneration += 1
        let generation = loadGeneration
        isLoading = rules.isEmpty
        isRefreshing = true
        error = nil
        defer {
            if generation == loadGeneration {
                isLoading = false
                isRefreshing = false
            }
        }

        do {
            let refreshed = try await api.fetchZoneRulesetRules(zoneID: zoneID, rulesetID: ruleset.id)
            guard !Task.isCancelled, generation == loadGeneration else { return }
            rules = refreshed
            Self.cache[key] = CacheEntry(rules: refreshed, updatedAt: .now)
        } catch is CancellationError {
            return
        } catch {
            guard generation == loadGeneration else { return }
            if rules.isEmpty { self.error = error.localizedDescription }
        }

    }

    private static func cacheKey(api: CloudflareAPI, zoneID: String, rulesetID: String) -> String {
        "\(api.cacheScope)|waf-ruleset|\(zoneID)|\(rulesetID)"
    }
}

private struct CloudflareRulesetDetailView: View {
    @State private var viewModel: CloudflareRulesetDetailViewModel

    init(api: CloudflareAPI, zoneID: String, ruleset: CloudflareSecurityItem) {
        _viewModel = State(
            wrappedValue: CloudflareRulesetDetailViewModel(api: api, zoneID: zoneID, ruleset: ruleset)
        )
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 28) {
                    CloudflareSecurityItemDetailCard(item: viewModel.ruleset)

                    CloudflareGroup(title: "Rules", count: viewModel.rules.count) {
                        if viewModel.isLoading && viewModel.rules.isEmpty {
                            ProgressView().tint(AppTheme.lineHosting).padding(.vertical, 34)
                        } else if let error = viewModel.error, viewModel.rules.isEmpty {
                            CloudflareEmptySection(
                                icon: "exclamationmark.triangle.fill",
                                title: "Rules unavailable",
                                message: error
                            )
                        } else if viewModel.rules.isEmpty {
                            CloudflareEmptySection(
                                icon: "list.bullet.rectangle",
                                title: "No rules",
                                message: "This ruleset did not return individual rules."
                            )
                        } else {
                            ForEach(viewModel.rules) { rule in
                                NavigationLink {
                                    CloudflareSecurityItemDetailView(title: rule.title, item: rule)
                                } label: {
                                    CloudflareResourceRow(
                                        icon: "shield.lefthalf.filled",
                                        title: rule.title,
                                        subtitle: [rule.status, rule.subtitle].compactMap { $0 }.joined(separator: ", "),
                                        tint: rule.status?.lowercased() == "block" ? CloudflareStyle.red : AppTheme.lineHosting
                                    )
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }
                .padding()
            }
        }
        .navigationTitle("WAF ruleset")
        .navigationBarTitleDisplayMode(.inline)
        .task { await viewModel.load() }
        .refreshable { await viewModel.load(forceRefresh: true) }
    }
}

private struct CloudflareSecurityItemDetailView: View {
    let title: String
    let item: CloudflareSecurityItem

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 28) {
                    CloudflareSecurityItemDetailCard(item: item)
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Raw returned configuration")
                            .font(.mono(weight: .semibold))
                            .foregroundStyle(AppTheme.lineHosting)
                        Text(prettySecurityJSON(item.raw))
                            .font(.mono())
                            .foregroundStyle(AppTheme.textSecondary)
                            .textSelection(.enabled)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(16)
                    .appSurface()
                }
                .padding()
            }
        }
        .navigationTitle(title)
        .navigationBarTitleDisplayMode(.inline)
    }
}

private struct CloudflareSecurityItemDetailCard: View {
    let item: CloudflareSecurityItem

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .top) {
                Image(systemName: "shield.checkered")
                    .font(.body.weight(.semibold))
                    .foregroundStyle(AppTheme.lineHosting)
                    .frame(width: 28, height: 42)
                VStack(alignment: .leading, spacing: 4) {
                    Text(item.title)
                        .font(.title3)
                        .foregroundStyle(AppTheme.textPrimary)
                    if let subtitle = item.subtitle {
                        Text(subtitle)
                            .font(.footnote)
                            .foregroundStyle(AppTheme.textSecondary)
                    }
                }
                Spacer()
                if let status = item.status {
                    CloudflareStatusPill(text: status.sentenceCased, color: AppTheme.lineHosting)
                }
            }
            Text(item.id)
                .font(.mono(weight: .semibold))
                .foregroundStyle(AppTheme.textTertiary)
                .textSelection(.enabled)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(18)
        .appSurface()
    }
}

private struct CloudflareAccessRuleEditor: View {
    let save: (String, String, String, String?) -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var target = "ip"
    @State private var value = ""
    @State private var mode = "block"
    @State private var notes = ""
    @State private var isConfirming = false

    private let targets = ["ip", "ip_range", "asn", "country"]
    private let modes = ["block", "challenge", "js_challenge", "whitelist"]

    var body: some View {
        NavigationStack {
            ZStack {
                AppTheme.canvas.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        VStack(alignment: .leading, spacing: 5) {
                            Text("Add IP access rule")
                                .font(.title2)
                                .foregroundStyle(AppTheme.textPrimary)
                            Text("The action applies immediately to matching requests for this zone.")
                                .font(.footnote)
                                .foregroundStyle(AppTheme.textSecondary)
                        }

                        pickerPanel("Target", values: targets, selection: $target)
                        securityTextField(valuePlaceholder, text: $value)
                            .keyboardType(target == "asn" ? .numberPad : .asciiCapable)
                        pickerPanel("Action", values: modes, selection: $mode)
                        securityTextField("Optional note", text: $notes)
                    }
                    .padding()
                }
            }
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Create") {
                        isConfirming = true
                    }
                    .fontWeight(.bold)
                    .disabled(value.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
            }
            .confirmationDialog(
                "Create this IP access rule?",
                isPresented: $isConfirming,
                titleVisibility: .visible
            ) {
                Button("Create Rule") {
                    save(
                        target,
                        value.trimmingCharacters(in: .whitespacesAndNewlines),
                        mode,
                        notes.isEmpty ? nil : notes
                    )
                    dismiss()
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("The \(mode.replacingOccurrences(of: "_", with: " ")) action applies immediately to matching traffic.")
            }
        }
        .presentationDetents([.large])
        .tint(AppTheme.lineHosting)
    }

    private var valuePlaceholder: String {
        switch target {
        case "ip": "IP address, e.g. 203.0.113.10"
        case "ip_range": "CIDR range, e.g. 203.0.113.0/24"
        case "asn": "ASN number"
        case "country": "Two-letter country code"
        default: "Value"
        }
    }

    private func pickerPanel(_ title: String, values: [String], selection: Binding<String>) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title)
                .font(.mono(size: 12, weight: .semibold))
                .foregroundStyle(AppTheme.textTertiary)
            Picker(title, selection: selection) {
                ForEach(values, id: \.self) { value in
                    Text(value.replacingOccurrences(of: "_", with: " ").capitalized).tag(value)
                }
            }
            .pickerStyle(.segmented)
        }
    }

    private func securityTextField(_ placeholder: String, text: Binding<String>) -> some View {
        TextField(placeholder, text: text)
            .textInputAutocapitalization(.never)
            .autocorrectionDisabled()
            .font(.mono(weight: .semibold))
            .foregroundStyle(AppTheme.textPrimary)
            .padding(14)
            .background(AppTheme.divider)
            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
    }
}

private func prettySecurityJSON(_ value: CloudflareJSONValue) -> String {
    guard let data = try? JSONEncoder().encode(value),
          let object = try? JSONSerialization.jsonObject(with: data),
          let pretty = try? JSONSerialization.data(withJSONObject: object, options: [.prettyPrinted, .sortedKeys]),
          let string = String(data: pretty, encoding: .utf8) else { return "Unable to format response." }
    return string
}
