import SwiftUI

struct SiteServiceConnectionView: View {
    @Environment(SiteStore.self) private var store

    let initialProvider: SiteIntegrationProvider
    let onBack: () -> Void
    let onConnected: () -> Void

    @State private var credential = ""
    @State private var siteURL = ""
    @State private var projectName = ""
    @State private var siteID = ""
    @State private var umamiBaseURL = "https://api.umami.is/v1"
    @State private var umamiAuthMode = "cloud"
    @State private var connectionTask: Task<Void, Never>?
    @State private var isVisible = false
    @FocusState private var focusedField: Field?

    private var googleOAuthIsConfigured: Bool {
        GoogleOAuthService.shared.isConfigured
    }

    private enum Field: Hashable {
        case credential
        case siteURL
        case projectName
        case siteID
        case baseURL
    }

    private var provider: SiteIntegrationProvider { initialProvider }

    var body: some View {
        ConnectionForm(
            title: "Connect \(provider.displayName)",
            subtitle: provider.connectionSubtitle,
            error: store.error,
            onBack: cancelConnectionAndGoBack
        ) {
            SiteProviderMark(provider: provider, size: 30)
        } content: {
            if provider.usesOAuth {
                oauthPreparation
            } else {
                ConnectionSteps(
                    title: "How to connect",
                    steps: [instructionOne, instructionTwo, "Paste the details below and connect"],
                    color: AppTheme.lineSites
                )
                AppExternalLinkButton(title: "Open \(provider.displayName) credentials", url: credentialPageURL)
                fields
                connectButton
                ConnectionPrivacyNote(
                    text: "Credentials stay in this device’s Keychain and go only to the service’s official API."
                )
            }
        }
        .onAppear {
            isVisible = true
            store.clearTransientError()
        }
        .onDisappear { cancelConnectionTask() }
    }

    @ViewBuilder
    private var oauthPreparation: some View {
        AppSection(title: "What the app can read") {
            AppRowGroup {
                ForEach(oauthCapabilities, id: \.self) { capability in
                    Text(capability)
                        .font(.body)
                        .foregroundStyle(AppTheme.textPrimary)
                        .frame(maxWidth: .infinity, minHeight: 52, alignment: .leading)
                        .padding(.horizontal, 18)
                }
            }
        }

        if googleOAuthIsConfigured {
            AppWorkingButton(title: "Continue with Google", isWorking: store.isConnecting, action: beginGoogleConnection)
                .disabled(store.isConnecting)
            ConnectionPrivacyNote(
                text: "Access is read-only. Google’s tokens stay in this device’s Keychain and refresh on their own."
            )
        } else {
            AppFeedbackBanner(
                title: "Google sign-in isn’t set up in this build",
                message: "Connecting stays off until the app includes a Google iOS OAuth client.",
                actionTitle: "Open Google Cloud credentials"
            ) {
                if let credentialPageURL { UIApplication.shared.open(credentialPageURL) }
            }
        }
    }

    private var oauthCapabilities: [String] {
        switch provider {
        case .googleSearchConsole:
            ["Verified properties", "Search performance", "Indexing and sitemaps"]
        case .googleAnalytics:
            ["Property discovery", "Traffic and engagement", "Realtime reporting"]
        default:
            []
        }
    }

    @ViewBuilder
    private var fields: some View {
        switch provider {
        case .pageSpeed:
            siteField("Site URL", placeholder: "https://example.com", text: $siteURL, field: .siteURL)
                .keyboardType(.URL)
            siteField("Google Cloud API key", placeholder: "Paste API key", text: $credential, field: .credential, secure: true)

        case .bingWebmaster:
            siteField("Bing Webmaster API key", placeholder: "Paste API key", text: $credential, field: .credential, secure: true)

        case .clarity:
            siteField("Project name", placeholder: "My website", text: $projectName, field: .projectName)
            siteField("Site URL (optional)", placeholder: "https://example.com", text: $siteURL, field: .siteURL)
                .keyboardType(.URL)
            siteField("Clarity export token", placeholder: "Paste bearer token", text: $credential, field: .credential, secure: true)

        case .plausible:
            siteField("Site ID", placeholder: "example.com", text: $siteID, field: .siteID)
                .keyboardType(.URL)
            siteField("Plausible Stats API key", placeholder: "Paste API key", text: $credential, field: .credential, secure: true)

        case .umami:
            Picker("Umami hosting", selection: $umamiAuthMode) {
                Text("Umami Cloud").tag("cloud")
                Text("Self-hosted").tag("selfHosted")
            }
            .pickerStyle(.segmented)

            if umamiAuthMode == "selfHosted" {
                siteField(
                    "Self-hosted base URL",
                    placeholder: "https://analytics.example.com",
                    text: $umamiBaseURL,
                    field: .baseURL
                )
                .keyboardType(.URL)
            }
            siteField(
                umamiAuthMode == "cloud" ? "Umami Cloud API key" : "Self-hosted bearer token",
                placeholder: "Paste credential",
                text: $credential,
                field: .credential,
                secure: true
            )

        case .uptimeRobot:
            siteField("UptimeRobot read-only API key", placeholder: "Paste API key", text: $credential, field: .credential, secure: true)

        case .betterStack:
            siteField("Better Stack API token", placeholder: "Paste bearer token", text: $credential, field: .credential, secure: true)

        case .googleSearchConsole, .googleAnalytics:
            EmptyView()
        }
    }

