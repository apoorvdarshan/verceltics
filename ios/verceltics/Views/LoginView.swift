import SwiftUI

enum ConnectionCategory: String, CaseIterable, Identifiable {
    case hosting
    case registrars
    case sites

    var id: Self { self }

    var title: String {
        switch self {
        case .hosting: "Hosting"
        case .registrars: "Registrars"
        case .sites: "Sites"
        }
    }

    var sectionTitle: String {
        switch self {
        case .hosting: "Connect a hosting platform"
        case .registrars: "Connect a registrar"
        case .sites: "Connect a site service"
        }
    }
}

struct LoginView: View {
    @Environment(AuthManager.self) private var authManager
    @Environment(RegistrarStore.self) private var registrarStore
    @Environment(SiteStore.self) private var siteStore
    @Environment(PaywallManager.self) private var paywall
    @Environment(\.horizontalSizeClass) private var hSize
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.dismiss) private var dismiss
    @State private var connectionCategory: ConnectionCategory
    @State private var tokenInput = ""
    @State private var selectedProvider: AccountProvider?
    @State private var selectedRegistrarProvider: RegistrarProvider?
    @State private var selectedSiteProvider: SiteIntegrationProvider?
    @State private var proGate = ProAccessGate<ConnectionRoute>()
    @State private var cloudflareEmail = ""
    @State private var cloudflareGlobalAPIKey = ""
    @State private var cloudflareAPIToken = ""
    @State private var cloudflareAuthenticationMode: CloudflareAuthenticationMode = .globalAPIKey
    @FocusState private var isTokenFocused: Bool
    @FocusState private var focusedCloudflareField: CloudflareField?

    private enum CloudflareField { case email, key }

    private enum ConnectionRoute {
        case hosting(AccountProvider)
        case registrar(RegistrarProvider)
        case site(SiteIntegrationProvider)
        /// The form is already open and keeps what was typed.
        case currentForm
    }

    init(initialCategory: ConnectionCategory = .hosting) {
        _connectionCategory = State(initialValue: initialCategory)
    }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()

            Group {
                if let siteProvider = selectedSiteProvider {
                    SiteServiceConnectionView(
                        initialProvider: siteProvider,
                        onBack: {
                            updateSelection { selectedSiteProvider = nil }
                        },
                        onConnected: {
                            selectedSiteProvider = nil
                            dismiss()
                        }
                    )
                } else if let registrar = selectedRegistrarProvider {
                    RegistrarConnectionView(
                        initialProvider: registrar,
                        onBack: {
                            updateSelection { selectedRegistrarProvider = nil }
                        },
                        onConnected: {
                            selectedRegistrarProvider = nil
                            dismiss()
                        }
                    )
                } else {
                    switch selectedProvider {
                    case .vercel:
                        tokenFieldView
                    case .cloudflare:
                        cloudflareCredentialsView
                    case .some(let provider):
                        HostingProviderCredentialView(provider: provider) {
                            authManager.error = nil
                            updateSelection { selectedProvider = nil }
                        }
                    case nil:
                        welcomeView
                    }
                }
            }
            .appContentWidth(contentMaxWidth, horizontalSizeClass: hSize)
        }
        .proPaywall(isPresented: $proGate.isPaywallPresented) {
            if let route = proGate.resumeAfterDismiss(hasProAccess: paywall.hasActiveSubscription) {
                open(route)
            }
        }
        .onChange(of: needsProForNewAccount) { _, needsPro in
            guard needsPro else { return }
            authManager.needsProForNewAccount = false
            registrarStore.needsProForNewAccount = false
            siteStore.needsProForNewAccount = false
            _ = proGate.request(.currentForm, hasProAccess: paywall.hasActiveSubscription)
        }
        .onDisappear { clearAccountLimitErrors() }
    }

    private var needsProForNewAccount: Bool {
        authManager.needsProForNewAccount || registrarStore.needsProForNewAccount || siteStore.needsProForNewAccount
    }

    /// A provider that is already connected opens its form, because that is also
    /// how its credentials are updated. The account limit is then checked once
    /// the provider says whose credentials they are.
    private func choose(_ route: ConnectionRoute) {
        let (connected, isUpdate) = switch route {
        case .hosting(let provider):
            (authManager.accounts.count, authManager.accounts.contains { $0.provider == provider })
        case .registrar(let provider):
            (registrarStore.accounts.count, registrarStore.accounts.contains { $0.provider == provider })
        case .site(let provider):
            (siteStore.accounts.count, siteStore.accounts.contains { $0.provider == provider })
        case .currentForm:
            (0, true)
        }
        let isAllowed = isUpdate
            || AccountLimit.allowsNewAccount(connected: connected, hasProAccess: paywall.hasActiveSubscription)
        if let route = proGate.request(route, hasProAccess: isAllowed) {
            open(route)
        }
    }

    private func open(_ route: ConnectionRoute) {
        switch route {
        case .hosting(let provider):
            authManager.error = nil
            updateSelection { selectedProvider = provider }
        case .registrar(let provider):
            updateSelection { selectedRegistrarProvider = provider }
        case .site(let provider):
            updateSelection { selectedSiteProvider = provider }
        case .currentForm:
            clearAccountLimitErrors()
        }
    }

    private func clearAccountLimitErrors() {
        if authManager.error == AccountLimit.message(for: .hosting) { authManager.error = nil }
        if registrarStore.error == AccountLimit.message(for: .registrars) { registrarStore.error = nil }
        if siteStore.error == AccountLimit.message(for: .sites) { siteStore.error = nil }
    }

    private var contentMaxWidth: CGFloat {
        if selectedProvider == nil, selectedRegistrarProvider == nil, selectedSiteProvider == nil {
            return AppLayout.catalogMaxWidth
        }
        return AppLayout.formMaxWidth
    }

    private var providerColumns: [GridItem] {
        AppLayout.adaptiveColumns(
            for: hSize,
            regularMinimum: 320,
            regularMaximum: 480,
            spacing: 40
        )
    }

    // MARK: - Platform selection

    private var welcomeView: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                Text(connectionCategory.sectionTitle)
                    .font(.largeTitle)
                    .foregroundStyle(AppTheme.textPrimary)
                    .fixedSize(horizontal: false, vertical: true)
                    .accessibilityAddTraits(.isHeader)
                    .contentTransition(.opacity)

                SampleWorkspaceButton {
                    Text("Explore sample data first")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(AppTheme.signal)
                        .frame(minHeight: 44)
                        .contentShape(Rectangle())
                }
                .padding(.top, 2)

                categorySelector
                    .frame(maxWidth: AppLayout.formMaxWidth)
                    .padding(.top, 10)

                LazyVGrid(columns: providerColumns, spacing: 0) {
                    switch connectionCategory {
                    case .hosting:
                        ForEach(AccountProvider.allCases) { provider in
                            catalogRow(
                                name: provider.displayName,
                                detail: provider.connectionSubtitle,
                                identifier: "connect.hosting.\(provider.rawValue)"
                            ) {
                                ProviderMark(provider: provider, size: 22)
                            } action: {
                                choose(.hosting(provider))
                            }
                        }
                    case .registrars:
                        ForEach(RegistrarProvider.allCases) { provider in
                            catalogRow(
                                name: provider.displayName,
                                detail: provider.apiDescription,
                                identifier: "connect.registrar.\(provider.rawValue)"
                            ) {
                                RegistrarMark(provider: provider, size: 40)
                            } action: {
                                choose(.registrar(provider))
                            }
                        }
                    case .sites:
                        ForEach(SiteIntegrationProvider.allCases) { provider in
                            catalogRow(
                                name: provider.displayName,
                                detail: provider.connectionSubtitle,
                                identifier: "connect.site.\(provider.rawValue)"
                            ) {
                                SiteProviderMark(provider: provider, size: 22)
                            } action: {
                                choose(.site(provider))
                            }
                        }
                    }
                }
                .padding(.top, 14)
            }
            .padding(.horizontal, AppLayout.pagePadding(for: hSize))
            .padding(.top, 24)
            .padding(.bottom, 40)
        }
        .scrollIndicators(.hidden)
    }

    private var categorySelector: some View {
        Picker("Connection type", selection: $connectionCategory) {
            ForEach(ConnectionCategory.allCases) { category in
                Text(category.title).tag(category)
            }
        }
        .pickerStyle(.segmented)
        .controlSize(.large)
        .frame(minHeight: 48)
        // UISegmentedControl does not grow gracefully through the full
        // accessibility range. Keep this compact navigation control legible
        // while allowing the actual catalog content to scale without a cap.
        .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
        .accessibilityLabel("Connection type")
    }

    private func catalogRow<Mark: View>(
        name: String,
        detail: String,
        identifier: String,
        @ViewBuilder mark: () -> Mark,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            HStack(spacing: 14) {
                mark()
                    .frame(width: 44, height: 44)
                    .background(AppTheme.surfaceRaised, in: Circle())
                VStack(alignment: .leading, spacing: 2) {
                    Text(name)
                        .font(.headline)
                        .foregroundStyle(AppTheme.textPrimary)
                    Text(detail)
                        .font(.subheadline)
                        .foregroundStyle(AppTheme.textSecondary)
                        .multilineTextAlignment(.leading)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 8)
                Image(systemName: "chevron.right")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(AppTheme.textSecondary)
                    .accessibilityHidden(true)
            }
            .padding(.vertical, 14)
            .contentShape(Rectangle())
            .overlay(alignment: .bottom) { AppInsetDivider(leading: 58) }
        }
        .buttonStyle(PressScaleButtonStyle())
        .hoverEffect(.highlight)
        .accessibilityLabel("Connect \(name)")
        .accessibilityHint(detail)
        .accessibilityIdentifier(identifier)
    }

    private func leaveProvider() {
        authManager.error = nil
        updateSelection { selectedProvider = nil }
    }

    // MARK: - Vercel

    private var tokenFieldView: some View {
        ConnectionForm(
            title: "Connect Vercel",
            subtitle: "Projects, deployments, domains and Web Analytics.",
            error: authManager.error,
            onBack: leaveProvider
        ) {
            ProviderMark(provider: .vercel, size: 28)
        } content: {
            ConnectionSteps(title: "How to get your token", steps: [
                "Open vercel.com/account/tokens",
                "Tap Create Token and give it any name",
                "Set the scope to your account",
                "Copy the token and paste it below",
            ])

            AppExternalLinkButton(
                title: "Open Vercel tokens page",
                url: URL(string: "https://vercel.com/account/tokens")
            )

            AppInputField(
                title: "Vercel token",
                placeholder: "Paste token",
                text: $tokenInput,
                isSecure: true,
                isFocused: isTokenFocused
            )
            .focused($isTokenFocused)
            .accessibilityIdentifier("vercel.token")

            AppWorkingButton(title: "Connect", isWorking: authManager.isLoading) {
                Task {
                    await authManager.login(token: tokenInput.trimmingCharacters(in: .whitespacesAndNewlines))
                    if authManager.error == nil {
                        dismiss()
                    }
                }
            }
            .disabled(tokenInput.isEmpty || authManager.isLoading)
            .accessibilityIdentifier("vercel.connect")

            ConnectionPrivacyNote(text: "Your token stays in this device’s Keychain and goes only to Vercel’s API.")
        }
    }

    // MARK: - Cloudflare

    private var cloudflareSteps: [String] {
        switch cloudflareAuthenticationMode {
        case .globalAPIKey:
            [
                "In Cloudflare, open My Profile, then API Tokens",
                "Tap View beside Global API Key and confirm it’s you",
                "Paste your login email and the key below",
            ]
        case .apiToken:
            [
                "In Cloudflare, open My Profile, then API Tokens",
                "Create a custom token with the permissions you need, including Account Read",
                "Paste the token below",
            ]
        }
    }

    private var cloudflareCredentialsView: some View {
        ConnectionForm(
            title: "Connect Cloudflare",
            subtitle: "Zones, DNS, Pages, Workers, storage and security.",
            error: authManager.error,
            onBack: leaveProvider
        ) {
            ProviderMark(provider: .cloudflare, size: 32)
        } content: {
            Picker("Authentication", selection: $cloudflareAuthenticationMode) {
                ForEach(CloudflareAuthenticationMode.allCases) { mode in
                    Text(mode.displayName).tag(mode)
                }
            }
            .pickerStyle(.segmented)
            .controlSize(.large)

            ConnectionSteps(
                title: cloudflareAuthenticationMode == .globalAPIKey ? "Use your Global API Key" : "Use a scoped API token",
                steps: cloudflareSteps
            )

            AppExternalLinkButton(
                title: "Open Cloudflare API tokens",
                url: URL(string: "https://dash.cloudflare.com/profile/api-tokens")
            )

            switch cloudflareAuthenticationMode {
            case .globalAPIKey:
                AppInputField(
                    title: "Cloudflare login email",
                    placeholder: "you@example.com",
                    text: $cloudflareEmail,
                    isFocused: focusedCloudflareField == .email
                )
                .keyboardType(.emailAddress)
                .focused($focusedCloudflareField, equals: .email)

                AppInputField(
                    title: "Global API Key",
                    placeholder: "Paste key",
                    text: $cloudflareGlobalAPIKey,
                    isSecure: true,
                    isFocused: focusedCloudflareField == .key
                )
                .focused($focusedCloudflareField, equals: .key)
            case .apiToken:
                AppInputField(
                    title: "Scoped API token",
                    placeholder: "Paste token",
                    text: $cloudflareAPIToken,
                    isSecure: true,
                    isFocused: focusedCloudflareField == .key
                )
                .focused($focusedCloudflareField, equals: .key)
            }

            AppWorkingButton(title: "Connect Cloudflare", isWorking: authManager.isLoading) {
                Task {
                    if cloudflareAuthenticationMode == .globalAPIKey {
                        await authManager.loginCloudflare(
                            email: cloudflareEmail.trimmingCharacters(in: .whitespacesAndNewlines),
                            globalAPIKey: cloudflareGlobalAPIKey.trimmingCharacters(in: .whitespacesAndNewlines)
                        )
                    } else {
                        await authManager.loginCloudflare(
                            apiToken: cloudflareAPIToken.trimmingCharacters(in: .whitespacesAndNewlines)
                        )
                    }
                    if authManager.error == nil { dismiss() }
                }
            }
            .disabled(!canConnectCloudflare || authManager.isLoading)

            ConnectionPrivacyNote(
                text: cloudflareAuthenticationMode == .globalAPIKey
                    ? "Stored only in this device’s Keychain. The Global API Key has the same access as your Cloudflare user, including write access."
                    : "Stored only in this device’s Keychain. The app can use only the permissions and resources in this token."
            )
        }
    }

    private var canConnectCloudflare: Bool {
        switch cloudflareAuthenticationMode {
        case .globalAPIKey:
            cloudflareEmail.contains("@") && !cloudflareGlobalAPIKey.isEmpty
        case .apiToken:
            !cloudflareAPIToken.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        }
    }

    private func updateSelection(_ changes: () -> Void) {
        if reduceMotion {
            changes()
        } else {
            withAnimation(.snappy(duration: 0.32)) { changes() }
        }
    }

}

struct PressScaleButtonStyle: ButtonStyle {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed && !reduceMotion ? 0.985 : 1)
            .opacity(configuration.isPressed ? 0.82 : 1)
            .animation(reduceMotion ? nil : .snappy(duration: 0.16), value: configuration.isPressed)
    }
}
