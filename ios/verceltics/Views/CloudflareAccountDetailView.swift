import SwiftUI

struct CloudflareAccountDetailView: View {
    let api: CloudflareAPI
    let account: CloudflareAccountSummary
    let email: String
    let zoneCount: Int
    let pagesCount: Int
    let workerCount: Int

    @Environment(\.horizontalSizeClass) private var horizontalSizeClass

    var body: some View {
        ZStack {
            AppTheme.canvas.ignoresSafeArea()

            ScrollView {
                VStack(alignment: .leading, spacing: 28) {
                    CloudflareDetailHeader(subtitle: email, metrics: [
                        LineMetric(title: "Zones", value: zoneCount.formatted(), color: AppTheme.lineHosting),
                        LineMetric(title: "Pages", value: pagesCount.formatted(), color: AppTheme.lineRegistrars),
                        LineMetric(title: "Workers", value: workerCount.formatted(), color: AppTheme.lineSites),
                    ])

                    operationsLink
                    accountPanel
                    securityPanel
                }
                .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
                .padding(.top, 2)
                .padding(.bottom, 32)
                .frame(maxWidth: horizontalSizeClass == .regular ? 760 : .infinity)
                .frame(maxWidth: .infinity)
            }
        }
        .navigationTitle(account.name)
        .navigationBarTitleDisplayMode(.large)
        .tint(AppTheme.lineHosting)
    }

    private var operationsLink: some View {
        NavigationLink {
            CloudflareAccountOperationsView(api: api, account: account, email: email)
        } label: {
            CloudflareResourceRow(
                icon: "switch.2",
                title: "Account operations",
                subtitle: "Members, roles, policies and the audit log"
            )
        }
        .buttonStyle(.plain)
        .appSurface()
    }

    private var accountPanel: some View {
        CloudflareGroup(title: "Identity") {
            CloudflareDetailRow(icon: "number", title: "Account ID", value: account.id)
            CloudflareDetailRow(icon: "building.2", title: "Name", value: account.name)
            CloudflareDetailRow(icon: "person.text.rectangle", title: "Type", value: account.type?.capitalized ?? "Standard")
            CloudflareDetailRow(icon: "envelope.fill", title: "Signed in as", value: email)
            if let createdDate = account.createdDate {
                CloudflareDetailRow(
                    icon: "calendar",
                    title: "Created",
                    value: createdDate.formatted(date: .abbreviated, time: .shortened)
                )
            }
        }
    }

    private var securityPanel: some View {
        CloudflareGroup(title: "Security policy") {
            CloudflareDetailRow(
                icon: "person.badge.shield.checkmark.fill",
                title: "Two-factor sign-in",
                value: twoFactorText,
                valueColor: account.settings?.enforceTwoFactor == true
                    ? CloudflareStyle.green
                    : AppTheme.textPrimary
            )
            CloudflareDetailRow(
                icon: "exclamationmark.bubble.fill",
                title: "Abuse contact",
                value: account.settings?.abuseContactEmail ?? "Not returned"
            )
        }
    }


    private var twoFactorText: String {
        guard let value = account.settings?.enforceTwoFactor else { return "Not returned" }
        return value ? "Required" : "Not required"
    }

}
