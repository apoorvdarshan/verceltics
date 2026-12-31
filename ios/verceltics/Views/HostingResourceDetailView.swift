import SwiftUI

@Observable
@MainActor
final class HostingResourceDetailViewModel {
    private struct CacheEntry {
        let deployments: [HostingDeployment]
        let updatedAt: Date
    }

    @ResettableMemoryCache private static var cachedDeployments: [String: CacheEntry] = [:]
    private static let cacheLifetime: TimeInterval = 180

    let api: HostingProviderAPI
    private let cacheScope: String
    var deployments: [HostingDeployment] = []
    var isLoading = true
    var isActing = false
    var error: String?
    var successMessage: String?
    private var loadGeneration = 0
    private var hasLoadedSnapshot = false

    init(account: VercelAccount, resource: HostingResource? = nil) {
        cacheScope = CredentialCacheScope.hostingAccount(account)
        api = HostingProviderAPI(account: account)
        if let resource,
           let cached = Self.cachedDeployments["\(cacheScope)|\(resource.id)"] {
            deployments = cached.deployments
            hasLoadedSnapshot = true
            isLoading = false
        }
    }

    func load(resource: HostingResource, forceRefresh: Bool = false) async {
        let cacheKey = "\(cacheScope)|\(resource.id)"
        if let cached = Self.cachedDeployments[cacheKey] {
            deployments = cached.deployments
            hasLoadedSnapshot = true
            isLoading = false
            error = nil
            if !forceRefresh,
               Date.now.timeIntervalSince(cached.updatedAt) < Self.cacheLifetime {
                return
            }
        }

        loadGeneration += 1
        let generation = loadGeneration
        isLoading = !hasLoadedSnapshot
        error = nil
        do {
            let loaded = try await api.fetchDeployments(for: resource)
            guard generation == loadGeneration else { return }
            deployments = loaded
            hasLoadedSnapshot = true
            Self.cachedDeployments[cacheKey] = CacheEntry(deployments: loaded, updatedAt: .now)
        }
        catch is CancellationError {
            // Going back can cancel a request; keep cached data intact.
        }
        catch {
            guard generation == loadGeneration else { return }
            self.error = error.localizedDescription
        }
        if generation == loadGeneration { isLoading = false }
    }

    func act(resource: HostingResource, label: String) async {
        isActing = true
        error = nil
        do {
            try await api.performPrimaryAction(for: resource, latestDeployment: deployments.first)
            successMessage = "\(label) request accepted."
            try? await Task.sleep(for: .seconds(1))
            await load(resource: resource, forceRefresh: true)
        } catch { self.error = error.localizedDescription }
        isActing = false
    }
}

struct HostingResourceDetailView: View {
    let account: VercelAccount
    let resource: HostingResource

    @State private var viewModel: HostingResourceDetailViewModel
    @State private var showActionConfirmation = false
    @Environment(ProActions.self) private var pro
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass

    init(account: VercelAccount, resource: HostingResource) {
        self.account = account
        self.resource = resource
        _viewModel = State(initialValue: HostingResourceDetailViewModel(account: account, resource: resource))
    }

