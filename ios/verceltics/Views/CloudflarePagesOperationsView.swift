import SwiftUI
import UIKit
import UniformTypeIdentifiers

@Observable
@MainActor
final class CloudflarePagesOperationsViewModel {
    private struct CacheEntry {
        let project: CloudflarePagesOperationsProject?
        let domains: [CloudflarePagesCustomDomain]
        let loadError: String?
        let domainsError: String?
        let updatedAt: Date
    }

    @ResettableMemoryCache private static var cache: [String: CacheEntry] = [:]
    private static let cacheLifetime: TimeInterval = 180

    let api: CloudflareAPI
    let accountID: String
    let initialProject: CloudflarePagesProject

    var project: CloudflarePagesOperationsProject?
    var domains: [CloudflarePagesCustomDomain] = []
    var isLoading = true
    var isWorking = false
    var workingResourceID: String?
    var loadError: String?
    var domainsError: String?
    var actionMessage: String?
    var actionFailed = false
    var didDeleteProject = false
    var directUploadProgress: CloudflarePagesDirectUploadProgress?
    private var loadGeneration = 0

    var projectName: String { project?.name ?? initialProject.name }

    init(api: CloudflareAPI, accountID: String, project: CloudflarePagesProject) {
        self.api = api
        self.accountID = accountID
        self.initialProject = project
    }

    private var cacheKey: String {
        "\(api.cacheScope)|\(accountID)|pages-operations|\(initialProject.name)"
    }

    func load(forceRefresh: Bool = false) async {
        var hydratedCache = false
        if let cached = Self.cache[cacheKey] {
            project = cached.project
            domains = cached.domains
            hydratedCache = true
            isLoading = false
            loadError = cached.loadError
            domainsError = cached.domainsError
            if !forceRefresh,
               Date.now.timeIntervalSince(cached.updatedAt) < Self.cacheLifetime {
                return
            }
        }

        loadGeneration += 1
        let generation = loadGeneration
        isLoading = !hydratedCache && project == nil

        async let projectResult = capture {
            try await api.pagesOperationsFetchProject(
                accountID: accountID,
                projectName: projectName
            )
        }
        async let domainsResult = capture {
            try await api.pagesOperationsFetchDomains(
                accountID: accountID,
                projectName: projectName
            )
        }
        let results = await (projectResult, domainsResult)
        if Task.isCancelled { return }
        guard generation == loadGeneration else { return }

        loadError = nil
        domainsError = nil
        var allSucceeded = true
        switch results.0 {
        case .success(let value): project = value
        case .failure(let error):
            allSucceeded = false
            loadError = error.localizedDescription
        }
        switch results.1 {
        case .success(let value):
            domains = value.sorted { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
        case .failure(let error):
            allSucceeded = false
            domainsError = error.localizedDescription
        }
        updateCache(updatedAt: allSucceeded ? .now : .distantPast)
        isLoading = false
    }

    func refreshDomains() async {
        do {
            domains = try await api.pagesOperationsFetchDomains(
                accountID: accountID,
                projectName: projectName
            )
            .sorted { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
            domainsError = nil
            updateCache()
        } catch is CancellationError {
            return
        } catch {
            domainsError = error.localizedDescription
        }
    }

    func save(_ draft: CloudflarePagesProjectEditDraft) async -> Bool {
        guard !draft.productionBranch.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
            showError("Production branch cannot be empty.")
            return false
        }

        return await runAction(resourceID: projectName, success: "Project settings saved.") {
            project = try await api.pagesOperationsUpdateProject(
                accountID: accountID,
                projectName: projectName,
                update: draft.request,
                confirmation: CloudflareMutationConfirmation(confirmingResourceID: projectPath)
            )
            updateCache()
        }
    }

    func addDomain(_ rawName: String) async -> Bool {
        let name = rawName
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .lowercased()
        guard !name.isEmpty, !name.contains(" "), name.contains(".") else {
            showError("Enter a valid hostname such as www.example.com.")
            return false
        }

        return await runAction(resourceID: name, success: "Domain added. Cloudflare is validating it.") {
            _ = try await api.pagesOperationsAddDomain(
                accountID: accountID,
                projectName: projectName,
                domainName: name,
                confirmation: CloudflareMutationConfirmation(confirmingResourceID: domainsPath)
            )
            await refreshDomains()
        }
    }

    func retryValidation(_ domain: CloudflarePagesCustomDomain) async {
        _ = await runAction(resourceID: domain.id, success: "Validation restarted for \(domain.name).") {
            _ = try await api.pagesOperationsRetryDomainValidation(
                accountID: accountID,
                projectName: projectName,
                domainName: domain.name,
                confirmation: CloudflareMutationConfirmation(confirmingResourceID: domainPath(domain.name))
            )
            await refreshDomains()
        }
    }

    func deleteDomain(_ domain: CloudflarePagesCustomDomain) async {
        _ = await runAction(resourceID: domain.id, success: "\(domain.name) removed from Pages.") {
            try await api.pagesOperationsDeleteDomain(
                accountID: accountID,
                projectName: projectName,
                domainName: domain.name,
                confirmation: CloudflareMutationConfirmation(confirmingResourceID: domainPath(domain.name))
            )
            await refreshDomains()
        }
    }

    func purgeBuildCache() async {
        _ = await runAction(resourceID: "build-cache", success: "Build cache purged.") {
            let path = projectPath + "/purge_build_cache"
            try await api.pagesOperationsPurgeBuildCache(
                accountID: accountID,
                projectName: projectName,
                confirmation: CloudflareMutationConfirmation(confirmingResourceID: path)
            )
        }
    }

    func redeploy(_ deployment: CloudflarePagesDeployment) async {
        _ = await runAction(resourceID: deployment.id, success: "A new deployment was created from the latest build.") {
            _ = try await api.retryPagesDeployment(
                accountID: accountID,
                projectName: projectName,
                deploymentID: deployment.id,
                confirmation: CloudflareMutationConfirmation(confirmingResourceID: deployment.id)
            )
            project = try await api.pagesOperationsFetchProject(
                accountID: accountID,
                projectName: projectName
            )
            updateCache()
        }
    }

    func uploadBuild(
        from directoryURL: URL,
        options: CloudflarePagesDirectUploadOptions
    ) async {
        guard !isWorking else { return }
        isWorking = true
        workingResourceID = "direct-upload"
        actionMessage = nil
        actionFailed = false
        directUploadProgress = .init(stage: .authorizing, completed: 0, total: 0)
        let hasSecurityScope = directoryURL.startAccessingSecurityScopedResource()
        defer {
            if hasSecurityScope { directoryURL.stopAccessingSecurityScopedResource() }
            directUploadProgress = nil
            isWorking = false
            workingResourceID = nil
        }

        let path = projectPath + "/deployments"
        do {
            let result = try await api.pagesOperationsDirectUpload(
                accountID: accountID,
                projectName: projectName,
                directoryURL: directoryURL,
                options: options,
                confirmation: CloudflareMutationConfirmation(confirmingResourceID: path),
                progress: { [weak self] update in
                    Task { @MainActor [weak self] in
                        guard self?.workingResourceID == "direct-upload" else { return }
                        self?.directUploadProgress = update
                    }
                }
            )
            let deploymentID = result.deployment.shortID ?? String(result.deployment.id.prefix(8))
            let reused = result.reusedAssetCount > 0
                ? ", \(result.reusedAssetCount) already on Cloudflare"
                : ""
            actionMessage = "Deployment \(deploymentID) created with \(result.assetCount) files\(reused)."
            actionFailed = false
            if let refreshedProject = try? await api.pagesOperationsFetchProject(
                accountID: accountID,
                projectName: projectName
            ) {
                project = refreshedProject
                updateCache()
            }
        } catch is CancellationError {
            return
        } catch {
            showError(error.localizedDescription)
        }
    }

    func deleteProject() async {
        _ = await runAction(resourceID: projectName, success: "Project deleted.") {
            try await api.pagesOperationsDeleteProject(
                accountID: accountID,
                projectName: projectName,
                confirmation: CloudflareMutationConfirmation(confirmingResourceID: projectPath)
            )
            didDeleteProject = true
            Self.cache.removeValue(forKey: cacheKey)
        }
    }

    private func runAction(
        resourceID: String,
        success: String,
        operation: () async throws -> Void
    ) async -> Bool {
        guard !isWorking else { return false }
        isWorking = true
        workingResourceID = resourceID
        actionMessage = nil
        defer {
            isWorking = false
            workingResourceID = nil
        }

        do {
            try await operation()
            actionMessage = success
            actionFailed = false
            return true
        } catch is CancellationError {
            return false
        } catch {
            showError(error.localizedDescription)
            return false
        }
    }

    private func showError(_ message: String) {
        actionMessage = message
        actionFailed = true
    }

    private func capture<Value>(_ operation: () async throws -> Value) async -> Result<Value, Error> {
        do { return .success(try await operation()) }
        catch { return .failure(error) }
    }

    private func updateCache(updatedAt: Date? = nil) {
        let hasLoadError = loadError != nil || domainsError != nil || project == nil
        Self.cache[cacheKey] = CacheEntry(
            project: project,
            domains: domains,
            loadError: loadError,
            domainsError: domainsError,
            updatedAt: updatedAt ?? (hasLoadError ? .distantPast : .now)
        )
    }

    private var projectPath: String {
        "/accounts/\(accountID)/pages/projects/\(projectName)"
    }

    private var domainsPath: String { projectPath + "/domains" }
    private func domainPath(_ name: String) -> String { domainsPath + "/\(name)" }
}

struct CloudflarePagesOperationsView: View {
    let api: CloudflareAPI
    let accountID: String
    let project: CloudflarePagesProject
    let onProjectDeleted: () -> Void

