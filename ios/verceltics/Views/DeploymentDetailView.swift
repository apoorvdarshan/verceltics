import SwiftUI

@Observable
@MainActor
final class DeploymentDetailViewModel {
    private struct CacheEntry {
        let events: [DeploymentEvent]
        let updatedAt: Date
    }

    @ResettableMemoryCache private static var cache: [String: CacheEntry] = [:]
    private static let cacheLifetime: TimeInterval = 120

    var events: [DeploymentEvent] = []
    var isLoadingEvents = true
    var error: String?
    private(set) var hasLoadedEvents = false
    private var loadGeneration = 0

    init(
        token: String? = nil,
        deployment: RecentDeployment? = nil,
        teamId: String? = nil
    ) {
        guard let token,
              let deployment,
              let idOrUrl = deployment.uid ?? deployment.url,
              let cached = Self.cache[Self.cacheKey(token: token, teamId: teamId, idOrUrl: idOrUrl)] else {
            return
        }
        events = cached.events
        hasLoadedEvents = true
        isLoadingEvents = false
    }

    func showSampleEvents(for deployment: RecentDeployment) {
        let started = deployment.createdAt ?? 0
        events = ["Cloned main", "Built 18 static pages", "Production deployment ready"].enumerated().map { index, text in
            DeploymentEvent(type: "stdout", created: started + index * 12, payload: ["text": .string(text)])
        }
        hasLoadedEvents = true
        isLoadingEvents = false
    }

    func load(
        token: String,
        deployment: RecentDeployment,
        teamId: String?,
        forceRefresh: Bool = false
    ) async {
        guard let idOrUrl = deployment.uid ?? deployment.url else {
            isLoadingEvents = false
            error = "This deployment does not include an event identifier."
            return
        }

        let cacheKey = Self.cacheKey(token: token, teamId: teamId, idOrUrl: idOrUrl)
        if let cached = Self.cache[cacheKey] {
            events = cached.events
            hasLoadedEvents = true
            isLoadingEvents = false
            error = nil
            if !forceRefresh,
               Date.now.timeIntervalSince(cached.updatedAt) < Self.cacheLifetime {
                return
            }
        }

        loadGeneration += 1
        let generation = loadGeneration
        isLoadingEvents = !hasLoadedEvents
        error = nil

        do {
            let loaded = try await VercelAPI(token: token)
                .fetchDeploymentEvents(idOrUrl: idOrUrl, teamId: teamId)
            guard generation == loadGeneration else { return }
            events = loaded
            hasLoadedEvents = true
            Self.cache[cacheKey] = CacheEntry(events: loaded, updatedAt: .now)
        } catch is CancellationError {
            return
        } catch {
            guard generation == loadGeneration else { return }
            self.error = error.localizedDescription
        }

        if generation == loadGeneration { isLoadingEvents = false }
    }

    private static func cacheKey(token: String, teamId: String?, idOrUrl: String) -> String {
        CredentialCacheScope.fingerprint(fields: [
            "vercel-deployment-events", token, teamId ?? "", idOrUrl
        ])
    }
}

struct DeploymentDetailView: View {
    let project: Project
    let deployment: RecentDeployment

    @Environment(AuthManager.self) private var authManager
    @Environment(\.horizontalSizeClass) private var hSize
    @State private var vm: DeploymentDetailViewModel

    private let isSample: Bool

