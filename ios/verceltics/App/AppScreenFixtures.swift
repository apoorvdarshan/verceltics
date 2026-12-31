#if DEBUG
import RevenueCat
import SwiftUI

/// Opens one screen with offline sample accounts, for design review and store
/// screenshots: `-uiTesting -uiTestingScreen analytics`. Simulator only.
@MainActor
enum AppScreenFixtures {
    static let argument = "-uiTestingScreen"
    private static let token = "fixture-only"

    enum Screen: String {
        case hosting, registrars, sites, about
        case analytics, deployment, domain, service, provider
        case welcome, connect, token, paywall, plans, comeback, developer, sample, loading, empty
        case cloudflare, zone, pages, worker, storage, security, catalog, resource, search, speed
        case account, accountOperations, zoneOperations, pagesOperations, workerOperations, products, datasets, explorer, dns
    }

    static var screen: Screen? {
        guard UITestEnvironment.isUITesting else { return nil }
        let arguments = ProcessInfo.processInfo.arguments
        guard let index = arguments.firstIndex(of: argument), arguments.indices.contains(index + 1) else { return nil }
        return Screen(rawValue: arguments[index + 1])
    }

    // MARK: Stores

    static let vercelAccount = VercelAccount(name: "Juniper Studio", token: token, provider: .vercel, email: "studio@juniper.example")
    static let netlifyAccount = VercelAccount(name: "Juniper Studio", token: token, provider: .netlify, email: "studio@juniper.example")
    static let registrarAccount = RegistrarAccount(provider: .namecheap, name: "Juniper Studio", primaryCredential: token)
    private static let siteAccountID = UUID(uuidString: "6E12A0C4-8C46-4261-A21E-32E7F1724E1D")!

    private static let managerWithPlans = makeManagerWithPlans()
    private static let managerWithComeback: PaywallManager = {
        let manager = makeManagerWithPlans()
        manager.membership = .lapsed
        manager.comebackOffer = ComebackOffer(price: "$7.99", promotionalOffer: nil)
        return manager
    }()

    private static func makeManagerWithPlans() -> PaywallManager {
        let plan = { (id: String, type: PackageType, name: String, amount: Decimal, unit: SubscriptionPeriod.Unit?) in
            Package(
                identifier: id, packageType: type,
                storeProduct: TestStoreProduct(
                    localizedTitle: name, price: amount, localizedPriceString: "$\(amount)", productIdentifier: id,
                    productType: unit == nil ? .nonConsumable : .autoRenewableSubscription, localizedDescription: name,
                    subscriptionPeriod: unit.map { SubscriptionPeriod(value: 1, unit: $0) }
                ).toStoreProduct(),
                offeringIdentifier: "default", webCheckoutUrl: nil
            )
        }
        let manager = PaywallManager.withoutRevenueCatForTesting()
        manager.packages = [
            plan(PaywallManager.yearlyProductID, .annual, "Yearly", Decimal(string: "14.99")!, .year),
            plan(PaywallManager.monthlyProductID, .monthly, "Monthly", Decimal(string: "2.99")!, .month),
            plan(PaywallManager.lifetimeProductID, .lifetime, "Lifetime", Decimal(string: "29.99")!, nil),
        ]
        return manager
    }

    private static let googleCredential: String = {
        let credential = GoogleOAuthCredential(
            accessToken: token, refreshToken: nil, tokenType: "Bearer", scopes: [], expiresAt: .distantFuture
        )
        return (try? JSONEncoder().encode(credential).base64EncodedString()) ?? token
    }()
    private static let speedAccountID = UUID(uuidString: "0B7C6C52-0B0B-4B7E-9C55-3C1B5D2A9A10")!

    static func makeAuthManager() -> AuthManager {
        ProjectsViewModel.seedForUITests(projects, token: token)
        AnalyticsViewModel.seedForUITests(
            traffic, deployments: deployments, domains: ["studio.example", "www.studio.example", "studio-web.vercel.app"],
            project: projects[0], token: token
        )
        return AuthManager(ephemeralAccounts: [vercelAccount])
    }

