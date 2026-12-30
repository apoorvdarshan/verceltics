import SwiftUI

@Observable
@MainActor
final class CloudflareDashboardViewModel {
    private struct CachedResources {
        let zones: [CloudflareZone]
        let pagesProjects: [CloudflarePagesProject]
        let workers: [CloudflareWorkerScript]
        let sectionWarnings: [String]
        let updatedAt: Date
    }

    private struct CachedDashboard {
        let accounts: [CloudflareAccountSummary]
        let selectedAccountID: String?
        let resourcesByAccountID: [String: CachedResources]
        let updatedAt: Date
    }

    @ResettableMemoryCache private static var dashboards: [String: CachedDashboard] = [:]
    private static let cacheLifetime = DashboardRefreshPolicy.inventoryFreshness

    private(set) var api: CloudflareAPI?
    private var loadedEmail: String?
    private var loadedCredential: String?
    private var loadedAuthenticationMode: CloudflareAuthenticationMode?
    private var loadedCacheKey: String?
    private var dashboardUpdatedAt: Date?
    private var inFlightCacheKey: String?
    private var dashboardLoadGeneration = 0
    private var resourceLoadGeneration = 0
    private var resourcesByAccountID: [String: CachedResources] = [:]

    var accounts: [CloudflareAccountSummary] = []
    var selectedAccountID: String?
    var zones: [CloudflareZone] = []
    var pagesProjects: [CloudflarePagesProject] = []
    var workers: [CloudflareWorkerScript] = []
    var isLoading = true
    var isRefreshing = false
    var error: String?
    var sectionWarnings: [String] = []

    var selectedAccount: CloudflareAccountSummary? {
        accounts.first { $0.id == selectedAccountID }
    }

    init(
        authenticationMode: CloudflareAuthenticationMode,
        email: String?,
        credential: String
    ) {
        let client = CloudflareAPI(
            authenticationMode: authenticationMode,
            email: email,
            credential: credential
        )
        let cacheKey = client.cacheScope
        api = client
        loadedEmail = email
        loadedCredential = credential
        loadedAuthenticationMode = authenticationMode
        loadedCacheKey = cacheKey

        guard let cached = Self.dashboards[cacheKey] else { return }
        accounts = cached.accounts
        selectedAccountID = cached.selectedAccountID ?? cached.accounts.first?.id
        resourcesByAccountID = cached.resourcesByAccountID
        dashboardUpdatedAt = cached.updatedAt
        _ = applyCachedResources(for: selectedAccountID)
        isLoading = false
    }

