import SwiftUI

/// A disposable workspace. No provider client, credential or purchase is needed.
struct SampleWorkspaceButton<Label: View>: View {
    @ViewBuilder let label: () -> Label
    @State private var isPresented = false

    var body: some View {
        Button { isPresented = true } label: { label() }
            .buttonStyle(PressScaleButtonStyle())
            .accessibilityLabel("Explore sample data")
            .accessibilityIdentifier("sample.open")
            .fullScreenCover(isPresented: $isPresented) { SampleWorkspaceView() }
    }
}

struct SampleWorkspaceView: View {
    @Environment(\.dismiss) private var dismiss
    @State private var account = RegistrarAccount(provider: .namecheap, name: "Juniper Studio", primaryCredential: "")
    @State private var domain = RegistrarDomain(
        name: "juniper.example", status: "active", createdAt: .now.addingTimeInterval(-86400 * 310),
        expiresAt: .now.addingTimeInterval(86400 * 55), autoRenew: true, locked: true, privacyEnabled: true,
        nameservers: ["ns1.juniper.example", "ns2.juniper.example"], metadata: [:]
    )
    @State private var dnsAddress = "192.0.2.12"
    @State private var refreshed = Date.now

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    Text("A made-up account to look around in. Everything you change resets when you leave.")
                        .font(.body)
                        .foregroundStyle(AppTheme.textSecondary)
                        .fixedSize(horizontal: false, vertical: true)

                    line("Hosting", color: AppTheme.lineHosting) {
                        ProviderMark(provider: .vercel, size: 18)
                    } first: {
                        stopLink("Project analytics", detail: "Visitors, pages and referrers", color: AppTheme.lineHosting) {
                            AnalyticsView(project: SampleProject.project, isSample: true)
                        }
                    } last: {
                        stopLink("Production deployment", detail: "Commit, branch and build events", color: AppTheme.lineHosting, isLast: true) {
                            DeploymentDetailView(project: SampleProject.project, deployment: SampleProject.deployment, isSample: true)
                        }
                    }

                    line("Registrars", color: AppTheme.lineRegistrars) {
                        RegistrarMark(provider: .namecheap, size: 36)
                    } first: {
                        stopLink("juniper.example", detail: "Expires in 55 days", color: AppTheme.lineRegistrars) {
                            RegistrarDomainDetailView(account: account, domain: domain, isSample: true)
                        }
                    } last: {
                        stopLink("DNS records", detail: "Edit a sample record", color: AppTheme.lineRegistrars, isLast: true) {
                            SampleDNSRecords(address: $dnsAddress)
                        }
                    }

                    line("Sites", color: AppTheme.lineSites) {
                        SiteProviderMark(provider: .pageSpeed, size: 20)
                    } first: {
                        EmptyView()
                    } last: {
                        stopLink("Site performance report", detail: "Mobile scores and Core Web Vitals", color: AppTheme.lineSites, isLast: true) {
                            SampleSiteReport(refreshed: $refreshed)
                        }
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 2)
                .padding(.bottom, 32)
                .frame(maxWidth: AppLayout.formMaxWidth, alignment: .leading)
                .frame(maxWidth: .infinity)
            }
            .background(AppTheme.canvas)
            .navigationTitle("Sample workspace")
            .navigationBarTitleDisplayMode(.large)
        }
        .safeAreaInset(edge: .bottom) {
            Button("Exit preview") { dismiss() }
                .buttonStyle(AppPrimaryButtonStyle(fill: AppTheme.textPrimary, label: AppTheme.canvas))
                .frame(maxWidth: 460)
                .padding(.horizontal, 16)
                .padding(.vertical, 8)
                .frame(maxWidth: .infinity)
                .background(AppTheme.canvas)
                .accessibilityIdentifier("sample.exit")
        }
    }

    private func line<Mark: View, First: View, Last: View>(
        _ title: String,
        color: Color,
        @ViewBuilder mark: @escaping () -> Mark,
        @ViewBuilder first: () -> First,
        @ViewBuilder last: () -> Last
    ) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            RailRow(position: RailPosition(isFirst: true), color: color) {
                RailStop(isRound: true, content: mark)
            } content: {
                Text(title)
                    .font(.title3)
                    .foregroundStyle(AppTheme.textPrimary)
                    .accessibilityAddTraits(.isHeader)
            }
            first()
            last()
        }
    }

    private func stopLink<Destination: View>(
        _ title: String,
        detail: String,
        color: Color,
        isLast: Bool = false,
        @ViewBuilder destination: @escaping () -> Destination
    ) -> some View {
        NavigationLink(destination: destination) {
            RailRow(position: RailPosition(isLast: isLast), color: color) {
                Circle()
                    .fill(color)
                    .frame(width: RailMetrics.smallStop, height: RailMetrics.smallStop)
                    .padding(RailMetrics.gap)
                    .background(AppTheme.canvas, in: Circle())
            } content: {
                HStack(spacing: 12) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(title)
                            .font(.headline)
                            .foregroundStyle(AppTheme.textPrimary)
                        Text(detail)
                            .font(.subheadline)
                            .foregroundStyle(AppTheme.textSecondary)
                    }
                    Spacer(minLength: 0)
                    CloudflareChevron()
                }
            }
        }
        .buttonStyle(PressScaleButtonStyle())
        .accessibilityLabel(title)
        .accessibilityHint(detail)
    }
}