    @Environment(ProActions.self) private var pro
    @Environment(\.dismiss) private var dismiss
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @State private var viewModel: CloudflarePagesOperationsViewModel
    @State private var selectedEnvironment: CloudflarePagesEnvironment = .production
    @State private var selectedDomain: CloudflarePagesCustomDomain?
    @State private var editDraft: CloudflarePagesProjectEditDraft?
    @State private var isAddingDomain = false
    @State private var pendingAction: CloudflarePagesOperationsPendingAction?
    @State private var directUploadDraft: CloudflarePagesDirectUploadDraft?

    init(
        api: CloudflareAPI,
        accountID: String,
        project: CloudflarePagesProject,
        onProjectDeleted: @escaping () -> Void = {}
    ) {
        self.api = api
        self.accountID = accountID
        self.project = project
        self.onProjectDeleted = onProjectDeleted
        _viewModel = State(
            initialValue: CloudflarePagesOperationsViewModel(
                api: api,
                accountID: accountID,
                project: project
            )
        )
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()

            if viewModel.isLoading {
                CloudflareLoadingView()
            } else if let error = viewModel.loadError, viewModel.project == nil {
                CloudflareErrorView(message: error) {
                    Task { await viewModel.load() }
                }
            } else if let fullProject = viewModel.project {
                content(fullProject)
            }
        }
        .navigationTitle("Settings and domains")
        .navigationBarTitleDisplayMode(.large)
        .task { await viewModel.load() }
        .refreshable { await viewModel.load(forceRefresh: true) }
        .sheet(item: $selectedDomain) { domain in
            CloudflarePagesDomainDetailSheet(
                api: api,
                accountID: accountID,
                projectName: viewModel.projectName,
                domain: domain
            )
            .presentationDetents([.medium, .large])
            .presentationDragIndicator(.visible)
        }
        .sheet(item: $editDraft) { draft in
            CloudflarePagesProjectEditorSheet(draft: draft) { updated in
                let saved = await viewModel.save(updated)
                if saved { editDraft = nil }
                return saved ? nil : (viewModel.actionMessage ?? "Cloudflare could not save these settings.")
            }
        }
        .sheet(isPresented: $isAddingDomain) {
            CloudflarePagesAddDomainSheet { domain in
                let added = await viewModel.addDomain(domain)
                if added { isAddingDomain = false }
                return added ? nil : (viewModel.actionMessage ?? "Cloudflare could not add this domain.")
            }
            .presentationDetents([.medium, .large])
            .presentationDragIndicator(.visible)
        }
        .sheet(item: $directUploadDraft) { draft in
            CloudflarePagesDirectUploadSheet(draft: draft) { directoryURL, options in
                directUploadDraft = nil
                Task { await viewModel.uploadBuild(from: directoryURL, options: options) }
            }
            .presentationDetents([.medium, .large])
            .presentationDragIndicator(.visible)
        }
        .confirmationDialog(
            pendingAction?.title ?? "Confirm action",
            isPresented: Binding(
                get: { pendingAction != nil },
                set: { if !$0 { pendingAction = nil } }
            ),
            titleVisibility: .visible
        ) {
            if let action = pendingAction {
                Button(action.confirmTitle, role: action.role) {
                    pendingAction = nil
                    Task { await perform(action) }
                }
                Button("Cancel", role: .cancel) { pendingAction = nil }
            }
        } message: {
            Text(pendingAction?.message ?? "")
        }
        .onChange(of: viewModel.didDeleteProject) { _, deleted in
            if deleted {
                onProjectDeleted()
                dismiss()
            }
        }
        .tint(AppTheme.lineHosting)
    }

