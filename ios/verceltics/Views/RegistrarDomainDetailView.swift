import SwiftUI

struct RegistrarDomainDetailView: View {
    let account: RegistrarAccount
    let domain: RegistrarDomain
    var isSample = false
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass

    private var provider: RegistrarProvider { account.provider }

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: AppTheme.sectionSpacing) {
                    hero
                    LazyVGrid(columns: detailColumns, alignment: .leading, spacing: AppTheme.sectionSpacing) {
                        settings
                        nameservers
                    }
                    if !isSample { liveCatalogLink }
                }
                .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
                .padding(.top, 8)
                .padding(.bottom, 40)
                .appContentWidth(AppLayout.detailMaxWidth, horizontalSizeClass: horizontalSizeClass)
            }
        }
        .navigationTitle(domain.name)
        .navigationBarTitleDisplayMode(.large)
    }

    private var liveCatalogLink: some View {
        NavigationLink {
            ProviderFullAPICatalogView(account: account)
        } label: {
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 3) {
                    Text("Full \(provider.displayName) API")
                        .font(.headline)
                    Text("Search every read and write operation and see the raw response.")
                        .font(.footnote)
                        .foregroundStyle(AppTheme.textSecondary)
                        .multilineTextAlignment(.leading)
                }
                Spacer(minLength: 8)
                CloudflareChevron()
            }
            .foregroundStyle(AppTheme.textPrimary)
            .padding(18)
            .appSurface()
        }
        .buttonStyle(PressScaleButtonStyle())
    }

    private var detailColumns: [GridItem] {
        AppLayout.adaptiveColumns(
            for: horizontalSizeClass,
            regularMinimum: 340,
            regularMaximum: 450,
            spacing: 40
        )
    }

    private var hero: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .firstTextBaseline, spacing: 10) {
                Text(expiryValue)
                    .font(.heroNumber)
                    .foregroundStyle(needsAttention ? RunwayLine.color(daysLeft: domain.daysUntilExpiry) : AppTheme.textPrimary)
                Text(expiryLabel)
                    .font(.title3)
                    .foregroundStyle(AppTheme.textSecondary)
            }
            .accessibilityElement(children: .combine)

            DomainLifeline(domain: domain)
                .padding(.top, 14)

            if !isSample {
                HStack(spacing: 10) {
                    if let url = URL(string: "https://\(domain.name)") {
                        Button("Open website") { UIApplication.shared.open(url) }
                    }
                    if let url = provider.dashboardURL {
                        Button("Open \(provider.displayName)") { UIApplication.shared.open(url) }
                    }
                }
                .buttonStyle(AppSecondaryButtonStyle(fillsWidth: true))
                .lineLimit(1)
                .minimumScaleFactor(0.8)
                .frame(maxWidth: 470)
                .padding(.top, 26)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var needsAttention: Bool { (domain.daysUntilExpiry ?? 365) <= 30 }

    private var settings: some View {
        AppSection(title: "Settings") {
            AppRowGroup {
                AppDetailRow(title: "Status", value: (domain.status ?? "Unknown").sentenceCased.capitalizedFirst)
                AppDetailRow(title: "Auto-renew", value: booleanText(domain.autoRenew))
                AppDetailRow(title: "Transfer lock", value: booleanText(domain.locked))
                AppDetailRow(title: "WHOIS privacy", value: booleanText(domain.privacyEnabled))
                AppDetailRow(title: "Registrar", value: provider.displayName)
            }
        }
    }

    private var nameservers: some View {
        AppSection(title: "Nameservers") {
            if domain.nameservers.isEmpty {
                Text("\(provider.displayName) didn’t include nameservers in its list. The full API has them.")
                    .font(.footnote)
                    .foregroundStyle(AppTheme.textSecondary)
            } else {
                AppRowGroup {
                    ForEach(domain.nameservers, id: \.self) { value in
                        Text(value)
                            .font(.mono(size: 14))
                            .foregroundStyle(AppTheme.textPrimary)
                            .textSelection(.enabled)
                            .frame(maxWidth: .infinity, minHeight: 50, alignment: .leading)
                            .padding(.horizontal, 18)
                    }
                }
            }
        }
    }

    private var expiryValue: String {
        guard let days = domain.daysUntilExpiry else { return "—" }
        return abs(days).formatted()
    }

    private var expiryLabel: String {
        guard let days = domain.daysUntilExpiry else { return "No expiry date" }
        return days < 0 ? "days since it expired" : (days == 1 ? "day left" : "days left")
    }

    private func booleanText(_ value: Bool?) -> String {
        switch value { case true: "On"; case false: "Off"; case nil: "Unknown" }
    }
}

/// The domain's whole life on one line: registered, today, expiry.
private struct DomainLifeline: View {
    let domain: RegistrarDomain

    private var elapsed: Double? {
        guard let created = domain.createdAt, let expires = domain.expiresAt, expires > created else { return nil }
        return min(max(Date.now.timeIntervalSince(created) / expires.timeIntervalSince(created), 0), 1)
    }

    var body: some View {
        let color = RunwayLine.color(daysLeft: domain.daysUntilExpiry)
        VStack(alignment: .leading, spacing: 12) {
            if let elapsed {
                GeometryReader { geometry in
                    let stop: CGFloat = 13
                    let travel = geometry.size.width - stop
                    let today = travel * elapsed
                    ZStack(alignment: .leading) {
                        Capsule().fill(AppTheme.track).frame(height: AppTheme.lineWidth)
                        Capsule()
                            .fill(color)
                            .frame(width: geometry.size.width - today, height: AppTheme.lineWidth)
                            .offset(x: today)
                        Circle().fill(AppTheme.textTertiary).frame(width: stop, height: stop)
                        Circle()
                            .strokeBorder(color, lineWidth: 4)
                            .frame(width: 19, height: 19)
                            .background(AppTheme.canvas, in: Circle())
                            .padding(RailMetrics.gap - 1)
                            .background(AppTheme.canvas, in: Circle())
                            .offset(x: min(max(today - 6, 10), travel - 22))
                        Circle().fill(color).frame(width: stop, height: stop).offset(x: travel)
                    }
                    .frame(maxHeight: .infinity)
                }
                .frame(height: 26)
                .accessibilityHidden(true)
            } else {
                RunwayLine(daysLeft: domain.daysUntilExpiry)
            }
            HStack(alignment: .top) {
                if let created = domain.createdAt { date("Registered", created, .leading) }
                Spacer(minLength: 16)
                if let expires = domain.expiresAt { date("Expires", expires, .trailing) }
            }
        }
    }

    private func date(_ label: String, _ date: Date, _ alignment: HorizontalAlignment) -> some View {
        VStack(alignment: alignment, spacing: 1) {
            Text(label)
                .font(.caption)
                .foregroundStyle(AppTheme.textSecondary)
            Text(date.formatted(date: .abbreviated, time: .omitted))
                .font(.subheadline.weight(.medium))
                .foregroundStyle(AppTheme.textPrimary)
        }
        .accessibilityElement(children: .combine)
    }
}
