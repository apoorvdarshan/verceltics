import Charts
import SwiftUI

@Observable
@MainActor
final class CloudflareZoneDetailViewModel {
    private struct CachedZone {
        let zone: CloudflareZone
        let updatedAt: Date
    }

    private struct CachedZoneAnalytics {
        let analytics: CloudflareZoneAnalyticsSummary
        let analyticsBreakdowns: CloudflareZoneAnalyticsBreakdowns?
        let updatedAt: Date
    }

    private struct CachedDNSRecords {
        let records: [CloudflareDNSRecord]
        let updatedAt: Date
    }

    private struct AnalyticsLoadResult {
        let analytics: Result<CloudflareZoneAnalyticsSummary, Error>
        let breakdowns: Result<CloudflareZoneAnalyticsBreakdowns, Error>
    }

    @ResettableMemoryCache private static var zoneCache: [String: CachedZone] = [:]
    @ResettableMemoryCache private static var analyticsCache: [String: CachedZoneAnalytics] = [:]
    @ResettableMemoryCache private static var dnsCache: [String: CachedDNSRecords] = [:]
    private static let cacheLifetime: TimeInterval = 180

    let api: CloudflareAPI
    let zoneID: String

    var zone: CloudflareZone
    var analytics: CloudflareZoneAnalyticsSummary?
    var analyticsBreakdowns: CloudflareZoneAnalyticsBreakdowns?
    var dnsRecords: [CloudflareDNSRecord] = []
    var isZoneLoading = false
    var isAnalyticsLoading = false
    var isDNSLoading = false
    var zoneError: String?
    var analyticsError: String?
    var analyticsBreakdownError: String?
    var dnsError: String?
    var workingResourceID: String?
    var actionMessage: String?
    var actionFailed = false
    var selectedAnalyticsRange: CloudflareAnalyticsRange = .days7
    var customAnalyticsFrom = Calendar.current.date(byAdding: .day, value: -30, to: Date()) ?? Date()
    var customAnalyticsTo = Date()
    private var zoneLoadGeneration = 0
    private var analyticsLoadGeneration = 0
    private var dnsLoadGeneration = 0
    private var hasLoadedAnalytics = false
    private var hasLoadedDNS = false
    private var zoneLoadTask: Task<Result<CloudflareZone, Error>, Never>?
    private var analyticsLoadTask: Task<AnalyticsLoadResult, Never>?
    private var analyticsInFlightKey: String?
    private var dnsLoadTask: Task<Result<[CloudflareDNSRecord], Error>, Never>?

    private var zoneCacheKey: String { "\(api.cacheScope)|\(zoneID)|zone" }
    private var dnsCacheKey: String { "\(api.cacheScope)|\(zoneID)|dns" }

    private var analyticsCacheKey: String {
        Self.analyticsCacheKey(
            credentialScope: api.cacheScope,
            zoneID: zoneID,
            range: selectedAnalyticsRange,
            customFrom: customAnalyticsFrom,
            customTo: customAnalyticsTo
        )
    }

    init(api: CloudflareAPI, zone: CloudflareZone) {
        self.api = api
        zoneID = zone.id
        let zoneKey = "\(api.cacheScope)|\(zone.id)|zone"
        if let cachedZone = Self.zoneCache[zoneKey], cachedZone.zone == zone {
            self.zone = cachedZone.zone
        } else {
            self.zone = zone
            Self.zoneCache[zoneKey] = CachedZone(zone: zone, updatedAt: .now)
        }
        if let cached = Self.analyticsCache[
            Self.analyticsCacheKey(
                credentialScope: api.cacheScope,
                zoneID: zone.id,
                range: .days7,
                customFrom: customAnalyticsFrom,
                customTo: customAnalyticsTo
            )
        ] {
            analytics = cached.analytics
            analyticsBreakdowns = cached.analyticsBreakdowns
            hasLoadedAnalytics = true
        }
        if let cachedDNS = Self.dnsCache["\(api.cacheScope)|\(zone.id)|dns"] {
            dnsRecords = cachedDNS.records
            hasLoadedDNS = true
        }
    }

    func load(forceRefresh: Bool = false) async {
        async let zoneLoad: Void = loadZone(forceRefresh: forceRefresh)
        async let analyticsLoad: Void = loadAnalytics(forceRefresh: forceRefresh)
        async let dnsLoad: Void = loadDNS(forceRefresh: forceRefresh)
        _ = await (zoneLoad, analyticsLoad, dnsLoad)
    }

