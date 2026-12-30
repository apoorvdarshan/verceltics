import SwiftUI
import UIKit

/// Colour and shape tokens. See `docs/design-system.md`.
enum AppTheme {
    private static func adaptive(_ light: UInt32, _ dark: UInt32) -> Color {
        adaptive(light: UIColor(hex: light), dark: UIColor(hex: dark))
    }

    private static func adaptive(light: UIColor, dark: UIColor) -> Color {
        Color(uiColor: UIColor { $0.userInterfaceStyle == .dark ? dark : light })
    }

    static let canvas = adaptive(0xFFFFFF, 0x000000)
    static let surface = adaptive(0xF4F5F8, 0x131315)
    static let surfaceRaised = adaptive(0xE9EBF0, 0x212124)

    static let textPrimary = adaptive(0x0B0C0F, 0xFFFFFF)
    static let textSecondary = adaptive(0x5A5D68, 0xA1A1AA)
    static let textTertiary = adaptive(0x70737F, 0x7C7C86)

    static let divider = adaptive(
        light: UIColor(hex: 0x0B0C0F).withAlphaComponent(0.09),
        dark: UIColor.white.withAlphaComponent(0.11)
    )
    /// The part of a line that is not filled.
    static let track = adaptive(
        light: UIColor(hex: 0x0B0C0F).withAlphaComponent(0.09),
        dark: UIColor.white.withAlphaComponent(0.13)
    )

    static let lineHosting = adaptive(0x0866F0, 0x2B8CFF)
    static let lineRegistrars = textPrimary
    static let lineSites = adaptive(0x8B3DF0, 0xB072FF)
    /// Links and the primary action.
    static let signal = lineHosting
    static let onSignal = adaptive(0xFFFFFF, 0x000000)

    static let success = adaptive(0x0B8548, 0x35D07F)
    static let warning = adaptive(0xA65C00, 0xFFB224)
    static let danger = adaptive(0xCF261D, 0xFF5F57)

    static let glassTint = adaptive(
        light: UIColor.white.withAlphaComponent(0.16),
        dark: UIColor.black.withAlphaComponent(0.58)
    )
    static let skeleton = track

    static let panelRadius: CGFloat = 22
    static let controlRadius: CGFloat = 14
    static let iconRadius: CGFloat = 12
    static let lineWidth: CGFloat = 5
    static let sectionSpacing: CGFloat = 36
}

private extension UIColor {
    convenience init(hex: UInt32) {
        self.init(
            red: CGFloat((hex >> 16) & 0xFF) / 255,
            green: CGFloat((hex >> 8) & 0xFF) / 255,
            blue: CGFloat(hex & 0xFF) / 255,
            alpha: 1
        )
    }
}

/// Shared responsive dimensions. Compact windows stay edge to edge; regular
/// windows gain density without stretching controls or long text.
enum AppLayout {
    static let formMaxWidth: CGFloat = 620
    static let detailMaxWidth: CGFloat = 920
    static let catalogMaxWidth: CGFloat = 1080
    static let dashboardMaxWidth: CGFloat = 1180

    static func pagePadding(for sizeClass: UserInterfaceSizeClass?) -> CGFloat {
        sizeClass == .regular ? 24 : 16
    }

    static func adaptiveColumns(
        for sizeClass: UserInterfaceSizeClass?,
        regularMinimum: CGFloat,
        regularMaximum: CGFloat = .infinity,
        spacing: CGFloat = 16
    ) -> [GridItem] {
        guard sizeClass == .regular else {
            return [GridItem(.flexible())]
        }
        return [
            GridItem(
                .adaptive(minimum: regularMinimum, maximum: regularMaximum),
                spacing: spacing,
                alignment: .top
            )
        ]
    }
}
