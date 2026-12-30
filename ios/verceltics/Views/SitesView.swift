import SwiftUI

private enum SiteProRoute: Hashable {
    case service(UUID)
    case resource(accountID: UUID, resourceID: String)
}

struct SitesView: View {
    @Environment(SiteStore.self) private var store
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @Environment(PaywallManager.self) private var paywallManager

    var startWithSearch = false
    var searchRequestID = 0
    var backgroundRefreshRequestID = 0

    @State private var searchText = ""
    @State private var isSearching = false
    @State private var showingConnection = false
    @State private var proGate = ProAccessGate<SiteProRoute>()
    @State private var navigationRoute: SiteProRoute?

    private var selection: SiteDashboardSelection? {
        SiteDashboardSelection.active(
            accounts: store.accounts,
            snapshots: store.snapshots,
            activeAccountID: store.activeAccountID
        )
    }

    private var activeAccount: SiteIntegrationAccount? {
        selection?.account
    }

    private var activeSnapshot: SiteIntegrationSnapshot? {
        selection?.snapshot
    }

    private var resources: [SiteIntegrationResource] {
        (activeSnapshot?.resources ?? [])
        .filter { resource in
            searchText.isEmpty
                || resource.name.localizedCaseInsensitiveContains(searchText)
                || resource.provider.displayName.localizedCaseInsensitiveContains(searchText)
                || (resource.status?.localizedCaseInsensitiveContains(searchText) ?? false)
                || (resource.subtitle?.localizedCaseInsensitiveContains(searchText) ?? false)
                || resource.metrics.contains {
                    $0.label.localizedCaseInsensitiveContains(searchText)
                        || (format($0).localizedCaseInsensitiveContains(searchText))
                }
        }
        .sorted { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
    }

    private var activeRefreshError: String? {
        guard let id = activeAccount?.id,
              let message = store.refreshErrors[id],
              !message.isEmpty else { return nil }
        return message
    }

    private var persistenceError: String? {
        guard let message = store.persistenceError, !message.isEmpty else { return nil }
        return message
    }

    private var isRefreshingActiveAccount: Bool {
        store.isRefreshing(accountID: activeAccount?.id)
    }

    var body: some View {
        NavigationStack {
            ZStack {
                AppTheme.canvas.ignoresSafeArea()

                if activeAccount == nil {
                    emptyState
                } else if isRefreshingActiveAccount && activeSnapshot == nil {
                    AppDashboardLoadingView(accent: activeAccount?.provider.accentColor ?? AppTheme.signal)
                } else {
                    dashboard
                }
            }
            .navigationTitle("Sites")
            .navigationBarTitleDisplayMode(.large)
            .searchable(text: $searchText, isPresented: $isSearching, prompt: searchPrompt)
            .toolbar {
                if let account = activeAccount {
                    ToolbarItem(placement: .topBarTrailing) {
                        AppRefreshButton(isRefreshing: isRefreshingActiveAccount, label: account.provider.displayName) {
                            refreshActive()
                        }
                    }
                }
                ToolbarItem(placement: .topBarTrailing) {
                    SiteAccountMenu()
                }
            }
            .task(id: siteAccountIdentity) {
                await loadActive(force: false)
            }
            .onChange(of: backgroundRefreshRequestID) { _, _ in
                Task { await loadActive(force: false) }
            }
            .onAppear {
                if startWithSearch { isSearching = true }
            }
            .onChange(of: searchRequestID) { _, _ in
                isSearching = true
            }
            .sheet(isPresented: $showingConnection) {
                LoginView(initialCategory: .sites)
                    .presentationSizing(.page)
                    .presentationDragIndicator(.visible)
            }
            .navigationDestination(item: $navigationRoute) { route in
                destination(for: route)
            }
            .proPaywall(
                isPresented: $proGate.isPaywallPresented,
                onDismiss: handlePaywallDismiss
            )
        }
        .id(siteAccountIdentity)
        .onChange(of: store.activeAccountID) { _, _ in
            searchText = ""
        }
    }

    private var dashboard: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                if let activeRefreshError, let account = activeAccount {
                    AppFeedbackBanner(
                        title: "Couldn’t refresh \(account.provider.displayName)",
                        message: activeRefreshError,
                        actionTitle: "Try again"
                    ) {
                        refreshActive()
                    }
                }

                if let persistenceError {
                    AppFeedbackBanner(
                        title: "Saved site data needs attention",
                        message: persistenceError,
                        tint: AppTheme.danger
                    )
                }

                if !snapshotWarnings.isEmpty {
                    AppFeedbackBanner(
                        title: snapshotWarnings.count == 1 ? "One note about this data" : "\(snapshotWarnings.count) notes about this data",
                        message: snapshotWarnings.prefix(3).joined(separator: "\n"),
                        tint: AppTheme.warning
                    )
                }

                VStack(alignment: .leading, spacing: 0) {
                    if let account = activeAccount {
                        Button {
                            request(.service(account.id))
                        } label: {
                            serviceStop(account)
                        }
                        .buttonStyle(PressScaleButtonStyle())
                    }

                    RailColumns(items: resources, columns: horizontalSizeClass == .regular ? 2 : 1) { resource, position in
                        Button {
                            if let account = activeAccount {
                                request(.resource(accountID: account.id, resourceID: resource.id))
                            }
                        } label: {
                            resourceRow(resource, position: position)
                        }
                        .buttonStyle(PressScaleButtonStyle())
                        .accessibilityIdentifier("sites.resource.\(resource.name)")
                    }
                }

                if resources.isEmpty {
                    AppEmptyState(
                        icon: "magnifyingglass",
                        title: searchText.isEmpty ? "No \(resourceSectionTitle.lowercased()) yet" : "No matches",
                        message: searchText.isEmpty
                            ? emptyResourceMessage
                            : "Nothing matches “\(searchText)”.",
                        actionTitle: searchText.isEmpty ? "Refresh" : "Clear search"
                    ) {
                        if searchText.isEmpty { refreshActive() }
                        else { searchText = "" }
                    }
                }

                Button("Add a site service") { showingConnection = true }
                    .buttonStyle(AppSecondaryButtonStyle())
                    .padding(.top, 14)
            }
            .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
            .padding(.top, 10)
            .padding(.bottom, 32)
            .appContentWidth(AppLayout.dashboardMaxWidth, horizontalSizeClass: horizontalSizeClass)
        }
        .refreshable { await loadActive(force: true) }
    }

    private var emptyState: some View {
        VStack(spacing: 10) {
            if let error = persistenceError {
                AppFeedbackBanner(
                    title: "Saved site services need attention",
                    message: error,
                    icon: "lock.trianglebadge.exclamationmark.fill",
                    tint: AppTheme.danger
                )
            }

            AppEmptyState(
                icon: "chart.xyaxis.line",
                title: "Connect a site service",
                message: "View search, analytics, performance, and uptime providers in separate focused dashboards.",
                actionTitle: "Connect a service"
            ) {
                showingConnection = true
            }
        }
        .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
        .appContentWidth(560, horizontalSizeClass: horizontalSizeClass)
    }

    @ViewBuilder
    private func destination(for route: SiteProRoute) -> some View {
        switch route {
        case .service(let accountID):
            if store.accounts.contains(where: { $0.id == accountID }) {
                SiteServiceDetailView(accountID: accountID)
            }
        case .resource(let accountID, let resourceID):
            if store.accounts.contains(where: { $0.id == accountID }),
               store.snapshot(for: accountID)?.resources.contains(where: { $0.id == resourceID }) == true {
                SiteServiceDetailView(
                    accountID: accountID,
                    initialResourceID: resourceID
                )
            }
        }
    }

    private func request(_ route: SiteProRoute) {
        if let route = proGate.request(
            route,
            hasProAccess: paywallManager.hasActiveSubscription
        ) {
            perform(route)
        }
    }

    private func handlePaywallDismiss() {
        if let route = proGate.resumeAfterDismiss(
            hasProAccess: paywallManager.hasActiveSubscription
        ) {
            perform(route)
        }
    }

    private func perform(_ route: SiteProRoute) {
        switch route {
        case .service(let accountID):
            guard store.accounts.contains(where: { $0.id == accountID }) else { return }
        case .resource(let accountID, let resourceID):
            guard store.accounts.contains(where: { $0.id == accountID }),
                  store.snapshot(for: accountID)?.resources.contains(where: { $0.id == resourceID }) == true else {
                return
            }
        }
        navigationRoute = route
    }

    private func serviceStop(_ account: SiteIntegrationAccount) -> some View {
        let status = siteServiceStatus(snapshot: activeSnapshot, refreshError: activeRefreshError)
        let count = activeSnapshot?.resources.count ?? 0
        let summary = "\(account.provider.displayName), \(count.formatted()) \(resourceNoun(for: account.provider, count: count).lowercased())"
        let metrics = Array((activeSnapshot?.metrics ?? []).filter { !isResourceCountMetric($0) }.prefix(3))
        let colors = [AppTheme.lineSites, AppTheme.lineHosting, AppTheme.lineRegistrars]

        return RailRow(
            position: RailPosition(isFirst: true, isLast: resources.isEmpty),
            color: AppTheme.lineSites,
            spacing: 30
        ) {
            RailStop(isRound: true) { SiteProviderMark(provider: account.provider, size: 22) }
        } content: {
            VStack(alignment: .leading, spacing: 18) {
                VStack(alignment: .leading, spacing: 2) {
                    HStack(alignment: .firstTextBaseline, spacing: 12) {
                        Text(account.name)
                            .font(.headline)
                            .foregroundStyle(AppTheme.textPrimary)
                            .lineLimit(1)
                        Spacer(minLength: 0)
                        if status.tone != .success {
                            AppStatusBadge(text: status.text, tone: status.tone)
                        }
                    }
                    Text(summary)
                        .font(.footnote)
                        .foregroundStyle(AppTheme.textSecondary)
                }
                if !metrics.isEmpty, activeSnapshot?.resources.count != 1 {
                    MetricTrio(metrics: metrics.enumerated().map { index, metric in
                        LineMetric(title: metric.label, value: format(metric), color: colors[index])
                    })
                }
            }
        }
        .accessibilityElement(children: .combine)
        .accessibilityHint("Open the \(account.provider.displayName) workspace")
    }

    private func resourceRow(_ resource: SiteIntegrationResource, position: RailPosition) -> some View {
        let tone = statusTone(resource.status ?? "")
        return RailRow(position: position, color: AppTheme.lineSites) {
            RailStop(alert: tone == .danger ? AppTheme.danger : nil) {
                ProjectIcon(domain: resource.url?.host(), name: resource.name)
            }
        } content: {
            VStack(alignment: .leading, spacing: 12) {
                VStack(alignment: .leading, spacing: 3) {
                    HStack(alignment: .firstTextBaseline, spacing: 12) {
                        Text(resource.name)
                            .font(.headline)
                            .foregroundStyle(AppTheme.textPrimary)
                            .lineLimit(1)
                            .truncationMode(.middle)
                        Spacer(minLength: 0)
                        if let status = resource.status {
                            AppStatusBadge(text: status, tone: tone)
                        }
                    }
                    if let subtitle = resource.subtitle {
                        Text(subtitle)
                            .font(.subheadline)
                            .foregroundStyle(AppTheme.textSecondary)
                            .lineLimit(1)
                            .truncationMode(.middle)
                    }
                }
                if !resource.metrics.isEmpty {
                    HStack(spacing: 24) {
                        ForEach(Array(resource.metrics.prefix(3))) { metric in
                            VStack(alignment: .leading, spacing: 1) {
                                Text(format(metric))
                                    .font(.headline)
                                    .foregroundStyle(AppTheme.textPrimary)
                                Text(metric.label)
                                    .font(.caption)
                                    .foregroundStyle(AppTheme.textSecondary)
                            }
                            .lineLimit(1)
                        }
                    }
                }
            }
        }
        .accessibilityElement(children: .combine)
        .accessibilityHint("Open \(resource.name) in \(resource.provider.displayName)")
    }

    private func resourceNoun(for provider: SiteIntegrationProvider, count: Int) -> String {
        let singular: String
        switch provider {
        case .googleSearchConsole, .googleAnalytics:
            singular = "Property"
        case .pageSpeed, .bingWebmaster, .clarity, .plausible, .umami:
            singular = "Site"
        case .uptimeRobot, .betterStack:
            singular = "Monitor"
        }
        if count == 1 { return singular }
        return singular == "Property" ? "Properties" : "\(singular)s"
    }

    private func isResourceCountMetric(_ metric: SiteIntegrationMetric) -> Bool {
        let label = metric.label
            .replacingOccurrences(of: " (partial)", with: "")
            .lowercased()
        return ["properties", "sites", "monitors"].contains(label)
    }

    private var snapshotWarnings: [String] {
        activeSnapshot?.warnings ?? []
    }

    private var resourceSectionTitle: String {
        guard let provider = activeAccount?.provider else { return "Resources" }
        return resourceNoun(for: provider, count: 2)
    }

    private var searchPrompt: String {
        guard let account = activeAccount else { return "Search site services" }
        return "Search \(account.provider.displayName) \(resourceSectionTitle.lowercased())"
    }

    private var emptyResourceMessage: String {
        guard let account = activeAccount else { return "Choose a site service and refresh it." }
        return "\(account.provider.displayName) has not returned any \(resourceSectionTitle.lowercased()) yet. Refresh this service or reconnect it from the service menu."
    }

    private func refreshActive() {
        Task { await loadActive(force: true) }
    }

    private func loadActive(force: Bool) async {
        guard let accountID = activeAccount?.id else { return }
        // Keep the provider-owned refresh alive when SwiftUI cancels this view task
        // during a rapid service switch. Returning to the service then observes the
        // in-flight result instead of getting stranded without a snapshot.
        let refreshTask = Task { await store.refresh(accountID: accountID, force: force) }
        await refreshTask.value
    }

    private var siteAccountIdentity: UUID? {
        selection?.dashboardID
    }

}