    static func makeRegistrarStore() -> RegistrarStore {
        RegistrarDashboardViewModel.seedForUITests(domains, account: registrarAccount)
        return RegistrarStore(ephemeralAccounts: [registrarAccount])
    }

    static func makeSiteStore() -> SiteStore {
        let account = SiteIntegrationAccount(
            id: siteAccountID, provider: .googleAnalytics, name: "Juniper Studio", credential: googleCredential
        )
        let resources = [
            site("studio.example", users: 12_463, sessions: 18_304),
            site("commerce.example", users: 8_120, sessions: 11_562),
            site("docs.example", users: 4_047, sessions: 6_014),
        ] + (fillsLargeScreen ? [
            site("launch-kit.example", users: 3_310, sessions: 4_902),
            site("newsletter.example", users: 2_785, sessions: 3_640),
            site("juniper.example", users: 2_214, sessions: 3_187),
            site("handbook.example", users: 1_906, sessions: 2_455),
            site("status.example", users: 1_122, sessions: 1_398),
        ] : [])
        let total = { (index: Int) in resources.reduce(0) { $0 + $1.metrics[index].value } }
        let snapshot = SiteIntegrationSnapshot(
            accountID: siteAccountID, provider: .googleAnalytics, resources: resources,
            metrics: [metric("activeUsers", "Active users", total(0)), metric("sessions", "Sessions", total(1))],
            status: "Connected", updatedAt: .now
        )
        let speed = SiteIntegrationAccount(id: speedAccountID, provider: .pageSpeed, name: "juniper.example", credential: token)
        let speedSnapshot = SiteIntegrationSnapshot(
            accountID: speedAccountID, provider: .pageSpeed,
            resources: [SiteIntegrationResource(
                id: "https://juniper.example", provider: .pageSpeed, name: "juniper.example", subtitle: nil,
                url: URL(string: "https://juniper.example"), status: nil, updatedAt: .now, metrics: []
            )],
            metrics: [], status: "Connected", updatedAt: .now
        )
        let opensSpeed = screen == .speed
        return SiteStore(
            ephemeralAccounts: opensSpeed ? [speed] : [account],
            activeAccountID: opensSpeed ? speedAccountID : siteAccountID,
            snapshots: opensSpeed ? [speedAccountID: speedSnapshot] : [siteAccountID: snapshot]
        )
    }

    // MARK: Screens

    @ViewBuilder
    static func view(for screen: Screen) -> some View {
        switch screen {
        case .hosting: tabs(.hosting)
        case .registrars: tabs(.registrars)
        case .sites: tabs(.sites)
        case .about: NavigationStack { AboutView() }
        case .analytics: NavigationStack { AnalyticsView(project: projects[0], initialToken: token) }
        case .deployment:
            NavigationStack { DeploymentDetailView(project: projects[0], deployment: deployments[1], isSample: true) }
        case .domain:
            NavigationStack { RegistrarDomainDetailView(account: registrarAccount, domain: domains[0]) }
        case .service: NavigationStack { SiteIntegrationProviderDetailView(accountID: siteAccountID) }
        case .provider: HostingDashboardView(account: netlifyAccount)
        case .welcome: FirstConnectionWelcomeView {}
        case .connect: LoginView()
        case .token: HostingProviderCredentialView(provider: .railway) {}
        case .sample: SampleWorkspaceView()
        case .paywall: PaywallView()
        case .plans: PaywallView().environment(Self.managerWithPlans)
        case .comeback: PaywallView().environment(Self.managerWithComeback)
        case .developer: DeveloperWelcomeView()
        case .loading: AppDashboardLoadingView()
        case .cloudflare:
            CloudflareDashboardView(authenticationMode: .globalAPIKey, email: "studio@juniper.example", credential: token)
        case .zone, .pages, .worker, .storage, .security, .catalog, .account, .accountOperations, .zoneOperations,
             .pagesOperations, .workerOperations, .products, .datasets, .explorer, .dns:
            CloudflareFixtureLoader(screen: screen)
        case .resource:
            NavigationStack {
                HostingResourceDetailView(account: netlifyAccount, resource: HostingResource(
                    id: "cafe-juniper", name: "cafe-juniper", subtitle: "cafe.example", url: "https://cafe.example",
                    status: "current", region: nil, kind: "Site", updatedAt: .now, metadata: [:]
                ))
            }
        case .search:
            NavigationStack {
                SearchConsoleDetailView(
                    account: SiteIntegrationAccount(provider: .googleSearchConsole, name: "Juniper Studio", credential: googleCredential),
                    initialSiteURL: "sc-domain:juniper.example", refreshAccount: nil
                )
            }
        case .speed: NavigationStack { SiteIntegrationProviderDetailView(accountID: speedAccountID) }
        case .empty:
            AppEmptyState(
                icon: "server.rack", title: "No hosting account",
                message: "Connect a hosting platform to see projects, deployments, logs, domains and analytics.",
                actionTitle: "Connect hosting", insetsFromEdge: true
            ) {}
        }
    }

