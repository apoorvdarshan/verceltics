import SwiftUI

@Observable
@MainActor
final class CloudflareFullAPICatalogViewModel {
    var catalog: CloudflareOpenAPICatalog?
    var tags: [CloudflareAPITagSummary] = []
    var isLoading = true
    var error: String?

    func load() async {
        guard catalog == nil else { return }
        isLoading = true
        error = nil
        do {
            let catalog = try await CloudflareOpenAPICatalogStore.shared.load()
            self.catalog = catalog
            let grouped = Dictionary(grouping: catalog.operations, by: \.primaryTag)
            tags = grouped.map { tag, operations in
                CloudflareAPITagSummary(
                    name: tag,
                    operationCount: operations.count,
                    writeCount: operations.count(where: \.isMutation)
                )
            }
            .sorted {
                if $0.operationCount == $1.operationCount {
                    return $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending
                }
                return $0.operationCount > $1.operationCount
            }
        } catch {
            self.error = error.localizedDescription
        }
        isLoading = false
    }
}

nonisolated struct CloudflareAPITagSummary: Identifiable, Sendable {
    let name: String
    let operationCount: Int
    let writeCount: Int
    var id: String { name }
}

private enum CloudflareOperationFilter: String, CaseIterable, Identifiable {
    case all = "All"
    case read = "Read"
    case write = "Write"
    var id: Self { self }

    func includes(_ operation: CloudflareOpenAPIOperation) -> Bool {
        switch self {
        case .all: true
        case .read: !operation.isMutation
        case .write: operation.isMutation
        }
    }
}

struct CloudflareFullAPICatalogView: View {
    let api: CloudflareAPI
    let accountID: String
    let zones: [CloudflareZone]
    let authenticationMode: CloudflareAuthenticationMode

    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @State private var viewModel = CloudflareFullAPICatalogViewModel()
    @State private var searchText = ""
    @State private var filter: CloudflareOperationFilter = .all

    private var searchResults: [CloudflareOpenAPIOperation] {
        guard let catalog = viewModel.catalog, !searchText.isEmpty else { return [] }
        return catalog.operations.filter { filter.includes($0) && $0.matches(searchText) }
    }

