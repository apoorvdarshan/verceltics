import SwiftUI

/// Keeps what the person asked for separate from the purchase state, so the
/// action can continue after a purchase. RevenueCat's entitlement remains the
/// only authority for Pro access.
struct ProAccessGate<Route> {
    var isPaywallPresented = false
    private(set) var pendingRoute: Route?

    mutating func request(_ route: Route, hasProAccess: Bool) -> Route? {
        guard !hasProAccess else { return route }
        pendingRoute = route
        isPaywallPresented = true
        return nil
    }

    mutating func resumeAfterDismiss(hasProAccess: Bool) -> Route? {
        defer { pendingRoute = nil }
        guard hasProAccess else { return nil }
        return pendingRoute
    }
}

/// Asks for Pro before anything that changes something at a provider. Viewing
/// never goes through here; see `docs/free-and-pro.md`.
///
///     @Environment(ProActions.self) private var pro
///     Button("Purge cache") { pro.require { showingPurgeCache = true } }
@Observable
@MainActor
final class ProActions {
    private var gate = ProAccessGate<@MainActor () -> Void>()
    @ObservationIgnored fileprivate(set) weak var paywall: PaywallManager?

    init(paywall: PaywallManager? = nil) {
        self.paywall = paywall
    }

    var isPaywallPresented: Bool {
        get { gate.isPaywallPresented }
        set { gate.isPaywallPresented = newValue }
    }

    private var hasProAccess: Bool { paywall?.hasActiveSubscription == true }

    /// Runs the action now with Pro. Otherwise shows the paywall and runs it
    /// once a purchase or restore succeeds.
    func require(_ action: @escaping @MainActor () -> Void) {
        gate.request(action, hasProAccess: hasProAccess)?()
    }

    /// Opens the plans without an action waiting behind them.
    func showPlans() {
        isPaywallPresented = true
    }

    func paywallDidDismiss() {
        gate.resumeAfterDismiss(hasProAccess: hasProAccess)?()
    }
}

/// How many accounts each workspace includes without Pro.
enum AccountLimit {
    nonisolated static let freeAccountsPerWorkspace = 1

    nonisolated static func allowsNewAccount(connected: Int, hasProAccess: Bool) -> Bool {
        hasProAccess || connected < freeAccountsPerWorkspace
    }

    static func message(for category: ConnectionCategory) -> String {
        let kind = switch category {
        case .hosting: "hosting account"
        case .registrars: "registrar account"
        case .sites: "site account"
        }
        return "Free includes one \(kind). Get Pro to add another, or remove the one you have."
    }
}

extension View {
    func proPaywall(
        isPresented: Binding<Bool>,
        onDismiss: @escaping () -> Void
    ) -> some View {
        sheet(isPresented: isPresented, onDismiss: onDismiss) {
            PaywallView()
                .presentationSizing(.page)
                .presentationDragIndicator(.visible)
        }
    }

    /// Provides `ProActions` and its paywall. The app root has one; a sheet that
    /// asks for Pro itself needs its own, since the paywall has to open above it.
    func proActions() -> some View {
        modifier(ProActionsModifier())
    }
}

private struct ProActionsModifier: ViewModifier {
    @Environment(PaywallManager.self) private var paywall
    @State private var actions = ProActions()

    func body(content: Content) -> some View {
        content
            .environment(actions)
            .proPaywall(isPresented: $actions.isPaywallPresented) { actions.paywallDidDismiss() }
            .onChange(of: ObjectIdentifier(paywall), initial: true) { actions.paywall = paywall }
    }
}
