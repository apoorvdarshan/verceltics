import SwiftUI

@Observable
@MainActor
final class CloudflareR2BucketViewModel {
    private struct CacheEntry {
        let bucket: CloudflareR2Bucket
        let updatedAt: Date
    }

    @ResettableMemoryCache private static var bucketCache: [String: CacheEntry] = [:]
    private static let cacheLifetime: TimeInterval = 180

    let api: CloudflareAPI
    let accountID: String
    let bucketName: String
    let jurisdiction: String?

    var bucket: CloudflareR2Bucket
    var isLoading = false
    var isRefreshing = false
    var isDeleting = false
    var didDelete = false
    var actionMessage: String?
    var actionFailed = false
    private var hasLoadedSnapshot = true
    private var loadGeneration = 0

    private var cacheKey: String { "\(api.cacheScope)|\(accountID)|\(bucketName)|\(jurisdiction ?? "")" }

    init(api: CloudflareAPI, accountID: String, bucket: CloudflareR2Bucket) {
        self.api = api
        self.accountID = accountID
        bucketName = bucket.name
        jurisdiction = bucket.jurisdiction
        let key = "\(api.cacheScope)|\(accountID)|\(bucket.name)|\(bucket.jurisdiction ?? "")"
        self.bucket = Self.bucketCache[key]?.bucket ?? bucket
    }

    func load(forceRefresh: Bool = false) async {
        if let cached = Self.bucketCache[cacheKey] {
            bucket = cached.bucket
            hasLoadedSnapshot = true
            isLoading = false
            if !forceRefresh,
               Date.now.timeIntervalSince(cached.updatedAt) < Self.cacheLifetime {
                return
            }
        }
        guard !isRefreshing else { return }

        loadGeneration += 1
        let generation = loadGeneration
        isLoading = !hasLoadedSnapshot
        isRefreshing = hasLoadedSnapshot
        defer {
            if generation == loadGeneration {
                isLoading = false
                isRefreshing = false
            }
        }
        do {
            let refreshed = try await api.fetchR2Bucket(
                accountID: accountID,
                bucketName: bucketName,
                jurisdiction: jurisdiction
            )
            guard generation == loadGeneration else { return }
            bucket = refreshed
            hasLoadedSnapshot = true
            updateCache()
        } catch is CancellationError {
            // Navigation can cancel an in-flight request; retain prior state.
        } catch let urlError as URLError where urlError.code == .cancelled {
            // Navigation can cancel an in-flight request; retain prior state.
        } catch {
            actionMessage = error.localizedDescription
            actionFailed = true
        }
    }

    func delete() async {
        cancelLoad()
        isDeleting = true
        defer { isDeleting = false }
        do {
            try await api.deleteR2Bucket(
                accountID: accountID,
                bucketName: bucketName,
                jurisdiction: jurisdiction,
                confirmation: CloudflareMutationConfirmation(confirmingResourceID: bucketName)
            )
            didDelete = true
            Self.bucketCache[cacheKey] = nil
        } catch {
            actionMessage = error.localizedDescription
            actionFailed = true
        }
    }

    private func updateCache() {
        Self.bucketCache[cacheKey] = CacheEntry(bucket: bucket, updatedAt: .now)
    }

    private func cancelLoad() {
        guard isLoading || isRefreshing else { return }
        loadGeneration += 1
        isLoading = false
        isRefreshing = false
    }
}

struct CloudflareR2BucketView: View {
    let api: CloudflareAPI
    let accountID: String
    let onChange: (CloudflareR2Bucket?) -> Void

    @Environment(ProActions.self) private var pro
    @Environment(\.dismiss) private var dismiss
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @Environment(\.scenePhase) private var scenePhase
    @State private var viewModel: CloudflareR2BucketViewModel
    @State private var isConfirmingDelete = false

