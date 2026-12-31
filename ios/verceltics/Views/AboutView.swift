import SwiftUI
import StoreKit

struct AboutView: View {
    @Environment(AppUpdateChecker.self) private var appUpdateChecker
    @Environment(AppAppearanceStore.self) private var appearanceStore
    @Environment(PaywallManager.self) private var paywall
    @Environment(ProActions.self) private var pro
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.horizontalSizeClass) private var hSize
    @Environment(\.openURL) private var openURL
    @Environment(\.requestReview) private var requestReview

    @State private var tipStore = TipStore()
    @State private var showingIssueOptions = false
    @State private var showingFeatureOptions = false

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 0) {
                    VStack(spacing: 32) {
                        aboutSections
                        footer
                    }
                    .padding(.top, 12)
                }
                .frame(maxWidth: hSize == .regular ? 960 : .infinity)
                .frame(maxWidth: .infinity)
            }
            .background(AppTheme.canvas)
            .navigationTitle("About")
            .navigationBarTitleDisplayMode(.large)
            .task {
                await appUpdateChecker.checkForUpdates()
            }
        }
    }

    @ViewBuilder
    private var aboutSections: some View {
        if hSize == .regular {
            HStack(alignment: .top, spacing: 0) {
                VStack(spacing: 32) {
                    appSection
                    appearanceSection
                    linksSection
                    waysToHelpSection
                }
                VStack(spacing: 32) {
                    helpSection
                    accountSection
                    legalSection
                    TipSectionView(store: tipStore)
                }
            }
        } else {
            VStack(spacing: 32) {
                appSection
                appearanceSection
                linksSection
                waysToHelpSection
                TipSectionView(store: tipStore)
                helpSection
                accountSection
                legalSection
            }
        }
    }

    private var appSection: some View {
        SectionCard(title: "App") {
            updateCheckRow
            AppInsetDivider()
            SampleWorkspaceButton {
                AboutRowContent(icon: "play.circle", title: "Explore sample data", subtitle: "Try every screen without an account")
            }
        }
    }

    private var appearanceSection: some View {
        SectionCard(title: "Appearance") {
            VStack(alignment: .leading, spacing: 14) {
                appearancePicker
                Text(appearanceStore.selection.explanation)
                    .font(.footnote)
                    .foregroundStyle(AppTheme.textSecondary)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .padding(18)
        }
    }

    @ViewBuilder
    private var appearancePicker: some View {
        let selection = Binding(
            get: { appearanceStore.selection },
            set: { appearanceStore.select($0) }
        )

        if dynamicTypeSize.isAccessibilitySize {
            Picker("Appearance", selection: selection) {
                ForEach(AppAppearance.allCases) { appearance in
                    Label(appearance.title, systemImage: appearance.systemImage)
                        .tag(appearance)
                }
            }
            .pickerStyle(.menu)
            .tint(AppTheme.signal)
            .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
            .padding(.horizontal, 12)
            .background(AppTheme.surfaceRaised)
            .clipShape(RoundedRectangle(cornerRadius: AppTheme.controlRadius, style: .continuous))
            .accessibilityIdentifier("about.appearancePicker")
        } else {
            Picker("Appearance", selection: selection) {
                ForEach(AppAppearance.allCases) { appearance in
                    Label(appearance.title, systemImage: appearance.systemImage)
                        .tag(appearance)
                }
            }
            .pickerStyle(.segmented)
            .accessibilityIdentifier("about.appearancePicker")
        }
    }

    private var linksSection: some View {
        SectionCard(title: "Links") {
            AboutRow(icon: "globe", title: "Website", subtitle: "verceltics.com", url: "https://verceltics.com")
            AppInsetDivider()
            AboutRow(icon: "chevron.left.forwardslash.chevron.right", title: "Source code", subtitle: "github.com/apoorvdarshan/verceltics", url: "https://github.com/apoorvdarshan/verceltics")
            AppInsetDivider()
            AboutRow(icon: "building.2", title: "Follow on LinkedIn", subtitle: "linkedin.com/company/verceltics", url: "https://www.linkedin.com/company/verceltics")
            AppInsetDivider()
            AboutRow(icon: "at", title: "Follow on X", subtitle: "@apoorvdarshan", url: "https://x.com/apoorvdarshan")
            AppInsetDivider()
            AboutRow(icon: "camera", title: "Follow on Instagram", subtitle: "@apoorvxi", url: "https://www.instagram.com/apoorvxi/")
            AppInsetDivider()
            AboutRow(icon: "bubble.left.and.bubble.right", title: "Join Discord", subtitle: "Get help and share ideas", url: "https://discord.gg/qv5nsTmkxA")
        }
    }

    private var helpSection: some View {
        SectionCard(title: "Help") {
            AboutRow(icon: "envelope", title: "Contact", subtitle: "ad13dtu@gmail.com", url: "mailto:ad13dtu@gmail.com")
            AppInsetDivider()
            AboutRow(
                icon: "ant",
                title: "Report an issue",
                subtitle: "Choose GitHub or Discord",
                action: { showingIssueOptions = true }
            )
            .confirmationDialog("Report an issue", isPresented: $showingIssueOptions, titleVisibility: .visible) {
                Button("Report on GitHub") {
                    openFeedbackURL("https://github.com/apoorvdarshan/verceltics/issues/new?template=bug_report.yml")
                }
                Button("Report on Discord") {
                    openFeedbackURL("https://discord.gg/fcdja6gx5J")
                }
                Button("Cancel", role: .cancel) { }
            } message: {
                Text("Use GitHub to open the bug report form. No GitHub account? Choose Discord and use /bug in #bug-reports-ios.")
            }
            AppInsetDivider()
            AboutRow(
                icon: "lightbulb",
                title: "Request a feature",
                subtitle: "Choose GitHub or Discord",
                action: { showingFeatureOptions = true }
            )
            .confirmationDialog("Request a feature", isPresented: $showingFeatureOptions, titleVisibility: .visible) {
                Button("Request on GitHub") {
                    openFeedbackURL("https://github.com/apoorvdarshan/verceltics/issues/new?template=feature_request.yml")
                }
                Button("Request on Discord") {
                    openFeedbackURL("https://discord.gg/R798cm6n3h")
                }
                Button("Cancel", role: .cancel) { }
            } message: {
                Text("Use GitHub to open the feature request form. No GitHub account? Choose Discord and use /feature in #feature-requests.")
            }
        }
    }

    private func openFeedbackURL(_ address: String) {
        guard let url = URL(string: address) else { return }
        openURL(url)
    }

    private var waysToHelpSection: some View {
        SectionCard(title: "Ways to help") {
            AboutRow(
                icon: "star.bubble",
                title: "Rate Verceltics",
                subtitle: "Tap a star, no App Store needed",
                action: { requestReview() }
            )
            AppInsetDivider()
            ShareAppRow()
            AppInsetDivider()
            AboutRow(
                icon: "star",
                title: "Star on GitHub",
                subtitle: "Open the GitHub repository",
                url: "https://github.com/apoorvdarshan/verceltics"
            )
            AppInsetDivider()
            AboutRow(
                icon: "arrow.up.circle",
                title: "Upvote on Product Hunt",
                subtitle: "producthunt.com/products/verceltics-2",
                url: "https://www.producthunt.com/products/verceltics-2"
            )
        }
    }

    private var accountSection: some View {
        SectionCard(title: "Account") {
            switch paywall.membership {
            case .lifetime:
                proRow(subtitle: "Lifetime access")
            case .active:
                proRow(subtitle: "Active")
                AppInsetDivider()
                manageSubscriptionRow
            case .ending(let date):
                proRow(subtitle: endingSubtitle(date), action: pro.showPlans)
                AppInsetDivider()
                manageSubscriptionRow
            case .lapsed:
                proRow(subtitle: comebackSubtitle ?? freeSubtitle, action: pro.showPlans)
            case .none:
                proRow(subtitle: freeSubtitle, action: pro.showPlans)
            }
        }
        .task { await paywall.loadProducts() }
    }

    private var freeSubtitle: String { "Make changes and add more accounts" }

    private var comebackSubtitle: String? {
        paywall.comebackOffer.map { "Come back for \($0.price) for the first year" }
    }

    private func endingSubtitle(_ date: Date?) -> String {
        guard let date else { return comebackSubtitle ?? "Set not to renew" }
        let day = date.formatted(.dateTime.day().month(.wide))
        guard let offer = paywall.comebackOffer else { return "Ends on \(day)" }
        return "Ends on \(day). Stay for \(offer.price) for a year"
    }

    private func proRow(subtitle: String, action: (() -> Void)? = nil) -> some View {
        AboutRow(icon: "sparkles", title: "Verceltics Pro", subtitle: subtitle, action: action)
    }

    private var manageSubscriptionRow: some View {
        AboutRow(icon: "creditcard", title: "Manage subscription", subtitle: "Change plan or cancel", url: "https://apps.apple.com/account/subscriptions")
    }

    private var legalSection: some View {
        SectionCard(title: "Legal") {
            AboutRow(icon: "hand.raised", title: "Privacy policy", subtitle: "verceltics.com/privacy", url: "https://verceltics.com/privacy")
            AppInsetDivider()
            AboutRow(icon: "doc.text", title: "Terms of service", subtitle: "verceltics.com/terms", url: "https://verceltics.com/terms")
            AppInsetDivider()
            AboutRow(icon: "checkmark.seal", title: "License", subtitle: "MIT License", url: "https://github.com/apoorvdarshan/verceltics/blob/main/LICENSE")
        }
    }

    private var footer: some View {
        VStack(alignment: .leading, spacing: 10) {
            LogoLinesMark(width: 60)
                .padding(.bottom, 8)
            Text("Made by Apoorv Darshan")
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(AppTheme.textPrimary)

            Text("Verceltics is an independent app and is not affiliated with, endorsed by, or sponsored by any supported hosting platform, domain registrar, analytics provider, or webmaster service. All provider names and marks belong to their respective owners.")
                .font(.caption)
                .foregroundStyle(AppTheme.textSecondary)
                .lineSpacing(2)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, 16)
        .padding(.top, 12)
        .padding(.bottom, 40)
    }

    private var updateCheckRow: some View {
        Button {
            if appUpdateChecker.isUpdateAvailable {
                openURL(appUpdateChecker.appStoreURL)
            } else {
                Task { await appUpdateChecker.checkForUpdates(force: true) }
            }
        } label: {
            AboutRowContent(
                icon: updateIcon,
                iconColor: updateIconColor,
                title: updateTitle,
                subtitle: updateSubtitle
            )
        }
        .buttonStyle(PressScaleButtonStyle())
        .disabled(appUpdateChecker.isChecking)
    }

    private var updateIcon: String {
        if appUpdateChecker.isChecking { return "arrow.triangle.2.circlepath" }
        if appUpdateChecker.isUpdateAvailable { return "arrow.down.circle.fill" }
        if appUpdateChecker.errorMessage != nil { return "exclamationmark.triangle.fill" }
        return "checkmark.seal.fill"
    }

    private var updateIconColor: Color {
        if appUpdateChecker.isUpdateAvailable { return AppTheme.success }
        if appUpdateChecker.errorMessage != nil { return AppTheme.warning }
        return AppTheme.textSecondary
    }

    private var updateTitle: String {
        if appUpdateChecker.isUpdateAvailable { return "Update available" }
        return "Check for updates"
    }

    private var updateSubtitle: String {
        if appUpdateChecker.isChecking {
            return "Checking the App Store"
        }
        if let errorMessage = appUpdateChecker.errorMessage {
            return errorMessage
        }
        if appUpdateChecker.isUpdateAvailable, let latestVersion = appUpdateChecker.latestVersion {
            return "Version \(latestVersion) is ready"
        }
        if appUpdateChecker.hasChecked {
            return "Version \(appUpdateChecker.currentVersion) is current"
        }
        return "Version \(appUpdateChecker.currentVersion)"
    }
}

