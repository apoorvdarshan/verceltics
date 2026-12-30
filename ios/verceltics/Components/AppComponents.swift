import SwiftUI
import UIKit

struct AppAdaptiveTwoPane<Primary: View, Secondary: View>: View {
    private let primary: Primary
    private let secondary: Secondary
    private let primaryMinimumWidth: CGFloat
    private let secondaryMinimumWidth: CGFloat
    private let spacing: CGFloat

    init(
        primaryMinimumWidth: CGFloat = 400,
        secondaryMinimumWidth: CGFloat = 320,
        spacing: CGFloat = 16,
        @ViewBuilder primary: () -> Primary,
        @ViewBuilder secondary: () -> Secondary
    ) {
        self.primary = primary()
        self.secondary = secondary()
        self.primaryMinimumWidth = primaryMinimumWidth
        self.secondaryMinimumWidth = secondaryMinimumWidth
        self.spacing = spacing
    }

    var body: some View {
        ViewThatFits(in: .horizontal) {
            HStack(alignment: .top, spacing: spacing) {
                primary
                    .frame(minWidth: primaryMinimumWidth, maxWidth: .infinity, alignment: .top)
                secondary
                    .frame(minWidth: secondaryMinimumWidth, maxWidth: .infinity, alignment: .top)
            }
            VStack(spacing: spacing) {
                primary
                secondary
            }
        }
    }
}

/// A filled group for things that act as one unit: settings, forms, code.
struct AppSurfaceModifier: ViewModifier {
    var cornerRadius: CGFloat = AppTheme.panelRadius
    var raised = false

    func body(content: Content) -> some View {
        content
            .background(raised ? AppTheme.surfaceRaised : AppTheme.surface)
            .clipShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
    }
}

struct NativeGlassSurfaceModifier: ViewModifier {
    let cornerRadius: CGFloat

    @ViewBuilder
    func body(content: Content) -> some View {
        if #available(iOS 26.0, *) {
            content
                .glassEffect(
                    .regular.tint(AppTheme.glassTint).interactive(),
                    in: .rect(cornerRadius: cornerRadius)
                )
        } else {
            content
                .background(.ultraThinMaterial)
                .clipShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
        }
    }
}

extension View {
    func appSurface(cornerRadius: CGFloat = AppTheme.panelRadius, raised: Bool = false) -> some View {
        modifier(AppSurfaceModifier(cornerRadius: cornerRadius, raised: raised))
    }

    func nativeGlassSurface(cornerRadius: CGFloat) -> some View {
        modifier(NativeGlassSurfaceModifier(cornerRadius: cornerRadius))
    }

    func appContentWidth(
        _ width: CGFloat,
        horizontalSizeClass: UserInterfaceSizeClass?
    ) -> some View {
        frame(maxWidth: horizontalSizeClass == .regular ? width : .infinity)
            .frame(maxWidth: .infinity)
    }
}

// MARK: - Buttons

struct AppPrimaryButtonStyle: ButtonStyle {
    @Environment(\.isEnabled) private var isEnabled
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    var fill: Color = AppTheme.signal
    var label: Color = AppTheme.onSignal

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.headline)
            .foregroundStyle(label)
            .frame(maxWidth: .infinity, minHeight: 52)
            .padding(.horizontal, 20)
            .background(fill, in: Capsule())
            .opacity(isEnabled ? (configuration.isPressed ? 0.8 : 1) : 0.4)
            .scaleEffect(configuration.isPressed && !reduceMotion ? 0.98 : 1)
            .animation(reduceMotion ? nil : .snappy(duration: 0.16), value: configuration.isPressed)
    }
}

struct AppSecondaryButtonStyle: ButtonStyle {
    @Environment(\.isEnabled) private var isEnabled
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    var fillsWidth = false
    var fill: Color = AppTheme.surfaceRaised

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(AppTheme.textPrimary)
            .padding(.horizontal, 18)
            .frame(maxWidth: fillsWidth ? .infinity : nil, minHeight: 46)
            .background(fill, in: Capsule())
            .opacity(isEnabled ? (configuration.isPressed ? 0.7 : 1) : 0.4)
            .scaleEffect(configuration.isPressed && !reduceMotion ? 0.98 : 1)
            .animation(reduceMotion ? nil : .snappy(duration: 0.16), value: configuration.isPressed)
    }
}

