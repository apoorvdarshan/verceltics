import SwiftUI

@Observable
@MainActor
final class AnalyticsViewModel {
    private struct CachedAnalytics {
        let data: AnalyticsData
        let hasLongAnalyticsHistory: Bool
        let analyticsUnavailableMessage: String?
        let updatedAt: Date
    }

    private struct CachedProjectContext {
        let projectDetails: Project
        let domains: [String]
        let recentDeployments: [RecentDeployment]
        let updatedAt: Date
    }

    private struct LoadedAnalytics {
        let data: AnalyticsData
        let didUnlockLongAnalyticsHistory: Bool
        let error: String?
        let unavailableMessage: String?
    }

    private struct LoadedProjectContext {
        let projectDetails: Project?
        let domains: [String]?
        let recentDeployments: [RecentDeployment]?

        var hasCompleteResponse: Bool {
            projectDetails != nil && domains != nil && recentDeployments != nil
        }
    }

    @ResettableMemoryCache private static var analyticsCache: [String: CachedAnalytics] = [:]
    @ResettableMemoryCache private static var projectContextCache: [String: CachedProjectContext] = [:]
    private static let analyticsCacheLifetime = DashboardRefreshPolicy.reportFreshness
    private static let projectContextCacheLifetime = DashboardRefreshPolicy.inventoryFreshness

    let project: Project

    var data = AnalyticsData()
    var projectDetails: Project
    var domains: [String] = []
    var recentDeployments: [RecentDeployment] = []
    var selectedRange: TimeRange = .week
    var selectedEnvironment: VercelEnvironment = .production
    var displayedRange: TimeRange?
    var displayedEnvironment: VercelEnvironment?
    var hasLongAnalyticsHistory = false
    var isLoading = true
    var error: String?
    var analyticsUnavailableMessage: String?
    private(set) var lastUpdated: Date?
    private var loadGeneration = 0

    init(project: Project, token: String? = nil) {
        self.project = project
        self.projectDetails = project
        self.domains = project.primaryDomain.map { [$0] } ?? []

        guard let token, !token.isEmpty else { return }
        let analyticsKey = Self.analyticsCacheKey(
            token: token,
            project: project,
            range: selectedRange,
            environment: selectedEnvironment
        )
        if let cached = Self.analyticsCache[analyticsKey] {
            data = cached.data
            hasLongAnalyticsHistory = cached.hasLongAnalyticsHistory
            analyticsUnavailableMessage = cached.analyticsUnavailableMessage
            displayedRange = selectedRange
            displayedEnvironment = selectedEnvironment
            lastUpdated = cached.updatedAt
            isLoading = false
        }

        let contextKey = Self.projectContextCacheKey(token: token, project: project)
        if let cached = Self.projectContextCache[contextKey] {
            projectDetails = cached.projectDetails
            domains = cached.domains
            recentDeployments = cached.recentDeployments
        }
    }

#if DEBUG
    static func seedForUITests(
        _ data: AnalyticsData,
        deployments: [RecentDeployment],
        domains: [String],
        project: Project,
        token: String
    ) {
        let key = analyticsCacheKey(token: token, project: project, range: .week, environment: .production)
        analyticsCache[key] = CachedAnalytics(
            data: data, hasLongAnalyticsHistory: true, analyticsUnavailableMessage: nil, updatedAt: .distantFuture
        )
        projectContextCache[projectContextCacheKey(token: token, project: project)] = CachedProjectContext(
            projectDetails: project, domains: domains, recentDeployments: deployments, updatedAt: .distantFuture
        )
    }
#endif

