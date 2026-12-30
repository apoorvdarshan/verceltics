import SwiftUI

struct RegistrarConnectionView: View {
    @Environment(RegistrarStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    @State private var selectedProvider: RegistrarProvider?
    private let onBack: (() -> Void)?
    private let onConnected: (() -> Void)?
    @State private var username = ""
    @State private var apiKey = ""
    @State private var apiSecret = ""
    @State private var clientIP = ""
    @State private var organization = ""
    @State private var detectedPublicIPv4: String?
    @State private var isDetectingPublicIPv4 = false
    @State private var publicIPv4Error: String?
    @State private var copiedPublicIPv4 = false
    @State private var copiedPublicIPv4RequestID: UUID?
    @State private var publicIPv4RequestID: UUID?
    @FocusState private var focusedField: Field?

    private enum Field: Hashable { case username, apiKey, apiSecret, clientIP, organization }

    init(
        initialProvider: RegistrarProvider? = nil,
        onBack: (() -> Void)? = nil,
        onConnected: (() -> Void)? = nil
    ) {
        _selectedProvider = State(initialValue: initialProvider)
        self.onBack = onBack
        self.onConnected = onConnected
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()
            if let provider = selectedProvider {
                credentialView(provider)
            } else {
                providerList
            }
        }
    }

    private func select(_ provider: RegistrarProvider?) {
        store.error = nil
        resetPublicIPv4LookupState()
        if reduceMotion { selectedProvider = provider }
        else { withAnimation(.snappy(duration: 0.32)) { selectedProvider = provider } }
    }