    func load(
        authenticationMode: CloudflareAuthenticationMode,
        email: String?,
        credential: String,
        preferredAccountID: String? = nil,
        forceRefresh: Bool = false
    ) async {
        let client = CloudflareAPI(
            authenticationMode: authenticationMode,
            email: email,
            credential: credential
        )
        let cacheKey = client.cacheScope
        let sameCredential = cacheKey == loadedCacheKey
        if !forceRefresh,
           sameCredential,
           isFresh(dashboardUpdatedAt),
           isFresh(resourcesByAccountID[selectedAccountID ?? ""]?.updatedAt) {
            return
        }
        guard inFlightCacheKey != cacheKey else { return }

        dashboardLoadGeneration += 1
        let dashboardGeneration = dashboardLoadGeneration
        let previousCacheKey = loadedCacheKey
        inFlightCacheKey = cacheKey
        defer {
            if dashboardGeneration == dashboardLoadGeneration {
                inFlightCacheKey = nil
                isLoading = false
                isRefreshing = false
            }
        }

        var restoredCachedDashboard = false
        if !forceRefresh, let cached = Self.dashboards[cacheKey] {
            api = client
            loadedEmail = email
            loadedCredential = credential
            loadedAuthenticationMode = authenticationMode
            loadedCacheKey = cacheKey
            accounts = cached.accounts
            let preferredSelection = preferredAccountID.flatMap { preferred in
                cached.accounts.contains(where: { $0.id == preferred }) ? preferred : nil
            }
            let cachedSelection = cached.selectedAccountID.flatMap { selected in
                cached.accounts.contains(where: { $0.id == selected }) ? selected : nil
            }
            selectedAccountID = preferredSelection ?? cachedSelection ?? cached.accounts.first?.id
            resourcesByAccountID = cached.resourcesByAccountID
            dashboardUpdatedAt = cached.updatedAt
            error = nil
            isLoading = false
            restoredCachedDashboard = true
            guard let accountID = selectedAccountID else { return }
            let hasCachedResources = applyCachedResources(for: accountID)
            if hasCachedResources,
               isFresh(cached.updatedAt),
               isFresh(cached.resourcesByAccountID[accountID]?.updatedAt) {
                return
            }

            if !hasCachedResources {
                // Account selection is persisted independently of the resource
                // cache. Load only that account while retaining the cached
                // account list instead of doing a second full dashboard fetch.
                zones = []
                pagesProjects = []
                workers = []
                sectionWarnings = []
                isRefreshing = true
                do {
                    try await loadSelectedAccount(
                        client: client,
                        accountID: accountID,
                        dashboardGeneration: dashboardGeneration
                    )
                    guard dashboardGeneration == dashboardLoadGeneration,
                          selectedAccountID == accountID else { return }
                    saveCache(cacheKey: cacheKey)
                } catch is CancellationError {
                    // A superseded credential or account selection owns the UI.
                } catch {
                    guard dashboardGeneration == dashboardLoadGeneration,
                          selectedAccountID == accountID else { return }
                    self.error = error.localizedDescription
                }
                return
            }
        }

        let credentialChanged = previousCacheKey != nil && previousCacheKey != cacheKey
        if credentialChanged && !restoredCachedDashboard {
            accounts = []
            selectedAccountID = nil
            zones = []
            pagesProjects = []
            workers = []
            sectionWarnings = []
            resourcesByAccountID = [:]
            dashboardUpdatedAt = nil
        }
        let isInitialLoad = accounts.isEmpty
        if isInitialLoad {
            isLoading = true
        } else {
            isRefreshing = true
        }
        error = nil

        api = client
        loadedEmail = email
        loadedCredential = credential
        loadedAuthenticationMode = authenticationMode
        loadedCacheKey = cacheKey

        do {
            let fetchedAccounts = try await client.fetchAccounts()
            guard dashboardGeneration == dashboardLoadGeneration else { return }
            guard !fetchedAccounts.isEmpty else {
                accounts = []
                zones = []
                pagesProjects = []
                workers = []
                error = "This Cloudflare user does not have access to an account."
                isLoading = false
                isRefreshing = false
                return
            }

            accounts = fetchedAccounts.sorted { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
            if let preferredAccountID,
               accounts.contains(where: { $0.id == preferredAccountID }) {
                selectedAccountID = preferredAccountID
            }
            if selectedAccountID == nil || !accounts.contains(where: { $0.id == selectedAccountID }) {
                selectedAccountID = accounts.first?.id
            }
            guard let accountID = selectedAccountID else { return }
            if resourcesByAccountID[accountID] == nil {
                zones = []
                pagesProjects = []
                workers = []
                sectionWarnings = []
            } else {
                _ = applyCachedResources(for: accountID)
            }
            try await loadSelectedAccount(
                client: client,
                accountID: accountID,
                dashboardGeneration: dashboardGeneration
            )
            guard dashboardGeneration == dashboardLoadGeneration else { return }
            dashboardUpdatedAt = Date.now
            saveCache(cacheKey: cacheKey)
        } catch is CancellationError {
            // Account switching can cancel an in-flight refresh.
        } catch {
            guard dashboardGeneration == dashboardLoadGeneration else { return }
            self.error = error.localizedDescription
        }
    }

    func selectAccount(_ id: String) async {
        guard selectedAccountID != id else { return }
        selectedAccountID = id
        let hasCachedResources = applyCachedResources(for: id)
        if !hasCachedResources {
            zones = []
            pagesProjects = []
            workers = []
            sectionWarnings = []
        }
        error = nil
        if hasCachedResources,
           isFresh(resourcesByAccountID[id]?.updatedAt) {
            if let loadedCacheKey { saveCache(cacheKey: loadedCacheKey) }
            return
        }
        isRefreshing = true
        guard let client = api else {
            isRefreshing = false
            return
        }
        let dashboardGeneration = dashboardLoadGeneration
        do {
            try await loadSelectedAccount(
                client: client,
                accountID: id,
                dashboardGeneration: dashboardGeneration
            )
            guard dashboardGeneration == dashboardLoadGeneration,
                  selectedAccountID == id else { return }
            if let loadedCacheKey { saveCache(cacheKey: loadedCacheKey) }
        } catch is CancellationError {
            // A superseded account selection must not replace a valid cache.
        } catch {
            guard dashboardGeneration == dashboardLoadGeneration,
                  selectedAccountID == id else { return }
            self.error = error.localizedDescription
        }
        if dashboardGeneration == dashboardLoadGeneration,
           selectedAccountID == id {
            isRefreshing = false
        }
    }

    func refresh() async {
        guard let loadedCredential, let loadedAuthenticationMode else { return }
        await load(
            authenticationMode: loadedAuthenticationMode,
            email: loadedEmail,
            credential: loadedCredential,
            forceRefresh: true
        )
    }

    func invalidateForExternalMutation() {
        guard let loadedCacheKey else { return }
        Self.dashboards.removeValue(forKey: loadedCacheKey)
        dashboardUpdatedAt = nil
        if let selectedAccountID,
           let resources = resourcesByAccountID[selectedAccountID] {
            resourcesByAccountID[selectedAccountID] = CachedResources(
                zones: resources.zones,
                pagesProjects: resources.pagesProjects,
                workers: resources.workers,
                sectionWarnings: resources.sectionWarnings,
                updatedAt: .distantPast
            )
        }
    }

    func reconcileZone(_ updatedZone: CloudflareZone) {
        guard let accountID = selectedAccountID,
              let index = zones.firstIndex(where: { $0.id == updatedZone.id }) else { return }
        zones[index] = updatedZone
        zones.sort { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
        persistCurrentResources(for: accountID)
    }

    func reconcileWorker(_ updatedWorker: CloudflareWorkerScript?, workerID: String) {
        guard let accountID = selectedAccountID else { return }
        if let updatedWorker {
            if let index = workers.firstIndex(where: { $0.id == workerID }) {
                workers[index] = updatedWorker
            } else {
                workers.append(updatedWorker)
            }
        } else {
            workers.removeAll { $0.id == workerID }
        }
        workers.sort { $0.id.localizedCaseInsensitiveCompare($1.id) == .orderedAscending }
        persistCurrentResources(for: accountID)
    }

    func reconcilePagesProject(_ updatedProject: CloudflarePagesProject?, projectID: String) {
        guard let accountID = selectedAccountID else { return }
        if let updatedProject {
            if let index = pagesProjects.firstIndex(where: { $0.id == projectID }) {
                pagesProjects[index] = updatedProject
            } else {
                pagesProjects.append(updatedProject)
            }
        } else {
            pagesProjects.removeAll { $0.id == projectID }
        }
        pagesProjects.sort { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
        persistCurrentResources(for: accountID)
    }

    private func loadSelectedAccount(
        client: CloudflareAPI,
        accountID: String,
        dashboardGeneration: Int
    ) async throws {
        resourceLoadGeneration += 1
        let generation = resourceLoadGeneration
        sectionWarnings = []
        async let zoneResult = capture { try await client.fetchZones(accountID: accountID) }
        async let pagesResult = capture { try await client.fetchPagesProjects(accountID: accountID) }
        async let workersResult = capture { try await client.fetchWorkerScripts(accountID: accountID) }

        let (zoneResponse, pagesResponse, workerResponse) = await (zoneResult, pagesResult, workersResult)
        guard dashboardGeneration == dashboardLoadGeneration,
              selectedAccountID == accountID,
              resourceLoadGeneration == generation else {
            throw CancellationError()
        }
        if isCancellation(zoneResponse)
            || isCancellation(pagesResponse)
            || isCancellation(workerResponse) {
            throw CancellationError()
        }
        apply(zoneResponse, to: &zones, section: "Zones")
        apply(pagesResponse, to: &pagesProjects, section: "Pages")
        apply(workerResponse, to: &workers, section: "Workers")

        zones.sort { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
        pagesProjects.sort { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
        workers.sort { $0.id.localizedCaseInsensitiveCompare($1.id) == .orderedAscending }
        let allSectionsSucceeded = succeeded(zoneResponse)
            && succeeded(pagesResponse)
            && succeeded(workerResponse)
        resourcesByAccountID[accountID] = CachedResources(
            zones: zones,
            pagesProjects: pagesProjects,
            workers: workers,
            sectionWarnings: sectionWarnings,
            // A partial response remains visible, but is immediately stale so
            // the next quiet background pass retries only after navigation has
            // settled instead of hiding the failure for the full TTL.
            updatedAt: allSectionsSucceeded ? Date.now : .distantPast
        )
    }

    private func saveCache(cacheKey: String) {
        Self.dashboards[cacheKey] = CachedDashboard(
            accounts: accounts,
            selectedAccountID: selectedAccountID,
            resourcesByAccountID: resourcesByAccountID,
            updatedAt: dashboardUpdatedAt ?? .distantPast
        )
    }

    private func persistCurrentResources(for accountID: String) {
        let previousUpdate = resourcesByAccountID[accountID]?.updatedAt ?? .distantPast
        resourcesByAccountID[accountID] = CachedResources(
            zones: zones,
            pagesProjects: pagesProjects,
            workers: workers,
            sectionWarnings: sectionWarnings,
            // Updating one child must not extend the TTL for unrelated
            // dashboard sections that were fetched earlier.
            updatedAt: previousUpdate
        )
        if let loadedCacheKey { saveCache(cacheKey: loadedCacheKey) }
    }

    @discardableResult
    private func applyCachedResources(for accountID: String?) -> Bool {
        guard let accountID, let cached = resourcesByAccountID[accountID] else { return false }
        zones = cached.zones
        pagesProjects = cached.pagesProjects
        workers = cached.workers
        sectionWarnings = cached.sectionWarnings
        return true
    }

    private func isFresh(_ date: Date?) -> Bool {
        guard let date else { return false }
        return Date.now.timeIntervalSince(date) < Self.cacheLifetime
    }

    private func capture<T>(_ operation: () async throws -> T) async -> Result<T, Error> {
        do {
            return .success(try await operation())
        } catch {
            return .failure(error)
        }
    }

    private func isCancellation<T>(_ result: Result<T, Error>) -> Bool {
        guard case .failure(let error) = result else { return false }
        return error is CancellationError || (error as? URLError)?.code == .cancelled
    }

    private func succeeded<T>(_ result: Result<T, Error>) -> Bool {
        if case .success = result { return true }
        return false
    }

    private func apply<T>(_ result: Result<[T], Error>, to value: inout [T], section: String) {
        switch result {
        case .success(let items):
            value = items
        case .failure(let error):
            if error is CancellationError
                || (error as? URLError)?.code == .cancelled {
                return
            }
            sectionWarnings.append("\(section): \(error.localizedDescription)")
        }
    }
}

private enum CloudflareProRoute: Hashable {
    case account(String)
    case zone(String)
    case pagesProject(accountID: String, projectID: String)
    case worker(accountID: String, workerID: String)
    case completeAPI(accountID: String)
    case graphQL(accountID: String)
    case productCenter(accountID: String)
    case storage(accountID: String)
    case apiExplorer(accountID: String?)
}

struct CloudflareDashboardView: View {
    let authenticationMode: CloudflareAuthenticationMode
    let email: String?
    let credential: String
    var startWithSearch = false
    var searchRequestID = 0
    var backgroundRefreshRequestID = 0

    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @Environment(AuthManager.self) private var authManager
    @Environment(PaywallManager.self) private var paywallManager
    @State private var viewModel: CloudflareDashboardViewModel
    @State private var searchText = ""
    @State private var isSearching = false
    @State private var proGate = ProAccessGate<CloudflareProRoute>()
    @State private var navigationRoute: CloudflareProRoute?
    @AppStorage("cloudflare.selectedNestedAccountID") private var persistedAccountID = ""

    init(
        authenticationMode: CloudflareAuthenticationMode,
        email: String?,
        credential: String,
        startWithSearch: Bool = false,
        searchRequestID: Int = 0,
        backgroundRefreshRequestID: Int = 0
    ) {
        self.authenticationMode = authenticationMode
        self.email = email
        self.credential = credential
        self.startWithSearch = startWithSearch
        self.searchRequestID = searchRequestID
        self.backgroundRefreshRequestID = backgroundRefreshRequestID
        _viewModel = State(initialValue: CloudflareDashboardViewModel(
            authenticationMode: authenticationMode,
            email: email,
            credential: credential
        ))
    }

    private var credentialCacheScope: String {
        CredentialCacheScope.cloudflare(
            authenticationMode: authenticationMode,
            email: email,
            credential: credential
        )
    }

    private var filteredZones: [CloudflareZone] {
        guard !searchText.isEmpty else { return viewModel.zones }
        return viewModel.zones.filter {
            $0.name.localizedCaseInsensitiveContains(searchText) ||
            ($0.status?.localizedCaseInsensitiveContains(searchText) ?? false)
        }
    }

    private var filteredPagesProjects: [CloudflarePagesProject] {
        guard !searchText.isEmpty else { return viewModel.pagesProjects }
        return viewModel.pagesProjects.filter {
            $0.name.localizedCaseInsensitiveContains(searchText) ||
            ($0.subdomain?.localizedCaseInsensitiveContains(searchText) ?? false) ||
            $0.domains.contains { $0.localizedCaseInsensitiveContains(searchText) }
        }
    }

    private var filteredWorkers: [CloudflareWorkerScript] {
        guard !searchText.isEmpty else { return viewModel.workers }
        return viewModel.workers.filter {
            $0.id.localizedCaseInsensitiveContains(searchText) ||
            $0.routes.contains { $0.pattern.localizedCaseInsensitiveContains(searchText) } ||
            $0.tags.contains { $0.localizedCaseInsensitiveContains(searchText) }
        }
    }

    private var hasSearchResults: Bool {
        !filteredZones.isEmpty || !filteredPagesProjects.isEmpty || !filteredWorkers.isEmpty
    }

    private var credentialLabel: String {
        email ?? "Scoped API token"
    }

    var body: some View {
        NavigationStack {
            ZStack {
                AppTheme.canvas.ignoresSafeArea()

                if viewModel.isLoading && viewModel.accounts.isEmpty {
                    CloudflareLoadingView()
                } else if let error = viewModel.error, viewModel.accounts.isEmpty {
                    CloudflareErrorView(message: error) {
                        Task { await viewModel.refresh() }
                    }
                } else {
                    dashboardContent
                }
            }
            .navigationTitle("Hosting")
            .navigationBarTitleDisplayMode(.large)
            .searchable(text: $searchText, isPresented: $isSearching, prompt: "Search Cloudflare")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    AppRefreshButton(isRefreshing: viewModel.isRefreshing, label: "Cloudflare") {
                        Task { await viewModel.refresh() }
                    }
                }
                ToolbarItem(placement: .topBarTrailing) {
                    ProviderAccountMenu()
                }
            }
            .task {
                await viewModel.load(
                    authenticationMode: authenticationMode,
                    email: email,
                    credential: credential,
                    preferredAccountID: persistedAccountID.isEmpty ? nil : persistedAccountID
                )
            }
            .onChange(of: backgroundRefreshRequestID) { _, _ in
                Task {
                    await viewModel.load(
                        authenticationMode: authenticationMode,
                        email: email,
                        credential: credential,
                        preferredAccountID: persistedAccountID.isEmpty ? nil : persistedAccountID
                    )
                }
            }
            .onChange(of: viewModel.selectedAccountID) { _, selectedID in
                if let selectedID { persistedAccountID = selectedID }
            }
            .onAppear {
                if startWithSearch { isSearching = true }
            }
            .onChange(of: searchRequestID) { _, _ in
                isSearching = true
            }
            .onReceive(NotificationCenter.default.publisher(for: .cloudflareDataDidChange)) { notification in
                guard notification.object as? String == credentialCacheScope,
                      let path = notification.userInfo?["path"] as? String,
                      mutationAffectsDashboardSummary(path) else { return }
                viewModel.invalidateForExternalMutation()
                Task { await viewModel.refresh() }
            }
            .navigationDestination(item: $navigationRoute) { route in
                destination(for: route)
            }
            .proPaywall(
                isPresented: $proGate.isPaywallPresented,
                onDismiss: handlePaywallDismiss
            )
        }
        .tint(AppTheme.lineHosting)
    }

    private func mutationAffectsDashboardSummary(_ path: String) -> Bool {
        let segments = path.split(separator: "/").map(String.init)
        guard let root = segments.first else { return false }

        if root == "zones" {
            // Zone create/update/delete affects the dashboard; nested DNS,
            // analytics, settings, and security mutations do not.
            return segments.count <= 2
        }
        guard root == "accounts" else { return false }
        if segments.count <= 2 { return true }
        guard segments.count >= 4 else { return false }

        let product = segments[2]
        let collection = segments[3]
        if product == "pages", collection == "projects" {
            return segments.count <= 5
        }
        if product == "workers", collection == "scripts" {
            return segments.count <= 5
        }
        return false
    }

    private var dashboardContent: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: AppTheme.sectionSpacing) {
                if let account = viewModel.selectedAccount {
                    accountHeader(account)
                }

                if let error = authManager.error {
                    AppFeedbackBanner(
                        title: "Saved account change failed",
                        message: error,
                        tint: AppTheme.danger
                    )
                }

                if let error = viewModel.error {
                    AppFeedbackBanner(
                        title: "Couldn’t refresh Cloudflare",
                        message: error,
                        actionTitle: "Try again"
                    ) {
                        Task { await viewModel.refresh() }
                    }
                }

                if !viewModel.sectionWarnings.isEmpty {
                    AppFeedbackBanner(
                        title: "Some of this account didn’t load",
                        message: viewModel.sectionWarnings.joined(separator: "\n"),
                        actionTitle: "Try again"
                    ) {
                        Task { await viewModel.refresh() }
                    }
                }

                if !searchText.isEmpty && !hasSearchResults {
                    CloudflareSearchEmptyView(searchText: searchText)
                } else {
                    resourceSections
                }

                advancedTools
            }
            .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
            .padding(.top, 10)
            .padding(.bottom, 32)
            .appContentWidth(AppLayout.dashboardMaxWidth, horizontalSizeClass: horizontalSizeClass)
        }
        .refreshable { await viewModel.refresh() }
    }