    private func content(_ fullProject: CloudflarePagesOperationsProject) -> some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 28) {
                projectHeader(fullProject)
                CloudflareWriteNotice()

                if let message = viewModel.actionMessage {
                    CloudflareActionResultBanner(message: message, isError: viewModel.actionFailed)
                }

                identityPanel(fullProject)
                buildPanel(fullProject)
                sourcePanel(fullProject)
                environmentPanel(fullProject)
                domainsPanel
                deploymentPanel(fullProject)
                maintenancePanel(fullProject)
            }
            .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
            .padding(.top, 2)
            .padding(.bottom, 32)
            .frame(maxWidth: horizontalSizeClass == .regular ? 880 : .infinity)
            .frame(maxWidth: .infinity)
        }
        .scrollDismissesKeyboard(.interactively)
    }

    private func projectHeader(_ fullProject: CloudflarePagesOperationsProject) -> some View {
        CloudflareDetailHeader(
            subtitle: [fullProject.framework, fullProject.productionBranch.map { "Production from \($0)" }]
                .compactMap { $0?.nilIfEmpty?.capitalizedFirst }.joined(separator: ", ").nilIfEmpty ?? "Cloudflare Pages",
            status: fullProject.latestDeployment?.displayStatus ?? "Ready",
            statusColor: deploymentTint(fullProject.latestDeployment)
        )
    }

    private func identityPanel(_ fullProject: CloudflarePagesOperationsProject) -> some View {
        CloudflareGroup(title: "Project") {
            CloudflareDetailRow(icon: "number", title: "Project ID", value: fullProject.id)
            CloudflareDetailRow(icon: "globe", title: "Pages subdomain", value: fullProject.subdomain ?? "Not assigned")
            CloudflareDetailRow(icon: "calendar", title: "Created", value: dateText(fullProject.createdDate))
            CloudflareDetailRow(
                icon: "square.stack.3d.up.fill",
                title: "Canonical deployment",
                value: deploymentLabel(fullProject.canonicalDeployment)
            )
            CloudflareDetailRow(
                icon: "bolt.horizontal.fill",
                title: "Production script",
                value: fullProject.productionScriptName ?? "Not provisioned"
            )
            CloudflareDetailRow(
                icon: "bolt.horizontal",
                title: "Preview script",
                value: fullProject.previewScriptName ?? "Not provisioned"
            )
        }
    }

    private func buildPanel(_ fullProject: CloudflarePagesOperationsProject) -> some View {
        CloudflareGroup(title: "Build") {

            if let config = fullProject.buildConfig {
                CloudflareDetailRow(icon: "terminal.fill", title: "Build command", value: valueOrNotSet(config.buildCommand))
                CloudflareDetailRow(icon: "folder.fill", title: "Output directory", value: valueOrNotSet(config.destinationDirectory))
                CloudflareDetailRow(icon: "folder.badge.gearshape", title: "Root directory", value: valueOrNotSet(config.rootDirectory))
                CloudflareDetailRow(icon: "shippingbox.fill", title: "Build cache", value: yesNo(config.buildCaching))
                CloudflareDetailRow(icon: "chart.xyaxis.line", title: "Web Analytics tag", value: valueOrNotSet(config.webAnalyticsTag))
                CloudflareDetailRow(
                    icon: "key.fill",
                    title: "Analytics token",
                    value: config.webAnalyticsTokenConfigured ? "Configured, value hidden" : "Not configured",
                    valueColor: config.webAnalyticsTokenConfigured ? CloudflareStyle.green : AppTheme.textSecondary
                )
            } else {
                CloudflareEmptySection(icon: "hammer", title: "No build configuration", message: "This project may use direct uploads.")
            }
        }
    }

    private func sourcePanel(_ fullProject: CloudflarePagesOperationsProject) -> some View {
        CloudflareGroup(title: "Source control") {

            if let source = fullProject.source, let config = source.config {
                CloudflareDetailRow(icon: "server.rack", title: "Provider", value: source.type?.sentenceCased ?? "Unknown")
                CloudflareDetailRow(
                    icon: "chevron.left.forwardslash.chevron.right",
                    title: "Repository",
                    value: [config.owner, config.repositoryName].compactMap { $0 }.joined(separator: "/").nilIfEmpty ?? "Not set"
                )
                CloudflareDetailRow(icon: "person.crop.circle", title: "Owner ID", value: valueOrNotSet(config.ownerID))
                CloudflareDetailRow(icon: "number", title: "Repository ID", value: valueOrNotSet(config.repositoryID))
                CloudflareDetailRow(icon: "arrow.triangle.branch", title: "Source production branch", value: valueOrNotSet(config.productionBranch))
                CloudflareDetailRow(icon: "bolt.fill", title: "Legacy deployment switch", value: enabledText(config.deploymentsEnabled))
                CloudflareDetailRow(icon: "arrow.up.circle.fill", title: "Production deploys", value: enabledText(config.productionDeploymentsEnabled))
                CloudflareDetailRow(icon: "eye.fill", title: "Preview deploys", value: config.previewDeploymentSetting?.capitalized ?? "Not set")
                CloudflareDetailRow(icon: "bubble.left.fill", title: "Pull request comments", value: enabledText(config.pullRequestCommentsEnabled))
                CloudflareDetailRow(icon: "line.3.horizontal.decrease", title: "Preview branches", value: ruleText(includes: config.previewBranchIncludes, excludes: config.previewBranchExcludes))
                CloudflareDetailRow(icon: "point.topleft.down.to.point.bottomright.curvepath", title: "Path filters", value: ruleText(includes: config.pathIncludes, excludes: config.pathExcludes))
            } else {
                CloudflareEmptySection(icon: "link.badge.plus", title: "Direct upload project", message: "No Git repository is connected to this project.")
            }
        }
    }

    private func environmentPanel(_ fullProject: CloudflarePagesOperationsProject) -> some View {
        let config = selectedEnvironment == .production
            ? fullProject.deploymentConfigs?.production
            : fullProject.deploymentConfigs?.preview

        return VStack(spacing: 0) {
            VStack(spacing: 12) {
                CloudflareSectionHeader(title: "Runtime", icon: "switch.2")

                Picker("Environment", selection: $selectedEnvironment) {
                    Label("Production", systemImage: "checkmark.seal.fill").tag(CloudflarePagesEnvironment.production)
                    Label("Preview", systemImage: "eye.fill").tag(CloudflarePagesEnvironment.preview)
                }
                .pickerStyle(.segmented)
                .padding(.horizontal, 14)
                .padding(.bottom, 4)
            }
            panelDivider

            if let config {
                environmentCore(config)
                environmentVariables(config)
                environmentBindings(config)
            } else {
                CloudflareEmptySection(icon: "switch.2", title: "No environment configuration", message: "Cloudflare returned no \(selectedEnvironment.rawValue) runtime settings.")
            }
        }
        .appSurface()
        .animation(.easeInOut(duration: 0.18), value: selectedEnvironment)
    }

    @ViewBuilder
    private func environmentCore(_ config: CloudflarePagesDeploymentConfiguration) -> some View {
        CloudflareDetailRow(icon: "calendar.badge.clock", title: "Compatibility date", value: valueOrNotSet(config.compatibilityDate))
        CloudflareDetailRow(icon: "flag.fill", title: "Compatibility flags", value: config.compatibilityFlags.isEmpty ? "None" : config.compatibilityFlags.joined(separator: ", "))
        CloudflareDetailRow(icon: "clock.arrow.circlepath", title: "Always latest date", value: yesNo(config.alwaysUseLatestCompatibilityDate))
        CloudflareDetailRow(icon: "shippingbox.fill", title: "Build image", value: config.buildImageMajorVersion.map { "Version \($0)" } ?? "Not set")
        CloudflareDetailRow(icon: "gauge.with.dots.needle.67percent", title: "Usage model", value: config.usageModel?.capitalized ?? "Standard")
        CloudflareDetailRow(icon: "exclamationmark.shield.fill", title: "Fail open", value: yesNo(config.failOpen))
        CloudflareDetailRow(icon: "gauge.with.dots.needle.33percent", title: "CPU limit", value: config.limits?.cpuMilliseconds.map { "\($0) ms" } ?? "Default")
        CloudflareDetailRow(icon: "location.fill", title: "Placement", value: config.placement?.mode?.capitalized ?? "Default")
        CloudflareDetailRow(icon: "doc.badge.gearshape.fill", title: "Wrangler config hash", value: valueOrNotSet(config.wranglerConfigHash))
    }

    @ViewBuilder
    private func environmentVariables(_ config: CloudflarePagesDeploymentConfiguration) -> some View {
        panelDivider
        CloudflareSectionHeader(title: "Environment variables", icon: "textformat.abc", count: config.environmentVariables.count)
        if config.environmentVariables.isEmpty {
            Text("No variables configured")
                .font(.footnote)
                .foregroundStyle(AppTheme.textSecondary)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 16)
                .padding(.bottom, 14)
        } else {
            ForEach(config.environmentVariables.keys.sorted(), id: \.self) { key in
                if let variable = config.environmentVariables[key] {
                    HStack(spacing: 11) {
                        Image(systemName: variable.isSecret ? "lock.fill" : "textformat")
                            .font(.footnote.weight(.semibold))
                            .foregroundStyle(variable.isSecret ? AppTheme.lineHosting : AppTheme.lineHosting)
                            .frame(width: 28, height: 30)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(key)
                                .font(.mono(weight: .semibold))
                                .foregroundStyle(AppTheme.textPrimary)
                            Text(variable.isSecret ? "Secret, value hidden" : "Plain text, value hidden")
                                .font(.caption.weight(.semibold))
                                .foregroundStyle(AppTheme.textSecondary)
                        }
                        Spacer()
                        CloudflareStatusPill(text: variable.valueConfigured ? "Set" : "Empty", color: variable.valueConfigured ? CloudflareStyle.green : AppTheme.textTertiary)
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 8)
                }
            }
        }
    }

    @ViewBuilder
    private func environmentBindings(_ config: CloudflarePagesDeploymentConfiguration) -> some View {
        panelDivider
        CloudflareSectionHeader(title: "Function bindings", icon: "link", count: config.bindingCount)
        if config.bindingGroups.isEmpty {
            Text("No resource bindings configured")
                .font(.footnote)
                .foregroundStyle(AppTheme.textSecondary)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 16)
                .padding(.bottom, 14)
        } else {
            ForEach(config.bindingGroups, id: \.name) { group in
                VStack(alignment: .leading, spacing: 7) {
                    Text(group.name)
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(AppTheme.textSecondary)
                    ForEach(group.values.keys.sorted(), id: \.self) { key in
                        if let reference = group.values[key] {
                            HStack(alignment: .firstTextBaseline, spacing: 8) {
                                Text(key)
                                    .font(.mono(weight: .semibold))
                                    .foregroundStyle(AppTheme.textPrimary)
                                Spacer(minLength: 8)
                                Text(reference.summary.nilIfEmpty ?? "Configured")
                                    .font(.footnote)
                                    .foregroundStyle(AppTheme.textSecondary)
                                    .lineLimit(2)
                                    .multilineTextAlignment(.trailing)
                            }
                        }
                    }
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 12)
            }
        }
    }

    private var domainsPanel: some View {
        CloudflareGroup(title: "Custom domains", count: viewModel.domains.count, actionTitle: "Add domain", action: { pro.require { isAddingDomain = true } }) {

            if let error = viewModel.domainsError, viewModel.domains.isEmpty {
                CloudflareEmptySection(icon: "exclamationmark.triangle.fill", title: "Domains unavailable", message: error)
            } else if viewModel.domains.isEmpty {
                CloudflareEmptySection(icon: "globe.badge.chevron.backward", title: "No custom domains", message: "Add a hostname to start Cloudflare validation and certificate issuance.")
            } else {
                ForEach(viewModel.domains) { domain in
                    domainRow(domain)
                    if domain.id != viewModel.domains.last?.id { panelDivider.padding(.leading, 64) }
                }
            }
        }
    }

    private func domainRow(_ domain: CloudflarePagesCustomDomain) -> some View {
        HStack(spacing: 10) {
            Button {
                selectedDomain = domain
            } label: {
                HStack(spacing: 12) {
                    Image(systemName: domain.isActive ? "checkmark.seal.fill" : "clock.badge.exclamationmark.fill")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(domainTint(domain))
                        .frame(width: 28, height: 36)
                    VStack(alignment: .leading, spacing: 3) {
                        Text(domain.name)
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(AppTheme.textPrimary)
                            .lineLimit(1)
                        Text(domain.validationData?.errorMessage ?? "Certificate: \(domain.certificateAuthority?.replacingOccurrences(of: "_", with: " ").capitalized ?? "pending")")
                            .font(.footnote)
                            .foregroundStyle(AppTheme.textSecondary)
                            .lineLimit(1)
                    }
                    Spacer(minLength: 6)
                    CloudflareStatusPill(text: (domain.status ?? "unknown").sentenceCased, color: domainTint(domain))
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)

            if viewModel.workingResourceID == domain.id {
                ProgressView().controlSize(.small).tint(AppTheme.lineHosting)
            } else {
                Menu {
                    Button {
                        selectedDomain = domain
                    } label: {
                        Label("View details", systemImage: "info.circle")
                    }
                    Button {
                        pro.require { Task { await viewModel.retryValidation(domain) } }
                    } label: {
                        Label("Retry validation", systemImage: "arrow.clockwise")
                    }
                    Button(role: .destructive) {
                        pro.require { pendingAction = .deleteDomain(domain) }
                    } label: {
                        Label("Remove domain", systemImage: "trash")
                    }
                } label: {
                    CloudflareMoreLabel()
                }
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 11)
    }

    private func deploymentPanel(_ fullProject: CloudflarePagesOperationsProject) -> some View {
        let preparation = api.pagesOperationsDirectUploadPreparation(
            accountID: accountID,
            projectName: fullProject.name
        )

        return CloudflareGroup(title: "Deploy a build") {

            if let latest = fullProject.latestDeployment {
                CloudflareDetailRow(icon: "clock.arrow.circlepath", title: "Latest deployment", value: deploymentLabel(latest))
                CloudflareDetailRow(icon: "globe", title: "Latest URL", value: valueOrNotSet(latest.url))
                CloudflareDetailRow(icon: "arrow.triangle.branch", title: "Latest source", value: [latest.branch, latest.commitHash.map { String($0.prefix(10)) }].compactMap { $0 }.joined(separator: ", ").nilIfEmpty ?? "Direct upload")
                CloudflareDetailRow(icon: "calendar", title: "Latest created", value: dateText(latest.createdDate))
                panelDivider
            }

            HStack(alignment: .top, spacing: 12) {
                Image(systemName: "arrow.up.doc.fill")
                    .font(.headline)
                    .foregroundStyle(AppTheme.lineHosting)
                    .frame(width: 28, height: 40)

                VStack(alignment: .leading, spacing: 6) {
                    Text("Direct upload")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(AppTheme.textPrimary)
                    Text("Choose a prebuilt folder and Verceltics will hash, deduplicate and upload every asset directly to Cloudflare Pages. Binary files stay intact and are sent only to Cloudflare.")
                        .font(.footnote)
                        .foregroundStyle(AppTheme.textSecondary)
                        .fixedSize(horizontal: false, vertical: true)
                    Text(preparation.endpointPath)
                        .font(.mono())
                        .foregroundStyle(AppTheme.textSecondary)
                        .lineLimit(2)
                        .textSelection(.enabled)
                }
            }
            .padding(16)

            if let uploadProgress = viewModel.directUploadProgress {
                VStack(alignment: .leading, spacing: 8) {
                    HStack(spacing: 8) {
                        ProgressView()
                            .controlSize(.small)
                            .tint(AppTheme.lineHosting)
                        Text(uploadProgress.message)
                            .font(.footnote.weight(.semibold))
                            .foregroundStyle(AppTheme.textSecondary)
                        Spacer(minLength: 0)
                    }
                    if let fraction = uploadProgress.fractionCompleted {
                        ProgressView(value: fraction)
                            .tint(AppTheme.lineHosting)
                    }
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 14)
            }

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 9) {
                    if viewModel.workingResourceID != "direct-upload" {
                        smallActionButton("Upload build", icon: "folder.badge.plus", disabled: viewModel.isWorking) {
                            pro.require {
                                directUploadDraft = CloudflarePagesDirectUploadDraft(
                                    environment: selectedEnvironment,
                                    productionBranch: fullProject.productionBranch
                                )
                            }
                        }
                    }
                    if let latestDeployment = fullProject.latestDeployment {
                        smallActionButton("Redeploy latest", icon: "arrow.clockwise", disabled: viewModel.isWorking) {
                            pro.require { Task { await viewModel.redeploy(latestDeployment) } }
                        }
                    }
                    smallActionButton("Upload guide", icon: "arrow.up.right") {
                        if let url = URL(string: "https://developers.cloudflare.com/pages/get-started/direct-upload/") {
                            UIApplication.shared.open(url)
                        }
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.bottom, 16)

            panelDivider
            CloudflareDetailRow(icon: "doc.text.fill", title: "Required multipart parts", value: preparation.requiredParts.joined(separator: ", "))
            CloudflareDetailRow(icon: "plus.square.on.square", title: "Optional metadata", value: preparation.optionalParts.joined(separator: ", "))
        }
    }

    private func maintenancePanel(_ fullProject: CloudflarePagesOperationsProject) -> some View {
        CloudflareGroup(title: "Project controls") {

            VStack(spacing: 10) {
                operationRow(
                    icon: "slider.horizontal.3",
                    title: "Build and deploy settings",
                    message: canSafelyEdit(fullProject)
                        ? "Edit the production branch, build pipeline and Git automation."
                        : "Cloudflare did not return every editable value, so this form stays read-only to avoid overwriting defaults.",
                    isEnabled: canSafelyEdit(fullProject)
                ) {
                    pro.require { editDraft = CloudflarePagesProjectEditDraft(project: fullProject) }
                }

                operationRow(
                    icon: "trash.slash.fill",
                    title: "Purge build cache",
                    message: "Clear cached dependencies and build artifacts before the next deployment."
                ) {
                    pro.require { pendingAction = .purgeCache }
                }
            }
            .padding(14)

            panelDivider

            VStack(alignment: .leading, spacing: 12) {
                Label("Danger zone", systemImage: "exclamationmark.triangle.fill")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(CloudflareStyle.red)

                destructiveButton("Delete Pages project", icon: "trash.fill") {
                    pro.require { pendingAction = .deleteProject(fullProject.name) }
                }
            }
            .padding(16)
            .background(CloudflareStyle.red.opacity(0.035))
        }
    }

    private func operationRow(
        icon: String,
        title: String,
        message: String,
        isEnabled: Bool = true,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            HStack(spacing: 11) {
                Image(systemName: icon)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(AppTheme.lineHosting)
                    .frame(width: 28, height: 36)
                VStack(alignment: .leading, spacing: 3) {
                    Text(title)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(AppTheme.textPrimary)
                    Text(message)
                        .font(.caption)
                        .foregroundStyle(AppTheme.textSecondary)
                        .lineLimit(2)
                }
                Spacer(minLength: 8)
                Image(systemName: "chevron.right")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(AppTheme.textSecondary)
            }
            .padding(11)
            .background(AppTheme.divider)
            .clipShape(RoundedRectangle(cornerRadius: 13, style: .continuous))
        }
        .buttonStyle(PressScaleButtonStyle())
        .disabled(viewModel.isWorking || !isEnabled)
        .opacity(isEnabled ? 1 : 0.56)
    }

    private func canSafelyEdit(_ project: CloudflarePagesOperationsProject) -> Bool {
        guard project.productionBranch != nil,
              project.buildConfig != nil,
              project.buildConfig?.buildCaching != nil else { return false }
        guard let source = project.source else { return true }
        guard let config = source.config else { return false }
        return config.productionDeploymentsEnabled != nil
            && config.previewDeploymentSetting != nil
            && config.pullRequestCommentsEnabled != nil
    }


    private func smallActionButton(
        _ title: String,
        icon: String,
        disabled: Bool = false,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            Label(title, systemImage: icon)
                .font(.footnote.weight(.semibold))
                .foregroundStyle(AppTheme.textPrimary)
                .padding(.horizontal, 14)
                .frame(minHeight: 38)
                .background(AppTheme.surfaceRaised)
                .clipShape(Capsule())
        }
        .buttonStyle(PressScaleButtonStyle())
        .disabled(disabled)
    }

    private func destructiveButton(_ title: String, icon: String, action: @escaping () -> Void) -> some View {
        Button(role: .destructive, action: action) {
            Label(title, systemImage: icon)
                .font(.footnote.weight(.semibold))
                .foregroundStyle(CloudflareStyle.red)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 11)
                .background(AppTheme.surfaceRaised)
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
        }
        .buttonStyle(PressScaleButtonStyle())
        .disabled(viewModel.isWorking)
    }

    private var panelDivider: some View {
        Divider().overlay(AppTheme.divider)
    }

    private func valueOrNotSet(_ value: String?) -> String {
        value?.trimmingCharacters(in: .whitespacesAndNewlines).nilIfEmpty ?? "Not set"
    }

    private func dateText(_ date: Date?) -> String {
        date?.formatted(date: .abbreviated, time: .shortened) ?? "Not available"
    }

    private func yesNo(_ value: Bool?) -> String {
        switch value { case true: "Enabled"; case false: "Disabled"; case nil: "Not set" }
    }

    private func enabledText(_ value: Bool?) -> String { yesNo(value) }

    private func deploymentLabel(_ deployment: CloudflarePagesDeployment?) -> String {
        guard let deployment else { return "Not available" }
        return "\(deployment.shortID ?? String(deployment.id.prefix(12))), \(deployment.displayStatus.capitalized)"
    }

    private func ruleText(includes: [String], excludes: [String]) -> String {
        let includeText = includes.isEmpty ? nil : "Include: \(includes.joined(separator: ", "))"
        let excludeText = excludes.isEmpty ? nil : "Exclude: \(excludes.joined(separator: ", "))"
        return [includeText, excludeText].compactMap { $0 }.joined(separator: ", ").nilIfEmpty ?? "No filters"
    }

    private func deploymentTint(_ deployment: CloudflarePagesDeployment?) -> Color {
        switch deployment?.displayStatus.lowercased() {
        case "success", "active": CloudflareStyle.green
        case "failure", "failed", "error": CloudflareStyle.red
        default: AppTheme.lineHosting
        }
    }

    private func domainTint(_ domain: CloudflarePagesCustomDomain) -> Color {
        switch domain.status?.lowercased() {
        case "active": CloudflareStyle.green
        case "error", "blocked", "deactivated": CloudflareStyle.red
        default: AppTheme.lineHosting
        }
    }

    private func perform(_ action: CloudflarePagesOperationsPendingAction) async {
        switch action {
        case .purgeCache:
            await viewModel.purgeBuildCache()
        case .deleteDomain(let domain):
            await viewModel.deleteDomain(domain)
        case .deleteProject:
            await viewModel.deleteProject()
        }
    }
}

