import SwiftUI

@Observable
@MainActor
final class RegistrarDashboardViewModel {
    private struct CachedDomains {
        let domains: [RegistrarDomain]
        let updatedAt: Date
    }

    @ResettableMemoryCache private static var cachedDomains: [String: CachedDomains] = [:]
    private static let cacheLifetime = DashboardRefreshPolicy.inventoryFreshness

    let account: RegistrarAccount
    let api: RegistrarAPI
    var domains: [RegistrarDomain] = []
    var isLoading = true
    var isRefreshing = false
    var error: String?
    private var hasLoaded = false
    private var lastUpdatedAt: Date?
    private var loadGeneration = 0
    private var isRequestInFlight = false
    private let cacheKey: String

    init(account: RegistrarAccount) {
        self.account = account
        api = RegistrarAPI(account: account)
        cacheKey = CredentialCacheScope.registrarAccount(account)
        if let cached = Self.cachedDomains[cacheKey] {
            domains = cached.domains
            lastUpdatedAt = cached.updatedAt
            isLoading = false
            hasLoaded = true
        }
    }

#if DEBUG
    static func seedForUITests(_ domains: [RegistrarDomain], account: RegistrarAccount) {
        cachedDomains[CredentialCacheScope.registrarAccount(account)] = CachedDomains(domains: domains, updatedAt: .distantFuture)
    }
#endif

    func load(refresh: Bool = false) async {
        if !refresh,
           let lastUpdatedAt,
           Date.now.timeIntervalSince(lastUpdatedAt) < Self.cacheLifetime {
            return
        }
        guard !isRequestInFlight else { return }
        isRequestInFlight = true
        loadGeneration += 1
        let generation = loadGeneration
        isLoading = !hasLoaded
        isRefreshing = hasLoaded
        error = nil
        defer {
            if generation == loadGeneration {
                isRequestInFlight = false
                isLoading = false
                isRefreshing = false
            }
        }
        do {
            let loadedDomains = try await api.fetchDomains().sorted {
                $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending
            }
            guard generation == loadGeneration else { return }
            let updatedAt = Date.now
            domains = loadedDomains
            hasLoaded = true
            lastUpdatedAt = updatedAt
            Self.cachedDomains[cacheKey] = CachedDomains(
                domains: loadedDomains,
                updatedAt: updatedAt
            )
        } catch is CancellationError {
            // Switching tabs can cancel a request; keep any cached content.
        } catch {
            guard generation == loadGeneration else { return }
            self.error = error.localizedDescription
        }
    }
}

struct RegistrarsView: View {
    @Environment(RegistrarStore.self) private var store
    @State private var showConnection = false
    var startWithSearch = false
    var searchRequestID = 0
    var backgroundRefreshRequestID = 0

    var body: some View {
        Group {
            if let account = store.activeAccount {
                RegistrarDashboardView(
                    account: account,
                    startWithSearch: startWithSearch,
                    searchRequestID: searchRequestID,
                    backgroundRefreshRequestID: backgroundRefreshRequestID
                )
                    .id(account.dashboardViewIdentity)
            } else {
                NavigationStack {
                    ZStack {
                        AppTheme.canvas.ignoresSafeArea()
                        VStack(spacing: 12) {
                            if let error = store.error {
                                AppFeedbackBanner(
                                    title: "Saved registrar accounts need attention",
                                    message: error,
                                    icon: "lock.trianglebadge.exclamationmark.fill",
                                    tint: AppTheme.danger
                                )
                            }
                            AppEmptyState(
                                icon: "globe.americas.fill",
                                title: "No registrar account",
                                message: "Connect a registrar to track expiry, renewal, privacy, locks, and nameservers.",
                                actionTitle: "Connect registrar"
                            ) {
                                showConnection = true
                            }
                        }
                        .padding(.horizontal, 16)
                        .frame(maxWidth: 560)
                    }
                    .navigationTitle("Registrars")
                    .navigationBarTitleDisplayMode(.large)
                    .toolbar {
                        ToolbarItem(placement: .topBarTrailing) {
                            RegistrarAccountMenu()
                        }
                    }
                }
            }
        }
        .sheet(isPresented: $showConnection) {
            LoginView(initialCategory: .registrars)
                .presentationSizing(.page)
                .presentationDragIndicator(.visible)
        }
    }
}

private enum RegistrarProRoute: Hashable {
    case domain(String)
    case completeAPI
    case providerDashboard
}

