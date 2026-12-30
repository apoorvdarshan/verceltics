import SwiftUI

@Observable
@MainActor
final class CloudflarePagesDeploymentDetailViewModel {
    private struct CacheEntry {
        let deployment: CloudflarePagesDeployment
        let logs: [CloudflarePagesDeploymentLog]
        let updatedAt: Date
    }

    @ResettableMemoryCache private static var cache: [String: CacheEntry] = [:]
    private static let cacheLifetime: TimeInterval = 120

    let api: CloudflareAPI
    let accountID: String
    let projectName: String
    let initialDeployment: CloudflarePagesDeployment

    var deployment: CloudflarePagesDeployment
    var logs: [CloudflarePagesDeploymentLog] = []
    var isLoading = true
    var detailError: String?
    var logsError: String?
    private var hasLoadedSnapshot = false
    private var loadGeneration = 0

    init(api: CloudflareAPI, accountID: String, projectName: String, deployment: CloudflarePagesDeployment) {
        self.api = api
        self.accountID = accountID
        self.projectName = projectName
        initialDeployment = deployment
        self.deployment = deployment
        let key = "\(api.cacheScope)|\(accountID)|pages-deployment|\(projectName)|\(deployment.id)"
        if let cached = Self.cache[key] {
            self.deployment = cached.deployment
            logs = cached.logs
            hasLoadedSnapshot = true
            isLoading = false
        }
    }

    private var cacheKey: String {
        "\(api.cacheScope)|\(accountID)|pages-deployment|\(projectName)|\(initialDeployment.id)"
    }

    func load(forceRefresh: Bool = false) async {
        if let cached = Self.cache[cacheKey] {
            deployment = cached.deployment
            logs = cached.logs
            hasLoadedSnapshot = true
            isLoading = false
            detailError = nil
            logsError = nil
            if !forceRefresh,
               Date.now.timeIntervalSince(cached.updatedAt) < Self.cacheLifetime {
                return
            }
        }

        loadGeneration += 1
        let generation = loadGeneration
        isLoading = !hasLoadedSnapshot
        detailError = nil
        logsError = nil

        async let detailResult = capture {
            try await api.fetchPagesDeployment(
                accountID: accountID,
                projectName: projectName,
                deploymentID: initialDeployment.id
            )
        }
        async let logsResult = capture {
            try await api.fetchPagesDeploymentLogs(
                accountID: accountID,
                projectName: projectName,
                deploymentID: initialDeployment.id
            )
        }

        let loadedDetail = await detailResult
        let loadedLogs = await logsResult
        guard generation == loadGeneration else { return }
        switch loadedDetail {
        case .success(let value): deployment = value
        case .failure(let error): detailError = error.localizedDescription
        }
        switch loadedLogs {
        case .success(let value): logs = value
        case .failure(let error): logsError = error.localizedDescription
        }
        if case .success = loadedDetail, case .success = loadedLogs {
            hasLoadedSnapshot = true
            Self.cache[cacheKey] = CacheEntry(deployment: deployment, logs: logs, updatedAt: .now)
        }
        isLoading = false
    }

    private func capture<T>(_ operation: () async throws -> T) async -> Result<T, Error> {
        do { return .success(try await operation()) }
        catch { return .failure(error) }
    }
}

struct CloudflarePagesDeploymentDetailView: View {
    let api: CloudflareAPI
    let accountID: String
    let projectName: String
    let deployment: CloudflarePagesDeployment

    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @State private var viewModel: CloudflarePagesDeploymentDetailViewModel