    func refreshZone(forceRefresh: Bool = false) async {
        await loadZone(forceRefresh: forceRefresh)
    }

    func selectAnalyticsRange(_ range: CloudflareAnalyticsRange) async {
        guard selectedAnalyticsRange != range else {
            await loadAnalytics(forceRefresh: false)
            return
        }
        selectedAnalyticsRange = range
        restoreAnalyticsCacheForSelectedRange()
        await loadAnalytics(forceRefresh: false, cancelPreviousRange: true)
    }

    func selectCustomAnalyticsRange(from: Date, to: Date) async {
        customAnalyticsFrom = from
        customAnalyticsTo = to
        selectedAnalyticsRange = .custom
        restoreAnalyticsCacheForSelectedRange()
        await loadAnalytics(forceRefresh: false, cancelPreviousRange: true)
    }

    func saveDNSRecord(existing: CloudflareDNSRecord?, input: CloudflareDNSRecordInput) async throws {
        cancelDNSLoad()
        let resourceID = existing?.id ?? "new-dns-record"
        workingResourceID = resourceID
        defer { workingResourceID = nil }

        let savedRecord: CloudflareDNSRecord
        do {
            if let existing {
                savedRecord = try await api.updateDNSRecord(
                    zoneID: zoneID,
                    recordID: existing.id,
                    record: input,
                    confirmation: CloudflareMutationConfirmation(confirmingResourceID: existing.id)
                )
                actionMessage = "DNS record updated."
            } else {
                savedRecord = try await api.createDNSRecord(
                    zoneID: zoneID,
                    record: input,
                    confirmation: CloudflareMutationConfirmation(confirmingResourceID: zoneID)
                )
                actionMessage = "DNS record created."
            }
        } catch {
            actionMessage = error.localizedDescription
            actionFailed = true
            throw error
        }

        // The mutation response is authoritative. Reconcile it directly rather
        // than turning a later list-refresh failure into a false save failure.
        dnsRecords.removeAll { $0.id == savedRecord.id || $0.id == existing?.id }
        dnsRecords.append(savedRecord)
        dnsRecords.sort(by: Self.dnsRecordSort)
        hasLoadedDNS = true
        dnsError = nil
        actionFailed = false
        Self.dnsCache[dnsCacheKey] = CachedDNSRecords(records: dnsRecords, updatedAt: .now)
    }

    func deleteDNSRecord(_ record: CloudflareDNSRecord) async {
        cancelDNSLoad()
        workingResourceID = record.id
        defer { workingResourceID = nil }

        do {
            try await api.deleteDNSRecord(
                zoneID: zoneID,
                recordID: record.id,
                confirmation: CloudflareMutationConfirmation(confirmingResourceID: record.id)
            )
            actionMessage = "DNS record deleted."
            actionFailed = false
            dnsRecords.removeAll { $0.id == record.id }
            hasLoadedDNS = true
            Self.dnsCache[dnsCacheKey] = CachedDNSRecords(records: dnsRecords, updatedAt: .now)
        } catch {
            actionMessage = error.localizedDescription
            actionFailed = true
        }
    }

    func purgeCache(_ purge: CloudflareCachePurge) async throws {
        workingResourceID = "cache-purge"
        defer { workingResourceID = nil }

        do {
            try await api.purgeCache(
                zoneID: zoneID,
                purge: purge,
                confirmation: CloudflareMutationConfirmation(confirmingResourceID: zoneID)
            )
            actionMessage = "Cache purge accepted by Cloudflare."
            actionFailed = false
        } catch {
            actionMessage = error.localizedDescription
            actionFailed = true
            throw error
        }
    }

    private func loadZone(forceRefresh: Bool) async {
        if let cached = Self.zoneCache[zoneCacheKey] {
            zone = cached.zone
            zoneError = nil
            if !forceRefresh, Self.isFresh(cached.updatedAt) { return }
        }

        if let task = zoneLoadTask {
            let generation = zoneLoadGeneration
            let result = await task.value
            applyZoneLoad(result, generation: generation)
            return
        }

        zoneLoadGeneration += 1
        let generation = zoneLoadGeneration
        let currentZoneID = zoneID
        let task = Task { [api] in
            await Self.capture { try await api.fetchZone(id: currentZoneID) }
        }
        zoneLoadTask = task
        zoneError = nil
        isZoneLoading = true

        let result = await task.value
        applyZoneLoad(result, generation: generation)
    }