    @ViewBuilder
    private var resourceSections: some View {
        if horizontalSizeClass == .regular {
            HStack(alignment: .top, spacing: 48) {
                zoneSection
                VStack(alignment: .leading, spacing: AppTheme.sectionSpacing) {
                    pagesSection
                    workersSection
                }
            }
        } else {
            zoneSection
            pagesSection
            workersSection
        }
    }

    private func accountHeader(_ account: CloudflareAccountSummary) -> some View {
        VStack(alignment: .leading, spacing: 22) {
            if viewModel.api != nil {
                Button {
                    request(.account(account.id))
                } label: {
                    CloudflareEdgeHeader(
                        accountName: account.name,
                        email: credentialLabel,
                        zones: viewModel.zones.count,
                        pages: viewModel.pagesProjects.count,
                        workers: viewModel.workers.count
                    )
                    .contentShape(Rectangle())
                }
                .buttonStyle(PressScaleButtonStyle())
                .accessibilityHint("Open account details")
            }

            if viewModel.accounts.count > 1 {
                Menu {
                    ForEach(viewModel.accounts, id: \.id) { item in
                        Button {
                            Task { await viewModel.selectAccount(item.id) }
                        } label: {
                            if item.id == viewModel.selectedAccountID {
                                Label(item.name, systemImage: "checkmark")
                            } else {
                                Text(item.name)
                            }
                        }
                    }
                } label: {
                    AppMenuLabel(title: "Switch Cloudflare account")
                }
            }
        }
    }