    private var visibleTags: [CloudflareAPITagSummary] {
        guard searchText.isEmpty else { return [] }
        return switch filter {
        case .all: viewModel.tags
        case .read: viewModel.tags.filter { $0.operationCount > $0.writeCount }
        case .write: viewModel.tags.filter { $0.writeCount > 0 }
        }
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()
            if viewModel.isLoading {
                CloudflareLoadingView()
            } else if let error = viewModel.error {
                CloudflareErrorView(message: error) { Task { await viewModel.load() } }
            } else {
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 28) {
                        catalogHeader
                        filterRail
                        if searchText.isEmpty {
                            tagDirectory
                        } else {
                            searchDirectory
                        }
                    }
                    .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
                    .padding(.top, 2)
                    .padding(.bottom, 32)
                    .frame(maxWidth: horizontalSizeClass == .regular ? 980 : .infinity)
                    .frame(maxWidth: .infinity)
                }
            }
        }
        .navigationTitle("Full API")
        .navigationBarTitleDisplayMode(.large)
        .searchable(text: $searchText, prompt: "Search official operations")
        .task { await viewModel.load() }
        .tint(AppTheme.lineHosting)
    }

    @ViewBuilder
    private var catalogHeader: some View {
        if let catalog = viewModel.catalog {
            CloudflareDetailHeader(
                subtitle: "From Cloudflare’s OpenAPI \(catalog.openAPIVersion) schema",
                metrics: [
                    LineMetric(title: "Operations", value: catalog.operationCount.formatted(), color: AppTheme.lineHosting),
                    LineMetric(title: "Products", value: catalog.tagCount.formatted(), color: AppTheme.lineRegistrars),
                    LineMetric(title: "Paths", value: Set(catalog.operations.map(\.path)).count.formatted(), color: AppTheme.lineSites),
                ]
            )
        }
    }


    private var filterRail: some View {
        Picker("Operations", selection: $filter) {
            ForEach(CloudflareOperationFilter.allCases) { item in
                Text(item.rawValue).tag(item)
            }
        }
        .pickerStyle(.segmented)
        .controlSize(.large)
    }

    private var tagDirectory: some View {
        CloudflareGroup(title: "Products", count: visibleTags.count) {
            if visibleTags.isEmpty {
                AppEmptyState(
                    icon: "line.3.horizontal.decrease.circle",
                    title: "No product groups",
                    message: "No Cloudflare product groups match this read/write filter."
                )
                .frame(maxWidth: .infinity)
            } else {
                ForEach(Array(visibleTags.enumerated()), id: \.element.id) { index, tag in
                    NavigationLink {
                        if let catalog = viewModel.catalog {
                            CloudflareAPITagView(
                                api: api,
                                accountID: accountID,
                                zones: zones,
                                authenticationMode: authenticationMode,
                                tag: tag.name,
                                operations: catalog.operations.filter { $0.primaryTag == tag.name }
                            )
                        }
                    } label: {
                        HStack(spacing: 12) {
                            VStack(alignment: .leading, spacing: 3) {
                                Text(tag.name)
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(AppTheme.textPrimary)
                                Text("\(tag.operationCount) operations, \(tag.writeCount) writes")
                                    .font(.caption)
                                    .foregroundStyle(AppTheme.textSecondary)
                            }
                            Spacer()
                            Image(systemName: "chevron.right")
                                .font(.caption.weight(.semibold))
                                .foregroundStyle(AppTheme.textSecondary)
                        }
                        .padding(.horizontal, 18)
                        .padding(.vertical, 12)
                        .frame(minHeight: 60)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    if index < visibleTags.count - 1 {
                        AppInsetDivider(leading: 18)
                    }
                }
            }
        }
    }

    @ViewBuilder
    private var searchDirectory: some View {
        if searchResults.isEmpty {
            CloudflareEmptySection(
                icon: "magnifyingglass",
                title: "No API operations found",
                message: "Search by product, endpoint, permission, method or path."
            )
            .appSurface()
        } else {
            CloudflareGroup(title: "Matches", count: searchResults.count) {
                ForEach(Array(searchResults.enumerated()), id: \.element.id) { index, operation in
                    endpointLink(operation)
                    if index < searchResults.count - 1 {
                        AppInsetDivider(leading: 18)
                    }
                }
            }
        }
    }

    private func endpointLink(_ operation: CloudflareOpenAPIOperation) -> some View {
        NavigationLink {
            CloudflareGeneratedOperationView(
                api: api,
                accountID: accountID,
                zones: zones,
                authenticationMode: authenticationMode,
                operation: operation
            )
        } label: {
            CloudflareOpenAPIOperationRow(operation: operation)
        }
        .buttonStyle(.plain)
    }
}

private struct CloudflareAPITagView: View {
    let api: CloudflareAPI
    let accountID: String
    let zones: [CloudflareZone]
    let authenticationMode: CloudflareAuthenticationMode
    let tag: String
    let operations: [CloudflareOpenAPIOperation]

    @State private var searchText = ""
    @State private var filter: CloudflareOperationFilter = .all

