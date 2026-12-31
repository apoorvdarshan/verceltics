import SwiftUI

@Observable
@MainActor
final class CloudflareZoneOperationsViewModel {
    private struct CacheEntry {
        let zone: CloudflareZone
        let dnssec: CloudflareDNSSECStatus?
        let settings: [CloudflareZoneSetting]
        let dnsSettings: CloudflareZoneDNSSettings?
        let dnsUsage: CloudflareDNSUsage?
        let dnsAnalytics: CloudflareDNSAnalyticsReport?
        let zoneError: String?
        let dnssecError: String?
        let settingsError: String?
        let dnsSettingsError: String?
        let dnsUsageError: String?
        let dnsAnalyticsError: String?
        let updatedAt: Date
    }

    @ResettableMemoryCache private static var cache: [String: CacheEntry] = [:]
    private static let cacheLifetime: TimeInterval = 180

    let api: CloudflareAPI
    var zone: CloudflareZone

    var dnssec: CloudflareDNSSECStatus?
    var settings: [CloudflareZoneSetting] = []
    var dnsSettings: CloudflareZoneDNSSettings?
    var dnsUsage: CloudflareDNSUsage?
    var dnsAnalytics: CloudflareDNSAnalyticsReport?
    var dnssecError: String?
    var settingsError: String?
    var dnsSettingsError: String?
    var dnsUsageError: String?
    var dnsAnalyticsError: String?
    var zoneError: String?
    var isLoading = true
    var workingAction: String?
    var actionMessage: String?
    var actionFailed = false
    private var loadGeneration = 0

    init(api: CloudflareAPI, zone: CloudflareZone) {
        self.api = api
        self.zone = zone
        let key = "\(api.cacheScope)|zone-operations|\(zone.id)"
        if let cached = Self.cache[key] {
            self.zone = cached.zone
            dnssec = cached.dnssec
            settings = cached.settings
            dnsSettings = cached.dnsSettings
            dnsUsage = cached.dnsUsage
            dnsAnalytics = cached.dnsAnalytics
            zoneError = cached.zoneError
            dnssecError = cached.dnssecError
            settingsError = cached.settingsError
            dnsSettingsError = cached.dnsSettingsError
            dnsUsageError = cached.dnsUsageError
            dnsAnalyticsError = cached.dnsAnalyticsError
            isLoading = false
        }
    }

    private var cacheKey: String { "\(api.cacheScope)|zone-operations|\(zone.id)" }

    func load(forceRefresh: Bool = false) async {
        var hydratedCache = false
        if let cached = Self.cache[cacheKey] {
            zone = cached.zone
            dnssec = cached.dnssec
            settings = cached.settings
            dnsSettings = cached.dnsSettings
            dnsUsage = cached.dnsUsage
            dnsAnalytics = cached.dnsAnalytics
            hydratedCache = true
            isLoading = false
            zoneError = cached.zoneError
            dnssecError = cached.dnssecError
            settingsError = cached.settingsError
            dnsSettingsError = cached.dnsSettingsError
            dnsUsageError = cached.dnsUsageError
            dnsAnalyticsError = cached.dnsAnalyticsError
            if !forceRefresh,
               Date.now.timeIntervalSince(cached.updatedAt) < Self.cacheLifetime {
                return
            }
        }

        loadGeneration += 1
        let generation = loadGeneration
        isLoading = !hydratedCache

        let until = Date()
        let since = until.addingTimeInterval(-86_400)
        async let zoneResult = capture { try await api.fetchZone(id: zone.id) }
        async let dnssecResult = capture { try await api.fetchZoneDNSSEC(zoneID: zone.id) }
        async let settingsResult = capture { try await api.fetchZoneSettings(zoneID: zone.id) }
        async let dnsSettingsResult = capture { try await api.fetchZoneDNSSettings(zoneID: zone.id) }
        async let usageResult = capture { try await api.fetchZoneDNSUsage(zoneID: zone.id) }
        async let analyticsResult = capture { try await api.fetchZoneDNSAnalytics(zoneID: zone.id, since: since, until: until) }

        let results = await (zoneResult, dnssecResult, settingsResult, dnsSettingsResult, usageResult, analyticsResult)
        if Task.isCancelled { return }
        guard generation == loadGeneration else { return }

        zoneError = nil
        dnssecError = nil
        settingsError = nil
        dnsSettingsError = nil
        dnsUsageError = nil
        dnsAnalyticsError = nil
        var allSucceeded = true
        switch results.0 {
        case .success(let value): zone = value
        case .failure(let error):
            allSucceeded = false
            zoneError = error.localizedDescription
        }
        switch results.1 {
        case .success(let value): dnssec = value
        case .failure(let error):
            allSucceeded = false
            dnssecError = error.localizedDescription
        }
        switch results.2 {
        case .success(let value): settings = value.sorted(by: settingSort)
        case .failure(let error):
            allSucceeded = false
            settingsError = error.localizedDescription
        }
        switch results.3 {
        case .success(let value): dnsSettings = value
        case .failure(let error):
            allSucceeded = false
            dnsSettingsError = error.localizedDescription
        }
        switch results.4 {
        case .success(let value): dnsUsage = value
        case .failure(let error):
            allSucceeded = false
            dnsUsageError = error.localizedDescription
        }
        switch results.5 {
        case .success(let value): dnsAnalytics = value
        case .failure(let error):
            allSucceeded = false
            dnsAnalyticsError = error.localizedDescription
        }

        updateCache(updatedAt: allSucceeded ? .now : .distantPast)
        isLoading = false
    }