    func load(
        token: String,
        hasLongAnalyticsHistory: Bool,
        forceRefresh: Bool = false
    ) async -> (didUnlock: Bool, applied: Bool, succeeded: Bool) {
        let range = selectedRange
        let environment = selectedEnvironment
        let projectContextCacheKey = Self.projectContextCacheKey(token: token, project: project)
        let analyticsCacheKey = Self.analyticsCacheKey(
            token: token,
            project: project,
            range: range,
            environment: environment
        )
        let now = Date.now
        self.hasLongAnalyticsHistory = hasLongAnalyticsHistory || self.hasLongAnalyticsHistory

        var analyticsCacheIsFresh = false
        if let cached = Self.analyticsCache[analyticsCacheKey] {
            data = cached.data
            self.hasLongAnalyticsHistory = hasLongAnalyticsHistory || cached.hasLongAnalyticsHistory
            analyticsUnavailableMessage = cached.analyticsUnavailableMessage
            displayedRange = range
            displayedEnvironment = environment
            lastUpdated = cached.updatedAt
            error = nil
            isLoading = false
            analyticsCacheIsFresh = now.timeIntervalSince(cached.updatedAt) < Self.analyticsCacheLifetime
        }

        var projectContextCacheIsFresh = false
        if let cached = Self.projectContextCache[projectContextCacheKey] {
            projectDetails = cached.projectDetails
            domains = cached.domains
            recentDeployments = cached.recentDeployments
            projectContextCacheIsFresh = now.timeIntervalSince(cached.updatedAt) < Self.projectContextCacheLifetime
        }

        let shouldFetchAnalytics = forceRefresh || !analyticsCacheIsFresh
        let shouldFetchProjectContext = forceRefresh || !projectContextCacheIsFresh
        guard shouldFetchAnalytics || shouldFetchProjectContext else {
            isLoading = false
            error = nil
            return (false, true, true)
        }

        loadGeneration += 1
        let generation = loadGeneration
        isLoading = true
        error = nil
        if displayedRange == nil { analyticsUnavailableMessage = nil }

        var loadedData = AnalyticsData()
        var loadedError: String?
        var loadedUnavailableMessage: String?
        let api = VercelAPI(token: token)
        let pid = project.id
        let tid = project.teamId
        let from = range.fromDate
        let to = range.toDate
        let prevFrom = range.previousFromDate
        let prevTo = range.previousToDate
        let env = environment.queryValue

        async let fetchedAnalytics = Self.fetchAnalyticsIfNeeded(
            shouldFetchAnalytics,
            api: api,
            projectID: pid,
            teamID: tid,
            range: range,
            environment: env,
            from: from,
            to: to,
            previousFrom: prevFrom,
            previousTo: prevTo
        )
        async let fetchedProjectContext = Self.fetchProjectContextIfNeeded(
            shouldFetchProjectContext,
            api: api,
            projectID: pid,
            teamID: tid
        )

        let analyticsResult: LoadedAnalytics?
        let projectContextResult: LoadedProjectContext?
        do {
            (analyticsResult, projectContextResult) = try await (fetchedAnalytics, fetchedProjectContext)
        } catch is CancellationError {
            guard generation == loadGeneration else { return (false, false, false) }
            isLoading = false
            return (false, false, false)
        } catch {
            guard generation == loadGeneration else { return (false, false, false) }
            isLoading = false
            self.error = error.localizedDescription
            return (false, true, false)
        }

        guard !Task.isCancelled, generation == loadGeneration else {
            return (false, false, false)
        }

        if let projectContextResult {
            if let loadedProject = projectContextResult.projectDetails {
                projectDetails = loadedProject
            }
            if let loadedDomains = projectContextResult.domains {
                domains = loadedDomains.isEmpty ? project.primaryDomain.map { [$0] } ?? [] : loadedDomains
            }
            if let loadedDeployments = projectContextResult.recentDeployments {
                recentDeployments = loadedDeployments
            }
            if projectContextResult.hasCompleteResponse {
                Self.projectContextCache[projectContextCacheKey] = CachedProjectContext(
                    projectDetails: projectDetails,
                    domains: domains,
                    recentDeployments: recentDeployments,
                    updatedAt: .now
                )
            }
        }

        let didUnlockLongAnalyticsHistory = analyticsResult?.didUnlockLongAnalyticsHistory ?? false
        if let analyticsResult {
            loadedData = analyticsResult.data
            loadedError = analyticsResult.error
            loadedUnavailableMessage = analyticsResult.unavailableMessage

            if loadedError == nil {
                data = loadedData
                displayedRange = range
                displayedEnvironment = environment
                analyticsUnavailableMessage = loadedUnavailableMessage
                self.hasLongAnalyticsHistory = hasLongAnalyticsHistory
                    || didUnlockLongAnalyticsHistory
                    || self.hasLongAnalyticsHistory

                let updatedAt = Date.now
                lastUpdated = updatedAt
                Self.analyticsCache[analyticsCacheKey] = CachedAnalytics(
                    data: data,
                    hasLongAnalyticsHistory: self.hasLongAnalyticsHistory,
                    analyticsUnavailableMessage: analyticsUnavailableMessage,
                    updatedAt: updatedAt
                )
            }
            error = loadedError
        } else {
            error = nil
        }

        isLoading = false
        return (didUnlockLongAnalyticsHistory, true, loadedError == nil)
    }