    private var provider: AccountProvider { account.provider }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: AppTheme.sectionSpacing) {
                    header

                    if let message = viewModel.successMessage {
                        AppFeedbackBanner(title: "Request accepted", message: message, tint: AppTheme.success)
                    }
                    if let error = viewModel.error {
                        AppFeedbackBanner(title: "Request failed", message: error, tint: AppTheme.danger)
                    }

                    AppSection(title: historyTitle, count: viewModel.isLoading ? nil : viewModel.deployments.count) {
                        if viewModel.isLoading {
                            LoadingRail(widths: [180, 140, 200])
                                .accessibilityElement(children: .ignore)
                                .accessibilityLabel("Loading \(historyTitle.lowercased())")
                        } else if viewModel.deployments.isEmpty {
                            Text("\(provider.displayName) didn’t return any \(historyTitle.lowercased()) for this resource.")
                                .font(.subheadline)
                                .foregroundStyle(AppTheme.textSecondary)
                        } else {
                            LazyVStack(spacing: 0) {
                                ForEach(Array(viewModel.deployments.enumerated()), id: \.element.id) { index, deployment in
                                    deploymentRow(deployment, position: RailPosition(
                                        index: index, count: viewModel.deployments.count, startsRail: true
                                    ))
                                }
                            }
                        }
                    }

                    metadata
                }
                .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
                .padding(.top, 8)
                .padding(.bottom, 40)
                .appContentWidth(AppLayout.detailMaxWidth, horizontalSizeClass: horizontalSizeClass)
            }
        }
        .navigationTitle(resource.name)
        .navigationBarTitleDisplayMode(.large)
        .task { await viewModel.load(resource: resource) }
        .refreshable { await viewModel.load(resource: resource, forceRefresh: true) }
        .confirmationDialog(
            "\(provider.primaryActionLabel ?? "Run action") \(resource.name)?",
            isPresented: $showActionConfirmation,
            titleVisibility: .visible
        ) {
            Button(provider.primaryActionLabel ?? "Run action") {
                Task { await viewModel.act(resource: resource, label: provider.primaryActionLabel ?? "Action") }
            }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("This sends a real write request to \(provider.displayName).")
        }
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: 22) {
            HStack(spacing: RailMetrics.textInset) {
                ProviderMark(provider: provider, size: 22)
                    .frame(width: RailMetrics.stop, height: RailMetrics.stop)
                    .background(AppTheme.surfaceRaised, in: Circle())
                VStack(alignment: .leading, spacing: 3) {
                    if let status = resource.status {
                        AppStatusBadge(text: status, tone: .status(status))
                    }
                    Text(resourceSubtitle.isEmpty ? provider.displayName : resourceSubtitle)
                        .font(.subheadline)
                        .foregroundStyle(AppTheme.textSecondary)
                }
            }

            actions
                .lineLimit(1)
                .minimumScaleFactor(0.8)
                .frame(maxWidth: 560)
        }
    }

    @ViewBuilder
    private var actions: some View {
        HStack(spacing: 10) {
            if let urlString = resource.url, let url = URL(string: urlString) {
                Button("Open site") { UIApplication.shared.open(url) }
            }
            if let url = viewModel.api.dashboardURL(for: resource) {
                Button("Dashboard") { UIApplication.shared.open(url) }
            }
            if let label = provider.primaryActionLabel {
                Button(label) { pro.require { showActionConfirmation = true } }
                    .disabled(viewModel.isActing)
            }
        }
        .buttonStyle(AppSecondaryButtonStyle(fillsWidth: true))
    }

    private var metadata: some View {
        NavigationLink {
            ProviderFullAPICatalogView(account: account)
        } label: {
            AppLinkRow(
                title: "Full \(provider.displayName) API",
                subtitle: "Search every official operation or send your own request"
            )
            .appSurface()
        }
        .buttonStyle(PressScaleButtonStyle())
    }

    private func deploymentRow(_ deployment: HostingDeployment, position: RailPosition) -> some View {
        let style = DeploymentStopStyle(state: deployment.status)
        return DeploymentRailRow(position: position, isPreview: false, style: style) {
            VStack(alignment: .leading, spacing: 3) {
                Text(deployment.commitMessage.flatMap { $0.isEmpty ? nil : $0 } ?? deployment.title)
                    .font(.headline)
                    .foregroundStyle(AppTheme.textPrimary)
                    .lineLimit(2)
                HStack(alignment: .firstTextBaseline, spacing: 12) {
                    Text(deployment.branch.flatMap { $0.isEmpty ? nil : "From \($0)" } ?? deployment.status.sentenceCased.capitalizedFirst)
                        .foregroundStyle(AppTheme.textSecondary)
                        .lineLimit(1)
                    Spacer(minLength: 0)
                    if style == .failed {
                        Text(deployment.status.sentenceCased.capitalizedFirst)
                            .fontWeight(.medium)
                            .foregroundStyle(AppTheme.danger)
                    } else if let date = deployment.createdAt {
                        Text(date.formatted(.relative(presentation: .named, unitsStyle: .abbreviated)))
                            .foregroundStyle(AppTheme.textSecondary)
                    }
                }
                .font(.footnote)
            }
        }
        .accessibilityElement(children: .combine)
    }

    private var resourceSubtitle: String {
        [resource.kind, resource.region]
            .compactMap { $0 }
            .filter { !$0.isEmpty }
            .joined(separator: ", ")
    }

    private var historyTitle: String {
        switch provider {
        case .heroku: "Releases"
        case .fly: "Machines"
        case .awsAmplify: "Build jobs"
        default: "Deployments"
        }
    }
}