    func setDNSSEC(enabled: Bool) async {
        workingAction = "dnssec"
        defer { workingAction = nil }
        let path = "/zones/\(zone.id)/dnssec"

        do {
            if enabled {
                dnssec = try await api.enableZoneDNSSEC(
                    zoneID: zone.id,
                    confirmation: CloudflareMutationConfirmation(confirmingResourceID: path)
                )
                actionMessage = "DNSSEC enabled. Add the returned DS record at your registrar if Cloudflare requires it."
            } else {
                try await api.disableZoneDNSSEC(
                    zoneID: zone.id,
                    confirmation: CloudflareMutationConfirmation(confirmingResourceID: path)
                )
                dnssec = try? await api.fetchZoneDNSSEC(zoneID: zone.id)
                actionMessage = "DNSSEC disabled."
            }
            dnssecError = nil
            actionFailed = false
            updateCache()
        } catch {
            actionMessage = error.localizedDescription
            actionFailed = true
        }
    }

    func updateSetting(_ setting: CloudflareZoneSetting, value: CloudflareJSONValue) async throws {
        workingAction = "setting:\(setting.id)"
        defer { workingAction = nil }
        let path = "/zones/\(zone.id)/settings/\(setting.id)"

        do {
            let updated = try await api.updateZoneSetting(
                zoneID: zone.id,
                settingID: setting.id,
                value: value,
                confirmation: CloudflareMutationConfirmation(confirmingResourceID: path)
            )
            if let index = settings.firstIndex(where: { $0.id == updated.id }) {
                settings[index] = updated
            }
            actionMessage = "\(settingDisplayName(setting.id)) updated."
            actionFailed = false
            updateCache()
        } catch {
            actionMessage = error.localizedDescription
            actionFailed = true
            throw error
        }
    }

    func updateDNSSettings(_ changes: [String: CloudflareJSONValue]) async throws {
        workingAction = "dns-settings"
        defer { workingAction = nil }
        let path = "/zones/\(zone.id)/dns_settings"

        do {
            dnsSettings = try await api.updateZoneDNSSettings(
                zoneID: zone.id,
                changes: changes,
                confirmation: CloudflareMutationConfirmation(confirmingResourceID: path)
            )
            actionMessage = "DNS settings updated."
            actionFailed = false
            updateCache()
        } catch {
            actionMessage = error.localizedDescription
            actionFailed = true
            throw error
        }
    }

    func requestActivationCheck() async {
        workingAction = "activation"
        defer { workingAction = nil }
        let path = "/zones/\(zone.id)/activation_check"

        do {
            _ = try await api.requestZoneActivationCheck(
                zoneID: zone.id,
                confirmation: CloudflareMutationConfirmation(confirmingResourceID: path)
            )
            if let refreshed = try? await api.fetchZone(id: zone.id) {
                zone = refreshed
            }
            actionMessage = "Cloudflare accepted the activation check."
            actionFailed = false
            updateCache()
        } catch {
            actionMessage = error.localizedDescription
            actionFailed = true
        }
    }

    func settingDisplayName(_ id: String) -> String {
        id.replacingOccurrences(of: "_", with: " ")
            .split(separator: " ")
            .map { $0.capitalized }
            .joined(separator: " ")
    }

    private func settingSort(_ lhs: CloudflareZoneSetting, _ rhs: CloudflareZoneSetting) -> Bool {
        let priority = Self.commonSettingIDs
        let left = priority.firstIndex(of: lhs.id)
        let right = priority.firstIndex(of: rhs.id)
        if let left, let right { return left < right }
        if left != nil { return true }
        if right != nil { return false }
        return lhs.id < rhs.id
    }

    private func capture<Value>(_ operation: () async throws -> Value) async -> Result<Value, Error> {
        do { return .success(try await operation()) }
        catch { return .failure(error) }
    }

    private func updateCache(updatedAt: Date? = nil) {
        let hasLoadError = zoneError != nil
            || dnssecError != nil
            || settingsError != nil
            || dnsSettingsError != nil
            || dnsUsageError != nil
            || dnsAnalyticsError != nil
        Self.cache[cacheKey] = CacheEntry(
            zone: zone,
            dnssec: dnssec,
            settings: settings,
            dnsSettings: dnsSettings,
            dnsUsage: dnsUsage,
            dnsAnalytics: dnsAnalytics,
            zoneError: zoneError,
            dnssecError: dnssecError,
            settingsError: settingsError,
            dnsSettingsError: dnsSettingsError,
            dnsUsageError: dnsUsageError,
            dnsAnalyticsError: dnsAnalyticsError,
            updatedAt: updatedAt ?? (hasLoadError ? .distantPast : .now)
        )
    }

    nonisolated static let commonSettingIDs = [
        "ssl", "min_tls_version", "always_use_https", "automatic_https_rewrites",
        "http2", "http3", "tls_1_3", "brotli", "early_hints", "ipv6",
        "security_level", "browser_check", "development_mode", "always_online",
        "cache_level", "browser_cache_ttl", "rocket_loader", "websockets"
    ]
}