    private static func tabs(_ workspace: PrimaryWorkspace) -> some View {
        MainTabView(performsUpdateCheck: false, performsAutomaticRefresh: false, initialWorkspace: workspace)
    }

    // MARK: Data

    /// An iPad shows about twice as many rows, so it gets more of them.
    private static let fillsLargeScreen = UIDevice.current.userInterfaceIdiom == .pad

    static let projects: [Project] = [
        project("studio-web", "studio.example", "nextjs", "Ship the pricing page refresh", minutesAgo: 29),
        project("commerce-store", "commerce.example", "nextjs", "Fix cart totals rounding", minutesAgo: 190),
        project("docs", "docs.example", "astro", "Add the webhook guide", minutesAgo: 1_500),
        project("launch-kit", "launch-kit.example", "sveltekit", "Tighten the hero copy", minutesAgo: 4_400),
        project("newsletter", "newsletter.example", "remix", "Move sign-up to the edge", minutesAgo: 13_100),
    ] + (fillsLargeScreen ? [
        project("status-page", "status.example", "sveltekit", "Show incidents by region", minutesAgo: 15_200),
        project("handbook", "handbook.example", "astro", "Update the on-call guide", minutesAgo: 18_900),
        project("brand-assets", "brand.example", "vite", "Add the new logo files", minutesAgo: 24_500),
        project("event-landing", "events.example", "nextjs", "Swap the speaker photos", minutesAgo: 31_000),
        project("careers", "careers.example", "nextjs", "Open two design roles", minutesAgo: 36_400),
        project("playground", "playground.example", "vite", "Upgrade the editor", minutesAgo: 43_000),
        project("changelog", "changelog.example", "astro", "Publish the December notes", minutesAgo: 47_800),
        project("link-shortener", "go.example", "hono", "Block expired links", minutesAgo: 56_000),
        project("invoice-tool", "invoices.example", "remix", "Round tax per line", minutesAgo: 64_000),
        project("photo-archive", "photos.example", "nuxtjs", "Load thumbnails lazily", minutesAgo: 79_000),
        project("api-reference", "api.example", "astro", "Document rate limits", minutesAgo: 88_000),
    ] : [])

    private static func project(
        _ name: String, _ domain: String, _ framework: String, _ message: String, minutesAgo: Int
    ) -> Project {
        Project(
            id: "fixture-\(name)", name: name, accountId: nil, framework: framework,
            latestDeployments: [.init(
                createdAt: milliseconds(minutesAgo: minutesAgo), alias: [domain], meta: .init(githubCommitMessage: message)
            )],
            updatedAt: nil, targets: nil, link: .init(repo: name, org: "juniper"), customEnvironments: nil,
            sourceScope: ProjectSourceScope(id: nil, name: "Juniper Studio", slug: "juniper", isTeam: true)
        )
    }

    static let deployments: [RecentDeployment] = [
        deployment("Ship the pricing page refresh", "main", "production", "READY", minutesAgo: 29),
        deployment("Try a denser pricing table", "pricing-table", nil, "READY", minutesAgo: 95),
        deployment("Compress hero images", "main", "production", "READY", minutesAgo: 310),
        deployment("Experiment with edge caching", "edge-cache", nil, "ERROR", minutesAgo: 1_480),
        deployment("Move analytics to the footer", "main", "production", "READY", minutesAgo: 2_960),
    ]

