import SwiftUI

@Observable
@MainActor
final class CloudflarePagesProjectDetailViewModel {
    private struct CacheEntry {
        let project: CloudflarePagesProject
        let deployments: [CloudflarePagesDeployment]
        let projectError: String?
        let deploymentsError: String?
        let updatedAt: Date
    }

    @ResettableMemoryCache private static var cache: [String: CacheEntry] = [:]
    private static let cacheLifetime: TimeInterval = 120

    let api: CloudflareAPI
    let accountID: String

    var project: CloudflarePagesProject
    var deployments: [CloudflarePagesDeployment] = []
    var isLoading = true
    var workingDeploymentID: String?
    var error: String?
    var projectError: String?
    var actionMessage: String?
    var actionFailed = false
    private var hasLoadedSnapshot = false
    private var loadGeneration = 0

    init(api: CloudflareAPI, accountID: String, project: CloudflarePagesProject) {
        self.api = api
        self.accountID = accountID
        self.project = project
        let key = "\(api.cacheScope)|\(accountID)|pages-project|\(project.name)"
        if let cached = Self.cache[key] {
            self.project = cached.project
            deployments = cached.deployments
            projectError = cached.projectError
            error = cached.deploymentsError
            hasLoadedSnapshot = true
            isLoading = false
        }
    }

    private var cacheKey: String {
        "\(api.cacheScope)|\(accountID)|pages-project|\(project.name)"
    }

    func load(forceRefresh: Bool = false) async {
        if let cached = Self.cache[cacheKey] {
            project = cached.project
            deployments = cached.deployments
            hasLoadedSnapshot = true
            isLoading = false
            projectError = cached.projectError
            error = cached.deploymentsError
            if !forceRefresh,
               Date.now.timeIntervalSince(cached.updatedAt) < Self.cacheLifetime {
                return
            }
        }

        loadGeneration += 1
        let generation = loadGeneration
        isLoading = !hasLoadedSnapshot
        projectError = nil
        error = nil

        async let projectResult = capture {
            try await api.fetchPagesProject(accountID: accountID, projectName: project.name)
        }
        async let deploymentsResult = capture {
            try await api.fetchPagesDeployments(
                accountID: accountID,
                projectName: project.name,
                environment: nil
            )
        }
        let results = await (projectResult, deploymentsResult)
        guard generation == loadGeneration else { return }
        if isCancellation(results.0) || isCancellation(results.1) {
            isLoading = false
            return
        }

        var allSucceeded = true
        switch results.0 {
        case .success(let loadedProject):
            project = loadedProject
        case .failure(let loadError):
            allSucceeded = false
            projectError = loadError.localizedDescription
        }
        switch results.1 {
        case .success(let loadedDeployments):
            deployments = loadedDeployments
            hasLoadedSnapshot = true
        case .failure(let loadError):
            allSucceeded = false
            error = loadError.localizedDescription
        }
        Self.cache[cacheKey] = CacheEntry(
            project: project,
            deployments: deployments,
            projectError: projectError,
            deploymentsError: error,
            updatedAt: allSucceeded ? .now : .distantPast
        )
        if generation == loadGeneration { isLoading = false }
    }

    func retry(_ deployment: CloudflarePagesDeployment) async {
        await runAction(id: deployment.id, success: "Deployment retry started.") {
            _ = try await api.retryPagesDeployment(
                accountID: accountID,
                projectName: project.name,
                deploymentID: deployment.id,
                confirmation: CloudflareMutationConfirmation(confirmingResourceID: deployment.id)
            )
        }
    }

    func rollback(_ deployment: CloudflarePagesDeployment) async {
        await runAction(id: deployment.id, success: "Production rollback started.") {
            _ = try await api.rollbackPagesDeployment(
                accountID: accountID,
                projectName: project.name,
                deploymentID: deployment.id,
                confirmation: CloudflareMutationConfirmation(confirmingResourceID: deployment.id)
            )
        }
    }