    private func applyZoneLoad(_ result: Result<CloudflareZone, Error>, generation: Int) {
        guard generation == zoneLoadGeneration else { return }
        zoneLoadTask = nil
        isZoneLoading = false
        if isCancellation(result) { return }

        switch result {
        case .success(let refreshedZone):
            zone = refreshedZone
            Self.zoneCache[zoneCacheKey] = CachedZone(zone: refreshedZone, updatedAt: .now)
        case .failure(let error):
            zoneError = error.localizedDescription
        }
    }

    private func loadAnalytics(forceRefresh: Bool, cancelPreviousRange: Bool = false) async {
        let key = analyticsCacheKey
        if cancelPreviousRange,
           let inFlightKey = analyticsInFlightKey,
           inFlightKey != key {
            analyticsLoadTask?.cancel()
            analyticsLoadTask = nil
            analyticsInFlightKey = nil
            analyticsLoadGeneration += 1
            isAnalyticsLoading = false
        }
        if let cached = Self.analyticsCache[key] {
            analytics = cached.analytics
            analyticsBreakdowns = cached.analyticsBreakdowns
            hasLoadedAnalytics = true
            analyticsError = nil
            analyticsBreakdownError = nil
            if !forceRefresh, Self.isFresh(cached.updatedAt) { return }
        }

        if analyticsInFlightKey == key, let task = analyticsLoadTask {
            let generation = analyticsLoadGeneration
            let result = await task.value
            applyAnalyticsLoad(result, key: key, generation: generation)
            return
        }

        if cancelPreviousRange || analyticsInFlightKey != key {
            analyticsLoadTask?.cancel()
        }
        analyticsLoadGeneration += 1
        let generation = analyticsLoadGeneration
        let dates = selectedAnalyticsRange.dates() ?? (customAnalyticsFrom, customAnalyticsTo)
        let from = dates.from
        let to = dates.to
        let currentZoneID = zoneID
        let task = Task { [api] in
            async let analyticsResult = Self.capture {
                try await api.fetchZoneAnalytics(zoneID: currentZoneID, from: from, to: to)
            }
            async let breakdownResult = Self.capture {
                try await api.fetchZoneAnalyticsBreakdowns(zoneID: currentZoneID, from: from, to: to)
            }
            return await AnalyticsLoadResult(
                analytics: analyticsResult,
                breakdowns: breakdownResult
            )
        }
        analyticsInFlightKey = key
        analyticsLoadTask = task
        analyticsError = nil
        analyticsBreakdownError = nil
        isAnalyticsLoading = !hasLoadedAnalytics

        let result = await task.value
        applyAnalyticsLoad(result, key: key, generation: generation)
    }

    private func applyAnalyticsLoad(_ result: AnalyticsLoadResult, key: String, generation: Int) {
        guard generation == analyticsLoadGeneration, key == analyticsInFlightKey else { return }
        analyticsLoadTask = nil
        analyticsInFlightKey = nil
        isAnalyticsLoading = false

        if isCancellation(result.analytics) || isCancellation(result.breakdowns) { return }

        switch result.analytics {
        case .success(let value):
            analytics = value
            hasLoadedAnalytics = true
            let cacheDate: Date
            switch result.breakdowns {
            case .success(let breakdowns):
                analyticsBreakdowns = breakdowns
                analyticsBreakdownError = nil
                cacheDate = .now
            case .failure(let error):
                analyticsBreakdowns = nil
                analyticsBreakdownError = error.localizedDescription
                // Keep the new summary visible, but make the combined snapshot
                // immediately stale so the missing breakdown can retry later.
                cacheDate = .distantPast
            }
            Self.analyticsCache[key] = CachedZoneAnalytics(
                analytics: value,
                analyticsBreakdowns: analyticsBreakdowns,
                updatedAt: cacheDate
            )
        case .failure(let error):
            analyticsError = error.localizedDescription
        }
    }

    private func loadDNS(forceRefresh: Bool) async {
        if let cached = Self.dnsCache[dnsCacheKey] {
            dnsRecords = cached.records
            hasLoadedDNS = true
            dnsError = nil
            if !forceRefresh, Self.isFresh(cached.updatedAt) { return }
        }

        if let task = dnsLoadTask {
            let generation = dnsLoadGeneration
            let result = await task.value
            applyDNSLoad(result, generation: generation)
            return
        }

        dnsLoadGeneration += 1
        let generation = dnsLoadGeneration
        let currentZoneID = zoneID
        let task = Task { [api] in
            await Self.capture { try await api.fetchDNSRecords(zoneID: currentZoneID) }
        }
        dnsLoadTask = task
        dnsError = nil
        isDNSLoading = !hasLoadedDNS

        let result = await task.value
        applyDNSLoad(result, generation: generation)
    }