    private var zoneSection: some View {
        resourceRail(
            title: "Zones",
            items: filteredZones,
            empty: searchText.isEmpty ? "This Cloudflare user has no zones." : "No zones match."
        ) { zone, position in
            Button {
                request(.zone(zone.id))
            } label: {
                railRow(
                    title: zone.name,
                    subtitle: zoneSubtitle(zone),
                    domain: zone.name,
                    status: zone.status,
                    position: position
                )
            }
        }
    }

    private var pagesSection: some View {
        resourceRail(
            title: "Pages",
            items: filteredPagesProjects,
            empty: searchText.isEmpty ? "This account has no Pages projects." : "No Pages projects match."
        ) { project, position in
            Button {
                if let accountID = viewModel.selectedAccountID {
                    request(.pagesProject(accountID: accountID, projectID: project.id))
                }
            } label: {
                railRow(
                    title: project.name,
                    subtitle: projectSubtitle(project),
                    domain: project.domains.first ?? project.subdomain,
                    position: position
                )
            }
        }
    }

    private var workersSection: some View {
        resourceRail(
            title: "Workers",
            items: filteredWorkers,
            empty: searchText.isEmpty ? "This account has no Worker scripts." : "No Workers match."
        ) { worker, position in
            Button {
                if let accountID = viewModel.selectedAccountID {
                    request(.worker(accountID: accountID, workerID: worker.id))
                }
            } label: {
                railRow(title: worker.id, subtitle: workerSubtitle(worker), domain: nil, position: position)
            }
        }
    }