/// One choice in a scrolling row of them.
struct AppChip: View {
    let title: String
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.subheadline.weight(.medium))
                .foregroundStyle(isSelected ? AppTheme.canvas : AppTheme.textPrimary)
                .lineLimit(1)
                .padding(.horizontal, 15)
                .frame(minHeight: 38)
                .background(isSelected ? AppTheme.textPrimary : AppTheme.surface, in: Capsule())
                .padding(.vertical, 3)
                .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleButtonStyle())
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

/// The visible part of a menu: current value and a chevron.
struct AppMenuLabel: View {
    let title: String
    var fill: Color = AppTheme.surface

    var body: some View {
        HStack(spacing: 7) {
            Text(title)
                .font(.subheadline.weight(.semibold))
                .lineLimit(1)
            Image(systemName: "chevron.down")
                .font(.caption2.weight(.semibold))
                .foregroundStyle(AppTheme.textTertiary)
        }
        .foregroundStyle(AppTheme.textPrimary)
        .padding(.horizontal, 16)
        .frame(minHeight: 44)
        .background(fill, in: Capsule())
    }
}

/// A row that opens another page: title, one line of explanation, chevron.
struct AppLinkRow: View {
    let title: String
    var subtitle: String?

    var body: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 3) {
                Text(title)
                    .font(.headline)
                    .foregroundStyle(AppTheme.textPrimary)
                if let subtitle {
                    Text(subtitle)
                        .font(.footnote)
                        .foregroundStyle(AppTheme.textSecondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .multilineTextAlignment(.leading)
            Spacer(minLength: 8)
            Image(systemName: "chevron.right")
                .font(.footnote.weight(.semibold))
                .foregroundStyle(AppTheme.textTertiary)
                .accessibilityHidden(true)
        }
        .padding(.horizontal, 18)
        .padding(.vertical, 14)
        .frame(maxWidth: .infinity, minHeight: 60, alignment: .leading)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}

// MARK: - Status

enum AppStatusTone {
    case success
    case warning
    case danger
    case progress
    case neutral

    var color: Color {
        switch self {
        case .success: AppTheme.success
        case .warning: AppTheme.warning
        case .danger: AppTheme.danger
        case .progress: AppTheme.signal
        case .neutral: AppTheme.textTertiary
        }
    }

    static func status(_ value: String) -> AppStatusTone {
        let value = value.lowercased()
        if value.contains("inactive") || value.contains("deactiv") || value.contains("expired")
            || value.contains("disabled") || value.contains("deleted") || value.contains("blocked")
            || value.contains("fail") || value.contains("error") || value.contains("cancel")
            || value.contains("suspend") || value.contains("fatal") || value.contains("stopped")
            || value.contains("offline") {
            return .danger
        }
        if value.contains("build") || value.contains("progress") || value.contains("initial") {
            return .progress
        }
        if value.contains("pending") || value.contains("queued") || value.contains("starting")
            || value.contains("warning") || value.contains("paused") || value.contains("not ready")
            || value.contains("incomplete") {
            return .warning
        }
        if value.contains("active") || value.contains("ready") || value.contains("success")
            || value.contains("live") || value.contains("running") || value.contains("published")
            || value.contains("succeed") || value.contains("complete") {
            return .success
        }
        return .neutral
    }
}

/// A dot and a word. Only problems get coloured text.
struct AppStatusBadge: View {
    let text: String
    var tone: AppStatusTone = .neutral

    private var textColor: Color {
        switch tone {
        case .warning, .danger: tone.color
        case .success, .progress, .neutral: AppTheme.textSecondary
        }
    }

    var body: some View {
        HStack(spacing: 7) {
            Circle()
                .fill(tone.color)
                .frame(width: 8, height: 8)
            Text(text.sentenceCased.capitalizedFirst)
                .font(.caption.weight(.medium))
                .foregroundStyle(textColor)
                .lineLimit(1)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Status: \(text)")
    }
}

// MARK: - Headers and rows

/// A plain symbol, sized for a row. No tile behind it.
struct AppIconTile: View {
    let icon: String
    var tint: Color = AppTheme.textSecondary
    var size: CGFloat = 36

    var body: some View {
        Image(systemName: icon)
            .font(.system(size: min(size * 0.5, 24), weight: .medium))
            .foregroundStyle(tint)
            .frame(width: min(size, 28), height: size)
            .accessibilityHidden(true)
    }
}

struct AppSectionHeader: View {
    let title: String
    var count: Int?

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 10) {
            Text(title)
                .font(.title3)
                .foregroundStyle(AppTheme.textPrimary)
                .accessibilityAddTraits(.isHeader)
            Spacer(minLength: 0)
            if let count {
                Text(count.formatted())
                    .font(.subheadline)
                    .foregroundStyle(AppTheme.textSecondary)
            }
        }
    }
}