    private static func deployment(
        _ message: String, _ branch: String, _ target: String?, _ state: String, minutesAgo: Int
    ) -> RecentDeployment {
        RecentDeployment(
            uid: "fixture-\(minutesAgo)", name: "studio-web", url: "studio-web-\(minutesAgo).vercel.app",
            inspectorUrl: "https://vercel.com", state: state, readyState: state, target: target,
            createdAt: milliseconds(minutesAgo: minutesAgo),
            meta: .init(
                githubCommitMessage: message, githubCommitRef: branch, githubCommitSha: "9f3c2a1b7e6d4410",
                githubCommitAuthorName: "Juniper Studio", githubOrg: "juniper", githubRepo: "studio-web"
            ),
            creator: nil
        )
    }

    static let domains: [RegistrarDomain] = [
        domain("commerce.example", registeredDaysAgo: 750, daysLeft: 347),
        domain("launch-kit.example", registeredDaysAgo: 353, daysLeft: 12, autoRenew: false),
        domain("newsletter.example", registeredDaysAgo: 662, daysLeft: 68),
        domain("studio.example", registeredDaysAgo: 1_300, daysLeft: 214),
        domain("docs.example", registeredDaysAgo: 340, daysLeft: 390),
        domain("old-campaign.example", registeredDaysAgo: 369, daysLeft: -4, autoRenew: false, locked: false),
    ] + (fillsLargeScreen ? [
        domain("juniper.example", registeredDaysAgo: 2_100, daysLeft: 96),
        domain("handbook.example", registeredDaysAgo: 610, daysLeft: 121),
        domain("status.example", registeredDaysAgo: 580, daysLeft: 152),
        domain("events.example", registeredDaysAgo: 540, daysLeft: 188),
        domain("careers.example", registeredDaysAgo: 480, daysLeft: 243),
        domain("playground.example", registeredDaysAgo: 460, daysLeft: 268),
        domain("changelog.example", registeredDaysAgo: 430, daysLeft: 296),
        domain("invoices.example", registeredDaysAgo: 420, daysLeft: 311),
        domain("photos.example", registeredDaysAgo: 390, daysLeft: 338),
        domain("brand.example", registeredDaysAgo: 370, daysLeft: 361),
        domain("cafe.example", registeredDaysAgo: 420, daysLeft: 45),
        domain("studio-labs.example", registeredDaysAgo: 340, daysLeft: 27),
    ] : [])

    private static func domain(
        _ name: String, registeredDaysAgo: Int, daysLeft: Int, autoRenew: Bool = true, locked: Bool = true
    ) -> RegistrarDomain {
        RegistrarDomain(
            name: name, status: daysLeft < 0 ? "EXPIRED" : "ACTIVE",
            createdAt: .now.addingTimeInterval(-86_400 * Double(registeredDaysAgo)),
            expiresAt: .now.addingTimeInterval(86_400 * (Double(daysLeft) + 0.5)),
            autoRenew: autoRenew, locked: locked, privacyEnabled: true,
            nameservers: ["maya.ns.cloudflare.com", "rick.ns.cloudflare.com"], metadata: [:]
        )
    }

    static let traffic: AnalyticsData = {
        let visitors = [1_402, 1_655, 1_588, 1_931, 2_133, 1_764, 1_990]
        var data = AnalyticsData()
        data.timeseries = visitors.enumerated().map { index, value in
            let date = Date.now.addingTimeInterval(-86_400 * Double(visitors.count - 1 - index))
            return TimeseriesPoint(
                key: date.ISO8601Format(), total: Int(Double(value) * 1.47), devices: value, bounceRate: 38 - index
            )
        }
        data.overview = AnalyticsOverview(total: 18_304, devices: 12_463, bounceRate: 34)
        data.previousOverview = AnalyticsOverview(total: 15_380, devices: 10_930, bounceRate: 36)
        data.pages = items([("/", 5_210), ("/pricing", 3_104), ("/blog/launch", 1_845), ("/docs", 1_202), ("/about", 610), ("/contact", 288)])
        data.referrers = items([("", 6_020), ("google.com", 3_410), ("news.ycombinator.com", 1_630), ("github.com", 870)])
        data.countries = items([("US", 4_890), ("IN", 2_610), ("DE", 1_320), ("GB", 1_105), ("BR", 640)])
        data.devices = items([("Mobile", 7_260), ("Desktop", 4_803), ("Tablet", 400)])
        return data
    }()