    private func applyDNSLoad(_ result: Result<[CloudflareDNSRecord], Error>, generation: Int) {
        guard generation == dnsLoadGeneration else { return }
        dnsLoadTask = nil
        isDNSLoading = false
        if isCancellation(result) { return }

        switch result {
        case .success(let records):
            dnsRecords = records.sorted(by: Self.dnsRecordSort)
            hasLoadedDNS = true
            Self.dnsCache[dnsCacheKey] = CachedDNSRecords(records: dnsRecords, updatedAt: .now)
        case .failure(let error):
            dnsError = error.localizedDescription
        }
    }

    private func cancelDNSLoad() {
        dnsLoadTask?.cancel()
        dnsLoadTask = nil
        dnsLoadGeneration += 1
        isDNSLoading = false
    }

    private static func capture<T>(_ operation: () async throws -> T) async -> Result<T, Error> {
        do { return .success(try await operation()) }
        catch { return .failure(error) }
    }

    private func isCancellation(_ error: Error) -> Bool {
        error is CancellationError || (error as? URLError)?.code == .cancelled
    }

    private func isCancellation<T>(_ result: Result<T, Error>) -> Bool {
        guard case .failure(let error) = result else { return false }
        return isCancellation(error)
    }

    private func restoreAnalyticsCacheForSelectedRange() {
        analyticsError = nil
        analyticsBreakdownError = nil
        if let cached = Self.analyticsCache[analyticsCacheKey] {
            analytics = cached.analytics
            analyticsBreakdowns = cached.analyticsBreakdowns
            hasLoadedAnalytics = true
        } else {
            analytics = nil
            analyticsBreakdowns = nil
            hasLoadedAnalytics = false
        }
    }

    private static func analyticsCacheKey(
        credentialScope: String,
        zoneID: String,
        range: CloudflareAnalyticsRange,
        customFrom: Date,
        customTo: Date
    ) -> String {
        let rangeScope: String
        if range == .custom {
            rangeScope = "custom|\(customFrom.timeIntervalSinceReferenceDate.bitPattern)|\(customTo.timeIntervalSinceReferenceDate.bitPattern)"
        } else {
            rangeScope = range.rawValue
        }
        return "\(credentialScope)|\(zoneID)|analytics|\(rangeScope)"
    }

    private static func isFresh(_ date: Date) -> Bool {
        Date.now.timeIntervalSince(date) < cacheLifetime
    }

    private static func dnsRecordSort(_ lhs: CloudflareDNSRecord, _ rhs: CloudflareDNSRecord) -> Bool {
        if lhs.name == rhs.name { return lhs.type < rhs.type }
        return lhs.name.localizedCaseInsensitiveCompare(rhs.name) == .orderedAscending
    }
}

struct CloudflareZoneDetailView: View {
    let api: CloudflareAPI
    let onZoneChange: (CloudflareZone) -> Void

    @Environment(ProActions.self) private var pro
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @Environment(\.scenePhase) private var scenePhase
    @State private var viewModel: CloudflareZoneDetailViewModel
    @State private var searchText = ""
    @State private var editingRecord: DNSRecordSheetItem?
    @State private var deletingRecord: CloudflareDNSRecord?
    @State private var showingPurgeCache = false
    @State private var showingCustomAnalyticsRange = false

    init(
        api: CloudflareAPI,
        zone: CloudflareZone,
        onZoneChange: @escaping (CloudflareZone) -> Void = { _ in }
    ) {
        self.api = api
        self.onZoneChange = onZoneChange
        _viewModel = State(wrappedValue: CloudflareZoneDetailViewModel(api: api, zone: zone))
    }

    private var filteredDNSRecords: [CloudflareDNSRecord] {
        guard !searchText.isEmpty else { return viewModel.dnsRecords }
        return viewModel.dnsRecords.filter {
            $0.name.localizedCaseInsensitiveContains(searchText) ||
            $0.type.localizedCaseInsensitiveContains(searchText) ||
            ($0.content?.localizedCaseInsensitiveContains(searchText) ?? false) ||
            ($0.comment?.localizedCaseInsensitiveContains(searchText) ?? false) ||
            $0.tags.contains { $0.localizedCaseInsensitiveContains(searchText) }
        }
    }