    init(project: Project, deployment: RecentDeployment, initialToken: String? = nil, isSample: Bool = false) {
        self.isSample = isSample
        self.project = project
        self.deployment = deployment
        _vm = State(initialValue: DeploymentDetailViewModel(
            token: initialToken,
            deployment: deployment,
            teamId: project.teamId
        ))
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()

            ScrollView {
                VStack(alignment: .leading, spacing: AppTheme.sectionSpacing) {
                    header
                    detailWorkspace
                }
                .padding(.horizontal, AppLayout.pagePadding(for: hSize))
                .padding(.top, 12)
                .padding(.bottom, 40)
                .appContentWidth(AppLayout.detailMaxWidth, horizontalSizeClass: hSize)
            }
        }
        .navigationTitle(project.name)
        .navigationBarTitleDisplayMode(.inline)
        .task {
            await loadEvents()
        }
        .refreshable {
            await loadEvents(forceRefresh: true)
        }
    }

    @ViewBuilder
    private var detailWorkspace: some View {
        if hSize == .regular {
            ViewThatFits(in: .horizontal) {
                HStack(alignment: .top, spacing: 40) {
                    metadataSection
                        .frame(width: 320)
                    eventsSection
                        .frame(minWidth: 420, maxWidth: .infinity)
                }

                compactDetailWorkspace
            }
        } else {
            compactDetailWorkspace
        }
    }

    private var compactDetailWorkspace: some View {
        VStack(alignment: .leading, spacing: AppTheme.sectionSpacing) {
            metadataSection
            eventsSection
        }
    }

    private var tone: AppStatusTone { .status(deployment.displayState) }

    /// What happened, in the order people ask: did it work, what was it, when.
    private var header: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 9) {
                Circle()
                    .fill(tone.color)
                    .frame(width: RailMetrics.smallStop, height: RailMetrics.smallStop)
                Text(deployment.displayState.sentenceCased)
                    .font(.headline)
                    .foregroundStyle(tone == .danger || tone == .warning ? tone.color : AppTheme.textPrimary)
            }
            .accessibilityElement(children: .combine)

            Text(deployment.meta?.githubCommitMessage ?? deployment.url ?? "Deployment")
                .font(.title)
                .foregroundStyle(AppTheme.textPrimary)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, 12)

            if let date = deployment.date {
                Text("\(deployment.displayTarget), \(date.formatted(.relative(presentation: .named)))")
                    .font(.body)
                    .foregroundStyle(AppTheme.textSecondary)
                    .padding(.top, 8)
            }

            let openURL = deployment.url.flatMap { URL(string: "https://\($0)") }
            let inspectorURL = deployment.inspectorUrl.flatMap(URL.init(string:))
            if openURL != nil || inspectorURL != nil {
                HStack(spacing: 10) {
                    if let openURL {
                        Button("Open website") { UIApplication.shared.open(openURL) }
                            .buttonStyle(AppPrimaryButtonStyle())
                    }
                    if let inspectorURL {
                        Button("Inspect") { UIApplication.shared.open(inspectorURL) }
                            .buttonStyle(AppPrimaryButtonStyle(fill: AppTheme.surfaceRaised, label: AppTheme.textPrimary))
                    }
                }
                .frame(maxWidth: 460)
                .padding(.top, 24)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var metadataSection: some View {
        AppSection(title: "Details") {
            AppRowGroup {
                AppDetailRow(title: "Target", value: deployment.displayTarget)
                if let branch = deployment.meta?.githubCommitRef {
                    AppDetailRow(title: "Branch", value: branch)
                }
                if let sha = deployment.meta?.githubCommitSha {
                    AppDetailRow(title: "Commit", value: String(sha.prefix(12)), isCode: true)
                }
                if let repo = repositoryName {
                    AppDetailRow(title: "Repository", value: repo)
                }
                if let creator = deployment.creator?.username ?? deployment.creator?.email {
                    AppDetailRow(title: "Creator", value: creator)
                }
                if let url = deployment.url {
                    AppDetailRow(title: "Address", value: url)
                }
            }
        }
    }

    private var eventsSection: some View {
        AppSection(title: "Build events") {
            if vm.isLoadingEvents && !vm.hasLoadedEvents {
                LoadingRail(widths: [190, 150, 210])
                    .accessibilityLabel("Loading events")
            } else if let error = vm.error, !vm.hasLoadedEvents {
                AppFeedbackBanner(
                    title: "Couldn’t load build events",
                    message: error,
                    actionTitle: "Try again"
                ) {
                    Task { await loadEvents(forceRefresh: true) }
                }
            } else if vm.events.isEmpty {
                if let error = vm.error {
                    AppFeedbackBanner(
                        title: "Event refresh failed",
                        message: "\(error) These are the events that loaded last.",
                        tint: AppTheme.warning,
                        actionTitle: "Retry"
                    ) {
                        Task { await loadEvents(forceRefresh: true) }
                    }
                    .padding(.bottom, 20)
                }
                Text("No build events returned")
                    .font(.footnote)
                    .foregroundStyle(AppTheme.textSecondary)
            } else {
                VStack(spacing: 0) {
                    if let error = vm.error {
                        AppFeedbackBanner(
                            title: "Event refresh failed",
                            message: "\(error) These are the events that loaded last.",
                            tint: AppTheme.warning,
                            actionTitle: "Retry"
                        ) {
                            Task { await loadEvents(forceRefresh: true) }
                        }
                        .padding(.bottom, 20)
                    }
                    let events = Array(vm.events.prefix(80))
                    LazyVStack(spacing: 0) {
                        ForEach(Array(events.enumerated()), id: \.element.id) { index, event in
                            eventRow(event, position: RailPosition(index: index, count: events.count, startsRail: true))
                        }
                    }
                }
            }
        }
    }

    private var repositoryName: String? {
        guard let org = deployment.meta?.githubOrg,
              let repo = deployment.meta?.githubRepo else { return nil }
        return "\(org)/\(repo)"
    }

    private func loadEvents(forceRefresh: Bool = false) async {
        if isSample {
            vm.showSampleEvents(for: deployment)
            return
        }
        guard let token = authManager.token else { return }
        await vm.load(
            token: token,
            deployment: deployment,
            teamId: project.teamId,
            forceRefresh: forceRefresh
        )
    }

    private func eventRow(_ event: DeploymentEvent, position: RailPosition) -> some View {
        let color = eventColor(event)
        return HStack(alignment: .top, spacing: 14) {
            Circle()
                .fill(color)
                .frame(width: 9, height: 9)
                .padding(3)
                .background(AppTheme.canvas, in: Circle())
                .padding(.top, 2)
            VStack(alignment: .leading, spacing: 4) {
                HStack(alignment: .firstTextBaseline, spacing: 10) {
                    Text(Self.eventTitle(event.type))
                        .font(.footnote.weight(.semibold))
                        .foregroundStyle(color == AppTheme.danger ? color : AppTheme.textPrimary)
                    Spacer(minLength: 0)
                    Text(event.date.formatted(.dateTime.hour().minute().second()))
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                }
                Text(event.message)
                    .font(.mono(size: 13))
                    .foregroundStyle(AppTheme.textSecondary)
                    .lineLimit(4)
                    .textSelection(.enabled)
            }
        }
        .padding(.bottom, position.isLast ? 0 : 18)
        .background(alignment: .topLeading) {
            GeometryReader { geometry in
                let start: CGFloat = position.isFirst ? 9 : 0
                Rectangle()
                    .fill(AppTheme.surfaceRaised)
                    .frame(width: 3, height: position.isLast ? 9 : geometry.size.height - start)
                    .offset(x: 6, y: start)
            }
        }
    }

    private static func eventTitle(_ type: String) -> String {
        switch type.lowercased() {
        case "stdout": "Output"
        case "stderr": "Error output"
        default: type.sentenceCased.capitalizedFirst
        }
    }

    private func eventColor(_ event: DeploymentEvent) -> Color {
        if let statusCode = event.statusCode, statusCode.hasPrefix("5") {
            return AppTheme.danger
        }

        switch event.type.uppercased() {
        case "ERROR", "FATAL", "WARNING":
            return AppTheme.danger
        case "READY", "DONE", "COMPLETE":
            return AppTheme.success
        case "BUILDING", "INITIALIZING", "COMMAND":
            return AppTheme.signal
        default:
            return AppTheme.textTertiary
        }
    }

}