    private static func items(_ values: [(String, Int)]) -> [BreakdownItem] {
        values.map { BreakdownItem(key: $0.0, visitors: $0.1, pageViews: Int(Double($0.1) * 1.4)) }
    }

    private static func site(_ name: String, users: Double, sessions: Double) -> SiteIntegrationResource {
        SiteIntegrationResource(
            id: name, provider: .googleAnalytics, name: name, subtitle: "Web stream", url: nil, status: nil, updatedAt: .now,
            metrics: [metric("activeUsers", "Active users", users), metric("sessions", "Sessions", sessions)]
        )
    }

    private static func metric(_ key: String, _ label: String, _ value: Double) -> SiteIntegrationMetric {
        SiteIntegrationMetric(key: key, label: label, value: value, unit: .count, formattedValue: nil)
    }

    private static func milliseconds(minutesAgo: Int) -> Int {
        Int(Date.now.addingTimeInterval(-60 * Double(minutesAgo)).timeIntervalSince1970 * 1000)
    }
}

/// Opens a Cloudflare page once the sample account has loaded.
private struct CloudflareFixtureLoader: View {
    let screen: AppScreenFixtures.Screen
    @State private var zones: [CloudflareZone] = []
    @State private var projects: [CloudflarePagesProject] = []
    @State private var workers: [CloudflareWorkerScript] = []
    @State private var account: CloudflareAccountSummary?
    private let api = CloudflareAPI(email: "studio@juniper.example", globalAPIKey: "fixture-only")

    var body: some View {
        NavigationStack {
            if let zone = zones.first, let project = projects.first, let worker = workers.first {
                switch screen {
                case .pages: CloudflarePagesProjectDetailView(api: api, accountID: "juniper", project: project) { _ in }
                case .worker: CloudflareWorkerDetailView(api: api, accountID: "juniper", worker: worker) { _ in }
                case .storage:
                    CloudflareStorageDashboardView(api: api, accountID: "juniper", accountName: "Juniper Studio", allowsR2: true)
                case .security: CloudflareSecurityCenterView(api: api, zone: zone)
                case .catalog:
                    CloudflareFullAPICatalogView(
                        api: api, accountID: "juniper", zones: zones, authenticationMode: .globalAPIKey
                    )
                case .account:
                    if let account {
                        CloudflareAccountDetailView(
                            api: api, account: account, email: "studio@juniper.example",
                            zoneCount: zones.count, pagesCount: projects.count, workerCount: workers.count
                        )
                    }
                case .accountOperations:
                    if let account {
                        CloudflareAccountOperationsView(api: api, account: account, email: "studio@juniper.example")
                    }
                case .zoneOperations: CloudflareZoneOperationsView(api: api, zone: zone)
                case .pagesOperations: CloudflarePagesOperationsView(api: api, accountID: "juniper", project: project) {}
                case .workerOperations: CloudflareWorkerOperationsView(api: api, accountID: "juniper", worker: worker) {}
                case .products:
                    CloudflareProductCenterView(
                        api: api, accountID: "juniper", accountName: "Juniper Studio", zones: zones,
                        authenticationMode: .globalAPIKey
                    )
                case .datasets: CloudflareGraphQLDatasetCatalogView(api: api, accountID: "juniper", zones: zones)
                case .explorer: CloudflareAPIExplorerView(api: api, accountID: "juniper", preset: nil)
                case .dns: CloudflareDNSRecordEditor(zoneName: zone.name, record: nil) { _ in }
                default: CloudflareZoneDetailView(api: api, zone: zone) { _ in }
                }
            }
        }
        .task {
            account = try? await api.fetchAccounts().first
            zones = (try? await api.fetchZones(accountID: "juniper")) ?? []
            workers = (try? await api.fetchWorkerScripts(accountID: "juniper")) ?? []
            projects = (try? await api.fetchPagesProjects(accountID: "juniper")) ?? []
        }
    }
}
#endif