struct AppFeedbackBanner: View {
    let title: String
    let message: String
    /// Kept for VoiceOver-independent call sites; the coloured line carries the state.
    var icon = "exclamationmark.triangle.fill"
    var tint = AppTheme.warning
    var actionTitle: String?
    var action: (() -> Void)?

    var body: some View {
        HStack(alignment: .top, spacing: 14) {
            Capsule()
                .fill(tint)
                .frame(width: AppTheme.lineWidth)
            VStack(alignment: .leading, spacing: 4) {
                Text(title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(AppTheme.textPrimary)
                Text(message)
                    .font(.footnote)
                    .foregroundStyle(AppTheme.textSecondary)
                    .fixedSize(horizontal: false, vertical: true)
                if let actionTitle, let action {
                    Button(actionTitle, action: action)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(AppTheme.signal)
                        .frame(minHeight: 44, alignment: .leading)
                        .contentShape(Rectangle())
                        .buttonStyle(.plain)
                }
            }
            .padding(.vertical, 2)
            Spacer(minLength: 0)
        }
        .fixedSize(horizontal: false, vertical: true)
        .padding(16)
        .appSurface()
    }
}

struct AppEmptyState: View {
    let icon: String
    let title: String
    let message: String
    var actionTitle: String?
    /// On when it fills a screen that has no page margin of its own.
    var insetsFromEdge = false
    var action: (() -> Void)?

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            LogoLinesMark(width: 72)
                .padding(.bottom, 22)
            Text(title)
                .font(.title2)
                .foregroundStyle(AppTheme.textPrimary)
                .fixedSize(horizontal: false, vertical: true)
            Text(message)
                .font(.body)
                .foregroundStyle(AppTheme.textSecondary)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, 8)
            if let actionTitle, let action {
                Button(actionTitle, action: action)
                    .buttonStyle(AppPrimaryButtonStyle())
                    .padding(.top, 24)
            }
        }
        .frame(maxWidth: 420, alignment: .leading)
        .padding(.horizontal, insetsFromEdge ? 24 : 0)
        .padding(.vertical, 28)
    }
}

/// Loading keeps the rail's shape: blank stops with grey bars beside them.
struct AppDashboardLoadingView: View {
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    var accent: Color = AppTheme.signal
    var showsMetrics = true

    private static let widths: [CGFloat] = [150, 118, 176, 132, 160, 124]

    var body: some View {
        ScrollView {
            LoadingRail(widths: Self.widths)
                .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
                .padding(.top, 18)
                .appContentWidth(AppLayout.dashboardMaxWidth, horizontalSizeClass: horizontalSizeClass)
        }
        .scrollDisabled(true)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Loading dashboard")
    }
}

struct LoadingRail: View {
    let widths: [CGFloat]

    var body: some View {
        VStack(spacing: 0) {
            ForEach(Array(widths.enumerated()), id: \.offset) { index, width in
                RailRow(
                    position: RailPosition(index: index, count: widths.count, startsRail: true),
                    color: AppTheme.surfaceRaised
                ) {
                    RailStop(isRound: index == 0) { Color.clear }
                } content: {
                    VStack(alignment: .leading, spacing: 9) {
                        Capsule().fill(AppTheme.skeleton).frame(width: width, height: 13)
                        Capsule().fill(AppTheme.skeleton).frame(width: width * 1.25, height: 9)
                    }
                }
            }
        }
        .compositingGroup()
        .shimmering()
    }
}

struct AppInsetDivider: View {
    var leading: CGFloat = 54

    var body: some View {
        Rectangle()
            .fill(AppTheme.divider)
            .frame(height: 1)
            .padding(.leading, leading)
    }
}

/// Label on the left, value on the right. A long value moves below its label.
struct AppDetailRow: View {
    let title: String
    let value: String
    var valueColor: Color = AppTheme.textPrimary
    var isCode = false
    var showsLink = false

