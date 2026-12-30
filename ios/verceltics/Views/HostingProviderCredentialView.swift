import SwiftUI

struct HostingProviderCredentialView: View {
    @Environment(AuthManager.self) private var authManager
    @Environment(\.dismiss) private var dismiss

    let provider: AccountProvider
    let onBack: () -> Void

    @State private var credential = ""
    @State private var organization = "personal"
    @State private var projectID = ""
    @State private var accessKeyID = ""
    @State private var region = "us-east-1"
    @State private var sessionToken = ""
    @State private var railwayTokenType = "account"
    @State private var firebaseAuthorizing = false
    @FocusState private var focusedField: Field?

    private enum Field: Hashable { case credential, organization, projectID, accessKeyID, region, sessionToken }

    var body: some View {
        ConnectionForm(
            title: "Connect \(provider.displayName)",
            subtitle: provider.connectionSubtitle,
            error: authManager.error,
            onBack: onBack
        ) {
            ProviderMark(provider: provider, size: 30)
        } content: {
            ConnectionSteps(title: "How to connect", steps: [
                instructionOne,
                instructionTwo,
                provider == .firebase
                    ? "Enter the project ID, then continue with Google"
                    : "Paste the details below and connect",
            ])

            AppExternalLinkButton(
                title: provider == .firebase ? "Open Firebase console" : "Open \(provider.displayName) credentials",
                url: provider.credentialPageURL
            )

            fields
            connectButton
            ConnectionPrivacyNote(text: credentialStorageMessage)
        }
    }

    private var credentialStorageMessage: String {
        if provider == .firebase {
            return "Google authorization stays in this device’s Keychain. Tokens go only to Google’s official OAuth and Firebase Hosting endpoints."
        }
        return "Credentials stay in this device’s Keychain. Verceltics sends them only to \(provider.displayName)’s official API."
    }

    @ViewBuilder
    private var fields: some View {
        if provider == .awsAmplify {
            providerField("AWS Access Key ID", text: $accessKeyID, field: .accessKeyID)
            providerField("AWS Secret Access Key", text: $credential, field: .credential, secure: true)
            providerField("AWS region", text: $region, field: .region)
            providerField("Session token (optional)", text: $sessionToken, field: .sessionToken, secure: true)
        } else if provider == .firebase {
            providerField("Firebase / Google Cloud project ID", text: $projectID, field: .projectID)
        } else {
            providerField(credentialPlaceholder, text: $credential, field: .credential, secure: true)
            if provider == .railway {
                Picker("Railway token type", selection: $railwayTokenType) {
                    Text("Account or workspace").tag("account")
                    Text("Project").tag("project")
                }
                .pickerStyle(.segmented)
            } else if provider == .fly {
                providerField("Organization slug", text: $organization, field: .organization)
            }
        }
    }

    private func providerField(
        _ title: String,
        text: Binding<String>,
        field: Field,
        secure: Bool = false
    ) -> some View {
        AppInputField(title: title, text: text, isSecure: secure, isFocused: focusedField == field)
            .focused($focusedField, equals: field)
    }

    @ViewBuilder
    private var connectButton: some View {
        if provider == .firebase {
            AppWorkingButton(
                title: "Continue with Google",
                isWorking: firebaseAuthorizing || authManager.isLoading,
                action: connectFirebase
            )
            .disabled(!canConnect || firebaseAuthorizing || authManager.isLoading)
        } else {
            AppWorkingButton(title: "Connect \(provider.displayName)", isWorking: authManager.isLoading) {
                Task {
                    await authManager.loginHostingProvider(provider, credential: credential, metadata: metadata)
                    if authManager.error == nil { dismiss() }
                }
            }
            .disabled(!canConnect || authManager.isLoading)
        }
    }

    private func connectFirebase() {
        let normalizedProjectID = projectID.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !normalizedProjectID.isEmpty else { return }
        Task {
            firebaseAuthorizing = true
            authManager.error = nil
            defer { firebaseAuthorizing = false }
            do {
                let googleCredential = try await GoogleOAuthService.shared.authorizeFirebaseHosting()
                try Task.checkCancellation()
                var firebaseMetadata = [
                    "projectID": normalizedProjectID,
                    "firebaseAuthMode": "googleOAuth",
                ]
                if let subject = googleCredential.subject { firebaseMetadata["googleSubject"] = subject }
                if let email = googleCredential.email { firebaseMetadata["googleEmail"] = email }
                await authManager.loginHostingProvider(
                    .firebase,
                    credential: try googleCredential.keychainValue(),
                    metadata: firebaseMetadata
                )
                if authManager.error == nil { dismiss() }
            } catch is CancellationError {
                return
            } catch let oauthError as GoogleOAuthError where oauthError == .authorizationCancelled {
                return
            } catch {
                authManager.error = error.localizedDescription
            }
        }
    }

    private var metadata: [String: String] {
        switch provider {
        case .railway: ["railwayTokenType": railwayTokenType]
        case .fly: ["organization": organization]
        case .firebase: ["projectID": projectID, "firebaseAuthMode": "googleOAuth"]
        case .awsAmplify: ["accessKeyID": accessKeyID, "region": region, "sessionToken": sessionToken]
        default: [:]
        }
    }

    private var canConnect: Bool {
        if provider == .firebase {
            return !projectID.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                && GoogleOAuthService.shared.isConfigured
        }
        guard !credential.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return false }
        switch provider {
        case .fly: return !organization.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        case .awsAmplify:
            return !accessKeyID.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                && !region.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        default: return true
        }
    }

    private var credentialPlaceholder: String {
        switch provider {
        case .fly: "Fly.io access token"
        default: "\(provider.displayName) API token"
        }
    }

    private var instructionOne: String {
        switch provider {
        case .awsAmplify: "Create an IAM access key with Amplify permissions"
        case .firebase: "Enable the Firebase Hosting API for your Google Cloud project"
        default: "Open \(provider.displayName)’s token or API key page"
        }
    }

    private var instructionTwo: String {
        switch provider {
        case .railway: railwayTokenType == "project" ? "Copy a project token from Project Settings, or choose Account or workspace for a broader API token" : "Create an account or workspace token with the access you want Verceltics to use"
        case .fly: "Copy the token and your organization slug"
        case .firebase: "Use a Google account with access to that Firebase project"
        case .awsAmplify: "Copy the access key ID, secret and AWS region"
        default: "Create a token with the access you want Verceltics to use"
        }
    }
}
