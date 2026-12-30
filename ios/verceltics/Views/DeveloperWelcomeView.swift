import SwiftUI

struct DeveloperWelcomeView: View {
    @Environment(DeveloperWelcomeStore.self) private var welcome
    @Environment(\.openURL) private var openURL
    @AccessibilityFocusState private var headingIsFocused: Bool

    var body: some View {
        GeometryReader { geometry in
            ZStack {
                // A blocking backdrop with no dismissal gesture. This is a
                // root overlay, so no sheet swipe or system dismissal can
                // accidentally acknowledge the introduction.
                Color.black.opacity(0.48)
                    .ignoresSafeArea()
                    .accessibilityHidden(true)

                card
                    .frame(maxWidth: 460)
                    .frame(maxHeight: max(0, min(680, geometry.size.height - 32)))
                    .padding(.horizontal, 20)
                    .padding(.vertical, 16)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("developerWelcome")
        .onAppear { headingIsFocused = true }
    }

    private var card: some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    introduction
                        .padding(.horizontal, 24)

                    VStack(spacing: 0) {
                        ForEach(DeveloperWelcomeLink.allCases) { link in
                            linkButton(link)
                            if link != DeveloperWelcomeLink.allCases.last { AppInsetDivider(leading: 62) }
                        }
                    }
                }
                .padding(.top, 28)
                .padding(.bottom, 12)
            }
            .scrollBounceBehavior(.basedOnSize)

            Button("Close") {
                welcome.close()
            }
            .buttonStyle(AppPrimaryButtonStyle(fill: AppTheme.textPrimary, label: AppTheme.canvas))
            .accessibilityHint("Dismiss this welcome permanently on this device.")
            .accessibilityIdentifier("developerWelcome.close")
            .padding(.horizontal, 24)
            .padding(.top, 8)
            .padding(.bottom, 22)
        }
        .background(AppTheme.canvas)
        .clipShape(RoundedRectangle(cornerRadius: 34, style: .continuous))
    }

    private var introduction: some View {
        VStack(alignment: .leading, spacing: 12) {
            LogoLinesMark(width: 72)
                .padding(.bottom, 10)

            Text("Meet the developer")
                .font(.title)
                .foregroundStyle(AppTheme.textPrimary)
                .fixedSize(horizontal: false, vertical: true)
                .accessibilityAddTraits(.isHeader)
                .accessibilityFocused($headingIsFocused)

            Text("Hi, I’m Apoorv. I build Verceltics independently. Say hello, share feedback, or help more people discover the app.")
                .font(.body)
                .foregroundStyle(AppTheme.textSecondary)
                .fixedSize(horizontal: false, vertical: true)
        }
    }

    private func linkButton(_ link: DeveloperWelcomeLink) -> some View {
        Button {
            guard let url = URL(string: link.address) else { return }
            // External navigation leaves the welcome pending and visible
            // when the user returns, including after the app is terminated.
            openURL(url)
        } label: {
            HStack(spacing: 14) {
                Image(systemName: link.icon)
                    .font(.title3)
                    .foregroundStyle(AppTheme.textSecondary)
                    .frame(width: 24)
                    .accessibilityHidden(true)

                VStack(alignment: .leading, spacing: 2) {
                    Text(link.title)
                        .font(.body.weight(.medium))
                        .foregroundStyle(AppTheme.textPrimary)
                    Text(link.subtitle)
                        .font(.footnote)
                        .foregroundStyle(AppTheme.textSecondary)
                }
                .fixedSize(horizontal: false, vertical: true)

                Spacer(minLength: 4)

                Image(systemName: "arrow.up.right")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(AppTheme.textSecondary)
                    .accessibilityHidden(true)
            }
            .padding(.horizontal, 24)
            .padding(.vertical, 10)
            .frame(maxWidth: .infinity, minHeight: 60, alignment: .leading)
            .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleButtonStyle())
        .accessibilityHint("Opens an external link. This welcome stays open.")
        .accessibilityIdentifier("developerWelcome.link.\(link.rawValue)")
    }
}

private enum DeveloperWelcomeLink: String, CaseIterable, Identifiable {
    case x
    case instagram
    case productHunt
    case github
    case discord

    var id: Self { self }

    var title: String {
        switch self {
        case .x: "Follow on X"
        case .instagram: "Follow on Instagram"
        case .productHunt: "Vote on Product Hunt"
        case .github: "Star on GitHub"
        case .discord: "Join Discord"
        }
    }

    var subtitle: String {
        switch self {
        case .x: "@apoorvdarshan"
        case .instagram: "@apoorvxi"
        case .productHunt: "Support the Verceltics launch"
        case .github: "Explore the open-source project"
        case .discord: "Get help and share ideas"
        }
    }

    var icon: String {
        switch self {
        case .x: "at"
        case .instagram: "camera"
        case .productHunt: "arrow.up.circle"
        case .github: "star"
        case .discord: "bubble.left.and.bubble.right"
        }
    }

    var address: String {
        switch self {
        case .x: "https://x.com/apoorvdarshan"
        case .instagram: "https://www.instagram.com/apoorvxi/"
        case .productHunt: "https://www.producthunt.com/products/verceltics-2"
        case .github: "https://github.com/apoorvdarshan/verceltics"
        case .discord: "https://discord.gg/qv5nsTmkxA"
        }
    }
}
