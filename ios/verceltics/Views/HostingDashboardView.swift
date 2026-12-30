import SwiftUI

@Observable
@MainActor
final class HostingDashboardViewModel {
    private struct CachedResources {
        let resources: [HostingResource]
        let updatedAt: Date
    }

    @ResettableMemoryCache private static var cachedResources: [String: CachedResources] = [:]
    private static let cacheLifetime = DashboardRefreshPolicy.inventoryFreshness

    let account: VercelAccount
    let api: HostingProviderAPI
    var resources: [HostingResource] = []
    var isLoading = true
    var isRefreshing = false
    var error: String?
    private var hasLoaded = false
    private var lastUpdatedAt: Date?
    private var loadGeneration = 0
    private var isRequestInFlight = false
    private let cacheKey: String

    init(account: VercelAccount) {
        self.account = account
        self.api = HostingProviderAPI(account: account)
        cacheKey = CredentialCacheScope.hostingAccount(account)
        if let cached = Self.cachedResources[cacheKey] {
            resources = cached.resources
            lastUpdatedAt = cached.updatedAt
            isLoading = false
            hasLoaded = true
        }
    }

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
            let loadedResources = try await api.fetchResources().sorted {
                $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending
            }
            guard generation == loadGeneration else { return }
            let updatedAt = Date.now
            resources = loadedResources
            hasLoaded = true
            lastUpdatedAt = updatedAt
            Self.cachedResources[cacheKey] = CachedResources(
                resources: loadedResources,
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

private enum HostingProRoute: Hashable {
    case resource(String)
    case completeAPI
    case providerDashboard
}

struct HostingDashboardView: View {
    let account: VercelAccount
    var startWithSearch = false
    var searchRequestID = 0
    var backgroundRefreshRequestID = 0

    @State private var viewModel: HostingDashboardViewModel
    @State private var searchText = ""
    @State private var isSearching = false
    @State private var proGate = ProAccessGate<HostingProRoute>()
    @State private var navigationRoute: HostingProRoute?
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @Environment(AuthManager.self) private var authManager
    @Environment(PaywallManager.self) private var paywallManager

    init(
        account: VercelAccount,
        startWithSearch: Bool = false,
        searchRequestID: Int = 0,
        backgroundRefreshRequestID: Int = 0
    ) {
        self.account = account
        self.startWithSearch = startWithSearch
        self.searchRequestID = searchRequestID
        self.backgroundRefreshRequestID = backgroundRefreshRequestID
        _viewModel = State(initialValue: HostingDashboardViewModel(account: account))
    }

    private var provider: AccountProvider { account.provider }

    private var filteredResources: [HostingResource] {
        guard !searchText.isEmpty else { return viewModel.resources }
        return viewModel.resources.filter {
            $0.name.localizedCaseInsensitiveContains(searchText)
                || ($0.subtitle?.localizedCaseInsensitiveContains(searchText) ?? false)
                || ($0.status?.localizedCaseInsensitiveContains(searchText) ?? false)
                || ($0.kind?.localizedCaseInsensitiveContains(searchText) ?? false)
        }
    }

    var body: some View {
        NavigationStack {
            ZStack {
                AppTheme.canvas.ignoresSafeArea()
                if viewModel.isLoading {
                    AppDashboardLoadingView(accent: provider.accentColor, showsMetrics: false)
                } else if let error = viewModel.error, viewModel.resources.isEmpty {
                    errorView(error)
                } else {
                    content
                }
            }
            .navigationTitle("Hosting")
            .navigationBarTitleDisplayMode(.large)
            .searchable(text: $searchText, isPresented: $isSearching, prompt: "Search \(provider.displayName)")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    AppRefreshButton(isRefreshing: viewModel.isRefreshing, label: provider.displayName) {
                        Task { await viewModel.load(refresh: true) }
                    }
                }
                ToolbarItem(placement: .topBarTrailing) { ProviderAccountMenu() }
            }
            .task { await viewModel.load() }
            .onChange(of: backgroundRefreshRequestID) { _, _ in
                Task { await viewModel.load() }
            }
            .onAppear {
                if startWithSearch {
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) { isSearching = true }
                }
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

    private var content: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                if let error = authManager.error {
                    AppFeedbackBanner(
                        title: "Saved account change failed",
                        message: error,
                        tint: AppTheme.danger
                    )
                }

                if let error = viewModel.error {
                    AppFeedbackBanner(
                        title: "Couldn’t refresh \(provider.displayName)",
                        message: error,
                        actionTitle: "Try again"
                    ) {
                        Task { await viewModel.load(refresh: true) }
                    }
                }

                VStack(alignment: .leading, spacing: 0) {
                    AccountStop(
                        name: account.name,
                        summary: accountSummary,
                        continues: !filteredResources.isEmpty
                    ) {
                        ProviderMark(provider: provider, size: 22)
                    }
                    RailColumns(items: filteredResources, columns: horizontalSizeClass == .regular ? 2 : 1) { resource, position in
                        Button {
                            request(.resource(resource.id))
                        } label: {
                            resourceRow(resource, position: position)
                        }
                        .buttonStyle(PressScaleButtonStyle())
                    }
                }

                if filteredResources.isEmpty {
                    AppEmptyState(
                        icon: "magnifyingglass",
                        title: searchText.isEmpty ? "No \(resourceTitle.lowercased()) yet" : "No matches",
                        message: searchText.isEmpty
                            ? "\(provider.displayName) didn’t return any \(resourceTitle.lowercased()) for this account."
                            : "Nothing matches “\(searchText)”."
                    )
                }

                actions
                    .padding(.top, 12)
            }
            .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
            .padding(.top, 10)
            .padding(.bottom, 32)
            .appContentWidth(AppLayout.dashboardMaxWidth, horizontalSizeClass: horizontalSizeClass)
        }
        .refreshable { await viewModel.load(refresh: true) }
    }

    private var accountSummary: String {
        let count = viewModel.resources.count
        let noun = resourceTitle.lowercased()
        return "\(provider.displayName), \(count.formatted()) \(count == 1 ? String(noun.dropLast()) : noun)"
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
    private func destination(for route: HostingProRoute) -> some View {
        switch route {
        case .resource(let resourceID):
            if let resource = viewModel.resources.first(where: { $0.id == resourceID }) {
                HostingResourceDetailView(account: account, resource: resource)
            }
        case .completeAPI:
            ProviderFullAPICatalogView(account: account)
        case .providerDashboard:
            EmptyView()
        }
    }

    private func request(_ route: HostingProRoute) {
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

    private func perform(_ route: HostingProRoute) {
        switch route {
        case .resource(let resourceID):
            guard viewModel.resources.contains(where: { $0.id == resourceID }) else { return }
            navigationRoute = route
        case .completeAPI:
            navigationRoute = route
        case .providerDashboard:
            if let url = viewModel.api.dashboardURL() {
                UIApplication.shared.open(url)
            }
        }
    }

    private func resourceRow(_ resource: HostingResource, position: RailPosition) -> some View {
        let tone = AppStatusTone.status(resource.status ?? "")
        return RailRow(position: position) {
            RailStop(alert: tone == .danger ? AppTheme.danger : nil) {
                ProjectIcon(domain: nil, name: resource.name)
            }
        } content: {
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
                Text([resource.subtitle, resource.region].compactMap { $0 }.filter { !$0.isEmpty }.joined(separator: ", "))
                    .font(.subheadline)
                    .foregroundStyle(AppTheme.textSecondary)
                    .lineLimit(2)
                    .multilineTextAlignment(.leading)
            }
        }
        .accessibilityElement(children: .combine)
        .accessibilityHint("Open \(resource.name) details")
    }

    private func errorView(_ message: String) -> some View {
        AppEmptyState(
            icon: "exclamationmark.triangle.fill",
            title: "Could not load \(provider.displayName)",
            message: message,
            actionTitle: "Try again", insetsFromEdge: true
        ) {
            Task { await viewModel.load(refresh: true) }
        }
    }

    private var resourceTitle: String {
        switch provider {
        case .netlify, .firebase: "Sites"
        case .railway: "Projects"
        case .render: "Services"
        case .digitalOcean, .heroku, .fly, .awsAmplify: "Apps"
        default: "Resources"
        }
    }

}

func statusColor(_ status: String) -> Color {
    AppStatusTone.status(status).color
}
