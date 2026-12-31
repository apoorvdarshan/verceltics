import SwiftUI
import UniformTypeIdentifiers

private let cloudflareExplorerUploadLimit = 25 * 1_024 * 1_024

@Observable
@MainActor
final class CloudflareAPIExplorerViewModel {
    let api: CloudflareAPI

    var method: CloudflareHTTPMethod = .get
    var path = "/accounts"
    var queryText = ""
    var headerText = ""
    var requestBody = ""
    var contentType = "application/json"
    var bodyEncoding: CloudflareRequestBodyEncoding = .utf8
    var readOnlyGraphQL = false
    var response: CloudflareRawResponse?
    var elapsedMilliseconds: Int?
    var isExecuting = false
    var error: String?

    init(api: CloudflareAPI, preset: CloudflareAPIOperationPreset? = nil) {
        self.api = api
        if let preset {
            method = preset.method
            path = preset.path
            queryText = preset.query
            headerText = preset.headers
            requestBody = preset.body
            contentType = preset.contentType
            bodyEncoding = preset.bodyEncoding
            readOnlyGraphQL = preset.readOnlyGraphQL
        }
    }

    func execute(confirmed: Bool) async {
        isExecuting = true
        response = nil
        elapsedMilliseconds = nil
        error = nil
        let started = ContinuousClock.now

        do {
            let confirmation = method.isMutation && confirmed
                ? CloudflareMutationConfirmation(confirmingResourceID: path)
                : nil
            response = try await api.rawRequest(
                method: method,
                path: path,
                query: try parseQuery(),
                headers: try parseHeaders(),
                bodyText: method == .get ? nil : requestBody,
                contentType: method == .get ? nil : contentType,
                bodyEncoding: bodyEncoding,
                allowReadOnlyGraphQL: readOnlyGraphQL,
                confirmation: confirmation
            )
            let duration = ContinuousClock.now - started
            elapsedMilliseconds = Int(duration.components.seconds * 1_000) +
                Int(duration.components.attoseconds / 1_000_000_000_000_000)
        } catch {
            self.error = error.localizedDescription
        }

        isExecuting = false
    }

    func clearResponse() {
        response = nil
        elapsedMilliseconds = nil
        error = nil
    }

    private func parseQuery() throws -> [String: String] {
        let normalized = queryText.replacingOccurrences(of: "&", with: "\n")
        let lines = normalized
            .split(separator: "\n")
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }

        var result: [String: String] = [:]
        for line in lines {
            let components = line.split(separator: "=", maxSplits: 1, omittingEmptySubsequences: false)
            guard components.count == 2 else {
                throw CloudflareExplorerError.invalidQuery(line)
            }
            let key = String(components[0]).trimmingCharacters(in: .whitespacesAndNewlines)
            let value = String(components[1]).trimmingCharacters(in: .whitespacesAndNewlines)
            guard !key.isEmpty else { throw CloudflareExplorerError.invalidQuery(line) }
            result[key.removingPercentEncoding ?? key] = value.removingPercentEncoding ?? value
        }
        return result
    }

    private func parseHeaders() throws -> [String: String] {
        let lines = headerText
            .split(separator: "\n")
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
        var result: [String: String] = [:]
        for line in lines {
            let separator = line.firstIndex(of: ":") ?? line.firstIndex(of: "=")
            guard let separator else { throw CloudflareExplorerError.invalidHeader(line) }
            let name = String(line[..<separator]).trimmingCharacters(in: .whitespacesAndNewlines)
            let value = String(line[line.index(after: separator)...]).trimmingCharacters(in: .whitespacesAndNewlines)
            guard !name.isEmpty else { throw CloudflareExplorerError.invalidHeader(line) }
            result[name] = value
        }
        return result
    }
}

struct CloudflareAPIExplorerView: View {
    let api: CloudflareAPI
    let accountID: String?
    let preset: CloudflareAPIOperationPreset?

    @Environment(ProActions.self) private var pro
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @State private var viewModel: CloudflareAPIExplorerViewModel
    @State private var showingMutationConfirmation = false
    @State private var showingHeaders = false
    @State private var showingBodyFileImporter = false
    @State private var showingMultipartComposer = false
    @State private var copied = false