// MARK: - Direct upload

nonisolated struct CloudflarePagesDirectUploadDraft: Identifiable, Sendable {
    let id = UUID()
    var environment: CloudflarePagesEnvironment
    let productionBranch: String?
    var previewBranch: String
    var commitMessage: String

    init(environment: CloudflarePagesEnvironment, productionBranch: String?) {
        self.environment = environment
        self.productionBranch = productionBranch?.trimmingCharacters(in: .whitespacesAndNewlines)
        previewBranch = "verceltics-preview"
        commitMessage = "Uploaded from Verceltics"
    }

    var options: CloudflarePagesDirectUploadOptions {
        .init(
            branch: environment == .production ? productionBranch : previewBranch,
            commitMessage: commitMessage
        )
    }
}

private struct CloudflarePagesDirectUploadSheet: View {
    @Environment(\.dismiss) private var dismiss
    @State var draft: CloudflarePagesDirectUploadDraft
    @State private var isChoosingFolder = false
    @State private var errorMessage: String?
    let onDeploy: (URL, CloudflarePagesDirectUploadOptions) -> Void

    var body: some View {
        NavigationStack {
            ZStack {
                AppTheme.canvas.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 28) {
                        HStack(alignment: .top, spacing: 12) {
                            VStack(alignment: .leading, spacing: 4) {
                                Text("Deploy a prebuilt folder")
                                    .font(.body.weight(.semibold))
                                    .foregroundStyle(AppTheme.textPrimary)
                                Text("Assets are hashed on this device, deduplicated by Cloudflare and then attached to a new Pages deployment.")
                                    .font(.footnote)
                                    .foregroundStyle(AppTheme.textSecondary)
                                    .fixedSize(horizontal: false, vertical: true)
                            }
                            Spacer(minLength: 0)
                        }
                        .padding(16)
                        .appSurface()

                        CloudflareGroup(title: "Deployment") {

                            Picker("Environment", selection: $draft.environment) {
                                Text("Production").tag(CloudflarePagesEnvironment.production)
                                Text("Preview").tag(CloudflarePagesEnvironment.preview)
                            }
                            .pickerStyle(.segmented)
                            .padding(14)

                            Divider().overlay(AppTheme.divider).padding(.leading, 14)

                            if draft.environment == .production {
                                HStack(spacing: 11) {
                                    Image(systemName: "arrow.triangle.branch")
                                        .foregroundStyle(AppTheme.lineHosting)
                                        .frame(width: 24)
                                    VStack(alignment: .leading, spacing: 3) {
                                        Text("Production branch")
                                            .font(.footnote.weight(.semibold))
                                            .foregroundStyle(AppTheme.textSecondary)
                                        Text(draft.productionBranch?.nilIfEmpty ?? "Cloudflare default")
                                            .font(.subheadline.weight(.semibold))
                                            .foregroundStyle(AppTheme.textPrimary)
                                    }
                                    Spacer()
                                }
                                .padding(14)
                            } else {
                                uploadField(
                                    "Preview branch",
                                    text: $draft.previewBranch,
                                    icon: "arrow.triangle.branch"
                                )
                            }

                            Divider().overlay(AppTheme.divider).padding(.leading, 14)
                            uploadField(
                                "Commit message (optional)",
                                text: $draft.commitMessage,
                                icon: "text.bubble.fill"
                            )
                        }

                        if let errorMessage {
                            CloudflareActionResultBanner(message: errorMessage, isError: true)
                        }

                        VStack(alignment: .leading, spacing: 10) {
                            Label("Choose the output folder, not the source project.", systemImage: "folder.fill")
                            Label("Each file may be up to 25 MiB; the account plan controls the file-count limit.", systemImage: "checkmark.shield.fill")
                            Label("Raw Pages Functions source must be bundled first.", systemImage: "function")
                        }
                        .font(.footnote)
                        .foregroundStyle(AppTheme.textSecondary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, 4)

                        Button {
                            let previewBranch = draft.previewBranch.trimmingCharacters(in: .whitespacesAndNewlines)
                            guard draft.environment == .production || !previewBranch.isEmpty else {
                                errorMessage = "Enter a branch name for the preview deployment."
                                return
                            }
                            errorMessage = nil
                            isChoosingFolder = true
                        } label: {
                            Text("Choose folder and deploy")
                        }
                        .buttonStyle(AppPrimaryButtonStyle())
                    }
                    .padding()
                }
            }
            .navigationTitle("Direct upload")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
            }
            .fileImporter(isPresented: $isChoosingFolder, allowedContentTypes: [.folder]) { result in
                do {
                    let url = try result.get()
                    onDeploy(url, draft.options)
                    dismiss()
                } catch {
                    errorMessage = error.localizedDescription
                }
            }
            .tint(AppTheme.lineHosting)
        }
    }

    private func uploadField(_ title: String, text: Binding<String>, icon: String) -> some View {
        HStack(spacing: 11) {
            Image(systemName: icon)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(AppTheme.lineHosting)
                .frame(width: 24)
            TextField(title, text: text)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(AppTheme.textPrimary)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
        }
        .padding(14)
    }
}