struct CloudflareZoneOperationsView: View {
    let api: CloudflareAPI

    @Environment(ProActions.self) private var pro
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @State private var viewModel: CloudflareZoneOperationsViewModel
    @State private var editingSetting: CloudflareZoneSetting?
    @State private var showingDNSSettingsEditor = false
    @State private var pendingDNSSECState: Bool?
    @State private var showingActivationConfirmation = false

    init(api: CloudflareAPI, zone: CloudflareZone) {
        self.api = api
        _viewModel = State(wrappedValue: CloudflareZoneOperationsViewModel(api: api, zone: zone))
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()

            ScrollView {
                VStack(alignment: .leading, spacing: 28) {
                    zoneHeader

                    if let error = viewModel.zoneError {
                        CloudflareActionResultBanner(message: "Zone refresh: \(error)", isError: true)
                    }

                    if let message = viewModel.actionMessage {
                        CloudflareActionResultBanner(message: message, isError: viewModel.actionFailed)
                    }

                    CloudflareWriteNotice()
                    dnsOverview
                    dnssecPanel
                    dnsSettingsPanel
                    zoneSettingsPanel
                    identityPanel
                    lifecyclePanel
                    nameserverPanel
                    planPanel
                    dynamicMetadataPanel
                }
                .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
                .padding(.top, 2)
                .padding(.bottom, 32)
                .frame(maxWidth: horizontalSizeClass == .regular ? 900 : .infinity)
                .frame(maxWidth: .infinity)
            }
        }
        .navigationTitle("Zone and DNS")
        .navigationBarTitleDisplayMode(.large)
        .task { await viewModel.load() }
        .refreshable { await viewModel.load(forceRefresh: true) }
        .sheet(item: $editingSetting) { setting in
            NavigationStack {
                CloudflareZoneSettingEditor(setting: setting) { value in
                    try await viewModel.updateSetting(setting, value: value)
                }
            }
        }
        .sheet(isPresented: $showingDNSSettingsEditor) {
            if let settings = viewModel.dnsSettings {
                NavigationStack {
                    CloudflareZoneDNSSettingsEditor(settings: settings) { changes in
                        try await viewModel.updateDNSSettings(changes)
                    }
                }
            }
        }
        .confirmationDialog(
            pendingDNSSECState == true ? "Enable DNSSEC?" : "Disable DNSSEC?",
            isPresented: Binding(
                get: { pendingDNSSECState != nil },
                set: { if !$0 { pendingDNSSECState = nil } }
            ),
            titleVisibility: .visible
        ) {
            if let enabled = pendingDNSSECState {
                Button(enabled ? "Enable DNSSEC" : "Disable DNSSEC", role: enabled ? nil : .destructive) {
                    pendingDNSSECState = nil
                    Task { await viewModel.setDNSSEC(enabled: enabled) }
                }
                Button("Cancel", role: .cancel) { pendingDNSSECState = nil }
            }
        } message: {
            Text(pendingDNSSECState == true
                ? "Cloudflare will sign this zone. You may need to publish its DS record at your registrar."
                : "DNSSEC validation can fail if the existing DS record remains at your registrar.")
        }
        .confirmationDialog(
            "Request an activation check?",
            isPresented: $showingActivationConfirmation,
            titleVisibility: .visible
        ) {
            Button("Request Check") { Task { await viewModel.requestActivationCheck() } }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Cloudflare rate-limits activation checks. Use this after updating the domain’s nameservers.")
        }
        .tint(AppTheme.lineHosting)
    }

    private var zoneHeader: some View {
        CloudflareDetailHeader(
            subtitle: viewModel.zone.name,
            status: viewModel.zone.paused == true ? "Paused" : viewModel.zone.status ?? "Unknown",
            statusColor: viewModel.zone.isActive ? AppTheme.success : AppTheme.warning
        ) {
            Button("Run activation check") { pro.require { showingActivationConfirmation = true } }
                .disabled(viewModel.workingAction == "activation")
        }
    }

    private var dnsOverview: some View {
        AppSection(title: "DNS in the last 24 hours") {
            if let analytics = viewModel.dnsAnalytics {
                MetricTrio(metrics: [
                    LineMetric(title: "Queries", value: metricText(analytics.total(named: "queryCount")), color: AppTheme.lineHosting),
                    LineMetric(title: "Uncached", value: metricText(analytics.total(named: "uncachedCount")), color: AppTheme.lineRegistrars),
                    LineMetric(title: "Stale", value: metricText(analytics.total(named: "staleCount")), color: AppTheme.lineSites),
                ])
            } else if viewModel.isLoading {
                loadingPanel
            } else if let error = viewModel.dnsAnalyticsError {
                AppFeedbackBanner(title: "DNS queries didn’t load", message: error)
            }

            if let usage = viewModel.dnsUsage {
                AppRowGroup {
                    AppDetailRow(title: "Records used", value: usage.recordUsage.formatted())
                    AppDetailRow(title: "Record limit", value: usage.recordQuota.map { $0.formatted() } ?? "Set by the account")
                }
            } else if let error = viewModel.dnsUsageError {
                AppFeedbackBanner(title: "The record limit didn’t load", message: error)
            }
        }
    }

    private var dnssecPanel: some View {
        CloudflareGroup(title: "DNSSEC") {
            if let dnssec = viewModel.dnssec {
                HStack(spacing: 11) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(dnssec.isActive ? "Zone signing is active" : "Zone signing is disabled")
                            .font(.headline)
                            .foregroundStyle(AppTheme.textPrimary)
                        Text(dnssec.isActive ? "Verify the DS record remains published at your registrar." : "Enable DNSSEC to protect DNS responses from tampering.")
                            .font(.footnote)
                            .foregroundStyle(AppTheme.textSecondary)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    Spacer(minLength: 8)
                    CloudflareStatusPill(text: dnssec.status?.sentenceCased ?? "Unknown", color: dnssec.isActive ? CloudflareStyle.green : AppTheme.lineHosting)
                }
                .padding(16)

                panelDivider.padding(.horizontal, 16)
                dnssecDetails(dnssec)
                panelDivider.padding(.horizontal, 16)

                CloudflareActionButton(
                    title: dnssec.isActive ? "Disable DNSSEC" : "Enable DNSSEC",
                    icon: dnssec.isActive ? "lock.open.fill" : "lock.shield.fill",
                    role: dnssec.isActive ? .destructive : nil,
                    isWorking: viewModel.workingAction == "dnssec"
                ) { pro.require { pendingDNSSECState = !dnssec.isActive } }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(16)
            } else if viewModel.isLoading {
                sectionLoading
            } else {
                unavailableSection(title: "DNSSEC unavailable", message: viewModel.dnssecError ?? "No DNSSEC status was returned.")
            }
        }
    }

    private func dnssecDetails(_ value: CloudflareDNSSECStatus) -> some View {
        VStack(spacing: 0) {
            if let keyTag = value.keyTag { CloudflareDetailRow(icon: "number", title: "Key tag", value: keyTag.formatted()) }
            if let algorithm = value.algorithm { CloudflareDetailRow(icon: "function", title: "Algorithm", value: algorithm) }
            if let digestType = value.digestType { CloudflareDetailRow(icon: "number.square.fill", title: "Digest type", value: digestType) }
            if let ds = value.ds { CloudflareDetailRow(icon: "doc.text.fill", title: "DS record", value: ds) }
            if let digest = value.digest { CloudflareDetailRow(icon: "number", title: "Digest", value: digest) }
            if let publicKey = value.publicKey { CloudflareDetailRow(icon: "key.fill", title: "Public key", value: publicKey) }
            CloudflareDetailRow(icon: "person.2.badge.gearshape.fill", title: "Multi-signer", value: optionalBoolean(value.multiSigner))
            CloudflareDetailRow(icon: "signature", title: "Pre-signed", value: optionalBoolean(value.presigned))
            CloudflareDetailRow(icon: "arrow.trianglehead.branch", title: "NSEC3", value: optionalBoolean(value.useNSEC3))
            if let date = value.modifiedDate { CloudflareDetailRow(icon: "calendar", title: "Modified", value: date.formatted(date: .abbreviated, time: .shortened)) }
        }
    }

    private var dnsSettingsPanel: some View {
        CloudflareGroup(title: "DNS configuration", actionTitle: viewModel.dnsSettings == nil ? nil : "Edit", action: { pro.require { showingDNSSettingsEditor = true } }) {
            if let settings = viewModel.dnsSettings {
                CloudflareDetailRow(icon: "rectangle.compress.vertical", title: "Flatten all CNAMEs", value: optionalBoolean(settings.flattenAllCNAMEs))
                CloudflareDetailRow(icon: "shield.lefthalf.filled", title: "Foundation DNS", value: optionalBoolean(settings.foundationDNS))
                CloudflareDetailRow(icon: "point.3.filled.connected.trianglepath.dotted", title: "Multi-provider DNS", value: optionalBoolean(settings.multiProvider))
                CloudflareDetailRow(icon: "arrow.trianglehead.2.clockwise.rotate.90", title: "Secondary overrides", value: optionalBoolean(settings.secondaryOverrides))
                CloudflareDetailRow(icon: "square.stack.3d.up.fill", title: "Zone mode", value: settings.zoneMode?.replacingOccurrences(of: "_", with: " ").capitalized ?? "Not returned")
                if let ttl = settings.nameServerTTL { CloudflareDetailRow(icon: "timer", title: "Nameserver TTL", value: durationText(ttl)) }
                CloudflareDetailRow(icon: "server.rack", title: "Nameserver type", value: settings.nameservers?.type ?? "Not returned")
                if let set = settings.nameservers?.set { CloudflareDetailRow(icon: "number", title: "Nameserver set", value: set.formatted()) }
                if let reference = settings.internalDNS?.referenceZoneID { CloudflareDetailRow(icon: "arrow.triangle.branch", title: "Internal fallback zone", value: reference) }
                if let soa = settings.soa {
                    CloudflareDetailRow(icon: "server.rack", title: "SOA primary", value: soa.primaryNameServer ?? "Cloudflare assigned")
                    CloudflareDetailRow(icon: "at", title: "SOA administrator", value: soa.responsibleName ?? "Not returned")
                    CloudflareDetailRow(icon: "arrow.clockwise", title: "SOA refresh / retry", value: "\(durationText(soa.refresh)) / \(durationText(soa.retry))")
                    CloudflareDetailRow(icon: "clock.badge.exclamationmark", title: "SOA expire / negative TTL", value: "\(durationText(soa.expire)) / \(durationText(soa.minimumTTL))")
                    CloudflareDetailRow(icon: "timer", title: "SOA TTL", value: durationText(soa.ttl))
                }
            } else if viewModel.isLoading {
                sectionLoading
            } else {
                unavailableSection(title: "DNS settings unavailable", message: viewModel.dnsSettingsError ?? "No DNS settings were returned.")
            }
        }
    }

    private var zoneSettingsPanel: some View {
        CloudflareGroup(title: "Zone settings", count: viewModel.settings.count) {
            if viewModel.isLoading && viewModel.settings.isEmpty {
                sectionLoading
            } else if let error = viewModel.settingsError {
                unavailableSection(title: "Zone settings unavailable", message: error)
            } else if viewModel.settings.isEmpty {
                unavailableSection(title: "No settings returned", message: "Cloudflare returned an empty settings collection for this zone.")
            } else {
                ForEach(Array(viewModel.settings.enumerated()), id: \.element.id) { index, setting in
                    Button {
                        if setting.editable && isScalar(setting.value) { pro.require { editingSetting = setting } }
                    } label: {
                        HStack(spacing: 11) {
                            Image(systemName: settingIcon(setting.id))
                                .font(.footnote.weight(.semibold))
                                .foregroundStyle(setting.editable ? AppTheme.lineHosting : AppTheme.textTertiary)
                                .frame(width: 28, height: 34)
                            VStack(alignment: .leading, spacing: 3) {
                                Text(viewModel.settingDisplayName(setting.id))
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(AppTheme.textPrimary)
                                Text(setting.value.operationsDisplayText)
                                    .font(.footnote)
                                    .foregroundStyle(AppTheme.textSecondary)
                                    .lineLimit(2)
                            }
                            Spacer(minLength: 8)
                            if viewModel.workingAction == "setting:\(setting.id)" {
                                ProgressView().controlSize(.small).tint(AppTheme.lineHosting)
                            } else if setting.editable && isScalar(setting.value) {
                                CloudflareChevron()
                            } else {
                                CloudflareStatusPill(text: setting.editable ? "Advanced" : "Read only", color: AppTheme.textTertiary)
                            }
                        }
                        .padding(.horizontal, 16)
                        .padding(.vertical, 11)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .disabled(viewModel.workingAction != nil)
                    if index < viewModel.settings.count - 1 { insetDivider }
                }
            }
        }
    }

    private var identityPanel: some View {
        metadataPanel(title: "Identity & ownership", icon: "info.circle.fill", rows: [
            ("number", "Zone ID", viewModel.zone.id),
            ("building.2", "Account", viewModel.zone.account?.name),
            ("number", "Account ID", viewModel.zone.account?.id),
            ("person.crop.circle", "Owner", jsonObjectSummary(viewModel.zone.owner)),
            ("building.columns", "Tenant", jsonObjectSummary(viewModel.zone.tenant)),
            ("square.grid.3x3", "Tenant unit", jsonObjectSummary(viewModel.zone.tenantUnit)),
            ("checkmark.seal.fill", "Verification key", viewModel.zone.verificationKey),
            ("lock.shield", "Permissions", viewModel.zone.permissions.isEmpty ? nil : viewModel.zone.permissions.joined(separator: ", "))
        ])
    }

    private var lifecyclePanel: some View {
        metadataPanel(title: "Lifecycle", icon: "clock.fill", rows: [
            ("circle.fill", "Status", viewModel.zone.status),
            ("pause.circle.fill", "Paused", optionalBoolean(viewModel.zone.paused)),
            ("rectangle.3.group", "Type", viewModel.zone.type),
            ("hammer.fill", "Development mode", (viewModel.zone.developmentMode ?? 0) > 0 ? "Active" : "Off"),
            ("calendar.badge.plus", "Created", formattedDate(viewModel.zone.createdDate)),
            ("calendar.badge.clock", "Modified", formattedDate(viewModel.zone.modifiedDate)),
            ("calendar.badge.checkmark", "Activated", formattedDate(viewModel.zone.activatedDate)),
            ("building.columns", "Original registrar", viewModel.zone.originalRegistrar),
            ("server.rack", "Original DNS host", viewModel.zone.originalDNSHost),
            ("link", "CNAME suffix", viewModel.zone.cnameSuffix)
        ])
    }

    private var nameserverPanel: some View {
        metadataPanel(title: "Nameservers", icon: "server.rack", rows: [
            ("server.rack", "Assigned", viewModel.zone.nameServers.isEmpty ? nil : viewModel.zone.nameServers.joined(separator: ", ")),
            ("clock.arrow.circlepath", "Original", viewModel.zone.originalNameServers.isEmpty ? nil : viewModel.zone.originalNameServers.joined(separator: ", ")),
            ("sparkles", "Vanity", viewModel.zone.vanityNameServers.isEmpty ? nil : viewModel.zone.vanityNameServers.joined(separator: ", "))
        ])
    }

    @ViewBuilder
    private var planPanel: some View {
        if let plan = viewModel.zone.plan {
            metadataPanel(title: "Plan", icon: "creditcard.fill", rows: [
                ("number", "Plan ID", plan.id),
                ("tag.fill", "Name", plan.name),
                ("coloncurrencysign", "Currency", plan.currency),
                ("calendar", "Billing frequency", plan.frequency),
                ("banknote.fill", "Price", plan.price.map { planPrice($0, currency: plan.currency, frequency: plan.frequency) }),
                ("checkmark.seal.fill", "Subscribed", optionalBoolean(plan.isSubscribed)),
                ("cart.fill", "Can subscribe", optionalBoolean(plan.canSubscribe)),
                ("building.2.fill", "Externally managed", optionalBoolean(plan.externallyManaged)),
                ("tag.slash.fill", "Legacy discount", optionalBoolean(plan.legacyDiscount)),
                ("number", "Legacy plan ID", plan.legacyID)
            ])
        }
    }

    @ViewBuilder
    private var dynamicMetadataPanel: some View {
        if !viewModel.zone.meta.isEmpty {
            CloudflareGroup(title: "Zone metadata", count: viewModel.zone.meta.count) {
                ForEach(Array(viewModel.zone.meta.sorted { $0.key < $1.key }.enumerated()), id: \.element.key) { _, item in
                    CloudflareDetailRow(
                        icon: "circle.fill",
                        title: item.key.replacingOccurrences(of: "_", with: " "),
                        value: item.value.operationsDisplayText
                    )
                }
            }
        }
    }

    private func metadataPanel(title: String, icon: String, rows: [(String, String, String?)]) -> some View {
        let populated = rows.filter { $0.2?.isEmpty == false }
        return CloudflareGroup(title: title) {
            ForEach(Array(populated.enumerated()), id: \.offset) { _, row in
                CloudflareDetailRow(icon: row.0, title: row.1, value: row.2 ?? "")
            }
        }
    }

    private var panelDivider: some View { Divider().overlay(AppTheme.divider) }
    private var insetDivider: some View { Divider().overlay(AppTheme.divider).padding(.leading, 61) }
    private var sectionLoading: some View {
        ProgressView().tint(AppTheme.lineHosting).frame(maxWidth: .infinity).padding(.vertical, 28)
    }
    private var loadingPanel: some View {
        ProgressView().tint(AppTheme.lineHosting).frame(maxWidth: .infinity).padding(.vertical, 22).appSurface()
    }

    private func unavailableSection(title: String, message: String) -> some View {
        CloudflareEmptySection(icon: "exclamationmark.triangle.fill", title: title, message: message)
    }

    private func unavailablePanel(title: String, message: String) -> some View {
        unavailableSection(title: title, message: message).appSurface()
    }

    private func metricText(_ value: Double?) -> String {
        guard let value else { return "—" }
        return value.formatted(.number.notation(.compactName).precision(.fractionLength(0...1)))
    }

    private func optionalBoolean(_ value: Bool?, trueText: String = "On", falseText: String = "Off") -> String {
        guard let value else { return "Not returned" }
        return value ? trueText : falseText
    }

    private func durationText(_ value: Double?) -> String {
        guard let value else { return "Not returned" }
        return Duration.seconds(value).formatted(.units(allowed: [.hours, .minutes, .seconds], width: .abbreviated))
    }

    private func formattedDate(_ date: Date?) -> String? {
        date?.formatted(date: .abbreviated, time: .shortened)
    }

    private func jsonObjectSummary(_ object: [String: CloudflareJSONValue]?) -> String? {
        guard let object, !object.isEmpty else { return nil }
        return CloudflareJSONValue.object(object).operationsDisplayText
    }

    private func planPrice(_ price: Double, currency: String?, frequency: String?) -> String {
        let amount = price.formatted(.currency(code: currency ?? "USD"))
        return frequency.map { "\(amount) / \($0)" } ?? amount
    }

    private func isScalar(_ value: CloudflareJSONValue) -> Bool {
        switch value {
        case .string, .int, .double, .bool: true
        case .object, .array, .null: false
        }
    }

    private func settingIcon(_ id: String) -> String {
        switch id {
        case "ssl", "min_tls_version", "tls_1_3": "lock.shield.fill"
        case "always_use_https", "automatic_https_rewrites": "arrowshape.turn.up.right.fill"
        case "http2", "http3", "ipv6": "network"
        case "brotli", "cache_level", "browser_cache_ttl": "bolt.fill"
        case "security_level", "browser_check": "shield.fill"
        case "development_mode": "hammer.fill"
        default: "switch.2"
        }
    }
}

