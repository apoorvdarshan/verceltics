import Foundation

/// What the person's Pro purchase looks like right now. It only decides which
/// words and offers to show; the RevenueCat entitlement alone grants access.
enum ProMembership: Equatable {
    /// Never subscribed.
    case none
    case active
    /// Still Pro, but set not to renew.
    case ending(Date?)
    /// A subscription or trial that is over.
    case lapsed
    case lifetime

    /// People who left or are leaving can come back at the comeback price.
    var isEligibleForComeback: Bool {
        switch self {
        case .ending, .lapsed: true
        case .none, .active, .lifetime: false
        }
    }

    static func resolve(
        isActive: Bool,
        isLifetime: Bool,
        isGranted: Bool,
        wasCanceled: Bool,
        expirationDate: Date?
    ) -> ProMembership {
        guard !isGranted else { return isActive ? .active : .none }
        guard !isLifetime else { return isActive ? .lifetime : .none }
        guard isActive else { return .lapsed }
        return wasCanceled ? .ending(expirationDate) : .active
    }
}