// MARK: - Project editor

nonisolated struct CloudflarePagesProjectEditDraft: Identifiable, Sendable {
    let id = UUID()
    var productionBranch: String
    var buildCommand: String
    var destinationDirectory: String
    var rootDirectory: String
    var buildCaching: Bool
    var sourceType: String?
    var sourceOwner: String?
    var sourceOwnerID: String?
    var sourceRepositoryID: String?
    var sourceRepositoryName: String?
    var productionDeploymentsEnabled: Bool
    var previewDeploymentSetting: String
    var pullRequestCommentsEnabled: Bool
    var previewBranchIncludes: String
    var previewBranchExcludes: String
    var pathIncludes: String
    var pathExcludes: String

    init(project: CloudflarePagesOperationsProject) {
        let config = project.source?.config
        productionBranch = project.productionBranch ?? config?.productionBranch ?? ""
        buildCommand = project.buildConfig?.buildCommand ?? ""
        destinationDirectory = project.buildConfig?.destinationDirectory ?? ""
        rootDirectory = project.buildConfig?.rootDirectory ?? ""
        buildCaching = project.buildConfig?.buildCaching ?? false
        sourceType = project.source?.type
        sourceOwner = config?.owner
        sourceOwnerID = config?.ownerID
        sourceRepositoryID = config?.repositoryID
        sourceRepositoryName = config?.repositoryName
        productionDeploymentsEnabled = config?.productionDeploymentsEnabled ?? false
        previewDeploymentSetting = config?.previewDeploymentSetting ?? "none"
        pullRequestCommentsEnabled = config?.pullRequestCommentsEnabled ?? false
        previewBranchIncludes = config?.previewBranchIncludes.joined(separator: ", ") ?? ""
        previewBranchExcludes = config?.previewBranchExcludes.joined(separator: ", ") ?? ""
        pathIncludes = config?.pathIncludes.joined(separator: ", ") ?? ""
        pathExcludes = config?.pathExcludes.joined(separator: ", ") ?? ""
    }

    var request: CloudflarePagesProjectUpdateRequest {
        let source: CloudflarePagesProjectUpdateRequest.Source?
        if let sourceType {
            source = .init(
                type: sourceType,
                config: .init(
                    owner: sourceOwner,
                    ownerID: sourceOwnerID,
                    repositoryID: sourceRepositoryID,
                    repositoryName: sourceRepositoryName,
                    productionBranch: productionBranch.trimmed,
                    productionDeploymentsEnabled: productionDeploymentsEnabled,
                    previewDeploymentSetting: previewDeploymentSetting,
                    previewBranchIncludes: list(previewBranchIncludes),
                    previewBranchExcludes: list(previewBranchExcludes),
                    pathIncludes: list(pathIncludes),
                    pathExcludes: list(pathExcludes),
                    pullRequestCommentsEnabled: pullRequestCommentsEnabled
                )
            )
        } else {
            source = nil
        }

        return .init(
            productionBranch: productionBranch.trimmed,
            buildConfig: .init(
                buildCommand: buildCommand.trimmed,
                destinationDirectory: destinationDirectory.trimmed,
                rootDirectory: rootDirectory.trimmed,
                buildCaching: buildCaching
            ),
            source: source
        )
    }

    private func list(_ value: String) -> [String] {
        value
            .components(separatedBy: CharacterSet(charactersIn: ",\n"))
            .map(\.trimmed)
            .filter { !$0.isEmpty }
    }
}