    private var providerList: some View {
        NavigationStack {
            ScrollView {
                LazyVStack(spacing: 0) {
                    ForEach(RegistrarProvider.allCases) { provider in
                        Button { select(provider) } label: {
                            HStack(spacing: 14) {
                                RegistrarMark(provider: provider, size: 40)
                                    .frame(width: 44, height: 44)
                                    .background(AppTheme.surfaceRaised, in: Circle())
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(provider.displayName)
                                        .font(.headline)
                                        .foregroundStyle(AppTheme.textPrimary)
                                    Text(provider.apiDescription)
                                        .font(.subheadline)
                                        .foregroundStyle(AppTheme.textSecondary)
                                        .multilineTextAlignment(.leading)
                                        .fixedSize(horizontal: false, vertical: true)
                                }
                                Spacer(minLength: 8)
                                CloudflareChevron()
                            }
                            .padding(.vertical, 14)
                            .contentShape(Rectangle())
                            .overlay(alignment: .bottom) { AppInsetDivider(leading: 58) }
                        }
                        .buttonStyle(PressScaleButtonStyle())
                        .accessibilityLabel("Connect \(provider.displayName)")
                    }
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 30)
            }
            .navigationTitle("Connect a registrar")
            .navigationBarTitleDisplayMode(.large)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Close") { dismiss() }.foregroundStyle(AppTheme.textPrimary)
                }
            }
        }
    }

    private func credentialView(_ provider: RegistrarProvider) -> some View {
        ConnectionForm(
            title: "Connect \(provider.displayName)",
            subtitle: provider.apiDescription,
            error: store.error
        ) {
            if let onBack {
                store.error = nil
                resetPublicIPv4LookupState()
                onBack()
            } else {
                select(nil)
            }
        } mark: {
            RegistrarMark(provider: provider, size: 54)
        } content: {
            Text(connectionNote(provider))
                .font(.body)
                .foregroundStyle(AppTheme.textPrimary)
                .fixedSize(horizontal: false, vertical: true)

            AppExternalLinkButton(title: "Open \(provider.displayName) API settings", url: provider.credentialURL)

            if [.namecheap, .nameDotCom].contains(provider) {
                publicIPv4Helper(provider)
            }

            fields(provider)

            AppWorkingButton(title: "Connect \(provider.displayName)", isWorking: store.isConnecting) {
                connect(provider)
            }
            .disabled(!canConnect(provider) || store.isConnecting)

            ConnectionPrivacyNote(
                text: "Credentials stay in this device’s Keychain and go only to the registrar’s official API."
            )
        }
        .task(id: provider) {
            guard [.namecheap, .nameDotCom].contains(provider) else { return }
            await detectPublicIPv4(for: provider, force: true)
        }
        .onDisappear {
            publicIPv4RequestID = nil
            isDetectingPublicIPv4 = false
        }
    }

    private func publicIPv4Helper(_ provider: RegistrarProvider) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(alignment: .top, spacing: 12) {
                VStack(alignment: .leading, spacing: 3) {
                    Text(provider == .namecheap ? "Namecheap needs this address" : "Address for Name.com’s allowlist (optional)")
                        .font(.subheadline)
                        .foregroundStyle(AppTheme.textSecondary)
                    Group {
                        if let address = detectedPublicIPv4 {
                            Text(address)
                                .font(.title3.monospaced().weight(.semibold))
                                .foregroundStyle(AppTheme.textPrimary)
                                .textSelection(.enabled)
                        } else {
                            Text(isDetectingPublicIPv4 ? "Finding this network’s address" : "Not found yet")
                                .font(.headline)
                                .foregroundStyle(AppTheme.textPrimary)
                        }
                    }
                }
                Spacer(minLength: 0)
                Button {
                    Task { await detectPublicIPv4(for: provider, force: true) }
                } label: {
                    Image(systemName: "arrow.clockwise")
                        .font(.headline)
                        .symbolEffect(.rotate, isActive: isDetectingPublicIPv4)
                        .frame(width: 44, height: 44)
                        .background(AppTheme.surfaceRaised, in: Circle())
                }
                .buttonStyle(PressScaleButtonStyle())
                .foregroundStyle(AppTheme.textPrimary)
                .disabled(isDetectingPublicIPv4)
                .accessibilityLabel("Detect public IPv4 again")
            }

            if let address = detectedPublicIPv4 {
                HStack(spacing: 10) {
                    Button {
                        useDetectedPublicIPv4(address, for: provider)
                    } label: {
                        Label(
                            detectedIPv4ActionTitle(provider, address: address),
                            systemImage: detectedIPv4ActionIcon(provider, address: address)
                        )
                    }
                    .buttonStyle(AppSecondaryButtonStyle(fillsWidth: true))

                    if provider == .namecheap {
                        Button {
                            copyPublicIPv4(address)
                        } label: {
                            Image(systemName: copiedPublicIPv4 ? "checkmark" : "doc.on.doc")
                                .font(.headline)
                                .frame(width: 46, height: 46)
                                .background(AppTheme.surfaceRaised, in: Circle())
                        }
                        .buttonStyle(PressScaleButtonStyle())
                        .foregroundStyle(AppTheme.textPrimary)
                        .accessibilityLabel(copiedPublicIPv4 ? "Public IPv4 copied" : "Copy public IPv4")
                    }
                }
            }

            if let publicIPv4Error {
                Text(publicIPv4Error)
                    .font(.footnote)
                    .foregroundStyle(AppTheme.warning)
                    .fixedSize(horizontal: false, vertical: true)
            }

            Text(publicIPv4Explanation(provider) + " Changing Wi-Fi, mobile network or VPN can change it.")
                .font(.footnote)
                .foregroundStyle(AppTheme.textSecondary)
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .appSurface()
    }

    @ViewBuilder
    private func fields(_ provider: RegistrarProvider) -> some View {
        switch provider {
        case .nameDotCom:
            field("API username", text: $username, field: .username)
            field("API token", text: $apiKey, field: .apiKey, secure: true)
        case .namecheap:
            field("Namecheap username", text: $username, field: .username)
            field("API key", text: $apiKey, field: .apiKey, secure: true)
            field("Whitelisted public IPv4 address", text: $clientIP, field: .clientIP)
                .keyboardType(.numbersAndPunctuation)
            if !clientIP.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
               PublicIPv4Lookup.normalizedPublicIPv4(clientIP) == nil {
                Text("Enter a public IPv4 address that is also allowed in Namecheap.")
                    .font(.footnote)
                    .foregroundStyle(AppTheme.warning)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
        case .porkbun, .spaceship, .goDaddy:
            field("API key", text: $apiKey, field: .apiKey, secure: true)
            field("API secret", text: $apiSecret, field: .apiSecret, secure: true)
        case .dynadot, .nameSilo:
            field("API key", text: $apiKey, field: .apiKey, secure: true)
        case .gandi:
            field("Personal access token", text: $apiKey, field: .apiKey, secure: true)
            field("Organization label (optional)", text: $organization, field: .organization)
        }
    }

    private func field(_ title: String, text: Binding<String>, field: Field, secure: Bool = false) -> some View {
        AppInputField(title: title, text: text, isSecure: secure, isFocused: focusedField == field)
            .focused($focusedField, equals: field)
    }

    private func connect(_ provider: RegistrarProvider) {
        Task {
            await store.connect(
                provider: provider,
                primaryCredential: apiKey,
                secondaryCredential: needsSecret(provider) ? apiSecret : nil,
                metadata: metadata(provider)
            )
            if store.error == nil {
                if let onConnected { onConnected() }
                else { dismiss() }
            }
        }
    }

    private func metadata(_ provider: RegistrarProvider) -> [String: String] {
        switch provider {
        case .nameDotCom: ["username": username.trimmingCharacters(in: .whitespacesAndNewlines)]
        case .namecheap: [
            "username": username.trimmingCharacters(in: .whitespacesAndNewlines),
            "clientIP": PublicIPv4Lookup.normalizedPublicIPv4(clientIP) ?? clientIP.trimmingCharacters(in: .whitespacesAndNewlines)
        ]
        case .gandi: ["organization": organization]
        default: [:]
        }
    }

    private func needsSecret(_ provider: RegistrarProvider) -> Bool {
        [.porkbun, .spaceship, .goDaddy].contains(provider)
    }

    private func canConnect(_ provider: RegistrarProvider) -> Bool {
        guard !apiKey.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return false }
        switch provider {
        case .nameDotCom: return !username.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        case .namecheap:
            return !username.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                && PublicIPv4Lookup.normalizedPublicIPv4(clientIP) != nil
        case .porkbun, .spaceship, .goDaddy: return !apiSecret.isEmpty
        default: return true
        }
    }

    private func connectionNote(_ provider: RegistrarProvider) -> String {
        switch provider {
        case .nameDotCom: "Use a CORE API username and production token. If two-step verification is enabled, also turn Name.com API Access ON under Security Settings; that toggle authorizes API calls without a 2FA code."
        case .namecheap: "Enable API access and whitelist the same public IPv4 address you enter here. Namecheap requires that address on every API call."
        case .goDaddy: "GoDaddy may require portfolio size or a paid Discount Domain Club plan before production Domains API access is enabled."
        case .gandi: "Create a scoped personal access token for the organization and domains you want available in the app."
        default: "Create a key with read access for domain lists and add write permissions only for operations you want to run."
        }
    }

    private func publicIPv4Explanation(_ provider: RegistrarProvider) -> String {
        switch provider {
        case .namecheap:
            "Add this exact address to Namecheap’s API whitelist, then choose Use this IP to place it in the required ClientIp field."
        case .nameDotCom:
            "Only copy this into Name.com if you enable its optional IP allowlist. It is not saved or sent as a Name.com API credential."
        default:
            ""
        }
    }

    private func detectPublicIPv4(for provider: RegistrarProvider, force: Bool = false) async {
        guard [.namecheap, .nameDotCom].contains(provider) else { return }
        if !force, detectedPublicIPv4 != nil { return }

        let requestID = UUID()
        publicIPv4RequestID = requestID
        isDetectingPublicIPv4 = true
        publicIPv4Error = nil
        detectedPublicIPv4 = nil
        copiedPublicIPv4 = false
        defer {
            if publicIPv4RequestID == requestID {
                isDetectingPublicIPv4 = false
            }
        }

        do {
            let address = try await PublicIPv4Lookup.resolve()
            guard !Task.isCancelled,
                  publicIPv4RequestID == requestID,
                  selectedProvider == provider else { return }
            detectedPublicIPv4 = address
        } catch is CancellationError {
            return
        } catch {
            guard !Task.isCancelled,
                  publicIPv4RequestID == requestID,
                  selectedProvider == provider else { return }
            publicIPv4Error = provider == .namecheap
                ? "Couldn’t detect this network. You can still enter the address manually."
                : "Couldn’t detect this network. Retry here or manage Name.com’s optional allowlist in its API settings."
        }
    }

    private func useDetectedPublicIPv4(_ address: String, for provider: RegistrarProvider) {
        if provider == .namecheap {
            clientIP = address
            focusedField = nil
        } else if provider == .nameDotCom {
            copyPublicIPv4(address)
        }
    }

    private func detectedIPv4ActionTitle(_ provider: RegistrarProvider, address: String) -> String {
        if provider == .namecheap {
            return PublicIPv4Lookup.normalizedPublicIPv4(clientIP) == address
                ? "Using this IP"
                : "Use this IP"
        }
        return copiedPublicIPv4 ? "Copied for Name.com" : "Copy for Name.com"
    }

    private func detectedIPv4ActionIcon(_ provider: RegistrarProvider, address: String) -> String {
        if provider == .namecheap,
           PublicIPv4Lookup.normalizedPublicIPv4(clientIP) == address {
            return "checkmark.circle.fill"
        }
        return provider == .namecheap ? "arrow.down.to.line" : "doc.on.doc"
    }

    private func resetPublicIPv4LookupState() {
        publicIPv4RequestID = nil
        detectedPublicIPv4 = nil
        publicIPv4Error = nil
        copiedPublicIPv4 = false
        copiedPublicIPv4RequestID = nil
        isDetectingPublicIPv4 = false
    }

    private func copyPublicIPv4(_ address: String) {
        let requestID = UUID()
        copiedPublicIPv4RequestID = requestID
        UIPasteboard.general.string = address
        copiedPublicIPv4 = true
        Task {
            try? await Task.sleep(for: .seconds(1.4))
            guard copiedPublicIPv4RequestID == requestID else { return }
            copiedPublicIPv4 = false
            copiedPublicIPv4RequestID = nil
        }
    }
}