private struct CloudflareZoneSettingEditor: View {
    let setting: CloudflareZoneSetting
    let onSave: (CloudflareJSONValue) async throws -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var textValue: String
    @State private var toggleValue: Bool
    @State private var showingConfirmation = false
    @State private var isSaving = false
    @State private var error: String?

    init(setting: CloudflareZoneSetting, onSave: @escaping (CloudflareJSONValue) async throws -> Void) {
        self.setting = setting
        self.onSave = onSave
        switch setting.value {
        case .string(let value):
            _textValue = State(initialValue: value)
            _toggleValue = State(initialValue: value.lowercased() == "on")
        case .int(let value):
            _textValue = State(initialValue: String(value))
            _toggleValue = State(initialValue: value != 0)
        case .double(let value):
            _textValue = State(initialValue: String(value))
            _toggleValue = State(initialValue: value != 0)
        case .bool(let value):
            _textValue = State(initialValue: value ? "true" : "false")
            _toggleValue = State(initialValue: value)
        case .object, .array, .null:
            _textValue = State(initialValue: setting.value.operationsDisplayText)
            _toggleValue = State(initialValue: false)
        }
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 28) {
                    VStack(alignment: .leading, spacing: 6) {
                        Text(displayName)
                            .font(.footnote.weight(.semibold))
                            .foregroundStyle(AppTheme.lineHosting)
                        Text("Current value: \(setting.value.operationsDisplayText)")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(AppTheme.textSecondary)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(16)
                    .appSurface()

                    editorPanel

                    if let error { CloudflareActionResultBanner(message: error, isError: true) }

                    Button {
                        error = nil
                        showingConfirmation = true
                    } label: {
                        HStack(spacing: 8) {
                            if isSaving { ProgressView().controlSize(.small).tint(AppTheme.onSignal) }
                            Text(isSaving ? "Saving" : "Save setting")
                                .font(.subheadline.weight(.semibold))
                        }
                        .foregroundStyle(AppTheme.onSignal)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 13)
                        .background(AppTheme.lineHosting)
                        .clipShape(RoundedRectangle(cornerRadius: 13, style: .continuous))
                    }
                    .buttonStyle(PressScaleButtonStyle())
                    .disabled(isSaving || proposedValue == nil)
                }
                .padding()
                .frame(maxWidth: 620)
                .frame(maxWidth: .infinity)
            }
        }
        .navigationTitle(displayName)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
        }
        .confirmationDialog("Save \(displayName)?", isPresented: $showingConfirmation, titleVisibility: .visible) {
            Button("Save setting") { Task { await save() } }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("This changes the live Cloudflare setting from \(setting.value.operationsDisplayText) to \(proposedValue?.operationsDisplayText ?? "an invalid value").")
        }
        .tint(AppTheme.lineHosting)
    }

    @ViewBuilder
    private var editorPanel: some View {
        VStack(alignment: .leading, spacing: 14) {
            if isOnOffString {
                Toggle("Enabled", isOn: $toggleValue)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(AppTheme.textPrimary)
            } else if case .bool = setting.value {
                Toggle("Enabled", isOn: $toggleValue)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(AppTheme.textPrimary)
            } else if !options.isEmpty {
                Picker("Value", selection: $textValue) {
                    ForEach(options, id: \.self) { option in
                        Text(option.replacingOccurrences(of: "_", with: " ").capitalized).tag(option)
                    }
                }
                .pickerStyle(.menu)
                .font(.subheadline.weight(.semibold))
            } else {
                TextField("Value", text: $textValue)
                    .font(isNumeric ? .mono(weight: .semibold) : .subheadline.weight(.semibold))
                    .foregroundStyle(AppTheme.textPrimary)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .keyboardType(isNumeric ? .decimalPad : .default)
                    .padding(13)
                    .background(AppTheme.surfaceRaised)
                    .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
            }

            Text("Cloudflare validates plan availability and allowed values when you save.")
                .font(.footnote)
                .foregroundStyle(AppTheme.textSecondary)
        }
        .padding(16)
        .appSurface()
    }

    private var displayName: String {
        setting.id.replacingOccurrences(of: "_", with: " ").capitalized
    }

    private var isOnOffString: Bool {
        guard case .string(let value) = setting.value else { return false }
        return value == "on" || value == "off"
    }

    private var isNumeric: Bool {
        switch setting.value {
        case .int, .double: true
        default: false
        }
    }

    private var options: [String] {
        switch setting.id {
        case "ssl": ["off", "flexible", "full", "strict", "origin_pull"]
        case "min_tls_version": ["1.0", "1.1", "1.2", "1.3"]
        case "security_level": ["off", "essentially_off", "low", "medium", "high", "under_attack"]
        case "cache_level": ["basic", "simplified", "aggressive"]
        case "pseudo_ipv4": ["off", "add_header", "overwrite_header"]
        case "rocket_loader": ["off", "manual", "on"]
        default: []
        }
    }

    private var proposedValue: CloudflareJSONValue? {
        switch setting.value {
        case .string:
            return .string(isOnOffString ? (toggleValue ? "on" : "off") : textValue)
        case .int:
            guard let value = Int64(textValue) else { return nil }
            return .int(value)
        case .double:
            guard let value = Double(textValue) else { return nil }
            return .double(value)
        case .bool:
            return .bool(toggleValue)
        case .object, .array, .null:
            return nil
        }
    }

    private func save() async {
        guard let proposedValue else { return }
        isSaving = true
        defer { isSaving = false }
        do {
            try await onSave(proposedValue)
            dismiss()
        } catch {
            self.error = error.localizedDescription
        }
    }
}

