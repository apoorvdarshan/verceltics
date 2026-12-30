import SwiftUI

struct FirstConnectionFlow: View {
    let experience: FirstLaunchExperienceStore
    let hasAnyConnection: Bool
    let hasActiveSubscription: Bool
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        Group {
            if experience.shouldPresentWelcome(
                hasAnyConnection: hasAnyConnection,
                hasActiveSubscription: hasActiveSubscription
            ) {
                FirstConnectionWelcomeView {
                    withAnimation(reduceMotion ? nil : .snappy(duration: 0.5)) {
                        experience.completeWelcome()
                    }
                }
                .transition(.asymmetric(
                    insertion: .opacity,
                    removal: .opacity.combined(with: .move(edge: .leading))
                ))
            } else {
                LoginView()
                    .transition(.opacity.combined(with: .move(edge: .trailing)))
            }
        }
        .task {
            experience.migrateIfNeeded(
                hasAnyConnection: hasAnyConnection,
                hasActiveSubscription: hasActiveSubscription
            )
        }
    }
}

struct FirstConnectionWelcomeView: View {
    let onContinue: () -> Void
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass

    private var integrationCount: Int {
        AccountProvider.allCases.count
            + RegistrarProvider.allCases.count
            + SiteIntegrationProvider.allCases.count
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                WelcomeRouteMap()
                    .frame(maxWidth: 560)
                    .padding(.top, 12)
                introduction
                    .padding(.top, 30)
            }
            .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass) + 4)
            .padding(.bottom, 24)
            .frame(maxWidth: 640)
            .frame(maxWidth: .infinity)
        }
        .scrollBounceBehavior(.basedOnSize)
        .scrollIndicators(.hidden)
        .background(AppTheme.canvas)
        .safeAreaInset(edge: .bottom) { actionBar }
    }

    private var introduction: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text("Check your whole stack. Close the laptop.")
                .font(.largeTitle)
                .foregroundStyle(AppTheme.textPrimary)
                .fixedSize(horizontal: false, vertical: true)
                .accessibilityAddTraits(.isHeader)

            Text("Hosting, domains and site analytics from \(integrationCount) services, in one app.")
                .font(.body)
                .foregroundStyle(AppTheme.textSecondary)
                .lineSpacing(3)
                .fixedSize(horizontal: false, vertical: true)

            Text("Your credentials stay in Keychain on this device and go only to the services you connect. No Verceltics account needed.")
                .font(.footnote)
                .foregroundStyle(AppTheme.textSecondary)
                .lineSpacing(2)
                .fixedSize(horizontal: false, vertical: true)
        }
    }

    private var actionBar: some View {
        VStack(spacing: 10) {
            Button(dynamicTypeSize.isAccessibilitySize ? "Connect services" : "Choose what to connect", action: onContinue)
                .buttonStyle(AppPrimaryButtonStyle())
                .accessibilityHint("Shows the providers you can connect")
                .accessibilityIdentifier("firstConnection.continue")
            SampleWorkspaceButton {
                Text("Explore sample data")
                    .font(.headline)
                    .foregroundStyle(AppTheme.textPrimary)
                    .frame(maxWidth: .infinity, minHeight: 48)
                    .contentShape(Rectangle())
            }
        }
        .padding(.horizontal, 24)
        .padding(.top, 12)
        .padding(.bottom, 4)
        .frame(maxWidth: 560)
        .frame(maxWidth: .infinity)
        .background(AppTheme.canvas)
    }
}