    private func resourceRail<Item: Identifiable, Row: View>(
        title: String,
        items: [Item],
        empty: String,
        @ViewBuilder row: @escaping (Item, RailPosition) -> Row
    ) -> some View {
        AppSection(title: title, count: items.count) {
            if items.isEmpty {
                Text(empty)
                    .font(.subheadline)
                    .foregroundStyle(AppTheme.textSecondary)
            } else {
                RailColumns(items: items, columns: 1, startsRail: true) { item, position in
                    row(item, position)
                        .buttonStyle(PressScaleButtonStyle())
                }
            }
        }
    }

    private func railRow(
        title: String,
        subtitle: String?,
        domain: String?,
        status: String? = nil,
        position: RailPosition
    ) -> some View {
        RailRow(position: position) {
            RailStop { ProjectIcon(domain: domain, name: title) }
        } content: {
            VStack(alignment: .leading, spacing: 3) {
                HStack(alignment: .firstTextBaseline, spacing: 12) {
                    Text(title)
                        .font(.headline)
                        .foregroundStyle(AppTheme.textPrimary)
                        .lineLimit(1)
                        .truncationMode(.middle)
                    Spacer(minLength: 0)
                    if let status {
                        AppStatusBadge(text: status, tone: .status(status))
                    }
                }
                if let subtitle {
                    Text(subtitle)
                        .font(.subheadline)
                        .foregroundStyle(AppTheme.textSecondary)
                        .lineLimit(1)
                        .truncationMode(.middle)
                }
            }
        }
        .accessibilityElement(children: .combine)
    }

