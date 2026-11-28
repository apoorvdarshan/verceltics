import SwiftUI

/// A disposable workspace. No provider client, credential or purchase is needed.
struct SampleWorkspaceButton: View {
    @State private var isPresented = false

    var body: some View {
        Button("Explore sample data", systemImage: "play.circle") { isPresented = true }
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
            List {
                Section {
                    Text("Juniper Studio is a fictional account. Explore reports and try changes here without connecting a provider or buying Pro. Changes reset when you exit.")
                }
                Section("Hosting · Vercel") {
                    NavigationLink("Project analytics") { AnalyticsView(project: SampleProject.project, isSample: true) }
                    NavigationLink("Production deployment") {
                        DeploymentDetailView(project: SampleProject.project, deployment: SampleProject.deployment, isSample: true)
                    }
                }
                Section("Registrars · Namecheap") {
                    NavigationLink("juniper.example") { RegistrarDomainDetailView(account: account, domain: domain, isSample: true) }
                    NavigationLink("DNS records") { SampleDNSRecords(address: $dnsAddress) }
                }
                Section("Sites · PageSpeed Insights") {
                    NavigationLink("Site performance report") {
                        List {
                            Section("Mobile · juniper.example") {
                                CloudflareMetricCard(title: "Performance", value: "96 / 100", icon: "gauge.with.dots.needle.67percent", accent: AppTheme.signal)
                                LabeledContent("Largest contentful paint", value: "1.4 s")
                                LabeledContent("Cumulative layout shift", value: "0.03")
                                LabeledContent("Interaction to next paint", value: "105 ms")
                            }
                            Section("Sample report") {
                                LabeledContent("Last refreshed", value: refreshed.formatted(date: .omitted, time: .standard))
                                Button("Refresh report") { refreshed = .now }
                            }
                        }
                        .navigationTitle("Site performance")
                    }
                }
            }
            .navigationTitle("Sample workspace")
        }
        .safeAreaInset(edge: .bottom) {
            Button("Exit preview") { dismiss() }
                .buttonStyle(.borderedProminent)
                .frame(maxWidth: .infinity).padding(8).background(.bar)
                .accessibilityIdentifier("sample.exit")
        }
    }
}

private struct SampleDNSRecords: View {
    @Binding var address: String
    @State private var editing = false
    @State private var draft = ""

    var body: some View {
        List {
            Section("juniper.example") {
                LabeledContent("A · @", value: address)
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel("A record")
                    .accessibilityValue(address)
                    .accessibilityIdentifier("sample.address")
                LabeledContent("CNAME · www", value: "juniper.example")
                Button("Edit sample A record") { draft = address; editing = true }
            }
            if editing {
                Section("Choose a sample address") {
                    Picker("Address", selection: $draft) {
                        ForEach(["192.0.2.12", "192.0.2.24"], id: \.self) { Text($0) }
                    }.pickerStyle(.segmented)
                    Button("Save sample change") { address = draft; editing = false }
                    Button("Cancel", role: .cancel) { editing = false }
                }
            }
        }.navigationTitle("DNS records")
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