struct SiteDashboardSelection: Equatable {
    let account: SiteIntegrationAccount
    let snapshot: SiteIntegrationSnapshot?

    var dashboardID: UUID { account.id }

    static func active(
        accounts: [SiteIntegrationAccount],
        snapshots: [UUID: SiteIntegrationSnapshot],
        activeAccountID: UUID?
    ) -> SiteDashboardSelection? {
        guard let activeAccountID,
              let account = accounts.first(where: { $0.id == activeAccountID }) else {
            return nil
        }
        return SiteDashboardSelection(
            account: account,
            snapshot: snapshots[activeAccountID]
        )
    }
}

private struct SiteServiceDetailView: View {
    @Environment(SiteStore.self) private var store
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    let accountID: UUID
    var initialResourceID: String? = nil

    @State private var preparedSearchConsoleAccount: SiteIntegrationAccount?
    @State private var preparationError: String?
    @State private var isPreparing = false

    private var account: SiteIntegrationAccount? {
        store.accounts.first { $0.id == accountID }
    }

    private var preferredSearchConsoleSiteURL: String? {
        guard let initialResourceID,
              let resource = store.snapshot(for: accountID)?.resources.first(where: { $0.id == initialResourceID }) else {
            return nil
        }
        return resource.metadata["propertyID"] ?? resource.subtitle
    }