    @ViewBuilder
    private var advancedTools: some View {
        if viewModel.api != nil {
            AppSection(title: "Tools") {
                AppRowGroup {
                    if let accountID = viewModel.selectedAccountID, viewModel.selectedAccount != nil {
                        toolRow("Storage and databases", authenticationMode == .apiToken
                            ? "D1, Workers KV and R2"
                            : "D1 and Workers KV. R2 needs a scoped token.", route: .storage(accountID: accountID))
                        toolRow("Product operations", "Shortcuts for common Cloudflare tasks", route: .productCenter(accountID: accountID))
                        toolRow("Full Cloudflare API", "Every official operation, with its parameters", route: .completeAPI(accountID: accountID))
                        toolRow("GraphQL datasets", "Fields, retention and query limits on your plan", route: .graphQL(accountID: accountID))
                    }
                    toolRow("API explorer", "Send any v4 request yourself", route: .apiExplorer(accountID: viewModel.selectedAccountID))
                }

                Text("Changes you make here are live. Anything destructive asks you to confirm first.")
                    .font(.footnote)
                    .foregroundStyle(AppTheme.textSecondary)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
    }

    private func toolRow(_ title: String, _ subtitle: String, route: CloudflareProRoute) -> some View {
        Button { request(route) } label: { AppLinkRow(title: title, subtitle: subtitle) }
            .buttonStyle(PressScaleButtonStyle())
    }

    @ViewBuilder
    private func destination(for route: CloudflareProRoute) -> some View {
        switch route {
        case .account(let accountID):
            if let api = viewModel.api,
               let account = viewModel.accounts.first(where: { $0.id == accountID }) {
                CloudflareAccountDetailView(
                    api: api,
                    account: account,
                    email: credentialLabel,
                    zoneCount: viewModel.zones.count,
                    pagesCount: viewModel.pagesProjects.count,
                    workerCount: viewModel.workers.count
                )
            }
        case .zone(let zoneID):
            if let api = viewModel.api,
               let zone = viewModel.zones.first(where: { $0.id == zoneID }) {
                CloudflareZoneDetailView(api: api, zone: zone) { updatedZone in
                    viewModel.reconcileZone(updatedZone)
                }
            }
        case .pagesProject(let accountID, let projectID):
            if let api = viewModel.api,
               let project = viewModel.pagesProjects.first(where: { $0.id == projectID }) {
                CloudflarePagesProjectDetailView(
                    api: api,
                    accountID: accountID,
                    project: project
                ) { updatedProject in
                    viewModel.reconcilePagesProject(updatedProject, projectID: projectID)
                }
            }
        case .worker(let accountID, let workerID):
            if let api = viewModel.api,
               let worker = viewModel.workers.first(where: { $0.id == workerID }) {
                CloudflareWorkerDetailView(
                    api: api,
                    accountID: accountID,
                    worker: worker
                ) { updatedWorker in
                    viewModel.reconcileWorker(updatedWorker, workerID: workerID)
                }
            }
        case .completeAPI(let accountID):
            if let api = viewModel.api {
                CloudflareFullAPICatalogView(
                    api: api,
                    accountID: accountID,
                    zones: viewModel.zones,
                    authenticationMode: authenticationMode
                )
            }
        case .graphQL(let accountID):
            if let api = viewModel.api {
                CloudflareGraphQLDatasetCatalogView(
                    api: api,
                    accountID: accountID,
                    zones: viewModel.zones
                )
            }
        case .productCenter(let accountID):
            if let api = viewModel.api,
               let account = viewModel.accounts.first(where: { $0.id == accountID }) {
                CloudflareProductCenterView(
                    api: api,
                    accountID: accountID,
                    accountName: account.name,
                    zones: viewModel.zones,
                    authenticationMode: authenticationMode
                )
            }
        case .storage(let accountID):
            if let api = viewModel.api,
               let account = viewModel.accounts.first(where: { $0.id == accountID }) {
                CloudflareStorageDashboardView(
                    api: api,
                    accountID: accountID,
                    accountName: account.name,
                    allowsR2: authenticationMode == .apiToken
                )
            }
        case .apiExplorer(let accountID):
            if let api = viewModel.api {
                CloudflareAPIExplorerView(api: api, accountID: accountID)
            }
        }
    }

    private func request(_ route: CloudflareProRoute) {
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

    private func perform(_ route: CloudflareProRoute) {
        guard destinationStillExists(for: route) else { return }
        navigationRoute = route
    }

    private func destinationStillExists(for route: CloudflareProRoute) -> Bool {
        guard viewModel.api != nil else { return false }
        switch route {
        case .account(let accountID):
            return viewModel.accounts.contains(where: { $0.id == accountID })
        case .zone(let zoneID):
            return viewModel.zones.contains(where: { $0.id == zoneID })
        case .pagesProject(let accountID, let projectID):
            return viewModel.accounts.contains(where: { $0.id == accountID })
                && viewModel.pagesProjects.contains(where: { $0.id == projectID })
        case .worker(let accountID, let workerID):
            return viewModel.accounts.contains(where: { $0.id == accountID })
                && viewModel.workers.contains(where: { $0.id == workerID })
        case .completeAPI(let accountID),
             .graphQL(let accountID),
             .productCenter(let accountID),
             .storage(let accountID):
            return viewModel.accounts.contains(where: { $0.id == accountID })
        case .apiExplorer(let accountID):
            return accountID == nil || viewModel.accounts.contains(where: { $0.id == accountID })
        }
    }

    private func zoneSubtitle(_ zone: CloudflareZone) -> String? {
        let values = [zone.type, zone.plan?.name]
            .compactMap { $0 }
            .filter { !$0.isEmpty }
            .map { $0.capitalized }
        return values.isEmpty ? zone.nameServers.first : values.joined(separator: ", ")
    }

    private func projectSubtitle(_ project: CloudflarePagesProject) -> String? {
        if let branch = project.productionBranch, !branch.isEmpty {
            return "Production from \(branch)"
        }
        return project.domains.first ?? project.subdomain
    }

    private func workerSubtitle(_ worker: CloudflareWorkerScript) -> String? {
        var values: [String] = []
        if worker.hasModules == true { values.append("Modules") }
        if worker.hasAssets == true { values.append("Assets") }
        if !worker.routes.isEmpty { values.append("\(worker.routes.count) routes") }
        return values.isEmpty ? worker.usageModel?.capitalized : values.joined(separator: ", ")
    }

}