    func delete(_ deployment: CloudflarePagesDeployment) async {
        await runAction(id: deployment.id, success: "Deployment deleted.") {
            try await api.deletePagesDeployment(
                accountID: accountID,
                projectName: project.name,
                deploymentID: deployment.id,
                confirmation: CloudflareMutationConfirmation(confirmingResourceID: deployment.id)
            )
        }
    }

    private func runAction(
        id: String,
        success: String,
        operation: () async throws -> Void
    ) async {
        workingDeploymentID = id
        actionMessage = nil
        do {
            try await operation()
            actionMessage = success
            actionFailed = false
            await load(forceRefresh: true)
        } catch {
            actionMessage = error.localizedDescription
            actionFailed = true
        }
        workingDeploymentID = nil
    }

    private func capture<Value>(_ operation: () async throws -> Value) async -> Result<Value, Error> {
        do { return .success(try await operation()) }
        catch { return .failure(error) }
    }

    private func isCancellation<Value>(_ result: Result<Value, Error>) -> Bool {
        guard case .failure(let error) = result else { return false }
        return error is CancellationError || (error as? URLError)?.code == .cancelled
    }
}

struct CloudflarePagesProjectDetailView: View {
    let api: CloudflareAPI
    let accountID: String
    let onProjectChange: (CloudflarePagesProject?) -> Void

    @Environment(ProActions.self) private var pro
    @Environment(\.dismiss) private var dismiss
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @State private var viewModel: CloudflarePagesProjectDetailViewModel
    @State private var pendingAction: PendingPagesAction?

    @State private var didDeleteProject = false

