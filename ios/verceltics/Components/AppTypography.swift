import SwiftUI
import UIKit

/// Onest is the app's one typeface. These members deliberately carry the same
/// names as SwiftUI's own text styles: inside this module they win, so every
/// `.font(.headline)` and `.font(.system(size:))` in the app gets Onest, scales
/// with Dynamic Type and never drops below a readable size.
nonisolated extension Font {
    static var largeTitle: Font { onest(34, .bold, .largeTitle) }
    static var title: Font { onest(28, .bold, .title) }
    static var title2: Font { onest(24, .bold, .title2) }
    static var title3: Font { onest(20, .bold, .title3) }
    static var headline: Font { onest(17, .semibold, .headline) }
    static var body: Font { onest(16, .regular, .body) }
    static var callout: Font { onest(16, .regular, .callout) }
    static var subheadline: Font { onest(15, .regular, .subheadline) }
    static var footnote: Font { onest(14, .regular, .footnote) }
    static var caption: Font { onest(13, .regular, .caption) }
    static var caption2: Font { onest(12, .medium, .caption2) }

    /// The single oversized number a screen may lead with.
    static var heroNumber: Font { onest(44, .semibold, .largeTitle) }

    static func system(size: CGFloat, weight: Font.Weight? = nil, design: Font.Design? = nil) -> Font {
        let size = max(size, 12)
        if design == .monospaced {
            return mono(size: size, weight: weight ?? .regular)
        }
        return onest(size, weight ?? .regular, size < 16 ? .footnote : .body)
    }

    /// Code, hashes, log lines and API bodies.
    static func mono(size: CGFloat = 13, weight: Font.Weight = .regular) -> Font {
        Font(UIFontMetrics(forTextStyle: .footnote).scaledFont(
            for: .monospacedSystemFont(ofSize: size, weight: weight.uiWeight)
        ))
    }

    private static func onest(_ size: CGFloat, _ weight: Font.Weight, _ style: Font.TextStyle) -> Font {
        .custom("Onest-Regular", size: size, relativeTo: style).weight(weight)
    }
}

nonisolated private extension Font.Weight {
    var uiWeight: UIFont.Weight {
        switch self {
        case .medium: .medium
        case .semibold: .semibold
        case .bold: .bold
        default: .regular
        }
    }
}

/// Bars and segmented controls are drawn by UIKit and need the typeface set once.
enum AppControlAppearance {
    static func install() {
        let navigationBar = UINavigationBar.appearance()
        navigationBar.titleTextAttributes = [.font: font("Onest-SemiBold", 17, .headline)]
        navigationBar.largeTitleTextAttributes = [.font: font("Onest-Bold", 34, .largeTitle), .kern: -0.5]

        let segments = UISegmentedControl.appearance()
        segments.selectedSegmentTintColor = UIColor(AppTheme.textPrimary)
        segments.setTitleTextAttributes([
            .font: font("Onest-Medium", 14, .footnote),
            .foregroundColor: UIColor(AppTheme.textSecondary),
        ], for: .normal)
        segments.setTitleTextAttributes([
            .font: font("Onest-SemiBold", 14, .footnote),
            .foregroundColor: UIColor(AppTheme.canvas),
        ], for: .selected)
    }

    private static func font(_ name: String, _ size: CGFloat, _ style: UIFont.TextStyle) -> UIFont {
        let base = UIFont(name: name, size: size) ?? .preferredFont(forTextStyle: style)
        return UIFontMetrics(forTextStyle: style).scaledFont(for: base, maximumPointSize: size * 1.5)
    }
}