    private static func projectContextCacheKey(token: String, project: Project) -> String {
        CredentialCacheScope.fingerprint(fields: [
            "vercel-analytics-project-context",
            token,
            project.id,
            project.teamId ?? ""
        ])
    }

    private static func analyticsCacheKey(
        token: String,
        project: Project,
        range: TimeRange,
        environment: VercelEnvironment
    ) -> String {
        CredentialCacheScope.fingerprint(fields: [
            "vercel-analytics",
            token,
            project.id,
            project.teamId ?? "",
            range.rawValue,
            environment.rawValue
        ])
    }

    private static func fetchAnalyticsIfNeeded(
        _ shouldFetch: Bool,
        api: VercelAPI,
        projectID: String,
        teamID: String?,
        range: TimeRange,
        environment: String?,
        from: String,
        to: String,
        previousFrom: String,
        previousTo: String
    ) async throws -> LoadedAnalytics? {
        guard shouldFetch else { return nil }
        try Task.checkCancellation()

        var loadedData = AnalyticsData()
        var loadedError: String?
        var unavailableMessage: String?

        do {
            async let overview = api.fetchOverview(projectId: projectID, teamId: teamID, from: from, to: to, environment: environment)
            async let previous = api.fetchPreviousOverview(projectId: projectID, teamId: teamID, from: previousFrom, to: previousTo, environment: environment)
            async let timeseries = api.fetchTimeseries(projectId: projectID, teamId: teamID, from: from, to: to, environment: environment)
            async let pages = api.fetchBreakdown(projectId: projectID, teamId: teamID, from: from, to: to, groupBy: "path", environment: environment)
            async let referrers = api.fetchBreakdown(projectId: projectID, teamId: teamID, from: from, to: to, groupBy: "referrer", environment: environment)
            async let countries = api.fetchBreakdown(projectId: projectID, teamId: teamID, from: from, to: to, groupBy: "country", environment: environment)
            async let devices = api.fetchBreakdown(projectId: projectID, teamId: teamID, from: from, to: to, groupBy: "device_type", environment: environment)
            async let browsers = api.fetchBreakdown(projectId: projectID, teamId: teamID, from: from, to: to, groupBy: "client_name", environment: environment)
            async let os = api.fetchBreakdown(projectId: projectID, teamId: teamID, from: from, to: to, groupBy: "os_name", environment: environment)
            async let utmSources = api.fetchBreakdown(projectId: projectID, teamId: teamID, from: from, to: to, groupBy: "utm", environment: environment)
            async let routes = api.fetchBreakdown(projectId: projectID, teamId: teamID, from: from, to: to, groupBy: "route", environment: environment)
            async let hostnames = api.fetchBreakdown(projectId: projectID, teamId: teamID, from: from, to: to, groupBy: "hostname", environment: environment)
            async let events = api.fetchBreakdown(projectId: projectID, teamId: teamID, from: from, to: to, groupBy: "event_name", environment: environment)
            async let flags = api.fetchBreakdown(projectId: projectID, teamId: teamID, from: from, to: to, groupBy: "flags", environment: environment)
            async let queryParams = api.fetchBreakdown(projectId: projectID, teamId: teamID, from: from, to: to, groupBy: "query_params", environment: environment)

            loadedData.overview = try await overview
            loadedData.previousOverview = try? await previous
            loadedData.timeseries = try await timeseries
            loadedData.pages = try await pages
            loadedData.referrers = try await referrers
            loadedData.countries = try await countries
            loadedData.devices = (try? await devices) ?? []
            loadedData.browsers = (try? await browsers) ?? []
            loadedData.os = (try? await os) ?? []
            loadedData.utmSources = (try? await utmSources) ?? []
            loadedData.routes = (try? await routes) ?? []
            loadedData.hostnames = (try? await hostnames) ?? []
            loadedData.events = (try? await events) ?? []
            loadedData.flags = (try? await flags) ?? []
            loadedData.queryParams = (try? await queryParams) ?? []
            try Task.checkCancellation()
        } catch is CancellationError {
            throw CancellationError()
        } catch let apiError as APIError {
            switch apiError {
            case .unauthorized:
                loadedError = apiError.localizedDescription
            case .serverError(let code) where code == 400 || code == 404:
                unavailableMessage = "Vercel Web Analytics is not available through token access right now. Project details, domains, and deployments are still shown below."
            case .serverError(let code):
                unavailableMessage = "Vercel Web Analytics returned HTTP \(code). Project details, domains, and deployments are still shown below."
            default:
                loadedError = apiError.localizedDescription
            }
        } catch {
            loadedError = error.localizedDescription
        }

        try Task.checkCancellation()
        return LoadedAnalytics(
            data: loadedData,
            didUnlockLongAnalyticsHistory: range.isPro
                && loadedError == nil
                && unavailableMessage == nil,
            error: loadedError,
            unavailableMessage: unavailableMessage
        )
    }

