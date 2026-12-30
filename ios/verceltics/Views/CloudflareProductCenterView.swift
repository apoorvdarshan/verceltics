import SwiftUI

struct CloudflareProductCenterView: View {
    let api: CloudflareAPI
    let accountID: String
    let accountName: String
    let zones: [CloudflareZone]
    let authenticationMode: CloudflareAuthenticationMode

    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @State private var searchText = ""
    @State private var selectedZoneID: String?

    init(
        api: CloudflareAPI,
        accountID: String,
        accountName: String,
        zones: [CloudflareZone],
        authenticationMode: CloudflareAuthenticationMode
    ) {
        self.api = api
        self.accountID = accountID
        self.accountName = accountName
        self.zones = zones
        self.authenticationMode = authenticationMode
        _selectedZoneID = State(initialValue: zones.first?.id)
    }

    private var selectedZone: CloudflareZone? {
        zones.first { $0.id == selectedZoneID }
    }

    private var filteredProducts: [CloudflareProductDefinition] {
        guard !searchText.isEmpty else { return CloudflareProductCatalog.products }
        return CloudflareProductCatalog.products.compactMap { product in
            let productMatches = product.title.localizedCaseInsensitiveContains(searchText)
                || product.summary.localizedCaseInsensitiveContains(searchText)
            let operations = product.operations.filter {
                productMatches || $0.title.localizedCaseInsensitiveContains(searchText)
                    || $0.summary.localizedCaseInsensitiveContains(searchText)
            }
            guard !operations.isEmpty else { return nil }
            return .init(
                id: product.id,
                title: product.title,
                summary: product.summary,
                icon: product.icon,
                operations: operations
            )
        }
    }

    private var productColumns: [GridItem] {
        AppLayout.adaptiveColumns(
            for: horizontalSizeClass,
            regularMinimum: 400,
            regularMaximum: 520,
            spacing: 16
        )
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 28) {
                    commandHeader
                    contextPanel

                    if filteredProducts.isEmpty {
                        CloudflareEmptySection(
                            icon: "magnifyingglass",
                            title: "No operations found",
                            message: "Try a product name such as DNS, Workers, Images or Tunnel."
                        )
                        .appSurface()
                    } else {
                        LazyVGrid(columns: productColumns, alignment: .leading, spacing: 16) {
                            ForEach(filteredProducts) { product in
                                productPanel(product)
                            }
                        }
                    }
                }
                .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
                .padding(.top, 2)
                .padding(.bottom, 32)
                .appContentWidth(AppLayout.catalogMaxWidth, horizontalSizeClass: horizontalSizeClass)
            }
        }
        .navigationTitle("Product operations")
        .navigationBarTitleDisplayMode(.large)
        .searchable(text: $searchText, prompt: "Search products and operations")
        .tint(AppTheme.lineHosting)
    }

    private var commandHeader: some View {
        CloudflareDetailHeader(
            subtitle: accountName,
            status: authenticationMode == .apiToken ? "Scoped token" : "Global key",
            metrics: [
                LineMetric(title: "Products", value: CloudflareProductCatalog.products.count.formatted(), color: AppTheme.lineHosting),
                LineMetric(
                    title: "Operations",
                    value: CloudflareProductCatalog.products.reduce(0) { $0 + $1.operations.count }.formatted(),
                    color: AppTheme.lineRegistrars
                ),
                LineMetric(title: "Zones", value: zones.count.formatted(), color: AppTheme.lineSites),
            ]
        )
    }


    private var contextPanel: some View {
        AppSection(title: "Used in requests") {
            VStack(spacing: 0) {
                AppDetailRow(title: "Account ID", value: accountID)
                if zones.isEmpty {
                    AppInsetDivider(leading: 18)
                    AppDetailRow(title: "Zone", value: "None")
                }
            }
            .appSurface()

            if !zones.isEmpty {
                Menu {
                    ForEach(zones.sorted { $0.name < $1.name }) { zone in
                        Button(zone.name) { selectedZoneID = zone.id }
                    }
                } label: {
                    AppMenuLabel(title: selectedZone?.name ?? "Choose a zone")
                }
                .accessibilityLabel("Zone")
                .accessibilityValue(selectedZone?.name ?? "")
            }

            Text("Anything that changes data opens for editing first and asks you to confirm before it’s sent.")
                .font(.footnote)
                .foregroundStyle(AppTheme.textSecondary)
                .fixedSize(horizontal: false, vertical: true)
        }
    }


    private func productPanel(_ product: CloudflareProductDefinition) -> some View {
        CloudflareGroup(title: product.title, count: product.operations.count) {
            ForEach(Array(product.operations.enumerated()), id: \.element.id) { index, operation in
                operationRow(operation)
                if index < product.operations.count - 1 { AppInsetDivider(leading: 18) }
            }
        }
    }

    @ViewBuilder
    private func operationRow(_ operation: CloudflareAPIOperationPreset) -> some View {
        let locked = operation.requiresAPIToken && authenticationMode != .apiToken
        let resolved = operation.resolved(accountID: accountID, zoneID: selectedZoneID)

        if locked {
            operationLabel(operation, locked: true)
                .opacity(0.48)
        } else {
            NavigationLink {
                CloudflareAPIExplorerView(api: api, accountID: accountID, preset: resolved)
            } label: {
                operationLabel(operation, locked: false)
            }
            .buttonStyle(.plain)
        }
    }

    private func operationLabel(_ operation: CloudflareAPIOperationPreset, locked: Bool) -> some View {
        HStack(spacing: 11) {
            Text(operation.method.rawValue)
                .font(.mono(size: 12, weight: .semibold))
                .foregroundStyle(methodColor(operation.method))
                .frame(width: 46, alignment: .leading)

            VStack(alignment: .leading, spacing: 3) {
                Text(operation.title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(AppTheme.textPrimary)
                Text(locked ? "Scoped API token required" : operation.summary)
                    .font(.caption)
                    .foregroundStyle(locked ? AppTheme.textSecondary : AppTheme.textTertiary)
                    .lineLimit(2)
            }
            Spacer(minLength: 6)
            Image(systemName: locked ? "lock.fill" : "chevron.right")
                .font(.caption.weight(.semibold))
                .foregroundStyle(AppTheme.textSecondary)
        }
        .padding(.horizontal, 18)
        .padding(.vertical, 13)
        .contentShape(Rectangle())
    }

    private func methodColor(_ method: CloudflareHTTPMethod) -> Color {
        switch method {
        case .get: CloudflareStyle.green
        case .post: AppTheme.lineHosting
        case .put, .patch: AppTheme.lineHosting
        case .delete: CloudflareStyle.red
        }
    }
}