    private func siteField(
        _ title: String,
        placeholder: String,
        text: Binding<String>,
        field: Field,
        secure: Bool = false
    ) -> some View {
        AppInputField(
            title: title,
            placeholder: placeholder,
            text: text,
            isSecure: secure,
            isFocused: focusedField == field
        )
        .focused($focusedField, equals: field)
    }

    private var connectButton: some View {
        AppWorkingButton(
            title: "Connect \(provider.displayName)",
            isWorking: store.isConnecting,
            action: beginAPIConnection
        )
        .disabled(!canConnect || store.isConnecting)
        .onChange(of: umamiAuthMode) { _, mode in
            if mode == "selfHosted", umamiBaseURL.contains("api.umami.is") {
                umamiBaseURL = ""
            } else if mode == "cloud" {
                umamiBaseURL = "https://api.umami.is/v1"
            }
        }
    }

    private func beginGoogleConnection() {
        connectionTask?.cancel()
        connectionTask = Task { @MainActor in
            let connected = await store.connectGoogle(provider: provider)
            guard connected, !Task.isCancelled, isVisible else { return }
            onConnected()
        }
    }

    private func beginAPIConnection() {
        connectionTask?.cancel()
        connectionTask = Task { @MainActor in
            let connected = await store.connect(
                provider: provider,
                credential: credential,
                metadata: metadata
            )
            guard connected, !Task.isCancelled, isVisible else { return }
            onConnected()
        }
    }

    private func cancelConnectionAndGoBack() {
        cancelConnectionTask()
        onBack()
    }

    private func cancelConnectionTask() {
        isVisible = false
        connectionTask?.cancel()
        connectionTask = nil
    }

    private var metadata: [String: String] {
        switch provider {
        case .pageSpeed:
            ["siteURL": siteURL]
        case .clarity:
            ["projectName": projectName, "siteURL": siteURL]
        case .plausible:
            ["siteID": siteID]
        case .umami:
            ["baseURL": umamiBaseURL, "authMode": umamiAuthMode]
        default:
            [:]
        }
    }

    private var canConnect: Bool {
        guard !credential.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return false }
        switch provider {
        case .pageSpeed:
            return validHTTPSURL(siteURL)
        case .clarity:
            return !projectName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                && (siteURL.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || validHTTPSURL(siteURL))
        case .plausible:
            return !siteID.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        case .umami:
            return validHTTPSURL(umamiBaseURL)
        case .googleSearchConsole, .googleAnalytics:
            return false
        case .bingWebmaster, .uptimeRobot, .betterStack:
            return true
        }
    }

    private func validHTTPSURL(_ value: String) -> Bool {
        guard let url = URL(string: value.trimmingCharacters(in: .whitespacesAndNewlines)) else { return false }
        return url.scheme?.lowercased() == "https" && url.host != nil
    }

    private var instructionOne: String {
        switch provider {
        case .pageSpeed: "Create an API key with PageSpeed Insights and Chrome UX Report enabled"
        case .bingWebmaster: "Generate an API key in Bing Webmaster Tools, under API Access"
        case .clarity: "Generate a project token in Settings, under Data Export"
        case .plausible: "Create a Stats API key in your Plausible account settings"
        case .umami: "Create a Cloud API key or a token for your self-hosted instance"
        case .uptimeRobot: "Create a read-only key in Integrations & API"
        case .betterStack: "Create a Uptime API token in Better Stack"
        case .googleSearchConsole, .googleAnalytics: "Configure the Google OAuth client"
        }
    }

    private var instructionTwo: String {
        switch provider {
        case .pageSpeed: "Enter a public HTTPS URL to audit on mobile and desktop"
        case .bingWebmaster: "The key can read every verified site in that Bing account"
        case .clarity: "Clarity export tokens belong to one project and expose the previous three days"
        case .plausible: "Enter the exact Site ID used by the Plausible dashboard"
        case .umami: "Choose Cloud or provide the HTTPS base URL of your self-hosted instance"
        case .uptimeRobot: "A read-only key exposes monitor state, uptime, and response time"
        case .betterStack: "The token reads monitors, check cadence, and availability state"
        case .googleSearchConsole, .googleAnalytics: "Authorize read-only access"
        }
    }

    private var credentialPageURL: URL? {
        let value: String
        switch provider {
        case .pageSpeed: value = "https://console.cloud.google.com/apis/credentials"
        case .bingWebmaster: value = "https://www.bing.com/webmasters/home"
        case .clarity: value = "https://clarity.microsoft.com/projects"
        case .plausible: value = "https://plausible.io/settings/api-keys"
        case .umami: value = "https://cloud.umami.is/settings/api-keys"
        case .uptimeRobot: value = "https://dashboard.uptimerobot.com/integrations"
        case .betterStack: value = "https://betterstack.com/settings/api-tokens"
        case .googleSearchConsole, .googleAnalytics: value = "https://console.cloud.google.com/apis/credentials"
        }
        return URL(string: value)
    }
}