    var body: some View {
        ViewThatFits(in: .horizontal) {
            HStack(alignment: .firstTextBaseline, spacing: 16) {
                label
                Spacer(minLength: 12)
                valueText.lineLimit(1).fixedSize()
                linkSymbol
            }
            HStack(alignment: .bottom, spacing: 12) {
                VStack(alignment: .leading, spacing: 3) {
                    label
                    valueText
                        .lineLimit(3)
                        .truncationMode(.middle)
                }
                Spacer(minLength: 0)
                linkSymbol
            }
        }
        .padding(.horizontal, 18)
        .padding(.vertical, 14)
        .frame(maxWidth: .infinity, minHeight: 50, alignment: .leading)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }

    private var label: some View {
        Text(title)
            .font(.subheadline)
            .foregroundStyle(AppTheme.textSecondary)
    }

    private var valueText: some View {
        Text(value)
            .font(isCode ? .mono(size: 14) : .subheadline.weight(.medium))
            .foregroundStyle(valueColor)
            .textSelection(.enabled)
    }

    @ViewBuilder
    private var linkSymbol: some View {
        if showsLink {
            Image(systemName: "arrow.up.right")
                .font(.footnote.weight(.semibold))
                .foregroundStyle(AppTheme.textTertiary)
                .accessibilityHidden(true)
        }
    }
}

/// Rows in one filled group, separated by hairlines.
struct AppRowGroup<Content: View>: View {
    @ViewBuilder let content: () -> Content

    var body: some View {
        VStack(spacing: 0) {
            Group(subviews: content()) { rows in
                ForEach(rows) { row in
                    row
                    if row.id != rows.last?.id { AppInsetDivider(leading: 18) }
                }
            }
        }
        .appSurface()
    }
}

/// A section title directly on the page with its content below.
struct AppSection<Content: View>: View {
    let title: String
    var count: Int?
    @ViewBuilder let content: () -> Content

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            AppSectionHeader(title: title, count: count)
            content()
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

struct AppRefreshButton: View {
    let isRefreshing: Bool
    let label: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: "arrow.clockwise")
                .fontWeight(.semibold)
                .symbolEffect(.rotate, isActive: isRefreshing)
        }
        .disabled(isRefreshing)
        .accessibilityLabel(isRefreshing ? "Refreshing \(label)" : "Refresh \(label)")
    }
}

struct AppAPIResponsePane: View {
    let statusCode: Int
    let headers: [String: String]
    let responseBody: String

    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @State private var selection: ResponseSection = .body

    private enum ResponseSection: String, CaseIterable, Identifiable {
        case body = "Body"
        case headers = "Headers"
        var id: Self { self }
    }

    init(statusCode: Int, headers: [String: String], body: String) {
        self.statusCode = statusCode
        self.headers = headers
        responseBody = body
    }

    private var selectedText: String {
        switch selection {
        case .body: responseBody
        case .headers:
            headers
                .sorted { $0.key.localizedCaseInsensitiveCompare($1.key) == .orderedAscending }
                .map { "\($0.key): \($0.value)" }
                .joined(separator: "\n")
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 10) {
                Text("Response")
                    .font(.headline)
                    .foregroundStyle(AppTheme.textPrimary)
                Spacer(minLength: 8)
                AppStatusBadge(
                    text: "HTTP \(statusCode)",
                    tone: (200...299).contains(statusCode) ? .success : .danger
                )
                Button {
                    UIPasteboard.general.string = selectedText
                } label: {
                    Image(systemName: "doc.on.doc")
                        .font(.subheadline.weight(.semibold))
                        .frame(width: 36, height: 36)
                        .contentShape(Rectangle())
                }
                .buttonStyle(PressScaleButtonStyle())
                .foregroundStyle(AppTheme.textSecondary)
                .accessibilityLabel("Copy \(selection.rawValue.lowercased())")
            }

            if !headers.isEmpty {
                Picker("Response section", selection: $selection) {
                    ForEach(ResponseSection.allCases) { section in
                        Text(section.rawValue).tag(section)
                    }
                }
                .pickerStyle(.segmented)
            }

            ScrollView([.horizontal, .vertical]) {
                Text(selectedText.isEmpty ? "No response content" : selectedText)
                    .font(.mono(size: 13))
                    .foregroundStyle(selectedText.isEmpty ? AppTheme.textTertiary : AppTheme.textPrimary)
                    .textSelection(.enabled)
                    .frame(maxWidth: .infinity, alignment: .topLeading)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(12)
            }
            .frame(
                minHeight: 190,
                maxHeight: horizontalSizeClass == .regular ? 460 : 320
            )
            .background(AppTheme.canvas, in: RoundedRectangle(cornerRadius: AppTheme.controlRadius, style: .continuous))
        }
        .padding(15)
        .appSurface()
    }
}