private struct SampleSiteReport: View {
    @Binding var refreshed: Date

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: AppTheme.sectionSpacing) {
                AppSection(title: "Mobile scores") {
                    VStack(spacing: 20) {
                        ScoreLine(label: "Performance", score: 96)
                        ScoreLine(label: "Accessibility", score: 100)
                        ScoreLine(label: "Best practices", score: 82)
                        ScoreLine(label: "SEO", score: 92)
                    }
                }
                AppSection(title: "Core Web Vitals") {
                    AppRowGroup {
                        AppDetailRow(title: "Largest contentful paint", value: "1.4 s")
                        AppDetailRow(title: "Cumulative layout shift", value: "0.03")
                        AppDetailRow(title: "Interaction to next paint", value: "105 ms")
                    }
                }
                VStack(alignment: .leading, spacing: 12) {
                    Text("Last refreshed at \(refreshed.formatted(date: .omitted, time: .standard))")
                        .font(.footnote)
                        .foregroundStyle(AppTheme.textSecondary)
                    Button("Refresh report") { refreshed = .now }
                        .buttonStyle(AppSecondaryButtonStyle())
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 32)
            .frame(maxWidth: AppLayout.formMaxWidth, alignment: .leading)
            .frame(maxWidth: .infinity)
        }
        .background(AppTheme.canvas)
        .navigationTitle("juniper.example")
        .navigationBarTitleDisplayMode(.large)
    }
}

private struct SampleDNSRecords: View {
    @Binding var address: String
    @State private var editing = false
    @State private var draft = ""

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: AppTheme.sectionSpacing) {
                AppSection(title: "juniper.example") {
                    AppRowGroup {
                        AppDetailRow(title: "A record for @", value: address, isCode: true)
                            .accessibilityElement(children: .ignore)
                            .accessibilityLabel("A record")
                            .accessibilityValue(address)
                            .accessibilityIdentifier("sample.address")
                        AppDetailRow(title: "CNAME record for www", value: "juniper.example", isCode: true)
                    }
                    if !editing {
                        Button("Edit sample A record") { draft = address; editing = true }
                            .buttonStyle(AppSecondaryButtonStyle())
                    }
                }
                if editing {
                    AppSection(title: "Choose a sample address") {
                        Picker("Address", selection: $draft) {
                            ForEach(["192.0.2.12", "192.0.2.24"], id: \.self) { Text($0) }
                        }
                        .pickerStyle(.segmented)
                        .controlSize(.large)
                        HStack(spacing: 10) {
                            Button("Save sample change") { address = draft; editing = false }
                                .buttonStyle(AppPrimaryButtonStyle())
                            Button("Cancel", role: .cancel) { editing = false }
                                .buttonStyle(AppSecondaryButtonStyle())
                        }
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 32)
            .frame(maxWidth: AppLayout.formMaxWidth, alignment: .leading)
            .frame(maxWidth: .infinity)
        }
        .background(AppTheme.canvas)
        .navigationTitle("DNS records")
        .navigationBarTitleDisplayMode(.large)
    }
}

/// No public hostnames: the project icon uses its local fallback and no live links are offered.
enum SampleProject {
    static let project = Project(id: "sample-juniper", name: "Juniper Studio", accountId: nil, framework: "nextjs",
                                 latestDeployments: nil, updatedAt: nil, targets: nil, link: nil, customEnvironments: nil)
    static let deployment = RecentDeployment(uid: "sample-production", name: "Juniper Studio", url: nil, inspectorUrl: nil,
                                             state: "READY", readyState: "READY", target: "production",
                                             createdAt: Int(Date.now.timeIntervalSince1970) - 600,
                                             meta: .init(githubCommitMessage: "Publish spring collection", githubCommitRef: "main",
                                                         githubCommitSha: "c108abcd", githubCommitAuthorName: "Juniper Studio",
                                                         githubOrg: nil, githubRepo: nil), creator: nil)

    static func traffic(range: TimeRange, environment: VercelEnvironment) -> AnalyticsData {
        let days = max(1, Int(-range.interval / 86400))
        let scale = environment == .preview ? 1 : (environment == .production ? 4 : 5)
        let now = Date.now
        var data = AnalyticsData()
        let points = (0..<7).map { index in
            let date = now.addingTimeInterval(range.interval * Double(6 - index) / 7)
            let visitors = (12 + index % 3 * 4 + index) * days * scale
            return TimeseriesPoint(key: date.ISO8601Format(), total: visitors * 2, devices: visitors, bounceRate: nil)
        }
        data.timeseries = points
        let visitors = points.reduce(0) { $0 + $1.devices }
        data.overview = AnalyticsOverview(total: visitors * 2, devices: visitors, bounceRate: nil)
        data.pages = [BreakdownItem(key: "/", visitors: visitors / 2, pageViews: visitors),
                      BreakdownItem(key: "/collection", visitors: visitors - visitors / 2, pageViews: visitors)]
        data.referrers = [BreakdownItem(key: "Direct", visitors: visitors, pageViews: visitors * 2)]
        return data
    }
}