    private static func fetchProjectContextIfNeeded(
        _ shouldFetch: Bool,
        api: VercelAPI,
        projectID: String,
        teamID: String?
    ) async throws -> LoadedProjectContext? {
        guard shouldFetch else { return nil }
        try Task.checkCancellation()

        async let fetchedProject: Project? = try? await api.fetchProject(id: projectID, teamId: teamID)
        async let fetchedDomains: [String]? = try? await api.fetchProjectDomains(projectId: projectID, teamId: teamID)
        async let fetchedDeployments: [RecentDeployment]? = try? await api.fetchDeployments(projectId: projectID, teamId: teamID)

        let (projectDetails, domains, recentDeployments) = await (
            fetchedProject,
            fetchedDomains,
            fetchedDeployments
        )
        let result = LoadedProjectContext(
            projectDetails: projectDetails,
            domains: domains,
            recentDeployments: recentDeployments
        )
        try Task.checkCancellation()
        return result
    }
}

struct AnalyticsView: View {
    let project: Project
    @Environment(AuthManager.self) private var authManager
    @Environment(\.horizontalSizeClass) private var hSize
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @State private var vm: AnalyticsViewModel
    @State private var lastUpdated: Date?
    @State private var loadTask: Task<Void, Never>?

    private let isSample: Bool

