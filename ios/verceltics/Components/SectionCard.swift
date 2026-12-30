import SwiftUI

/// Titled group of rows used by About and other settings-style screens.
struct SectionCard<Content: View>: View {
    let title: String
    @ViewBuilder var content: () -> Content

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(title)
                .font(.title3)
                .foregroundStyle(AppTheme.textPrimary)
                .accessibilityAddTraits(.isHeader)

            VStack(spacing: 0) {
                content()
            }
            .appSurface()
        }
        .padding(.horizontal, 20)
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// Share-the-app row used in About's support section.
struct ShareAppRow: View {
    var body: some View {
        let message = """
        Verceltics — hosting, domains, deployments, analytics, search, speed, and uptime on iPhone and iPad. Open source, no ads.

        App Store: https://apps.apple.com/us/app/verceltics/id6761645656
        Website: https://verceltics.com
        """
        ShareLink(item: message) {
            AboutRowContent(
                icon: "square.and.arrow.up",
                title: "Share Verceltics",
                subtitle: "Tell others about the app"
            )
        }
        .buttonStyle(PressScaleButtonStyle())
        .hoverEffect(.highlight)
    }
}