private struct CloudflarePagesProjectEditorSheet: View {
    @Environment(\.dismiss) private var dismiss
    @State var draft: CloudflarePagesProjectEditDraft
    @State private var isSaving = false
    @State private var errorMessage: String?
    let save: (CloudflarePagesProjectEditDraft) async -> String?

    var body: some View {
        NavigationStack {
            ZStack {
                AppTheme.canvas.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 28) {
                        editorSection("Build", icon: "hammer.fill") {
                            editorField("Production branch", text: $draft.productionBranch, icon: "arrow.triangle.branch")
                            editorField("Build command", text: $draft.buildCommand, icon: "terminal.fill")
                            editorField("Output directory", text: $draft.destinationDirectory, icon: "folder.fill")
                            editorField("Root directory", text: $draft.rootDirectory, icon: "folder.badge.gearshape")
                            Toggle("Build caching", isOn: $draft.buildCaching)
                                .font(.subheadline.weight(.semibold))
                                .foregroundStyle(AppTheme.textPrimary)
                                .tint(AppTheme.lineHosting)
                                .padding(14)
                        }

                        if draft.sourceType != nil {
                            editorSection("Git automation", icon: "arrow.triangle.branch") {
                                Toggle("Production deployments", isOn: $draft.productionDeploymentsEnabled)
                                    .editorToggleStyle()
                                Picker("Preview deployments", selection: $draft.previewDeploymentSetting) {
                                    Text("All branches").tag("all")
                                    Text("Disabled").tag("none")
                                    Text("Custom rules").tag("custom")
                                }
                                .font(.subheadline.weight(.semibold))
                                .foregroundStyle(AppTheme.textPrimary)
                                .padding(14)
                                Toggle("Pull request comments", isOn: $draft.pullRequestCommentsEnabled)
                                    .editorToggleStyle()

                                if draft.previewDeploymentSetting == "custom" {
                                    editorField("Preview branch includes", text: $draft.previewBranchIncludes, icon: "plus.circle")
                                    editorField("Preview branch excludes", text: $draft.previewBranchExcludes, icon: "minus.circle")
                                }
                                editorField("Path includes", text: $draft.pathIncludes, icon: "plus.forwardslash.minus")
                                editorField("Path excludes", text: $draft.pathExcludes, icon: "minus.forwardslash.plus")
                            }
                        }

                        Text("Separate multiple branches or paths with commas. Secret variables and Analytics credentials are never sent by this editor, so existing sensitive values remain untouched.")
                            .font(.footnote)
                            .foregroundStyle(AppTheme.textSecondary)
                            .fixedSize(horizontal: false, vertical: true)
                            .padding(.horizontal, 4)

                        if let errorMessage {
                            CloudflareActionResultBanner(message: errorMessage, isError: true)
                        }
                    }
                    .padding()
                }
            }
            .navigationTitle("Project settings")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }.disabled(isSaving)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button {
                        isSaving = true
                        Task {
                            errorMessage = await save(draft)
                            isSaving = false
                        }
                    } label: {
                        if isSaving { ProgressView().controlSize(.small) } else { Text("Save") }
                    }
                    .fontWeight(.bold)
                    .disabled(isSaving || draft.productionBranch.trimmed.isEmpty)
                }
            }
        }
        .interactiveDismissDisabled(isSaving)
    }

    private func editorSection<Content: View>(
        _ title: String,
        icon: String,
        @ViewBuilder content: () -> Content
    ) -> some View {
        CloudflareGroup(title: title) {
            content()
        }
    }

    private func editorField(_ title: String, text: Binding<String>, icon: String) -> some View {
        HStack(spacing: 10) {
            Image(systemName: icon)
                .font(.footnote.weight(.semibold))
                .foregroundStyle(AppTheme.textSecondary)
                .frame(width: 18)
            TextField(title, text: text, axis: .vertical)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(AppTheme.textPrimary)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .lineLimit(1...3)
        }
        .padding(14)
    }
}