    private var visibleOperations: [CloudflareOpenAPIOperation] {
        operations.filter { filter.includes($0) && $0.matches(searchText) }
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()
            ScrollView {
                Group {
                    if visibleOperations.isEmpty {
                        AppEmptyState(
                            icon: "magnifyingglass",
                            title: "No operations found",
                            message: "Adjust the search or read/write filter for this product group."
                        )
                        .frame(maxWidth: .infinity)
                    } else {
                        LazyVStack(spacing: 0) {
                            ForEach(Array(visibleOperations.enumerated()), id: \.element.id) { index, operation in
                                NavigationLink {
                                    CloudflareGeneratedOperationView(
                                        api: api,
                                        accountID: accountID,
                                        zones: zones,
                                        authenticationMode: authenticationMode,
                                        operation: operation
                                    )
                                } label: {
                                    CloudflareOpenAPIOperationRow(operation: operation)
                                }
                                .buttonStyle(.plain)
                                if index < visibleOperations.count - 1 {
                                    AppInsetDivider(leading: 18)
                                }
                            }
                        }
                        .appSurface()
                    }
                }
                .padding()
            }
        }
        .navigationTitle(tag)
        .navigationBarTitleDisplayMode(.inline)
        .searchable(text: $searchText, prompt: "Search \(operations.count) operations")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Menu(filter.rawValue) {
                    ForEach(CloudflareOperationFilter.allCases) { value in
                        Button(value.rawValue) { filter = value }
                    }
                }
                .font(.subheadline.weight(.semibold))
            }
        }
        .tint(AppTheme.lineHosting)
    }
}

private struct CloudflareOpenAPIOperationRow: View {
    let operation: CloudflareOpenAPIOperation

    var body: some View {
        HStack(spacing: 11) {
            Text(operation.method.rawValue)
                .font(.mono(weight: .semibold))
                .foregroundStyle(methodColor)
                .frame(width: 28, height: 32)
            VStack(alignment: .leading, spacing: 3) {
                Text(operation.summary)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(operation.deprecated ? AppTheme.textTertiary : AppTheme.textPrimary)
                    .lineLimit(2)
                Text(operation.path)
                    .font(.mono())
                    .foregroundStyle(AppTheme.textSecondary)
                    .lineLimit(1)
            }
            Spacer(minLength: 6)
            if operation.deprecated {
                Text("OLD")
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(AppTheme.lineHosting)
            }
            Image(systemName: "chevron.right")
                .font(.caption.weight(.semibold))
                .foregroundStyle(AppTheme.textSecondary)
        }
        .padding(13)
        .frame(minHeight: 58)
        .contentShape(Rectangle())
    }

    private var methodColor: Color {
        switch operation.method {
        case .get: CloudflareStyle.green
        case .post: AppTheme.lineHosting
        case .put, .patch: AppTheme.lineHosting
        case .delete: CloudflareStyle.red
        }
    }
}

private struct CloudflareGeneratedOperationView: View {
    let api: CloudflareAPI
    let accountID: String
    let zones: [CloudflareZone]
    let authenticationMode: CloudflareAuthenticationMode
    let operation: CloudflareOpenAPIOperation

    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @State private var values: [String: String]
    @State private var bodyText: String
    @State private var contentType: String

    init(
        api: CloudflareAPI,
        accountID: String,
        zones: [CloudflareZone],
        authenticationMode: CloudflareAuthenticationMode,
        operation: CloudflareOpenAPIOperation
    ) {
        self.api = api
        self.accountID = accountID
        self.zones = zones
        self.authenticationMode = authenticationMode
        self.operation = operation
        var initialValues: [String: String] = [:]
        for parameter in operation.parameters {
            let lowercased = parameter.name.lowercased()
            if parameter.location == .path, lowercased.contains("account") {
                initialValues[parameter.id] = accountID
            } else if parameter.location == .path, lowercased.contains("zone"), let zoneID = zones.first?.id {
                initialValues[parameter.id] = zoneID
            } else {
                initialValues[parameter.id] = parameter.suggestedValue
            }
        }
        _values = State(initialValue: initialValues)
        _bodyText = State(initialValue: operation.bodyTemplate)
        _contentType = State(initialValue: operation.contentTypes.first ?? "application/json")
    }