struct RegistrarDashboardView: View {
    let account: RegistrarAccount
    var startWithSearch = false
    var searchRequestID = 0
    var backgroundRefreshRequestID = 0
    @State private var viewModel: RegistrarDashboardViewModel
    @State private var searchText = ""
    @State private var isSearching = false
    @State private var proGate = ProAccessGate<RegistrarProRoute>()
    @State private var navigationRoute: RegistrarProRoute?
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @Environment(RegistrarStore.self) private var store
    @Environment(PaywallManager.self) private var paywallManager

    init(
        account: RegistrarAccount,
        startWithSearch: Bool = false,
        searchRequestID: Int = 0,
        backgroundRefreshRequestID: Int = 0
    ) {
        self.account = account
        self.startWithSearch = startWithSearch
        self.searchRequestID = searchRequestID
        self.backgroundRefreshRequestID = backgroundRefreshRequestID
        _viewModel = State(initialValue: RegistrarDashboardViewModel(account: account))
    }

    private var provider: RegistrarProvider { account.provider }
    private var filteredDomains: [RegistrarDomain] {
        let domains = viewModel.domains.sorted {
            ($0.expiresAt ?? .distantFuture) < ($1.expiresAt ?? .distantFuture)
        }
        guard !searchText.isEmpty else { return domains }
        return domains.filter {
            $0.name.localizedCaseInsensitiveContains(searchText) || ($0.status?.localizedCaseInsensitiveContains(searchText) ?? false)
        }
    }
    private var expiringDomains: [RegistrarDomain] {
        viewModel.domains.filter { guard let days = $0.daysUntilExpiry else { return false }; return days <= 30 }
    }