    init(project: Project, initialToken: String? = nil, isSample: Bool = false) {
        self.isSample = isSample
        self.project = project
        _vm = State(wrappedValue: AnalyticsViewModel(project: project, token: initialToken))
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()

            if vm.isLoading && !hasVisibleContent {
                AnalyticsSkeletonView()
            } else if let error = vm.error, !hasVisibleContent {
                ErrorStateView(message: error) {
                    startLoad(forceRefresh: true)
                }
            } else {
                analyticsContent
            }
        }
        .navigationTitle(project.name)
        .navigationBarTitleDisplayMode(.large)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                AppRefreshButton(isRefreshing: vm.isLoading, label: "analytics") {
                    startLoad(forceRefresh: true)
                }
            }
        }
        .onAppear {
            startLoad()
        }
        .onChange(of: vm.selectedRange) {
            startLoad(debounce: true)
        }
        .onChange(of: vm.selectedEnvironment) {
            startLoad(debounce: true)
        }
        .onDisappear {
            loadTask?.cancel()
            loadTask = nil
        }
        .sensoryFeedback(.selection, trigger: vm.selectedRange)
        .sensoryFeedback(.selection, trigger: vm.selectedEnvironment)
    }

    private var hasVisibleContent: Bool {
        vm.displayedRange != nil
    }

    private var breakdownColumns: [GridItem] {
        AppLayout.adaptiveColumns(for: hSize, regularMinimum: 320, regularMaximum: 520, spacing: 40)
    }

    private var chartHeight: CGFloat {
        if dynamicTypeSize.isAccessibilitySize { return 340 }
        return hSize == .regular ? 320 : 230
    }

    private var analyticsContent: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: AppTheme.sectionSpacing) {
                header

                if let error = vm.error {
                    AppFeedbackBanner(
                        title: "Analytics refresh failed",
                        message: staleAnalyticsMessage(error),
                        tint: AppTheme.warning,
                        actionTitle: "Retry"
                    ) {
                        startLoad(forceRefresh: true)
                    }
                }

                if let analyticsUnavailableMessage = vm.analyticsUnavailableMessage {
                    analyticsUnavailableCard(analyticsUnavailableMessage)
                } else {
                    AnalyticsTrend(analytics: vm.data, chartHeight: chartHeight)
                }

                deploymentsSection

                if vm.analyticsUnavailableMessage == nil {
                    breakdownSections
                }

                projectSection
                domainsSection
            }
            .padding(.horizontal, AppLayout.pagePadding(for: hSize))
            .padding(.top, 4)
            .padding(.bottom, 40)
            .appContentWidth(1100, horizontalSizeClass: hSize)
        }
        .refreshable {
            let task = startLoad(forceRefresh: true)
            await task.value
        }
    }

    private func analyticsUnavailableCard(_ message: String) -> some View {
        AppFeedbackBanner(
            title: "Analytics unavailable",
            message: message,
            icon: "chart.bar.xaxis",
            tint: AppTheme.signal
        )
    }

    private func staleAnalyticsMessage(_ error: String) -> String {
        guard let range = vm.displayedRange, let environment = vm.displayedEnvironment else { return error }
        return "\(error) Showing the last \(range.controlLabel.lowercased()) of \(environment.controlLabel.lowercased()) data that loaded."
    }

    private struct Breakdown: Identifiable {
        let title: String
        let items: [BreakdownItem]
        var emptyLabel = "Unknown"
        var isCountry = false
        var requirement: String?
        var id: String { title }
    }

    private var breakdowns: [Breakdown] {
        [
            Breakdown(title: "Pages", items: vm.data.pages),
            Breakdown(title: "Referrers", items: vm.data.referrers, emptyLabel: "Direct"),
            Breakdown(title: "Countries", items: vm.data.countries, isCountry: true),
            Breakdown(title: "Devices", items: vm.data.devices),
            Breakdown(title: "Browsers", items: vm.data.browsers),
            Breakdown(title: "Operating systems", items: vm.data.os),
            Breakdown(title: "Routes", items: vm.data.routes),
            Breakdown(title: "Hostnames", items: vm.data.hostnames),
            Breakdown(
                title: "UTM parameters",
                items: vm.data.utmSources,
                requirement: vm.hasLongAnalyticsHistory ? "Needs Web Analytics Plus" : "Needs Vercel Pro and Web Analytics Plus"
            ),
            Breakdown(title: "Events", items: vm.data.events, requirement: "Needs Vercel Pro"),
            Breakdown(title: "Flags", items: vm.data.flags),
            Breakdown(title: "Query parameters", items: vm.data.queryParams),
        ]
    }

    @ViewBuilder
    private var breakdownSections: some View {
        let filled = breakdowns.filter { !$0.items.isEmpty }
        let empty = breakdowns.filter { $0.items.isEmpty }

        if !filled.isEmpty {
            LazyVGrid(columns: breakdownColumns, alignment: .leading, spacing: AppTheme.sectionSpacing) {
                ForEach(filled) { breakdown in
                    BreakdownSection(title: breakdown.title, items: breakdown.items) { key in
                        displayName(key, emptyLabel: breakdown.emptyLabel, isCountry: breakdown.isCountry)
                    }
                }
            }
        }

        if !empty.isEmpty {
            AppSection(title: "No data yet") {
                AppRowGroup {
                    ForEach(empty) { breakdown in
                        AppDetailRow(
                            title: breakdown.title,
                            value: breakdown.requirement ?? "Nothing in this period",
                            valueColor: AppTheme.textTertiary
                        )
                    }
                }
            }
        }
    }

    // MARK: - Header

    private var header: some View {
        VStack(alignment: .leading, spacing: 18) {
            if let domain = project.primaryDomain, let url = URL(string: "https://\(domain)") {
                Button {
                    UIApplication.shared.open(url)
                } label: {
                    HStack(spacing: 6) {
                        Text(domain)
                            .font(.body.weight(.medium))
                            .lineLimit(1)
                            .truncationMode(.middle)
                        Image(systemName: "arrow.up.right")
                            .font(.footnote.weight(.semibold))
                    }
                    .foregroundStyle(AppTheme.signal)
                    .contentShape(Rectangle())
                }
                .buttonStyle(PressScaleButtonStyle())
                .accessibilityLabel("Open \(domain)")
            }

            let layout = dynamicTypeSize.isAccessibilitySize
                ? AnyLayout(VStackLayout(alignment: .leading, spacing: 10))
                : AnyLayout(HStackLayout(spacing: 10))
            layout {
                rangeMenu
                environmentMenu
                if vm.isLoading {
                    ProgressView()
                        .controlSize(.small)
                        .accessibilityLabel("Refreshing analytics")
                }
            }
        }
    }

    private var rangeMenu: some View {
        Menu {
            ForEach(TimeRange.allCases) { range in
                Button {
                    vm.selectedRange = range
                } label: {
                    HStack {
                        Text(range.label)
                        if range.isPro && !vm.hasLongAnalyticsHistory {
                            Image(systemName: "lock.fill")
                        }
                        if vm.selectedRange == range {
                            Image(systemName: "checkmark")
                        }
                    }
                }
            }
        } label: {
            AppMenuLabel(title: vm.selectedRange.controlLabel)
        }
        .buttonStyle(PressScaleButtonStyle())
        .accessibilityLabel("Analytics range")
        .accessibilityValue(vm.selectedRange.controlLabel)
    }

    private var environmentMenu: some View {
        Menu {
            ForEach(VercelEnvironment.allCases) { environment in
                Button {
                    vm.selectedEnvironment = environment
                } label: {
                    HStack {
                        Text(environment.label)
                        if vm.selectedEnvironment == environment {
                            Image(systemName: "checkmark")
                        }
                    }
                }
            }
        } label: {
            AppMenuLabel(title: vm.selectedEnvironment.controlLabel)
        }
        .buttonStyle(PressScaleButtonStyle())
        .layoutPriority(1)
        .accessibilityLabel("Deployment environment")
        .accessibilityValue(vm.selectedEnvironment.controlLabel)
    }

    // MARK: - Project

    private var projectSection: some View {
        AppSection(title: "Project") {
            AppRowGroup {
                AppDetailRow(
                    title: "Scope",
                    value: vm.projectDetails.sourceScope?.name ?? project.sourceScope?.name ?? "Personal"
                )
                AppDetailRow(
                    title: "Framework",
                    value: (vm.projectDetails.framework ?? project.framework).map(Project.frameworkName) ?? "Not set"
                )
                if let link = vm.projectDetails.link ?? project.link,
                   let org = link.org,
                   let repo = link.repo {
                    AppDetailRow(title: "Repository", value: "\(org)/\(repo)")
                }
            }
        }
    }

    private var deploymentsSection: some View {
        AppSection(title: "Deployments") {
            if vm.recentDeployments.isEmpty {
                emptyInfoState("No deployments returned")
            } else {
                let deployments = Array(vm.recentDeployments.prefix(5))
                VStack(spacing: 0) {
                    ForEach(Array(deployments.enumerated()), id: \.element.id) { index, deployment in
                        NavigationLink {
                            DeploymentDetailView(
                                project: project,
                                deployment: deployment,
                                initialToken: isSample ? nil : authManager.token, isSample: isSample
                            )
                        } label: {
                            DeploymentRow(
                                deployment: deployment,
                                position: RailPosition(index: index, count: deployments.count, startsRail: true)
                            )
                        }
                        .buttonStyle(PressScaleButtonStyle())
                    }
                }
            }
        }
    }

    @ViewBuilder
    private var domainsSection: some View {
        if !vm.domains.isEmpty {
            AppSection(title: "Domains", count: vm.domains.count) {
                AppRowGroup {
                    ForEach(vm.domains.prefix(8), id: \.self) { domain in
                        Button {
                            if let url = URL(string: "https://\(domain)") { UIApplication.shared.open(url) }
                        } label: {
                            AppDetailRow(
                                title: Project.isVercelDomain(domain) ? "Vercel alias" : "Custom domain",
                                value: domain,
                                showsLink: true
                            )
                        }
                        .buttonStyle(PressScaleButtonStyle())
                    }
                }
            }
        }
    }

    private func emptyInfoState(_ text: String) -> some View {
        Text(text)
            .font(.footnote)
            .foregroundStyle(AppTheme.textSecondary)
    }

    // MARK: - Helpers

    @discardableResult
    private func startLoad(
        forceRefresh: Bool = false,
        debounce: Bool = false
    ) -> Task<Void, Never> {
        loadTask?.cancel()

        let task = Task { @MainActor in
            if debounce {
                do {
                    try await Task.sleep(for: .milliseconds(250))
                } catch {
                    return
                }
            }
            guard !Task.isCancelled else { return }
            await loadData(forceRefresh: forceRefresh)
        }
        loadTask = task
        return task
    }

    private func loadData(forceRefresh: Bool = false) async {
        if isSample {
            vm.data = SampleProject.traffic(range: vm.selectedRange, environment: vm.selectedEnvironment)
            vm.recentDeployments = [SampleProject.deployment]
            vm.hasLongAnalyticsHistory = true
            vm.displayedRange = vm.selectedRange
            vm.displayedEnvironment = vm.selectedEnvironment
            vm.isLoading = false
            lastUpdated = .now
            return
        }
        guard let token = authManager.token else { return }
        let accountId = authManager.activeAccountId
        let result = await vm.load(
            token: token,
            hasLongAnalyticsHistory: authManager.hasLongAnalyticsHistory(for: accountId),
            forceRefresh: forceRefresh
        )
        guard result.applied else { return }
        if result.didUnlock {
            authManager.markLongAnalyticsHistoryAvailable(for: accountId)
        }
        if result.succeeded {
            lastUpdated = vm.lastUpdated ?? Date()
        } else if let cachedDate = vm.lastUpdated {
            lastUpdated = cachedDate
        }
    }

    private func displayName(_ key: String, emptyLabel: String, isCountry: Bool) -> String {
        if key.isEmpty { return emptyLabel }
        return isCountry ? "\(countryFlag(key))  \(countryName(key))" : key
    }

    private func countryFlag(_ code: String) -> String {
        guard code.count == 2 else { return "" }
        let base: UInt32 = 127397
        return code.uppercased().unicodeScalars.compactMap { UnicodeScalar(base + $0.value) }.map { String($0) }.joined()
    }

    private func countryName(_ code: String) -> String {
        Locale.current.localizedString(forRegionCode: code) ?? code
    }
}