    init(api: CloudflareAPI, accountID: String, projectName: String, deployment: CloudflarePagesDeployment) {
        self.api = api
        self.accountID = accountID
        self.projectName = projectName
        self.deployment = deployment
        _viewModel = State(
            wrappedValue: CloudflarePagesDeploymentDetailViewModel(
                api: api,
                accountID: accountID,
                projectName: projectName,
                deployment: deployment
            )
        )
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 28) {
                    header
                    identityPanel
                    sourcePanel
                    stagesPanel
                    configurationPanel
                    logsPanel
                }
                .padding()
                .frame(maxWidth: horizontalSizeClass == .regular ? 850 : .infinity)
                .frame(maxWidth: .infinity)
            }
        }
        .navigationTitle(projectName)
        .navigationBarTitleDisplayMode(.inline)
        .task { await viewModel.load() }
        .refreshable { await viewModel.load(forceRefresh: true) }
        .tint(AppTheme.lineHosting)
    }

    private var header: some View {
        let item = viewModel.deployment
        return VStack(alignment: .leading, spacing: 14) {
            Text(item.commitMessage ?? item.shortID ?? projectName)
                .font(.title2)
                .foregroundStyle(AppTheme.textPrimary)
                .fixedSize(horizontal: false, vertical: true)
            CloudflareDetailHeader(
                subtitle: [item.environment?.rawValue.capitalized, item.branch.map { "from \($0)" }]
                    .compactMap { $0 }.joined(separator: " "),
                status: item.displayStatus,
                statusColor: statusColor
            ) {
                if let rawURL = item.url,
                   let url = URL(string: rawURL.hasPrefix("http") ? rawURL : "https://\(rawURL)") {
                    Button("Open deployment") { UIApplication.shared.open(url) }
                }
            }
        }
    }

    private var identityPanel: some View {
        let item = viewModel.deployment
        return CloudflareGroup(title: "Deployment") {
            CloudflareDetailRow(icon: "number", title: "Deployment ID", value: item.id)
            CloudflareDetailRow(icon: "folder", title: "Project", value: item.projectName ?? projectName)
            CloudflareDetailRow(icon: "shippingbox", title: "Environment", value: item.environment?.rawValue.capitalized ?? "Unknown")
            CloudflareDetailRow(icon: "link", title: "URL", value: item.url ?? "Not returned")
            CloudflareDetailRow(icon: "point.3.connected.trianglepath.dotted", title: "Aliases", value: item.aliases.isEmpty ? "None" : item.aliases.joined(separator: ", "))
            CloudflareDetailRow(icon: "function", title: "Functions", value: item.usesFunctions == true ? "Used" : "Not detected")
            CloudflareDetailRow(icon: "calendar", title: "Created", value: formatted(item.createdDate))
            CloudflareDetailRow(icon: "clock", title: "Modified", value: formatted(item.modifiedDate))
            if let detailError = viewModel.detailError {
                CloudflareDetailRow(icon: "exclamationmark.triangle", title: "Refresh warning", value: detailError, valueColor: AppTheme.lineHosting)
            }
        }
    }

    private var sourcePanel: some View {
        let item = viewModel.deployment
        return CloudflareGroup(title: "Source") {
            CloudflareDetailRow(icon: "bolt", title: "Trigger", value: item.deploymentTrigger?.type ?? "Unknown")
            CloudflareDetailRow(icon: "arrow.triangle.branch", title: "Branch", value: item.branch ?? "Not returned")
            CloudflareDetailRow(icon: "number", title: "Commit", value: item.commitHash ?? "Not returned")
            CloudflareDetailRow(icon: "text.bubble", title: "Message", value: item.commitMessage ?? "Not returned")
            CloudflareDetailRow(
                icon: "pencil.and.outline",
                title: "Dirty working tree",
                value: item.deploymentTrigger?.metadata?.commitDirty == true ? "Yes" : "No"
            )
        }
    }

    private var stagesPanel: some View {
        let stages = viewModel.deployment.stages.isEmpty
            ? [viewModel.deployment.latestStage].compactMap { $0 }
            : viewModel.deployment.stages
        return CloudflareGroup(title: "Build stages", count: stages.count) {
            if stages.isEmpty {
                CloudflareEmptySection(icon: "list.bullet", title: "No stages returned", message: "Cloudflare did not include build-stage history for this deployment.")
            } else {
                ForEach(Array(stages.enumerated()), id: \.offset) { index, stage in
                    CloudflareResourceRow(
                        icon: stageIcon(stage.status),
                        title: stage.name?.capitalized ?? "Stage \(index + 1)",
                        subtitle: stageTime(stage),
                        tint: stageColor(stage.status)
                    ) {
                        CloudflareStatusPill(text: (stage.status ?? "unknown").sentenceCased, color: stageColor(stage.status))
                    }
                    if index < stages.count - 1 {
                        Divider().overlay(AppTheme.divider).padding(.leading, 64)
                    }
                }
            }
        }
    }

    private var configurationPanel: some View {
        let item = viewModel.deployment
        let config = item.buildConfig
        let environmentKeys = item.environmentVariables.keys.sorted()
        return CloudflareGroup(title: "Build configuration") {
            CloudflareDetailRow(icon: "terminal", title: "Build command", value: config?.buildCommand ?? "Not set")
            CloudflareDetailRow(icon: "folder", title: "Destination", value: config?.destinationDirectory ?? "Not set")
            CloudflareDetailRow(icon: "folder.badge.gearshape", title: "Root directory", value: config?.rootDirectory ?? "Not set")
            CloudflareDetailRow(icon: "externaldrive.fill", title: "Build cache", value: config?.buildCaching == true ? "Enabled" : "Off")
            CloudflareDetailRow(icon: "chart.bar.fill", title: "Web Analytics tag", value: config?.webAnalyticsTag ?? "Not set")
            CloudflareDetailRow(
                icon: "key.fill",
                title: "Environment keys",
                value: environmentKeys.isEmpty ? "None returned" : environmentKeys.joined(separator: ", ")
            )
        }
    }

    private var logsPanel: some View {
        CloudflareGroup(title: "Deployment logs", count: viewModel.logs.count) {
            if viewModel.isLoading && viewModel.logs.isEmpty {
                ProgressView().tint(AppTheme.lineHosting).padding(.vertical, 32)
                    .frame(maxWidth: .infinity)
            } else if let logsError = viewModel.logsError, viewModel.logs.isEmpty {
                CloudflareEmptySection(icon: "exclamationmark.triangle.fill", title: "Logs unavailable", message: logsError)
            } else if viewModel.logs.isEmpty {
                CloudflareEmptySection(icon: "doc.text", title: "No logs returned", message: "This deployment has no build-history logs available.")
            } else {
                if let logsError = viewModel.logsError {
                    CloudflareDetailRow(
                        icon: "exclamationmark.triangle",
                        title: "Refresh warning",
                        value: "\(logsError) Showing cached logs.",
                        valueColor: AppTheme.lineHosting
                    )
                }
                ForEach(viewModel.logs) { log in
                    VStack(alignment: .leading, spacing: 5) {
                        if let date = log.date {
                            Text(date.formatted(date: .omitted, time: .standard))
                                .font(.mono(weight: .semibold))
                                .foregroundStyle(AppTheme.textSecondary)
                        }
                        Text(log.line)
                            .font(.mono())
                            .foregroundStyle(AppTheme.textSecondary)
                            .textSelection(.enabled)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 10)
                    Divider().overlay(AppTheme.divider).padding(.leading, 16)
                }
            }
        }
    }

    private var statusColor: Color { stageColor(viewModel.deployment.displayStatus) }

    private func stageColor(_ status: String?) -> Color {
        switch status?.lowercased() {
        case "success": CloudflareStyle.green
        case "active", "queued", "idle": AppTheme.lineHosting
        case "failure", "canceled": CloudflareStyle.red
        default: AppTheme.lineHosting
        }
    }

    private func stageIcon(_ status: String?) -> String {
        switch status?.lowercased() {
        case "success": "checkmark.circle.fill"
        case "failure", "canceled": "xmark.circle.fill"
        default: "clock.fill"
        }
    }

    private func stageTime(_ stage: CloudflarePagesDeployment.Stage) -> String? {
        let start = CloudflareDateParser.date(from: stage.startedOn)
        let end = CloudflareDateParser.date(from: stage.endedOn)
        if let start, let end {
            return Duration.seconds(end.timeIntervalSince(start)).formatted(.units(allowed: [.minutes, .seconds], width: .abbreviated))
        }
        return start?.formatted(date: .omitted, time: .shortened)
    }

    private func formatted(_ date: Date?) -> String {
        date?.formatted(date: .abbreviated, time: .shortened) ?? "Not returned"
    }
}