    var body: some View {
        NavigationStack {
            ZStack {
                AppTheme.canvas.ignoresSafeArea()
                if viewModel.isLoading {
                    AppDashboardLoadingView(accent: provider.accentColor)
                } else if let error = viewModel.error, viewModel.domains.isEmpty {
                    errorView(error)
                } else {
                    dashboard
                }
            }
            .navigationTitle("Registrars")
            .navigationBarTitleDisplayMode(.large)
            .searchable(text: $searchText, isPresented: $isSearching, prompt: "Search domains")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    AppRefreshButton(isRefreshing: viewModel.isRefreshing, label: "domains") {
                        Task { await viewModel.load(refresh: true) }
                    }
                }
                ToolbarItem(placement: .topBarTrailing) { RegistrarAccountMenu() }
            }
            .task { await viewModel.load() }
            .onChange(of: backgroundRefreshRequestID) { _, _ in
                Task { await viewModel.load() }
            }
            .onAppear {
                if startWithSearch { isSearching = true }
            }
            .onChange(of: searchRequestID) { _, _ in
                isSearching = true
            }
            .navigationDestination(item: $navigationRoute) { route in
                destination(for: route)
            }
            .proPaywall(
                isPresented: $proGate.isPaywallPresented,
                onDismiss: handlePaywallDismiss
            )
        }
    }

    private var dashboard: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 28) {
                headline

                if let error = store.error {
                    AppFeedbackBanner(
                        title: "Saved registrar change failed",
                        message: error,
                        tint: AppTheme.danger
                    )
                }

                if let error = viewModel.error {
                    AppFeedbackBanner(
                        title: "Couldn’t refresh domains",
                        message: error,
                        actionTitle: "Try again"
                    ) {
                        Task { await viewModel.load(refresh: true) }
                    }
                }

                if filteredDomains.isEmpty {
                    AppEmptyState(
                        icon: "globe",
                        title: searchText.isEmpty ? "No domains yet" : "No matches",
                        message: searchText.isEmpty
                            ? "\(provider.displayName) didn’t return any domains for this account."
                            : "Nothing matches “\(searchText)”."
                    )
                } else {
                    runway
                }

                actions
            }
            .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
            .padding(.top, 10)
            .padding(.bottom, 32)
            .appContentWidth(AppLayout.dashboardMaxWidth, horizontalSizeClass: horizontalSizeClass)
        }
        .refreshable { await viewModel.load(refresh: true) }
    }

    /// The answer to "do I need to do anything?", before any list.
    private var headline: some View {
        VStack(alignment: .leading, spacing: 18) {
            Text(headlineText)
                .font(.title2)
                .foregroundStyle(AppTheme.textPrimary)
                .fixedSize(horizontal: false, vertical: true)

            HStack(spacing: 12) {
                RegistrarMark(provider: provider, size: 40)
                    .background(AppTheme.surfaceRaised, in: Circle())
                VStack(alignment: .leading, spacing: 2) {
                    Text(account.name)
                        .font(.headline)
                        .foregroundStyle(AppTheme.textPrimary)
                        .lineLimit(1)
                    Text(accountSummary)
                        .font(.footnote)
                        .foregroundStyle(AppTheme.textSecondary)
                }
            }
            .accessibilityElement(children: .combine)
        }
    }

    private var headlineText: String {
        let domains = viewModel.domains
        guard !domains.isEmpty else { return "No domains here yet." }
        let expired = domains.filter { ($0.daysUntilExpiry ?? 0) < 0 }.count
        let soon = expiringDomains.count - expired
        func phrase(_ count: Int, _ one: String, _ many: String) -> String {
            count == 1 ? "1 domain \(one)" : "\(count) domains \(many)"
        }
        if expired > 0 {
            return phrase(expired, "has expired", "have expired") + (soon > 0 ? ". \(soon) more within 30 days." : ".")
        }
        if soon > 0 {
            return phrase(soon, "expires", "expire") + " in the next 30 days."
        }
        return "Nothing expires in the next 30 days."
    }

    private var accountSummary: String {
        let count = viewModel.domains.count
        let renewing = viewModel.domains.filter { $0.autoRenew == true }.count
        return "\(count.formatted()) \(count == 1 ? "domain" : "domains"), \(renewing.formatted()) on auto-renew"
    }

    private var runway: some View {
        VStack(alignment: .leading, spacing: 0) {
            let columns = horizontalSizeClass == .regular && filteredDomains.count > 3 ? 2 : 1
            let domains = filteredDomains
            let height = (domains.count + columns - 1) / columns
            HStack(alignment: .top, spacing: 48) {
                ForEach(0..<columns, id: \.self) { column in
                    LazyVStack(spacing: 0) {
                        RunwayScale()
                            .padding(.bottom, 6)
                        ForEach(domains.dropFirst(column * height).prefix(height)) { domain in
                            Button {
                                request(.domain(domain.id))
                            } label: {
                                RunwayRow(domain: domain)
                            }
                            .buttonStyle(PressScaleButtonStyle())
                            .accessibilityHint("Open \(domain.name) details")
                        }
                    }
                }
            }
        }
    }

    private var actions: some View {
        HStack(spacing: 10) {
            Button("Open \(provider.displayName)") { request(.providerDashboard) }
            Button("Full API") { request(.completeAPI) }
        }
        .buttonStyle(AppSecondaryButtonStyle(fillsWidth: true))
        .lineLimit(1)
        .minimumScaleFactor(0.8)
        .frame(maxWidth: 470)
    }

    @ViewBuilder
    private func destination(for route: RegistrarProRoute) -> some View {
        switch route {
        case .domain(let domainID):
            if let domain = viewModel.domains.first(where: { $0.id == domainID }) {
                RegistrarDomainDetailView(account: account, domain: domain)
            }
        case .completeAPI:
            ProviderFullAPICatalogView(account: account)
        case .providerDashboard:
            EmptyView()
        }
    }

    private func request(_ route: RegistrarProRoute) {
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

    private func perform(_ route: RegistrarProRoute) {
        switch route {
        case .domain(let domainID):
            guard viewModel.domains.contains(where: { $0.id == domainID }) else { return }
            navigationRoute = route
        case .completeAPI:
            navigationRoute = route
        case .providerDashboard:
            if let url = provider.dashboardURL {
                UIApplication.shared.open(url)
            }
        }
    }

    private func errorView(_ message: String) -> some View {
        AppEmptyState(
            icon: "exclamationmark.triangle.fill",
            title: "Couldn’t load domains",
            message: message,
            actionTitle: "Try again", insetsFromEdge: true
        ) {
            Task { await viewModel.load(refresh: true) }
        }
    }
}

private extension RegistrarAccount {
    var dashboardViewIdentity: String {
        let metadataValue = metadata
            .sorted { $0.key < $1.key }
            .map { "\($0.key)=\($0.value)" }
            .joined(separator: "&")
        return "\(id.uuidString)|\(primaryCredential.hashValue)|\(secondaryCredential?.hashValue ?? 0)|\(metadataValue.hashValue)"
    }
}