    var body: some View {
        Group {
            if let account {
                if account.provider == .googleSearchConsole {
                    searchConsoleDestination(account)
                } else {
                    SiteIntegrationProviderDetailView(
                        accountID: accountID,
                        initialResourceID: initialResourceID
                    )
                }
            } else {
                ZStack {
                    AppTheme.canvas.ignoresSafeArea()
                    AppFeedbackBanner(
                        title: "This service is no longer connected",
                        message: "Return to Sites to choose another connected service.",
                        icon: "link.badge.plus",
                        tint: AppTheme.textSecondary
                    )
                    .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
                    .appContentWidth(560, horizontalSizeClass: horizontalSizeClass)
                }
                .navigationTitle("Site service")
            }
        }
        .task(id: accountID) {
            guard account?.provider == .googleSearchConsole else { return }
            await prepareSearchConsoleAccount(forceCredentialRefresh: false)
        }
    }

    @ViewBuilder
    private func searchConsoleDestination(_ account: SiteIntegrationAccount) -> some View {
        if let preparedSearchConsoleAccount {
            SearchConsoleDetailView(
                account: preparedSearchConsoleAccount,
                initialSiteURL: preferredSearchConsoleSiteURL,
                refreshAccount: {
                    try await store.accountForDirectRequest(
                        id: accountID,
                        forceCredentialRefresh: true
                    )
                }
            )
        } else if let preparationError {
            ZStack {
                AppTheme.canvas.ignoresSafeArea()
                AppFeedbackBanner(
                    title: "Couldn’t open Search Console",
                    message: preparationError,
                    tint: AppTheme.danger,
                    actionTitle: "Try again"
                ) {
                    Task { await prepareSearchConsoleAccount(forceCredentialRefresh: true) }
                }
                .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
                .appContentWidth(560, horizontalSizeClass: horizontalSizeClass)
            }
            .navigationTitle(account.provider.displayName)
            .navigationBarTitleDisplayMode(.inline)
        } else {
            ZStack {
                AppTheme.canvas.ignoresSafeArea()
                AppDashboardLoadingView(
                    accent: SiteIntegrationProvider.googleSearchConsole.accentColor,
                    showsMetrics: true
                )
            }
            .navigationTitle(account.provider.displayName)
            .navigationBarTitleDisplayMode(.inline)
        }
    }