    init(
        api: CloudflareAPI,
        accountID: String? = nil,
        preset: CloudflareAPIOperationPreset? = nil
    ) {
        self.api = api
        self.accountID = accountID
        self.preset = preset
        _viewModel = State(wrappedValue: CloudflareAPIExplorerViewModel(api: api, preset: preset))
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()

            ScrollView {
                VStack(alignment: .leading, spacing: 28) {
                    explorerNotice
                    requestPanel

                    if let error = viewModel.error {
                        CloudflareActionResultBanner(message: error, isError: true)
                    }

                    if let response = viewModel.response {
                        responsePanel(response)
                    } else if !viewModel.isExecuting && viewModel.error == nil {
                        CloudflareEmptySection(
                            icon: "terminal",
                            title: "Ready for a request",
                            message: "Responses stay only in this screen and are never saved."
                        )
                        .appSurface()
                    }
                }
                .padding()
                .frame(maxWidth: horizontalSizeClass == .regular ? 900 : .infinity)
                .frame(maxWidth: .infinity)
            }
        }
        .navigationTitle(preset?.title ?? "API explorer")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button("Clear") { viewModel.clearResponse() }
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(AppTheme.textSecondary)
                    .disabled(viewModel.response == nil && viewModel.error == nil)
            }
        }
        .confirmationDialog(
            confirmationTitle,
            isPresented: $showingMutationConfirmation,
            titleVisibility: .visible
        ) {
            Button(
                "Send \(viewModel.method.rawValue) Request",
                role: viewModel.method == .delete ? .destructive : nil
            ) {
                Task { await viewModel.execute(confirmed: true) }
            }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("\(viewModel.method.rawValue) \(normalizedDisplayPath)\nThis request can change live Cloudflare resources.")
        }
        .fileImporter(isPresented: $showingBodyFileImporter, allowedContentTypes: [.data]) { result in
            importBodyFile(result)
        }
        .sheet(isPresented: $showingMultipartComposer) {
            NavigationStack {
                CloudflareMultipartComposerView(schemaFields: preset?.multipartFields ?? []) { body, contentType in
                    viewModel.requestBody = body
                    viewModel.contentType = contentType
                    viewModel.bodyEncoding = .base64
                    viewModel.clearResponse()
                }
            }
        }
        .tint(AppTheme.lineHosting)
    }

    private var explorerNotice: some View {
        Text(preset?.summary ?? "Send any v4 request. Your credential is added for you and never shown here.")
            .font(.subheadline)
            .foregroundStyle(AppTheme.textSecondary)
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var requestPanel: some View {
        CloudflareGroup(title: "Request") {

            methodPicker
                .padding(14)

            Divider().overlay(AppTheme.divider).padding(.horizontal, 16)

            VStack(alignment: .leading, spacing: 8) {
                Text("Relative path")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(AppTheme.textSecondary)
                HStack(spacing: 0) {
                    Text("/client/v4")
                        .font(.mono(weight: .semibold))
                        .foregroundStyle(AppTheme.textTertiary)
                    TextField("/accounts", text: $viewModel.path)
                        .font(.mono(weight: .semibold))
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .foregroundStyle(AppTheme.textPrimary)
                }
                .padding(12)
                .background(AppTheme.surfaceRaised)
                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
            }
            .padding(16)

            quickPaths
                .padding(.horizontal, 16)
                .padding(.bottom, 14)

            Divider().overlay(AppTheme.divider).padding(.horizontal, 16)

            editor(label: "Query parameters", placeholder: "page=1\nper_page=50", text: $viewModel.queryText, minHeight: 74)

            Divider().overlay(AppTheme.divider).padding(.horizontal, 16)
            editor(
                label: "Request headers (optional)",
                placeholder: "If-Match: etag\nAccept: application/json",
                text: $viewModel.headerText,
                minHeight: 74
            )

            if viewModel.method != .get {
                Divider().overlay(AppTheme.divider).padding(.horizontal, 16)
                bodyOptions
                Divider().overlay(AppTheme.divider).padding(.horizontal, 16)
                editor(
                    label: "Request body, \(viewModel.bodyEncoding.rawValue)",
                    placeholder: viewModel.bodyEncoding == .base64
                        ? "Paste a Base64-encoded raw request body"
                        : "{\n  \"key\": \"value\"\n}",
                    text: $viewModel.requestBody,
                    minHeight: 150
                )
            }

            Button {
                if viewModel.method.isMutation && !viewModel.readOnlyGraphQL {
                    pro.require { showingMutationConfirmation = true }
                } else {
                    Task { await viewModel.execute(confirmed: false) }
                }
            } label: {
                Text(viewModel.isExecuting ? "Sending" : "Send \(viewModel.method.rawValue) request")
            }
            .buttonStyle(AppPrimaryButtonStyle(fill: viewModel.method == .delete ? AppTheme.danger : AppTheme.signal))
            .disabled(viewModel.isExecuting || viewModel.path.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            .padding(16)
        }
    }

    private var bodyOptions: some View {
        VStack(alignment: .leading, spacing: 12) {
            VStack(alignment: .leading, spacing: 7) {
                Text("Content type")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(AppTheme.textSecondary)
                TextField("application/json", text: $viewModel.contentType)
                    .font(.mono())
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .padding(11)
                    .background(AppTheme.surfaceRaised)
                    .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
            }

            Picker("Body encoding", selection: $viewModel.bodyEncoding) {
                ForEach(CloudflareRequestBodyEncoding.allCases) { encoding in
                    Text(encoding.rawValue).tag(encoding)
                }
            }
            .pickerStyle(.segmented)

            Button {
                showingBodyFileImporter = true
            } label: {
                Label("Import raw body file as Base64", systemImage: "doc.badge.plus")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(AppTheme.lineHosting)
            }
            .buttonStyle(.plain)

            if viewModel.contentType.lowercased().contains("multipart/form-data") {
                Button {
                    showingMultipartComposer = true
                } label: {
                    Label("Compose fields and files", systemImage: "shippingbox.and.arrow.backward.fill")
                        .font(.footnote.weight(.semibold))
                        .foregroundStyle(AppTheme.lineHosting)
                }
                .buttonStyle(.plain)

                Text("The composer adds the matching boundary and converts the complete binary body to Base64. You can still paste a prebuilt multipart body manually.")
                    .font(.footnote)
                    .foregroundStyle(AppTheme.textSecondary)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .padding(16)
    }

    private var methodPicker: some View {
        Picker("Method", selection: Binding(
            get: { viewModel.method },
            set: { method in
                viewModel.method = method
                viewModel.clearResponse()
            }
        )) {
            ForEach(CloudflareHTTPMethod.allCases) { method in
                Text(method.rawValue).tag(method)
            }
        }
        .pickerStyle(.segmented)
        .controlSize(.large)
    }

    private var quickPaths: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 7) {
                quickPath("Accounts", path: "/accounts")
                quickPath("Zones", path: accountID.map { "/zones?account.id=\($0)" } ?? "/zones")
                if let accountID {
                    quickPath("Pages", path: "/accounts/\(accountID)/pages/projects")
                    quickPath("Workers", path: "/accounts/\(accountID)/workers/scripts")
                    quickPath("D1", path: "/accounts/\(accountID)/d1/database")
                    quickPath("R2", path: "/accounts/\(accountID)/r2/buckets")
                    quickPath("KV", path: "/accounts/\(accountID)/storage/kv/namespaces")
                }
            }
        }
    }

    private func quickPath(_ title: String, path: String) -> some View {
        Button {
            let components = path.split(separator: "?", maxSplits: 1).map(String.init)
            if components.count == 2 {
                viewModel.path = components[0]
                viewModel.queryText = components[1].replacingOccurrences(of: "&", with: "\n")
            } else {
                viewModel.path = path
                viewModel.queryText = ""
            }
            viewModel.method = .get
            viewModel.clearResponse()
        } label: {
            Text(title)
                .font(.footnote.weight(.semibold))
                .foregroundStyle(AppTheme.textSecondary)
                .padding(.horizontal, 10)
                .padding(.vertical, 7)
                .background(AppTheme.divider)
                .clipShape(Capsule())
        }
        .buttonStyle(.plain)
    }

    private func editor(
        label: String,
        placeholder: String,
        text: Binding<String>,
        minHeight: CGFloat
    ) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text(label)
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(AppTheme.textSecondary)
                Spacer()
                if !text.wrappedValue.isEmpty {
                    Button("Clear") { text.wrappedValue = "" }
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(AppTheme.textSecondary)
                }
            }

            ZStack(alignment: .topLeading) {
                if text.wrappedValue.isEmpty {
                    Text(placeholder)
                        .font(.mono())
                        .foregroundStyle(AppTheme.textTertiary)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 16)
                        .allowsHitTesting(false)
                }
                TextEditor(text: text)
                    .font(.mono())
                    .foregroundStyle(AppTheme.textPrimary)
                    .scrollContentBackground(.hidden)
                    .frame(minHeight: minHeight)
                    .padding(7)
            }
            .background(AppTheme.surfaceRaised)
            .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
        }
        .padding(16)
    }

    private func responsePanel(_ response: CloudflareRawResponse) -> some View {
        VStack(spacing: 0) {
            HStack(spacing: 9) {
                Image(systemName: responseIsSuccess(response) ? "checkmark.circle.fill" : "exclamationmark.circle.fill")
                    .foregroundStyle(responseColor(response))
                Text("HTTP \(response.statusCode)")
                    .font(.mono(weight: .semibold))
                    .foregroundStyle(AppTheme.textPrimary)
                if let elapsedMilliseconds = viewModel.elapsedMilliseconds {
                    Text("\(elapsedMilliseconds) ms")
                        .font(.footnote.weight(.semibold))
                        .foregroundStyle(AppTheme.textSecondary)
                }
                Spacer()
                Button {
                    UIPasteboard.general.string = response.prettyPrintedBody
                    copied = true
                    Task {
                        try? await Task.sleep(for: .seconds(1.5))
                        copied = false
                    }
                } label: {
                    Label(copied ? "Copied" : "Copy", systemImage: copied ? "checkmark" : "doc.on.doc")
                        .font(.footnote.weight(.semibold))
                        .foregroundStyle(copied ? CloudflareStyle.green : AppTheme.lineHosting)
                }
                .buttonStyle(.plain)
            }
            .padding(16)

            Divider().overlay(AppTheme.divider)

            ScrollView([.horizontal, .vertical], showsIndicators: true) {
                Text(response.prettyPrintedBody.isEmpty ? "<empty response body>" : response.prettyPrintedBody)
                    .font(.mono())
                    .foregroundStyle(AppTheme.textSecondary)
                    .textSelection(.enabled)
                    .padding(16)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            .frame(minHeight: 120, maxHeight: 520)

            Divider().overlay(AppTheme.divider)

            Button {
                withAnimation(.easeInOut(duration: 0.18)) { showingHeaders.toggle() }
            } label: {
                HStack {
                    Text("Response headers: \(response.headers.count)")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(AppTheme.textSecondary)
                    Spacer()
                    Image(systemName: "chevron.down")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(AppTheme.textSecondary)
                        .rotationEffect(.degrees(showingHeaders ? 180 : 0))
                }
                .padding(16)
            }
            .buttonStyle(.plain)

            if showingHeaders {
                VStack(alignment: .leading, spacing: 7) {
                    ForEach(response.headers.sorted(by: { $0.key < $1.key }), id: \.key) { key, value in
                        Text("\(key): \(value)")
                            .font(.mono())
                            .foregroundStyle(AppTheme.textSecondary)
                            .textSelection(.enabled)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 16)
            }
        }
        .appSurface()
    }

    private var confirmationTitle: String {
        viewModel.method == .delete ? "Send a destructive API request?" : "Send a write API request?"
    }

    private var normalizedDisplayPath: String {
        let path = viewModel.path.hasPrefix("/") ? viewModel.path : "/\(viewModel.path)"
        return "/client/v4\(path)"
    }

    private var methodColor: Color { color(for: viewModel.method) }

    private func color(for method: CloudflareHTTPMethod) -> Color {
        switch method {
        case .get: CloudflareStyle.green
        case .post: AppTheme.lineHosting
        case .put, .patch: AppTheme.lineHosting
        case .delete: CloudflareStyle.red
        }
    }

    private func responseIsSuccess(_ response: CloudflareRawResponse) -> Bool {
        (200...299).contains(response.statusCode)
    }

    private func responseColor(_ response: CloudflareRawResponse) -> Color {
        responseIsSuccess(response) ? CloudflareStyle.green : CloudflareStyle.red
    }

    private func importBodyFile(_ result: Result<URL, Error>) {
        do {
            let url = try result.get()
            let didAccess = url.startAccessingSecurityScopedResource()
            defer { if didAccess { url.stopAccessingSecurityScopedResource() } }
            if let fileSize = try url.resourceValues(forKeys: [.fileSizeKey]).fileSize,
               fileSize > cloudflareExplorerUploadLimit {
                throw CloudflareExplorerError.fileTooLarge
            }
            let data = try Data(contentsOf: url, options: [.mappedIfSafe])
            guard data.count <= cloudflareExplorerUploadLimit else {
                throw CloudflareExplorerError.fileTooLarge
            }
            viewModel.requestBody = data.base64EncodedString(options: [.lineLength64Characters])
            viewModel.bodyEncoding = .base64
            if viewModel.contentType == "application/json" {
                viewModel.contentType = "application/octet-stream"
            }
            viewModel.error = nil
        } catch {
            viewModel.error = "Could not import the request body: \(error.localizedDescription)"
        }
    }
}

private enum CloudflareExplorerError: LocalizedError {
    case invalidQuery(String)
    case invalidHeader(String)
    case fileTooLarge

    var errorDescription: String? {
        switch self {
        case .invalidQuery(let line):
            "Query parameter “\(line)” must use key=value format."
        case .invalidHeader(let line):
            "Request header “\(line)” must use Name: value format."
        case .fileTooLarge:
            "Request body files must be 25 MB or smaller."
        }
    }
}