    private var requestPreset: CloudflareAPIOperationPreset {
        let query = operation.parameters
            .filter { $0.location == .query && !(values[$0.id] ?? "").isEmpty }
            .map { "\($0.name)=\(values[$0.id] ?? "")" }
            .joined(separator: "\n")
        let headers = operation.parameters
            .filter { $0.location == .header && !(values[$0.id] ?? "").isEmpty }
            .map { "\($0.name): \(values[$0.id] ?? "")" }
            .joined(separator: "\n")
        var path = operation.path
        for parameter in operation.parameters where parameter.location == .path {
            let rawValue = values[parameter.id] ?? ""
            let value = rawValue.isEmpty ? parameter.name.uppercased() : pathEncoded(rawValue)
            path = path.replacingOccurrences(of: "{\(parameter.name)}", with: value)
        }
        return .init(
            id: operation.id,
            title: operation.summary,
            summary: operation.description.isEmpty ? operation.path : operation.description,
            method: operation.method,
            path: path,
            query: query,
            headers: headers,
            body: bodyText,
            contentType: contentType,
            multipartFields: operation.multipartFields
        )
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 28) {
                    operationHeader
                    if !credentialIsSupported { credentialWarning }
                    if !operation.permissions.isEmpty { permissionPanel }
                    parameterPanel
                    if !operation.contentTypes.isEmpty { requestBodyPanel }
                    NavigationLink {
                        CloudflareAPIExplorerView(api: api, accountID: accountID, preset: requestPreset)
                    } label: {
                        Text("Review and execute request")
                    }
                    .buttonStyle(AppPrimaryButtonStyle())
                    .disabled(!credentialIsSupported)
                }
                .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
                .padding(.top, 2)
                .padding(.bottom, 32)
                .frame(maxWidth: horizontalSizeClass == .regular ? 860 : .infinity)
                .frame(maxWidth: .infinity)
            }
        }
        .navigationTitle(operation.summary)
        .navigationBarTitleDisplayMode(.inline)
        .tint(AppTheme.lineHosting)
    }

    private var operationHeader: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text(operation.method.rawValue)
                    .font(.mono(weight: .semibold))
                    .foregroundStyle(AppTheme.lineHosting)
                Text(operation.primaryTag)
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(AppTheme.textSecondary)
                Spacer()
                if operation.deprecated {
                    CloudflareStatusPill(text: "Deprecated", color: AppTheme.lineHosting)
                }
            }
            Text(operation.summary)
                .font(.title3)
                .foregroundStyle(AppTheme.textPrimary)
            Text(operation.path)
                .font(.mono(weight: .semibold))
                .foregroundStyle(AppTheme.textSecondary)
                .textSelection(.enabled)
            if !operation.description.isEmpty {
                Text(operation.description)
                    .font(.footnote)
                    .foregroundStyle(AppTheme.textSecondary)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .padding(17)
        .appSurface()
    }

    private var permissionPanel: some View {
        VStack(alignment: .leading, spacing: 9) {
            Text("Required token permissions")
                .font(.caption.weight(.semibold))
                .foregroundStyle(AppTheme.textSecondary)
            ForEach(operation.permissions, id: \.self) { permission in
                Label(permission, systemImage: "key.fill")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(AppTheme.textSecondary)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(15)
        .appSurface()
    }

    private var credentialIsSupported: Bool {
        switch authenticationMode {
        case .globalAPIKey: operation.supportsGlobalKey
        case .apiToken: operation.supportsAPIToken
        }
    }

    private var credentialWarning: some View {
        CloudflareActionResultBanner(
            message: authenticationMode == .globalAPIKey
                ? "Cloudflare’s schema marks this endpoint as API-token only. Add a scoped token with the permissions shown below."
                : "Cloudflare’s schema does not list API-token authentication for this endpoint. Switch to a Global API Key account.",
            isError: true
        )
    }

    @ViewBuilder
    private var parameterPanel: some View {
        if !operation.parameters.isEmpty {
            CloudflareGroup(title: "Parameters", count: operation.parameters.count) {
                ForEach(Array(operation.parameters.enumerated()), id: \.element.id) { index, parameter in
                    parameterEditor(parameter)
                    if index < operation.parameters.count - 1 {
                        Divider().overlay(AppTheme.divider).padding(.leading, 16)
                    }
                }
            }
        }
    }

    private func parameterEditor(_ parameter: CloudflareOpenAPIParameter) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 7) {
                Text(parameter.location.rawValue)
                    .font(.mono(size: 12, weight: .semibold))
                    .foregroundStyle(AppTheme.lineHosting)
                Text(parameter.name)
                    .font(.mono(weight: .semibold))
                    .foregroundStyle(AppTheme.textSecondary)
                if parameter.required {
                    Text("Required")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(CloudflareStyle.red.opacity(0.8))
                }
                Spacer()
                Text(parameter.format ?? parameter.type ?? "value")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(AppTheme.textSecondary)
            }
            if let values = parameter.enumValues, !values.isEmpty {
                Menu {
                    ForEach(values.map(\.catalogText), id: \.self) { value in
                        Button(value) { self.values[parameter.id] = value }
                    }
                } label: {
                    parameterField(parameter)
                }
            } else {
                parameterField(parameter)
            }
            if !parameter.description.isEmpty {
                Text(parameter.description)
                    .font(.caption)
                    .foregroundStyle(AppTheme.textSecondary)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .padding(14)
    }

    private func parameterField(_ parameter: CloudflareOpenAPIParameter) -> some View {
        TextField(parameter.required ? "Required value" : "Optional", text: valueBinding(parameter.id))
            .font(.mono())
            .textInputAutocapitalization(.never)
            .autocorrectionDisabled()
            .padding(11)
            .background(AppTheme.surfaceRaised, in: RoundedRectangle(cornerRadius: 9))
    }

    private var requestBodyPanel: some View {
        CloudflareGroup(title: "Request body") {
            VStack(alignment: .leading, spacing: 11) {
                Picker("Content type", selection: $contentType) {
                    ForEach(operation.contentTypes, id: \.self) { Text($0).tag($0) }
                }
                .pickerStyle(.menu)
                .font(.footnote.weight(.semibold))

                if operation.isMultipart {
                    Text("The API Explorer includes a multipart composer for these \(operation.multipartFields.count) schema fields, including files.")
                        .font(.footnote)
                        .foregroundStyle(AppTheme.textSecondary)
                    ForEach(operation.multipartFields) { field in
                        HStack {
                            Image(systemName: field.isFile ? "doc.badge.plus" : "text.cursor")
                                .foregroundStyle(AppTheme.lineHosting)
                            Text(field.name)
                                .font(.mono(weight: .semibold))
                                .foregroundStyle(AppTheme.textSecondary)
                            Spacer()
                            Text(field.required ? "Required" : (field.format ?? field.type ?? "Field"))
                                .font(.caption.weight(.semibold))
                                .foregroundStyle(AppTheme.textSecondary)
                        }
                    }
                } else {
                    TextEditor(text: $bodyText)
                        .font(.mono())
                        .foregroundStyle(AppTheme.textPrimary)
                        .scrollContentBackground(.hidden)
                        .frame(minHeight: 180)
                        .padding(8)
                        .background(AppTheme.surfaceRaised, in: RoundedRectangle(cornerRadius: 10))
                }
            }
            .padding(14)
        }
    }

    private func valueBinding(_ id: String) -> Binding<String> {
        Binding(get: { values[id] ?? "" }, set: { values[id] = $0 })
    }

    private func pathEncoded(_ value: String) -> String {
        var allowed = CharacterSet.urlPathAllowed
        allowed.remove(charactersIn: "/?#")
        return value.addingPercentEncoding(withAllowedCharacters: allowed) ?? value
    }
}