    @MainActor
    private func prepareSearchConsoleAccount(forceCredentialRefresh: Bool) async {
        guard !isPreparing else { return }
        isPreparing = true
        preparationError = nil
        defer { isPreparing = false }
        do {
            preparedSearchConsoleAccount = try await store.accountForDirectRequest(
                id: accountID,
                forceCredentialRefresh: forceCredentialRefresh
            )
        } catch is CancellationError {
            return
        } catch {
            preparedSearchConsoleAccount = nil
            preparationError = error.localizedDescription
        }
    }
}

private struct SiteServiceStatusPresentation {
    let text: String
    let tone: AppStatusTone
}

private func siteServiceStatus(
    snapshot: SiteIntegrationSnapshot?,
    refreshError: String?
) -> SiteServiceStatusPresentation {
    if refreshError != nil {
        return SiteServiceStatusPresentation(text: "Refresh failed", tone: .danger)
    }
    guard let snapshot else {
        return SiteServiceStatusPresentation(text: "Loading", tone: .progress)
    }
    if let status = snapshot.status, !status.isEmpty {
        let tone = statusTone(status)
        if case .danger = tone {
            return SiteServiceStatusPresentation(text: status, tone: tone)
        }
        if !snapshot.warnings.isEmpty {
            return SiteServiceStatusPresentation(text: "Needs review", tone: .warning)
        }
        return SiteServiceStatusPresentation(text: status, tone: tone)
    }
    if !snapshot.warnings.isEmpty {
        return SiteServiceStatusPresentation(text: "Needs review", tone: .warning)
    }
    return SiteServiceStatusPresentation(text: "Connected", tone: .success)
}