private extension View {
    func editorToggleStyle() -> some View {
        font(.footnote.weight(.semibold))
            .foregroundStyle(AppTheme.textPrimary)
            .tint(AppTheme.lineHosting)
            .padding(14)
    }
}

// MARK: - Domain sheets

private struct CloudflarePagesAddDomainSheet: View {
    @Environment(\.dismiss) private var dismiss
    @State private var domain = ""
    @State private var isAdding = false
    @State private var errorMessage: String?
    let add: (String) async -> String?

    var body: some View {
        NavigationStack {
            ZStack {
                AppTheme.canvas.ignoresSafeArea()
                VStack(alignment: .leading, spacing: 16) {
                    Label("Connect a hostname", systemImage: "globe.badge.chevron.backward")
                        .font(.title3)
                        .foregroundStyle(AppTheme.textPrimary)
                    Text("Cloudflare will check DNS ownership, validate the hostname and provision its certificate.")
                        .font(.footnote)
                        .foregroundStyle(AppTheme.textSecondary)
                        .fixedSize(horizontal: false, vertical: true)

                    TextField("www.example.com", text: $domain)
                        .font(.mono(weight: .semibold))
                        .foregroundStyle(AppTheme.textPrimary)
                        .textInputAutocapitalization(.never)
                        .keyboardType(.URL)
                        .autocorrectionDisabled()
                        .padding(14)
                        .background(AppTheme.divider)
                        .clipShape(RoundedRectangle(cornerRadius: 13, style: .continuous))

                    if let errorMessage {
                        CloudflareActionResultBanner(message: errorMessage, isError: true)
                    }

                    Button {
                        isAdding = true
                        Task {
                            errorMessage = await add(domain)
                            isAdding = false
                        }
                    } label: {
                        HStack {
                            if isAdding { ProgressView().tint(AppTheme.onSignal) }
                            Text(isAdding ? "Adding domain…" : "Add domain")
                        }
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(AppTheme.onSignal)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 13)
                        .background(AppTheme.lineHosting)
                        .clipShape(RoundedRectangle(cornerRadius: 13, style: .continuous))
                    }
                    .buttonStyle(PressScaleButtonStyle())
                    .disabled(isAdding || domain.trimmed.isEmpty)

                    Spacer()
                }
                .padding(20)
            }
            .navigationTitle("Custom domain")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }.disabled(isAdding)
                }
            }
        }
        .interactiveDismissDisabled(isAdding)
    }
}

@Observable
@MainActor
private final class CloudflarePagesDomainDetailViewModel {
    private struct CacheEntry {
        let domain: CloudflarePagesCustomDomain
        let updatedAt: Date
    }

    @ResettableMemoryCache private static var cache: [String: CacheEntry] = [:]
    private static let cacheLifetime: TimeInterval = 120

    let api: CloudflareAPI
    let accountID: String
    let projectName: String
    let domain: CloudflarePagesCustomDomain