/// The logo drawn as a route map: each line picks up its own providers on the
/// way, and the Hosting line carries on to the right edge.
private struct WelcomeRouteMap: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var progress: CGFloat = 0

    private static let mapSize = CGSize(width: 350, height: 250)
    private static let lineWidth: CGFloat = 9

    private enum Mark {
        case hosting(AccountProvider)
        case registrar(RegistrarProvider)
        case site(SiteIntegrationProvider)
    }

    private struct Stop: Identifiable {
        let mark: Mark
        let point: CGPoint
        /// How far along its line the stop sits, so it appears as the line arrives.
        let arrival: CGFloat
        var id: String { "\(point.x)-\(point.y)" }
    }

    private static let stops: [Stop] = [
        Stop(mark: .hosting(.vercel), point: CGPoint(x: 24, y: 46), arrival: 0),
        Stop(mark: .hosting(.cloudflare), point: CGPoint(x: 92, y: 46), arrival: 0.2),
        Stop(mark: .hosting(.netlify), point: CGPoint(x: 260, y: 125), arrival: 0.74),
        Stop(mark: .hosting(.railway), point: CGPoint(x: 326, y: 125), arrival: 0.96),
        Stop(mark: .registrar(.namecheap), point: CGPoint(x: 24, y: 125), arrival: 0),
        Stop(mark: .registrar(.goDaddy), point: CGPoint(x: 92, y: 125), arrival: 0.7),
        Stop(mark: .site(.googleSearchConsole), point: CGPoint(x: 24, y: 206), arrival: 0),
        Stop(mark: .site(.googleAnalytics), point: CGPoint(x: 92, y: 206), arrival: 0.42),
        Stop(mark: .site(.pageSpeed), point: CGPoint(x: 178, y: 172), arrival: 0.96),
    ]

    var body: some View {
        GeometryReader { geometry in
            let scale = geometry.size.width / Self.mapSize.width
            ZStack(alignment: .topLeading) {
                ForEach([LogoLine.registrars, .sites, .hosting], id: \.self) { line in
                    Self.path(for: line)
                        .trim(from: 0, to: progress)
                        .stroke(line.color, style: StrokeStyle(lineWidth: Self.lineWidth, lineCap: .round, lineJoin: .round))
                }
                ForEach(Self.stops) { stop in
                    stopView(stop)
                        .scaleEffect(progress >= stop.arrival ? 1 : 0.4)
                        .opacity(progress >= stop.arrival ? 1 : 0)
                        .animation(reduceMotion ? nil : .spring(duration: 0.4, bounce: 0.3).delay(Double(stop.arrival) * 1.3), value: progress)
                        .position(stop.point)
                }
            }
            .frame(width: Self.mapSize.width, height: Self.mapSize.height)
            .scaleEffect(scale, anchor: .topLeading)
        }
        .aspectRatio(Self.mapSize.width / Self.mapSize.height, contentMode: .fit)
        .onAppear {
            if reduceMotion {
                progress = 1
            } else {
                withAnimation(.easeInOut(duration: 1.5)) { progress = 1 }
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Hosting, domain and site services joining into one app")
    }

    private static func path(for line: LogoLine) -> Path {
        Path { path in
            switch line {
            case .hosting:
                path.move(to: CGPoint(x: 24, y: 46))
                path.addLine(to: CGPoint(x: 104, y: 46))
                path.addCurve(to: CGPoint(x: 236, y: 125), control1: CGPoint(x: 172, y: 46), control2: CGPoint(x: 172, y: 125))
                path.addLine(to: CGPoint(x: 326, y: 125))
            case .registrars:
                path.move(to: CGPoint(x: 24, y: 125))
                path.addLine(to: CGPoint(x: 134, y: 125))
            case .sites:
                path.move(to: CGPoint(x: 24, y: 206))
                path.addLine(to: CGPoint(x: 104, y: 206))
                path.addCurve(to: CGPoint(x: 178, y: 172), control1: CGPoint(x: 140, y: 206), control2: CGPoint(x: 158, y: 192))
            }
        }
    }

    private func stopView(_ stop: Stop) -> some View {
        Group {
            switch stop.mark {
            case .hosting(let provider): ProviderMark(provider: provider, size: 21)
            case .registrar(let provider): RegistrarMark(provider: provider, size: 36)
            case .site(let provider): SiteProviderMark(provider: provider, size: 21)
            }
        }
        .frame(width: 42, height: 42)
        .background(AppTheme.surfaceRaised, in: Circle())
        .padding(5)
        .background(AppTheme.canvas, in: Circle())
    }
}