/// One breakdown: the top five as share lines, the rest on request.
private struct BreakdownSection: View {
    let title: String
    let items: [BreakdownItem]
    let label: (String) -> String
    @State private var showsAll = false

    private static let collapsedCount = 5

    var body: some View {
        let largest = max(items.map(\.visitors).max() ?? 0, 1)
        AppSection(title: title) {
            VStack(alignment: .leading, spacing: 16) {
                ForEach(showsAll ? items : Array(items.prefix(Self.collapsedCount))) { item in
                    ShareRow(
                        label: label(item.key),
                        value: item.visitors.formatted(),
                        fraction: Double(item.visitors) / Double(largest)
                    )
                    .accessibilityValue("\(item.visitors) visitors, \(item.pageViews) page views")
                }
                if items.count > Self.collapsedCount {
                    Button(showsAll ? "Show fewer" : "Show all \(items.count)") { showsAll.toggle() }
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(AppTheme.signal)
                        .frame(minHeight: 44)
                        .buttonStyle(.plain)
                }
            }
        }
    }
}

/// A deployment on the rail. Previews branch off it.
struct DeploymentRow: View {
    let deployment: RecentDeployment
    let position: RailPosition

    private var isPreview: Bool { deployment.target != "production" }
    private var style: DeploymentStopStyle { DeploymentStopStyle(state: deployment.displayState) }