private func format(_ metric: SiteIntegrationMetric) -> String {
    if let formatted = metric.formattedValue, !formatted.isEmpty { return formatted }
    switch metric.unit {
    case .count:
        return metric.value.formatted(.number.precision(.fractionLength(0)))
    case .percent:
        return metric.value.formatted(.number.precision(.fractionLength(1))) + "%"
    case .milliseconds:
        return metric.value.formatted(.number.precision(.fractionLength(0))) + " ms"
    case .seconds:
        return metric.value.formatted(.number.precision(.fractionLength(1))) + " s"
    case .bytes:
        return ByteCountFormatter.string(fromByteCount: Int64(metric.value), countStyle: .file)
    case .score:
        let value = metric.value <= 1 ? metric.value * 100 : metric.value
        return value.formatted(.number.precision(.fractionLength(0)))
    case .ratio:
        return metric.value.formatted(.number.precision(.fractionLength(2)))
    case .position:
        return metric.value.formatted(.number.precision(.fractionLength(1)))
    case .none:
        return metric.value.formatted(.number.precision(.fractionLength(0...2)))
    }
}

private func statusTone(_ status: String) -> AppStatusTone {
    let value = status.lowercased()
    if ["down", "error", "fail", "offline", "poor", "expired", "blocked", "disabled", "inactive", "unhealthy"].contains(where: value.contains) {
        return .danger
    }
    if ["paused", "warning", "pending", "unknown", "degraded", "attention", "needs work", "not checked", "not ready", "not connected", "not verified", "unverified", "not ok"].contains(where: value.contains) {
        return .warning
    }
    if ["refreshing", "loading", "checking", "progress", "initializing"].contains(where: value.contains) {
        return .progress
    }
    if value.containsStatusWord("up")
        || ["active", "verified", "connected", "good", "healthy", "operational", "ok", "clear"].contains(where: value.contains) {
        return .success
    }
    return .neutral
}

private extension String {
    func containsStatusWord(_ word: String) -> Bool {
        split { !$0.isLetter && !$0.isNumber }
            .contains { $0 == Substring(word) }
    }
}