    private var breakdownColumns: [GridItem] {
        AppLayout.adaptiveColumns(
            for: horizontalSizeClass,
            regularMinimum: 360,
            regularMaximum: 520,
            spacing: 40
        )
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()

            ScrollView {
                VStack(alignment: .leading, spacing: 28) {
                    zoneHeader
                    if let error = viewModel.zoneError {
                        AppFeedbackBanner(title: "Zone didn’t refresh", message: error)
                    }
                    trafficSection

                    if let breakdowns = viewModel.analyticsBreakdowns, viewModel.analytics != nil {
                        analyticsBreakdownSection(breakdowns)
                    } else if let error = viewModel.analyticsBreakdownError {
                        AppFeedbackBanner(title: "Breakdowns didn’t load", message: error)
                    }

                    controlCenterLinks
                    zoneDetails
                    CloudflareWriteNotice()

                    if let message = viewModel.actionMessage {
                        CloudflareActionResultBanner(message: message, isError: viewModel.actionFailed)
                    }

                    dnsSection
                }
                .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
                .padding(.top, 2)
                .padding(.bottom, 32)
                .appContentWidth(AppLayout.catalogMaxWidth, horizontalSizeClass: horizontalSizeClass)
            }
        }
        .navigationTitle(viewModel.zone.name)
        .navigationBarTitleDisplayMode(.large)
        .searchable(text: $searchText, prompt: "Search DNS records")
        .task { await viewModel.load() }
        .refreshable { await viewModel.load(forceRefresh: true) }
        .onChange(of: viewModel.zone) { _, updatedZone in
            onZoneChange(updatedZone)
        }
        .onChange(of: scenePhase) { _, phase in
            guard phase == .active else { return }
            Task { await viewModel.load() }
        }
        .onReceive(NotificationCenter.default.publisher(for: .cloudflareDataDidChange)) { notification in
            let zonePath = "/zones/\(viewModel.zoneID)"
            guard notification.object as? String == api.cacheScope,
                  let path = notification.userInfo?["path"] as? String,
                  path == zonePath || path.hasPrefix(zonePath + "/"),
                  !path.contains("/dns_records") else { return }
            Task { await viewModel.refreshZone(forceRefresh: true) }
        }
        .sheet(item: $editingRecord) { item in
            NavigationStack {
                CloudflareDNSRecordEditor(
                    zoneName: viewModel.zone.name,
                    record: item.record,
                    onSave: { input in
                        try await viewModel.saveDNSRecord(existing: item.record, input: input)
                    }
                )
            }
        }
        .sheet(isPresented: $showingPurgeCache) {
            NavigationStack {
                CloudflareCachePurgeView(zone: viewModel.zone) { purge in
                    try await viewModel.purgeCache(purge)
                }
            }
        }
        .sheet(isPresented: $showingCustomAnalyticsRange) {
            NavigationStack {
                CloudflareCustomAnalyticsRangeView(
                    initialFrom: viewModel.customAnalyticsFrom,
                    initialTo: viewModel.customAnalyticsTo
                ) { from, to in
                    await viewModel.selectCustomAnalyticsRange(from: from, to: to)
                }
            }
        }
        .confirmationDialog(
            "Delete this DNS record?",
            isPresented: Binding(
                get: { deletingRecord != nil },
                set: { if !$0 { deletingRecord = nil } }
            ),
            titleVisibility: .visible
        ) {
            if let record = deletingRecord {
                Button("Delete \(record.type) Record", role: .destructive) {
                    let selected = record
                    deletingRecord = nil
                    Task { await viewModel.deleteDNSRecord(selected) }
                }
                Button("Cancel", role: .cancel) { deletingRecord = nil }
            }
        } message: {
            if let record = deletingRecord {
                Text("\(record.name) → \(record.content ?? "structured data") will be permanently removed.")
            }
        }
        .tint(AppTheme.lineHosting)
    }

    private var controlCenterLinks: some View {
        VStack(spacing: 0) {
            NavigationLink {
                CloudflareZoneOperationsView(api: api, zone: viewModel.zone)
            } label: {
                CloudflareResourceRow(
                    icon: "switch.2",
                    title: "Zone and DNS settings",
                    subtitle: "DNSSEC, zone settings, quotas and DNS queries"
                )
            }
            .buttonStyle(.plain)

            Divider().overlay(AppTheme.divider).padding(.leading, 64)

            NavigationLink {
                CloudflareSecurityCenterView(api: api, zone: viewModel.zone)
            } label: {
                CloudflareResourceRow(
                    icon: "lock.shield.fill",
                    title: "Security",
                    subtitle: "Firewall, rate limits, certificates and bots"
                )
            }
            .buttonStyle(.plain)
        }
        .appSurface()
    }

    private var analyticsRangeRail: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(CloudflareAnalyticsRange.allCases) { range in
                    AppChip(title: range.displayName, isSelected: viewModel.selectedAnalyticsRange == range) {
                        if range == .custom {
                            showingCustomAnalyticsRange = true
                        } else {
                            Task { await viewModel.selectAnalyticsRange(range) }
                        }
                    }
                }
            }
        }
        .scrollClipDisabled()
    }

    private var trafficSection: some View {
        VStack(alignment: .leading, spacing: 18) {
            HStack {
                AppSectionHeader(title: "Traffic")
                if viewModel.isAnalyticsLoading { ProgressView().controlSize(.small) }
            }
            analyticsRangeRail

            if let analytics = viewModel.analytics {
                analyticsSection(analytics)
            } else if let error = viewModel.analyticsError {
                AppFeedbackBanner(title: "Traffic didn’t load", message: error)
            }
        }
    }

    private var zoneHeader: some View {
        CloudflareDetailHeader(
            subtitle: viewModel.zone.plan?.name ?? viewModel.zone.type?.capitalized ?? "Cloudflare zone",
            status: viewModel.zone.paused == true ? "Paused" : viewModel.zone.status ?? "Unknown",
            statusColor: viewModel.zone.isActive ? AppTheme.success : AppTheme.warning
        ) {
            if let url = URL(string: "https://\(viewModel.zone.name)") {
                Button("Open site") { UIApplication.shared.open(url) }
            }
            if let accountID = viewModel.zone.account?.id,
               !accountID.isEmpty,
               let url = URL(string: "https://dash.cloudflare.com/\(accountID)/\(viewModel.zone.name)") {
                Button("Dashboard") { UIApplication.shared.open(url) }
            }
            Button("Purge cache") { pro.require { showingPurgeCache = true } }
                .disabled(viewModel.workingResourceID == "cache-purge")
        }
    }

    private func analyticsSection(_ analytics: CloudflareZoneAnalyticsSummary) -> some View {
        let totals = analytics.totals
        return VStack(alignment: .leading, spacing: 24) {
            if analytics.isWindowLimited {
                Text("This plan keeps less history, so Cloudflare shortened the period.")
                    .font(.footnote)
                    .foregroundStyle(AppTheme.textSecondary)
                    .fixedSize(horizontal: false, vertical: true)
            }

            MetricTrio(metrics: [
                LineMetric(title: "Requests", value: compact(totals.requests), color: AppTheme.lineHosting),
                LineMetric(title: "Visitors", value: compact(totals.uniqueVisitors), color: AppTheme.lineRegistrars),
                LineMetric(title: "Cache hit", value: percent(totals.cacheHitRate), color: AppTheme.lineSites),
            ])

            if !analytics.series.isEmpty { trafficChart(analytics.series) }

            AppRowGroup {
                AppDetailRow(title: "Bandwidth", value: ByteCountFormatter.string(fromByteCount: totals.bytes, countStyle: .file))
                AppDetailRow(title: "Served from cache", value: ByteCountFormatter.string(fromByteCount: totals.cachedBytes, countStyle: .file))
                AppDetailRow(title: "Page views", value: totals.pageViews.formatted())
                AppDetailRow(title: "HTTPS requests", value: percent(totals.encryptedRequestRate))
                AppDetailRow(title: "Threats", value: totals.threats.formatted())
            }
        }
    }

    private func compact(_ value: Int64) -> String {
        value.formatted(.number.notation(.compactName))
    }

    private func percent(_ value: Double?) -> String {
        value.map { "\($0.formatted(.number.precision(.fractionLength(0...1))))%" } ?? "None"
    }

    private func trafficChart(_ series: [CloudflareZoneAnalyticsPoint]) -> some View {
        Chart {
            ForEach(series) { point in
                LineMark(
                    x: .value("Time", point.timestamp),
                    y: .value("Requests", point.metrics.requests)
                )
                .foregroundStyle(AppTheme.lineHosting)
                .interpolationMethod(.monotone)
                .lineStyle(StrokeStyle(lineWidth: 4, lineCap: .round, lineJoin: .round))
            }
            if let last = series.last {
                PointMark(
                    x: .value("Time", last.timestamp),
                    y: .value("Requests", last.metrics.requests)
                )
                .symbol { AppChartStop(color: AppTheme.lineHosting) }
            }
        }
        .chartXScale(range: .plotDimension(startPadding: 4, endPadding: 12))
        .chartXAxis {
            AxisMarks(preset: .aligned, values: .automatic(desiredCount: 4)) {
                AxisValueLabel(format: viewModel.selectedAnalyticsRange == .hours24
                    ? .dateTime.hour()
                    : .dateTime.month(.abbreviated).day())
                    .font(.caption2)
                    .foregroundStyle(AppTheme.textTertiary)
            }
        }
        .chartYAxis {
            AxisMarks(position: .trailing, values: .automatic(desiredCount: 3)) { value in
                AxisGridLine(stroke: StrokeStyle(lineWidth: 1))
                    .foregroundStyle(AppTheme.divider)
                AxisValueLabel {
                    if let number = value.as(Double.self), number > 0 {
                        Text(number.formatted(.number.notation(.compactName)))
                            .font(.caption2)
                            .foregroundStyle(AppTheme.textTertiary)
                    }
                }
            }
        }
        .frame(height: horizontalSizeClass == .regular ? 300 : 220)
        .accessibilityLabel("Requests over time")
    }

    @ViewBuilder
    private func analyticsBreakdownSection(_ breakdowns: CloudflareZoneAnalyticsBreakdowns) -> some View {
        let sections: [(String, [CloudflareAnalyticsBreakdownItem])] = [
            ("Countries", breakdowns.countries),
            ("Status codes", breakdowns.statusCodes),
            ("Content types", breakdowns.contentTypes),
            ("Browsers", breakdowns.browsers),
            ("TLS versions", breakdowns.tlsProtocols),
            ("IP classes", breakdowns.ipClasses),
            ("Threat paths", breakdowns.threatTypes)
        ].filter { !$0.1.isEmpty }

        if !sections.isEmpty {
            LazyVGrid(columns: breakdownColumns, alignment: .leading, spacing: AppTheme.sectionSpacing) {
                ForEach(sections, id: \.0) { section in
                    analyticsBreakdownPanel(title: section.0, items: section.1)
                }
            }
        }
    }

    private func analyticsBreakdownPanel(title: String, items: [CloudflareAnalyticsBreakdownItem]) -> some View {
        let shown = Array(items.prefix(6))
        let largest = Double(shown.map(breakdownCount).max() ?? 1)
        return AppSection(title: title) {
            VStack(spacing: 16) {
                ForEach(shown) { item in
                    ShareRow(
                        label: item.label,
                        value: compact(breakdownCount(item)),
                        fraction: Double(breakdownCount(item)) / max(largest, 1)
                    )
                }
            }
        }
    }

    private func breakdownCount(_ item: CloudflareAnalyticsBreakdownItem) -> Int64 {
        item.requests > 0 ? item.requests : item.pageViews
    }



    private var zoneDetails: some View {
        CloudflareGroup(title: "Zone") {
            CloudflareDetailRow(icon: "number", title: "Zone ID", value: viewModel.zone.id)
            CloudflareDetailRow(icon: "building.2", title: "Account", value: viewModel.zone.account?.name ?? "Unknown")
            CloudflareDetailRow(icon: "building.columns", title: "Registrar", value: viewModel.zone.originalRegistrar ?? "Unknown")
            CloudflareDetailRow(
                icon: "server.rack",
                title: "Name servers",
                value: viewModel.zone.nameServers.isEmpty ? "None returned" : viewModel.zone.nameServers.joined(separator: ", ")
            )
            CloudflareDetailRow(
                icon: "hammer.fill",
                title: "Development mode",
                value: (viewModel.zone.developmentMode ?? 0) > 0 ? "Active" : "Off"
            )
        }
    }

    private var dnsSection: some View {
        CloudflareGroup(title: "DNS records", count: filteredDNSRecords.count, actionTitle: "Add record", action: { pro.require { editingRecord = DNSRecordSheetItem(record: nil) } }) {

            if viewModel.isDNSLoading {
                ProgressView()
                    .tint(AppTheme.lineHosting)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 34)
            } else if let error = viewModel.dnsError, viewModel.dnsRecords.isEmpty {
                CloudflareEmptySection(
                    icon: "exclamationmark.triangle.fill",
                    title: "DNS unavailable",
                    message: error
                )
            } else if filteredDNSRecords.isEmpty {
                CloudflareEmptySection(
                    icon: searchText.isEmpty ? "server.rack" : "magnifyingglass",
                    title: searchText.isEmpty ? "No DNS records" : "No matches",
                    message: searchText.isEmpty
                        ? "Create a DNS record to begin routing this zone."
                        : "No DNS records match “\(searchText)”."
                )
            } else {
                ForEach(filteredDNSRecords, id: \.id) { record in
                    dnsRecordRow(record)
                    if record.id != filteredDNSRecords.last?.id {
                        AppInsetDivider(leading: 18)
                    }
                }
            }
        }
    }

    private func dnsRecordRow(_ record: CloudflareDNSRecord) -> some View {
        HStack(spacing: 4) {
            HStack(alignment: .firstTextBaseline, spacing: 12) {
                Text(record.type)
                    .font(.mono(weight: .semibold))
                    .foregroundStyle(record.proxied == true ? AppTheme.lineHosting : AppTheme.textSecondary)
                    .frame(width: 54, alignment: .leading)

                VStack(alignment: .leading, spacing: 3) {
                    HStack(spacing: 6) {
                        Text(record.name)
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(AppTheme.textPrimary)
                            .lineLimit(1)
                            .truncationMode(.middle)
                        if record.locked == true {
                            Image(systemName: "lock.fill")
                                .font(.caption)
                                .foregroundStyle(AppTheme.textSecondary)
                                .accessibilityLabel("Locked")
                        }
                    }
                    Text(record.content ?? "Structured record data")
                        .font(.mono())
                        .foregroundStyle(AppTheme.textSecondary)
                        .lineLimit(1)
                        .truncationMode(.middle)
                    if record.proxied == true {
                        Text("Proxied")
                            .font(.caption)
                            .foregroundStyle(AppTheme.textSecondary)
                    }
                }
                Spacer(minLength: 0)
            }
            .accessibilityElement(children: .combine)

            if viewModel.workingResourceID == record.id {
                ProgressView().controlSize(.small).frame(width: 44, height: 44)
            } else {
                Menu {
                    Button {
                        pro.require { editingRecord = DNSRecordSheetItem(record: record) }
                    } label: {
                        Label("Edit record", systemImage: "pencil")
                    }

                    Button {
                        UIPasteboard.general.string = record.content ?? record.name
                    } label: {
                        Label("Copy value", systemImage: "doc.on.doc")
                    }

                    if record.locked != true {
                        Button(role: .destructive) {
                            pro.require { deletingRecord = record }
                        } label: {
                            Label("Delete record", systemImage: "trash")
                        }
                    }
                } label: {
                    CloudflareMoreLabel()
                }
                .accessibilityLabel("Actions for \(record.type) \(record.name)")
            }
        }
        .padding(.leading, 18)
        .padding(.trailing, 6)
        .padding(.vertical, 12)
    }


}