    init(
        api: CloudflareAPI,
        accountID: String,
        bucket: CloudflareR2Bucket,
        onChange: @escaping (CloudflareR2Bucket?) -> Void = { _ in }
    ) {
        self.api = api
        self.accountID = accountID
        self.onChange = onChange
        _viewModel = State(wrappedValue: CloudflareR2BucketViewModel(api: api, accountID: accountID, bucket: bucket))
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()

            ScrollView {
                VStack(alignment: .leading, spacing: 28) {
                    header
                    metadata
                    CloudflareWriteNotice()

                    if let message = viewModel.actionMessage {
                        CloudflareActionResultBanner(message: message, isError: viewModel.actionFailed)
                    }

                    objectOperations
                    dangerZone
                }
                .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
                .padding(.top, 2)
                .padding(.bottom, 32)
                .frame(maxWidth: horizontalSizeClass == .regular ? 850 : .infinity)
                .frame(maxWidth: .infinity)
            }
        }
        .navigationTitle(viewModel.bucket.name)
        .navigationBarTitleDisplayMode(.large)
        .task { await viewModel.load() }
        .refreshable { await viewModel.load(forceRefresh: true) }
        .onChange(of: scenePhase) { _, phase in
            guard phase == .active else { return }
            Task { await viewModel.load() }
        }
        .onChange(of: viewModel.bucket) { _, bucket in onChange(bucket) }
        .onChange(of: viewModel.didDelete) { _, deleted in
            if deleted {
                onChange(nil)
                dismiss()
            }
        }
        .confirmationDialog("Delete this R2 bucket?", isPresented: $isConfirmingDelete, titleVisibility: .visible) {
            Button("Delete Bucket", role: .destructive) { Task { await viewModel.delete() } }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Cloudflare only deletes an empty bucket. The bucket and all of its configuration will be permanently removed.")
        }
        .tint(AppTheme.lineHosting)
    }

    private var header: some View {
        CloudflareDetailHeader(subtitle: "R2 bucket", status: "Available") {
            if let dashboardURL = URL(
                string: "https://dash.cloudflare.com/\(accountID)/r2/\(viewModel.bucket.jurisdiction ?? "default")/buckets/\(viewModel.bucket.name)"
            ) {
                Button("Open in Cloudflare") { UIApplication.shared.open(dashboardURL) }
            }
        }
    }

    private var metadata: some View {
        CloudflareGroup(title: "Details") {
            CloudflareDetailRow(icon: "shippingbox", title: "Name", value: viewModel.bucket.name)
            CloudflareDetailRow(
                icon: "globe",
                title: "Jurisdiction",
                value: viewModel.bucket.jurisdiction?.sentenceCased ?? "Default"
            )
            CloudflareDetailRow(
                icon: "mappin.and.ellipse",
                title: "Location",
                value: viewModel.bucket.location?.sentenceCased ?? "Automatic"
            )
            CloudflareDetailRow(
                icon: "archivebox.fill",
                title: "Default storage class",
                value: storageClassLabel(viewModel.bucket.storageClass)
            )
            if let date = viewModel.bucket.createdDate {
                CloudflareDetailRow(
                    icon: "calendar",
                    title: "Created",
                    value: date.formatted(date: .abbreviated, time: .shortened)
                )
            }
        }
    }

    private var objectOperations: some View {
        CloudflareGroup(title: "Objects and settings") {
            ForEach(Array(r2Operations.enumerated()), id: \.element.id) { index, operation in
                NavigationLink {
                    CloudflareAPIExplorerView(api: api, accountID: accountID, preset: operation)
                } label: {
                    HStack(spacing: 12) {
                        Text(operation.method.rawValue)
                            .font(.mono(size: 12, weight: .semibold))
                            .foregroundStyle(AppTheme.lineHosting)
                            .frame(width: 58, alignment: .leading)
                        VStack(alignment: .leading, spacing: 3) {
                            Text(operation.title)
                                .font(.subheadline.weight(.semibold))
                                .foregroundStyle(AppTheme.textPrimary)
                            Text(operation.summary)
                                .font(.caption)
                                .foregroundStyle(AppTheme.textSecondary)
                                .lineLimit(2)
                        }
                        Spacer()
                        Image(systemName: "chevron.right")
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(AppTheme.textSecondary)
                    }
                    .padding(14)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                if index < r2Operations.count - 1 {
                    Divider().overlay(AppTheme.divider).padding(.leading, 64)
                }
            }
        }
    }

    private var r2Operations: [CloudflareAPIOperationPreset] {
        let bucketPath = "/accounts/\(accountID)/r2/buckets/\(viewModel.bucket.name)"
        return [
            .init(id: "objects", title: "List objects", summary: "Browse object names, sizes, checksums and metadata.", method: .get, path: "\(bucketPath)/objects", query: "per_page=100", requiresAPIToken: true),
            .init(id: "object-get", title: "Download object", summary: "Replace OBJECT_KEY, then receive the raw object response.", method: .get, path: "\(bucketPath)/objects/OBJECT_KEY", requiresAPIToken: true),
            .init(id: "object-put", title: "Upload object", summary: "Replace OBJECT_KEY and import a raw body file as Base64.", method: .put, path: "\(bucketPath)/objects/OBJECT_KEY", contentType: "application/octet-stream", requiresAPIToken: true),
            .init(id: "object-delete", title: "Delete object", summary: "Replace OBJECT_KEY and confirm permanent deletion.", method: .delete, path: "\(bucketPath)/objects/OBJECT_KEY", requiresAPIToken: true),
            .init(id: "cors", title: "CORS rules", summary: "Read or switch to PUT to replace browser-access rules.", method: .get, path: "\(bucketPath)/cors", requiresAPIToken: true),
            .init(id: "domains", title: "Custom domains", summary: "Read domains attached to this bucket.", method: .get, path: "\(bucketPath)/domains/custom", requiresAPIToken: true),
            .init(id: "lifecycle", title: "Lifecycle rules", summary: "Read or switch to PUT to replace expiration and transition rules.", method: .get, path: "\(bucketPath)/lifecycle", requiresAPIToken: true)
        ]
    }

    private var dangerZone: some View {
        CloudflareGroup(title: "Danger zone") {
            HStack(alignment: .top, spacing: 12) {
                VStack(alignment: .leading, spacing: 3) {
                    Text("Delete bucket")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(AppTheme.textPrimary)
                    Text("The bucket must be empty before Cloudflare will delete it.")
                        .font(.footnote)
                        .foregroundStyle(AppTheme.textSecondary)
                }
                Spacer(minLength: 8)
                CloudflareActionButton(
                    title: "Delete",
                    icon: "trash.fill",
                    role: .destructive,
                    isWorking: viewModel.isDeleting,
                    action: { pro.require { isConfirmingDelete = true } }
                )
            }
            .padding(16)
        }
    }

    private func storageClassLabel(_ value: String?) -> String {
        switch value {
        case "InfrequentAccess": "Infrequent Access"
        case let value?: value
        case nil: "Standard"
        }
    }
}