    private var stateText: String? {
        switch style {
        case .live: nil
        case .building, .failed: deployment.displayState.sentenceCased
        }
    }

    private var detail: String {
        [deployment.displayTarget, deployment.meta?.githubCommitRef.map { "from \($0)" }]
            .compactMap { $0 }
            .joined(separator: " ")
    }

    var body: some View {
        DeploymentRailRow(position: position, isPreview: isPreview, style: style) {
            VStack(alignment: .leading, spacing: 3) {
                Text(deployment.meta?.githubCommitMessage ?? deployment.name ?? deployment.url ?? "Deployment")
                    .font(.headline)
                    .foregroundStyle(AppTheme.textPrimary)
                    .lineLimit(2)
                    .multilineTextAlignment(.leading)
                HStack(alignment: .firstTextBaseline, spacing: 12) {
                    Text(detail)
                        .foregroundStyle(AppTheme.textSecondary)
                        .lineLimit(1)
                    Spacer(minLength: 0)
                    if let stateText {
                        Text(stateText)
                            .fontWeight(.medium)
                            .foregroundStyle(style == .failed ? AppTheme.danger : AppTheme.signal)
                    } else if let date = deployment.date {
                        Text(date.formatted(.relative(presentation: .named, unitsStyle: .abbreviated)))
                            .foregroundStyle(AppTheme.textSecondary)
                    }
                }
                .font(.footnote)
            }
        }
        .accessibilityElement(children: .combine)
    }
}