private struct DNSRecordSheetItem: Identifiable {
    let id = UUID()
    let record: CloudflareDNSRecord?
}

private struct CloudflareCustomAnalyticsRangeView: View {
    let onApply: (Date, Date) async -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var from: Date
    @State private var to: Date
    @State private var isApplying = false
    @State private var errorMessage: String?

    init(initialFrom: Date, initialTo: Date, onApply: @escaping (Date, Date) async -> Void) {
        self.onApply = onApply
        _from = State(initialValue: initialFrom)
        _to = State(initialValue: initialTo)
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 28) {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("Custom traffic window")
                            .font(.footnote.weight(.semibold))
                            .foregroundStyle(AppTheme.lineHosting)
                        Text("Choose any range. Cloudflare will shorten it only when your zone’s plan or dataset retention requires it.")
                            .font(.subheadline)
                            .foregroundStyle(AppTheme.textSecondary)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(16)
                    .appSurface()

                    VStack(spacing: 0) {
                        DatePicker("From", selection: $from, in: ...Date(), displayedComponents: [.date, .hourAndMinute])
                            .padding(16)
                        Divider().overlay(AppTheme.divider)
                        DatePicker("To", selection: $to, in: ...Date(), displayedComponents: [.date, .hourAndMinute])
                            .padding(16)
                    }
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(AppTheme.textPrimary)
                    .appSurface()

                    if let errorMessage {
                        CloudflareActionResultBanner(message: errorMessage, isError: true)
                    }

                    Button {
                        apply()
                    } label: {
                        Text(isApplying ? "Loading" : "Apply range")
                    }
                    .buttonStyle(AppPrimaryButtonStyle())
                    .disabled(isApplying)
                }
                .padding()
            }
        }
        .navigationTitle("Custom interval")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("Cancel") { dismiss() }
            }
        }
    }

    private func apply() {
        errorMessage = nil
        guard from < to else {
            errorMessage = "The start must be earlier than the end."
            return
        }
        isApplying = true
        Task {
            await onApply(from, to)
            isApplying = false
            dismiss()
        }
    }
}