private struct CloudflareZoneDNSSettingsEditor: View {
    let settings: CloudflareZoneDNSSettings
    let onSave: ([String: CloudflareJSONValue]) async throws -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var flattenAllCNAMEs: Bool
    @State private var foundationDNS: Bool
    @State private var multiProvider: Bool
    @State private var secondaryOverrides: Bool
    @State private var zoneMode: String
    @State private var nameServerTTL: String
    @State private var showingConfirmation = false
    @State private var isSaving = false
    @State private var error: String?

    init(settings: CloudflareZoneDNSSettings, onSave: @escaping ([String: CloudflareJSONValue]) async throws -> Void) {
        self.settings = settings
        self.onSave = onSave
        _flattenAllCNAMEs = State(initialValue: settings.flattenAllCNAMEs ?? false)
        _foundationDNS = State(initialValue: settings.foundationDNS ?? false)
        _multiProvider = State(initialValue: settings.multiProvider ?? false)
        _secondaryOverrides = State(initialValue: settings.secondaryOverrides ?? false)
        _zoneMode = State(initialValue: settings.zoneMode ?? "standard")
        _nameServerTTL = State(initialValue: settings.nameServerTTL.map { String(Int($0)) } ?? "")
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 28) {
                    CloudflareWriteNotice()
                    CloudflareGroup(title: "Resolution") {
                        toggleRow("Flatten all CNAMEs", detail: "Flatten CNAME records throughout this zone.", value: $flattenAllCNAMEs)
                        toggleRow("Multi-provider DNS", detail: "Respect other providers’ apex NS records.", value: $multiProvider)
                        toggleRow("Secondary overrides", detail: "Allow proxied overrides for Secondary DNS.", value: $secondaryOverrides)
                        toggleRow("Foundation DNS", detail: "Use Advanced Nameservers when the plan supports it.", value: $foundationDNS)
                    }

                    CloudflareGroup(title: "Zone mode & TTL") {
                        VStack(alignment: .leading, spacing: 9) {
                            Text("Zone mode")
                                .font(.caption.weight(.semibold))
                                .foregroundStyle(AppTheme.textSecondary)
                            Picker("Zone mode", selection: $zoneMode) {
                                Text("Standard").tag("standard")
                                Text("CDN only").tag("cdn_only")
                                Text("DNS only").tag("dns_only")
                            }
                            .pickerStyle(.segmented)
                        }
                        .padding(16)
                        Divider().overlay(AppTheme.divider).padding(.horizontal, 16)
                        VStack(alignment: .leading, spacing: 8) {
                            Text("Nameserver TTL, 30 to 86,400 seconds")
                                .font(.caption.weight(.semibold))
                                .foregroundStyle(AppTheme.textSecondary)
                            TextField("86400", text: $nameServerTTL)
                                .font(.mono(weight: .semibold))
                                .keyboardType(.numberPad)
                                .foregroundStyle(AppTheme.textPrimary)
                                .padding(12)
                                .background(AppTheme.surfaceRaised)
                                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                        }
                        .padding(16)
                    }

                    if let error { CloudflareActionResultBanner(message: error, isError: true) }

                    Button {
                        error = nil
                        if changes.isEmpty {
                            error = "No DNS settings have changed."
                        } else if !ttlIsValid {
                            error = "Nameserver TTL must be between 30 and 86,400 seconds."
                        } else {
                            showingConfirmation = true
                        }
                    } label: {
                        HStack(spacing: 8) {
                            if isSaving { ProgressView().controlSize(.small).tint(AppTheme.onSignal) }
                            Text(isSaving ? "Saving" : "Save DNS settings")
                                .font(.subheadline.weight(.semibold))
                        }
                        .foregroundStyle(AppTheme.onSignal)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 13)
                        .background(AppTheme.lineHosting)
                        .clipShape(RoundedRectangle(cornerRadius: 13, style: .continuous))
                    }
                    .buttonStyle(PressScaleButtonStyle())
                    .disabled(isSaving)
                }
                .padding()
                .frame(maxWidth: 680)
                .frame(maxWidth: .infinity)
            }
        }
        .navigationTitle("DNS settings")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } } }
        .confirmationDialog("Save DNS settings?", isPresented: $showingConfirmation, titleVisibility: .visible) {
            Button("Save changes") { Task { await save() } }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("This updates \(changes.count) live DNS configuration \(changes.count == 1 ? "field" : "fields") for the zone.")
        }
        .tint(AppTheme.lineHosting)
    }

    private func toggleRow(_ title: String, detail: String, value: Binding<Bool>) -> some View {
        Toggle(isOn: value) {
            VStack(alignment: .leading, spacing: 3) {
                Text(title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(AppTheme.textPrimary)
                Text(detail)
                    .font(.footnote)
                    .foregroundStyle(AppTheme.textSecondary)
            }
        }
        .tint(AppTheme.lineHosting)
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
    }

    private var changes: [String: CloudflareJSONValue] {
        var value: [String: CloudflareJSONValue] = [:]
        if flattenAllCNAMEs != settings.flattenAllCNAMEs { value["flatten_all_cnames"] = .bool(flattenAllCNAMEs) }
        if foundationDNS != settings.foundationDNS { value["foundation_dns"] = .bool(foundationDNS) }
        if multiProvider != settings.multiProvider { value["multi_provider"] = .bool(multiProvider) }
        if secondaryOverrides != settings.secondaryOverrides { value["secondary_overrides"] = .bool(secondaryOverrides) }
        if zoneMode != settings.zoneMode { value["zone_mode"] = .string(zoneMode) }
        if let ttl = Int64(nameServerTTL), Double(ttl) != settings.nameServerTTL { value["ns_ttl"] = .int(ttl) }
        return value
    }

    private var ttlIsValid: Bool {
        guard let value = Int(nameServerTTL) else { return false }
        return (30...86_400).contains(value)
    }

    private func save() async {
        isSaving = true
        defer { isSaving = false }
        do {
            try await onSave(changes)
            dismiss()
        } catch {
            self.error = error.localizedDescription
        }
    }
}