// MARK: - Loading

struct AnalyticsSkeletonView: View {
    @Environment(\.horizontalSizeClass) private var hSize

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: AppTheme.sectionSpacing) {
                HStack(alignment: .top, spacing: 14) {
                    ForEach(0..<3, id: \.self) { _ in
                        VStack(alignment: .leading, spacing: 12) {
                            Capsule().fill(AppTheme.skeleton).frame(width: 24, height: AppTheme.lineWidth)
                            Capsule().fill(AppTheme.skeleton).frame(width: 58, height: 10)
                            Capsule().fill(AppTheme.skeleton).frame(width: 74, height: 20)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                    }
                }
                Path { path in
                    path.move(to: CGPoint(x: 4, y: 150))
                    path.addCurve(to: CGPoint(x: 330, y: 30), control1: CGPoint(x: 130, y: 150), control2: CGPoint(x: 190, y: 40))
                }
                .stroke(AppTheme.skeleton, style: StrokeStyle(lineWidth: 4, lineCap: .round))
                .frame(height: 200)
                LoadingRail(widths: [170, 140, 190])
            }
            .padding(.horizontal, AppLayout.pagePadding(for: hSize))
            .padding(.top, 60)
            .appContentWidth(1100, horizontalSizeClass: hSize)
            .shimmering()
        }
        .scrollDisabled(true)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Loading analytics")
    }
}