// MARK: - About Row

struct AboutRow: View {
    let icon: String
    let iconColor: Color
    let title: String
    let subtitle: String
    let url: String?
    let action: (() -> Void)?

    init(icon: String, iconColor: Color = AppTheme.textSecondary, title: String, subtitle: String, url: String? = nil, action: (() -> Void)? = nil) {
        self.icon = icon
        self.iconColor = iconColor
        self.title = title
        self.subtitle = subtitle
        self.url = url
        self.action = action
    }

    private var isInteractive: Bool { url != nil || action != nil }

    var body: some View {
        let content = AboutRowContent(
            icon: icon,
            iconColor: iconColor,
            title: title,
            subtitle: subtitle,
            showsChevron: isInteractive
        )

        if let action {
            Button(action: action) { content }
                .buttonStyle(PressScaleButtonStyle())
                .hoverEffect(.highlight)
        } else if let url, let link = URL(string: url) {
            Button { UIApplication.shared.open(link) } label: { content }
                .buttonStyle(PressScaleButtonStyle())
                .hoverEffect(.highlight)
        } else {
            content
        }
    }
}

struct AboutRowContent: View {
    let icon: String
    var iconColor: Color = AppTheme.textSecondary
    let title: String
    let subtitle: String
    var showsChevron: Bool = true

    var body: some View {
        HStack(spacing: 14) {
            Image(systemName: icon)
                .font(.title3)
                .foregroundStyle(iconColor)
                .frame(width: 24)

            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.body.weight(.medium))
                    .foregroundStyle(AppTheme.textPrimary)
                Text(subtitle)
                    .font(.footnote)
                    .foregroundStyle(AppTheme.textSecondary)
                    .lineLimit(2)
                    .truncationMode(.middle)
            }

            Spacer()

            if showsChevron {
                Image(systemName: "chevron.right")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(AppTheme.textSecondary)
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .frame(minHeight: 62)
        .contentShape(Rectangle())
    }
}