    var detail: CloudflarePagesCustomDomain?
    var error: String?
    var isRefreshing = false
    private var loadGeneration = 0

    var current: CloudflarePagesCustomDomain { detail ?? domain }

    init(api: CloudflareAPI, accountID: String, projectName: String, domain: CloudflarePagesCustomDomain) {
        self.api = api
        self.accountID = accountID
        self.projectName = projectName
        self.domain = domain

        if let cached = Self.cache[Self.cacheKey(
            api: api,
            accountID: accountID,
            projectName: projectName,
            domainName: domain.name
        )] {
            detail = cached.domain
        }
    }

    func load(forceRefresh: Bool = false) async {
        let key = Self.cacheKey(
            api: api,
            accountID: accountID,
            projectName: projectName,
            domainName: domain.name
        )
        if let cached = Self.cache[key] {
            detail = cached.domain
            if !forceRefresh, Date.now.timeIntervalSince(cached.updatedAt) < Self.cacheLifetime {
                return
            }
        }

        guard !isRefreshing else { return }
        loadGeneration += 1
        let generation = loadGeneration
        isRefreshing = true
        error = nil
        defer {
            if generation == loadGeneration { isRefreshing = false }
        }

        do {
            let refreshed = try await api.pagesOperationsFetchDomain(
                accountID: accountID,
                projectName: projectName,
                domainName: domain.name
            )
            guard !Task.isCancelled, generation == loadGeneration else { return }
            detail = refreshed
            Self.cache[key] = CacheEntry(domain: refreshed, updatedAt: .now)
        } catch is CancellationError {
            return
        } catch {
            guard generation == loadGeneration else { return }
            self.error = error.localizedDescription
        }
    }

    private static func cacheKey(
        api: CloudflareAPI,
        accountID: String,
        projectName: String,
        domainName: String
    ) -> String {
        "\(api.cacheScope)|\(accountID)|pages-domain|\(projectName)|\(domainName.lowercased())"
    }
}

private struct CloudflarePagesDomainDetailSheet: View {
    @State private var viewModel: CloudflarePagesDomainDetailViewModel

    init(api: CloudflareAPI, accountID: String, projectName: String, domain: CloudflarePagesCustomDomain) {
        _viewModel = State(
            wrappedValue: CloudflarePagesDomainDetailViewModel(
                api: api,
                accountID: accountID,
                projectName: projectName,
                domain: domain
            )
        )
    }

    var body: some View {
        NavigationStack {
            ZStack {
                AppTheme.canvas.ignoresSafeArea()
                ScrollView {
                    let current = viewModel.current
                    VStack(spacing: 16) {
                        domainHero(current)
                        if let error = viewModel.error {
                            CloudflareActionResultBanner(message: error, isError: true)
                        }
                        domainMetadata(current)
                        validationPanel(current)
                    }
                    .padding()
                }
                .refreshable { await viewModel.load(forceRefresh: true) }
            }
            .navigationTitle(viewModel.domain.name)
            .navigationBarTitleDisplayMode(.inline)
            .task { await viewModel.load() }
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        Task { await viewModel.load(forceRefresh: true) }
                    } label: {
                        if viewModel.isRefreshing {
                            ProgressView().controlSize(.small)
                        } else {
                            Image(systemName: "arrow.clockwise")
                        }
                    }
                    .disabled(viewModel.isRefreshing)
                    .accessibilityLabel("Refresh custom domain")
                }
            }
        }
    }

    private func domainHero(_ current: CloudflarePagesCustomDomain) -> some View {
        HStack(spacing: 13) {
            Image(systemName: current.isActive ? "checkmark.seal.fill" : "globe.badge.chevron.backward")
                .font(.title3)
                .foregroundStyle(current.isActive ? CloudflareStyle.green : AppTheme.lineHosting)
                .frame(width: 28, height: 46)
            VStack(alignment: .leading, spacing: 4) {
                Text(current.name)
                    .font(.title3)
                    .foregroundStyle(AppTheme.textPrimary)
                Text((current.status ?? "unknown").capitalized)
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(AppTheme.textSecondary)
            }
            Spacer()
        }
        .padding(16)
        .appSurface()
    }

    private func domainMetadata(_ current: CloudflarePagesCustomDomain) -> some View {
        CloudflareGroup(title: "Domain") {
            CloudflareDetailRow(icon: "number", title: "Domain ID", value: current.domainID ?? current.id)
            CloudflareDetailRow(icon: "number", title: "Zone tag", value: current.zoneTag ?? "Not linked")
            CloudflareDetailRow(icon: "checkmark.shield.fill", title: "Certificate authority", value: current.certificateAuthority?.replacingOccurrences(of: "_", with: " ").capitalized ?? "Pending")
            CloudflareDetailRow(icon: "calendar", title: "Created", value: current.createdDate?.formatted(date: .abbreviated, time: .shortened) ?? "Not available")
        }
    }

    private func validationPanel(_ current: CloudflarePagesCustomDomain) -> some View {
        CloudflareGroup(title: "Validation") {
            CloudflareDetailRow(icon: "network", title: "Method", value: current.validationData?.method?.sentenceCased ?? "Not assigned")
            CloudflareDetailRow(icon: "checkmark.circle", title: "Validation status", value: current.validationData?.status?.capitalized ?? "Pending")
            CloudflareDetailRow(icon: "checkmark.seal", title: "Verification status", value: current.verificationData?.status?.capitalized ?? "Pending")
            if let txtName = current.validationData?.txtName {
                CloudflareDetailRow(icon: "text.quote", title: "TXT name", value: txtName)
            }
            if let txtValue = current.validationData?.txtValue {
                CloudflareDetailRow(icon: "textformat.abc", title: "TXT value", value: txtValue)
            }
            if let message = current.validationData?.errorMessage ?? current.verificationData?.errorMessage {
                CloudflareDetailRow(icon: "exclamationmark.triangle.fill", title: "Cloudflare message", value: message, valueColor: CloudflareStyle.red)
            }
        }
    }
}

private enum CloudflarePagesOperationsPendingAction: Identifiable {
    case purgeCache
    case deleteDomain(CloudflarePagesCustomDomain)
    case deleteProject(String)

    var id: String {
        switch self {
        case .purgeCache: "purge-cache"
        case .deleteDomain(let domain): "delete-domain-\(domain.id)"
        case .deleteProject(let name): "delete-project-\(name)"
        }
    }

    var title: String {
        switch self {
        case .purgeCache: "Purge the build cache?"
        case .deleteDomain(let domain): "Remove \(domain.name)?"
        case .deleteProject: "Delete this Pages project?"
        }
    }

    var message: String {
        switch self {
        case .purgeCache:
            "The next build will recreate every cached dependency and artifact. Existing deployments stay online."
        case .deleteDomain(let domain):
            "Cloudflare will detach \(domain.name) and stop serving it from this project."
        case .deleteProject(let name):
            "\(name), its deployments and Pages configuration will be permanently removed. This cannot be undone."
        }
    }

    var confirmTitle: String {
        switch self {
        case .purgeCache: "Purge Cache"
        case .deleteDomain: "Remove Domain"
        case .deleteProject: "Delete Project"
        }
    }

    var role: ButtonRole? {
        switch self {
        case .purgeCache: nil
        case .deleteDomain, .deleteProject: .destructive
        }
    }
}

private extension String {
    nonisolated var trimmed: String { trimmingCharacters(in: .whitespacesAndNewlines) }
    nonisolated var nilIfEmpty: String? { isEmpty ? nil : self }
}