    init(
        api: CloudflareAPI,
        accountID: String,
        project: CloudflarePagesProject,
        onProjectChange: @escaping (CloudflarePagesProject?) -> Void = { _ in }
    ) {
        self.api = api
        self.accountID = accountID
        self.onProjectChange = onProjectChange
        _viewModel = State(
            wrappedValue: CloudflarePagesProjectDetailViewModel(
                api: api,
                accountID: accountID,
                project: project
            )
        )
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()

            ScrollView {
                VStack(alignment: .leading, spacing: 28) {
                    projectHeader
                    if let error = viewModel.projectError {
                        AppFeedbackBanner(
                            title: "Project didn’t refresh",
                            message: "\(error) Showing the last successful project details.",
                            tint: AppTheme.warning,
                            actionTitle: "Try again"
                        ) {
                            Task { await viewModel.load(forceRefresh: true) }
                        }
                    }
                    if let message = viewModel.actionMessage {
                        CloudflareActionResultBanner(message: message, isError: viewModel.actionFailed)
                    }

                    deploymentsPanel
                    operationsLink
                    projectDetails
                }
                .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
                .padding(.top, 2)
                .padding(.bottom, 32)
                .frame(maxWidth: horizontalSizeClass == .regular ? 850 : .infinity)
                .frame(maxWidth: .infinity)
            }
        }
        .navigationTitle(viewModel.project.name)
        .navigationBarTitleDisplayMode(.large)
        .task { await viewModel.load() }
        .refreshable { await viewModel.load(forceRefresh: true) }
        .onChange(of: viewModel.project) { _, updatedProject in
            onProjectChange(updatedProject)
        }
        .onReceive(NotificationCenter.default.publisher(for: .cloudflareDataDidChange)) { notification in
            let projectPath = "/accounts/\(accountID)/pages/projects/\(viewModel.project.name)"
            guard notification.object as? String == api.cacheScope,
                  let path = notification.userInfo?["path"] as? String,
                  path == projectPath || path.hasPrefix(projectPath + "/") else { return }
            Task {
                guard !didDeleteProject else { return }
                await viewModel.load(forceRefresh: true)
            }
        }
        .confirmationDialog(
            pendingAction?.title ?? "Confirm action",
            isPresented: Binding(
                get: { pendingAction != nil },
                set: { if !$0 { pendingAction = nil } }
            ),
            titleVisibility: .visible
        ) {
            if let pendingAction {
                Button(pendingAction.confirmTitle, role: pendingAction.role) {
                    let action = pendingAction
                    self.pendingAction = nil
                    Task { await perform(action) }
                }
                Button("Cancel", role: .cancel) { self.pendingAction = nil }
            }
        } message: {
            Text(pendingAction?.message ?? "")
        }
        .tint(AppTheme.lineHosting)
    }

    private var operationsLink: some View {
        NavigationLink {
            CloudflarePagesOperationsView(
                api: api,
                accountID: accountID,
                project: viewModel.project
            ) {
                didDeleteProject = true
                onProjectChange(nil)
                dismiss()
            }
        } label: {
            CloudflareResourceRow(
                icon: "switch.2",
                title: "Settings and domains",
                subtitle: "Builds, bindings, custom domains and uploads"
            )
        }
        .buttonStyle(.plain)
        .appSurface()
    }

    private var projectHeader: some View {
        CloudflareDetailHeader(
            subtitle: viewModel.project.domains.first ?? viewModel.project.subdomain ?? "Cloudflare Pages",
            status: viewModel.project.latestDeployment?.environment?.rawValue,
            statusColor: viewModel.project.latestDeployment?.environment == .production ? AppTheme.success : AppTheme.lineSites
        ) {
            if let host = viewModel.project.domains.first ?? viewModel.project.subdomain,
               let url = URL(string: host.hasPrefix("http") ? host : "https://\(host)") {
                Button("Open site") { UIApplication.shared.open(url) }
            }
            if let url = URL(string: "https://dash.cloudflare.com/\(accountID)/pages/view/\(viewModel.project.name)") {
                Button("Dashboard") { UIApplication.shared.open(url) }
            }
        }
    }

    private var projectDetails: some View {
        CloudflareGroup(title: "Project") {
            CloudflareDetailRow(icon: "number", title: "Project ID", value: viewModel.project.id)
            CloudflareDetailRow(
                icon: "arrow.triangle.branch",
                title: "Production branch",
                value: viewModel.project.productionBranch ?? "Not set"
            )
            CloudflareDetailRow(
                icon: "function",
                title: "Functions",
                value: viewModel.project.usesFunctions == true ? "Enabled" : "Not detected"
            )
            if let framework = viewModel.project.framework, !framework.isEmpty {
                CloudflareDetailRow(
                    icon: "shippingbox.fill",
                    title: "Framework",
                    value: [framework, viewModel.project.frameworkVersion].compactMap { $0 }.joined(separator: " ")
                )
            }
            CloudflareDetailRow(
                icon: "globe",
                title: "Domains",
                value: viewModel.project.domains.isEmpty
                    ? "None"
                    : viewModel.project.domains.joined(separator: ", ")
            )
        }
    }

    private var deploymentsPanel: some View {
        AppSection(title: "Deployments", count: viewModel.isLoading ? nil : viewModel.deployments.count) {
            if let error = viewModel.error {
                AppFeedbackBanner(
                    title: viewModel.deployments.isEmpty ? "Deployments didn’t load" : "Deployments didn’t refresh",
                    message: error,
                    actionTitle: "Try again"
                ) {
                    Task { await viewModel.load(forceRefresh: true) }
                }
            }
            if viewModel.isLoading {
                LoadingRail(widths: [180, 140, 200])
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel("Loading deployments")
            } else if viewModel.deployments.isEmpty, viewModel.error == nil {
                Text("This project has no deployments yet.")
                    .font(.subheadline)
                    .foregroundStyle(AppTheme.textSecondary)
            } else {
                VStack(spacing: 0) {
                    ForEach(Array(viewModel.deployments.enumerated()), id: \.element.id) { index, deployment in
                        deploymentRow(deployment, position: RailPosition(
                            index: index, count: viewModel.deployments.count, startsRail: true
                        ))
                    }
                }
            }
        }
    }

    private func deploymentRow(_ deployment: CloudflarePagesDeployment, position: RailPosition) -> some View {
        let style: DeploymentStopStyle = DeploymentStopStyle(state: deployment.displayStatus)
        let environment = deployment.environment?.rawValue.capitalized ?? "Deployment"
        return DeploymentRailRow(position: position, isPreview: deployment.environment == .preview, style: style) {
            HStack(alignment: .top, spacing: 4) {
                NavigationLink {
                    CloudflarePagesDeploymentDetailView(
                        api: api,
                        accountID: accountID,
                        projectName: viewModel.project.name,
                        deployment: deployment
                    )
                } label: {
                    VStack(alignment: .leading, spacing: 3) {
                        Text(deployment.commitMessage ?? deployment.shortID ?? String(deployment.id.prefix(12)))
                            .font(.headline)
                            .foregroundStyle(AppTheme.textPrimary)
                            .lineLimit(2)
                            .multilineTextAlignment(.leading)
                        HStack(alignment: .firstTextBaseline, spacing: 12) {
                            Text(deployment.isSkipped == true
                                ? "Skipped"
                                : deployment.branch.map { "\(environment) from \($0)" } ?? environment)
                                .foregroundStyle(AppTheme.textSecondary)
                                .lineLimit(1)
                            Spacer(minLength: 0)
                            if style == .failed {
                                Text("Failed")
                                    .fontWeight(.medium)
                                    .foregroundStyle(AppTheme.danger)
                            } else if let date = deployment.createdDate {
                                Text(date.formatted(.relative(presentation: .named, unitsStyle: .abbreviated)))
                                    .foregroundStyle(AppTheme.textSecondary)
                            }
                        }
                        .font(.footnote)
                    }
                    .contentShape(Rectangle())
                    .accessibilityElement(children: .combine)
                }
                .buttonStyle(PressScaleButtonStyle())

                if viewModel.workingDeploymentID == deployment.id {
                    ProgressView().controlSize(.small).frame(width: 44, height: 44)
                } else {
                    Menu {
                        if let rawURL = deployment.url,
                           let url = URL(string: rawURL.hasPrefix("http") ? rawURL : "https://\(rawURL)") {
                            Button {
                                UIApplication.shared.open(url)
                            } label: {
                                Label("Open deployment", systemImage: "arrow.up.right")
                            }
                        }

                        Button {
                            pro.require { pendingAction = .retry(deployment) }
                        } label: {
                            Label("Retry deployment", systemImage: "arrow.clockwise")
                        }

                        Button {
                            pro.require { pendingAction = .rollback(deployment) }
                        } label: {
                            Label("Roll back production", systemImage: "arrow.uturn.backward")
                        }

                        Button(role: .destructive) {
                            pro.require { pendingAction = .delete(deployment) }
                        } label: {
                            Label("Delete deployment", systemImage: "trash")
                        }
                    } label: {
                        CloudflareMoreLabel()
                    }
                    .padding(.top, -10)
                    .padding(.trailing, -12)
                    .accessibilityLabel("Deployment actions")
                }
            }
        }
    }



    private func perform(_ action: PendingPagesAction) async {
        switch action {
        case .retry(let deployment): await viewModel.retry(deployment)
        case .rollback(let deployment): await viewModel.rollback(deployment)
        case .delete(let deployment): await viewModel.delete(deployment)
        }
    }
}

private enum PendingPagesAction: Identifiable {
    case retry(CloudflarePagesDeployment)
    case rollback(CloudflarePagesDeployment)
    case delete(CloudflarePagesDeployment)

    var id: String {
        switch self {
        case .retry(let deployment): "retry-\(deployment.id)"
        case .rollback(let deployment): "rollback-\(deployment.id)"
        case .delete(let deployment): "delete-\(deployment.id)"
        }
    }

    var title: String {
        switch self {
        case .retry: "Retry this deployment?"
        case .rollback: "Roll production back?"
        case .delete: "Delete this deployment?"
        }
    }

    var message: String {
        switch self {
        case .retry:
            "Cloudflare will create a new deployment using this deployment’s configuration."
        case .rollback:
            "Cloudflare will make this deployment the active production version."
        case .delete:
            "This deployment will be permanently removed from Cloudflare Pages."
        }
    }

    var confirmTitle: String {
        switch self {
        case .retry: "Retry Deployment"
        case .rollback: "Roll Back"
        case .delete: "Delete Deployment"
        }
    }

    var role: ButtonRole? {
        switch self {
        case .delete, .rollback: .destructive
        case .retry: nil
        }
    }
}
