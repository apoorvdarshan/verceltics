import SwiftUI

/// The parts of the route-map language shared by every workspace.
enum RailMetrics {
    /// Distance from a row's leading edge to the centre of the rail.
    static let center: CGFloat = 20
    static let stop: CGFloat = 40
    static let smallStop: CGFloat = 14
    static let gap: CGFloat = 4
    static let textInset: CGFloat = 16
    static let rowSpacing: CGFloat = 26
}

/// Where a row sits on its rail. The rail is drawn row by row, so rows must be
/// stacked with no spacing between them; each row adds its own space below.
struct RailPosition {
    var isFirst = false
    var isLast = false

    init(isFirst: Bool = false, isLast: Bool = false) {
        self.isFirst = isFirst
        self.isLast = isLast
    }

    init(index: Int, count: Int, startsRail: Bool = false) {
        isFirst = startsRail && index == 0
        isLast = index == count - 1
    }
}

/// One row on a vertical rail: a stop on the left, content on the right.
struct RailRow<Stop: View, Content: View>: View {
    let position: RailPosition
    var color: Color = AppTheme.lineHosting
    var spacing: CGFloat = RailMetrics.rowSpacing
    @ViewBuilder let stop: () -> Stop
    @ViewBuilder let content: () -> Content

    var body: some View {
        HStack(alignment: .top, spacing: RailMetrics.textInset) {
            stop()
                .frame(width: RailMetrics.stop, height: RailMetrics.stop)
            content()
                .frame(maxWidth: .infinity, minHeight: RailMetrics.stop, alignment: .leading)
        }
        .padding(.bottom, position.isLast ? 0 : spacing)
        .background(alignment: .topLeading) {
            GeometryReader { geometry in
                let start = position.isFirst ? RailMetrics.center : 0
                let end = position.isLast ? RailMetrics.center : geometry.size.height + 0.5
                Rectangle()
                    .fill(color)
                    .frame(width: AppTheme.lineWidth, height: max(0, end - start))
                    .offset(x: RailMetrics.center - AppTheme.lineWidth / 2, y: start)
            }
            .accessibilityHidden(true)
        }
        .contentShape(Rectangle())
    }
}

/// A 40-point stop that interrupts the rail with a canvas-coloured gap.
struct RailStop<Content: View>: View {
    var isRound = false
    var alert: Color?
    @ViewBuilder let content: () -> Content

    private var shape: AnyShape {
        isRound
            ? AnyShape(Circle())
            : AnyShape(RoundedRectangle(cornerRadius: AppTheme.iconRadius, style: .continuous))
    }

    var body: some View {
        content()
            .frame(width: RailMetrics.stop, height: RailMetrics.stop)
            .background(AppTheme.surfaceRaised)
            .clipShape(shape)
            .background {
                RoundedRectangle(
                    cornerRadius: isRound ? 40 : AppTheme.iconRadius + RailMetrics.gap,
                    style: .continuous
                )
                .fill(AppTheme.canvas)
                .padding(-RailMetrics.gap)
            }
            .overlay(alignment: .bottomTrailing) {
                if let alert {
                    Circle()
                        .fill(alert)
                        .frame(width: 12, height: 12)
                        .padding(3)
                        .background(AppTheme.canvas, in: Circle())
                        .offset(x: 6, y: 6)
                }
            }
    }
}

/// The account a rail starts from.
struct AccountStop<Mark: View>: View {
    let name: String
    let summary: String
    var color: Color = AppTheme.lineHosting
    var continues = true
    @ViewBuilder let mark: () -> Mark

    var body: some View {
        RailRow(position: RailPosition(isFirst: true, isLast: !continues), color: color) {
            RailStop(isRound: true, content: mark)
        } content: {
            VStack(alignment: .leading, spacing: 2) {
                Text(name)
                    .font(.headline)
                    .foregroundStyle(AppTheme.textPrimary)
                    .lineLimit(1)
                Text(summary)
                    .font(.footnote)
                    .foregroundStyle(AppTheme.textSecondary)
                    .lineLimit(2)
            }
        }
        .accessibilityElement(children: .combine)
    }
}

/// A rail list that becomes parallel rails when the window is wide.
struct RailColumns<Item: Identifiable, Row: View>: View {
    let items: [Item]
    let columns: Int
    /// True when nothing above the first column already started its rail.
    var startsRail = false
    @ViewBuilder let row: (Item, RailPosition) -> Row

    var body: some View {
        if columns <= 1 || items.count < 4 {
            column(items, startsRail: startsRail)
        } else {
            let height = (items.count + columns - 1) / columns
            HStack(alignment: .top, spacing: 48) {
                ForEach(0..<columns, id: \.self) { index in
                    column(
                        Array(items.dropFirst(index * height).prefix(height)),
                        startsRail: startsRail || index > 0
                    )
                }
            }
        }
    }

    private func column(_ items: [Item], startsRail: Bool) -> some View {
        LazyVStack(spacing: 0) {
            ForEach(Array(items.enumerated()), id: \.element.id) { index, item in
                row(item, RailPosition(index: index, count: items.count, startsRail: startsRail))
            }
        }
    }
}

// MARK: - Deployment rail

/// How one deployment meets the rail. Previews leave it on the logo's curve.
enum DeploymentStopStyle {
    case live
    case building
    case failed

    init(state: String) {
        switch AppStatusTone.status(state) {
        case .danger: self = .failed
        case .progress, .warning: self = .building
        case .success, .neutral: self = .live
        }
    }
}

struct DeploymentRailRow<Content: View>: View {
    let position: RailPosition
    let isPreview: Bool
    let style: DeploymentStopStyle
    @ViewBuilder let content: () -> Content

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var isPulsing = false

    private static var stopCenterY: CGFloat { 11 }
    /// A preview joins the rail this far below its own stop.
    private static var branchDrop: CGFloat { 40 }

    private var lineColor: Color { isPreview ? AppTheme.lineSites : AppTheme.lineHosting }
    private var stopColor: Color { style == .failed ? AppTheme.danger : lineColor }

    var body: some View {
        content()
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.leading, RailMetrics.stop + RailMetrics.textInset)
            .padding(.bottom, position.isLast ? 0 : 22)
            .frame(minHeight: isPreview ? Self.stopCenterY + Self.branchDrop : nil, alignment: .top)
            .background(alignment: .topLeading) { rail }
            .contentShape(Rectangle())
    }

    private var rail: some View {
        ZStack(alignment: .topLeading) {
            GeometryReader { geometry in
                let joint = isPreview ? Self.stopCenterY + Self.branchDrop : Self.stopCenterY
                let start = position.isFirst ? joint : 0
                let end = position.isLast ? joint : geometry.size.height + 0.5
                if isPreview {
                    PreviewBranch(drop: Self.branchDrop, stopCenterY: Self.stopCenterY)
                        .stroke(
                            AppTheme.lineSites,
                            style: StrokeStyle(lineWidth: AppTheme.lineWidth, lineCap: .butt)
                        )
                }

                Path { path in
                    path.move(to: CGPoint(x: RailMetrics.center, y: start))
                    path.addLine(to: CGPoint(x: RailMetrics.center, y: max(start, end)))
                }
                .stroke(
                    AppTheme.lineHosting,
                    style: StrokeStyle(lineWidth: AppTheme.lineWidth, lineCap: isPreview && position.isLast ? .round : .butt)
                )
            }
            stop
                .offset(
                    x: RailMetrics.center + (isPreview ? 20 : 0) - RailMetrics.smallStop / 2,
                    y: Self.stopCenterY - RailMetrics.smallStop / 2
                )
        }
        .accessibilityHidden(true)
    }

    private var stop: some View {
        Group {
            if style == .live {
                Circle().fill(stopColor)
            } else {
                Circle()
                    .strokeBorder(stopColor, lineWidth: 4)
                    .opacity(isPulsing ? 0.35 : 1)
            }
        }
        .frame(width: RailMetrics.smallStop, height: RailMetrics.smallStop)
        .background {
            Circle().fill(AppTheme.canvas).padding(-RailMetrics.gap)
        }
        .onAppear {
            guard style == .building, !reduceMotion else { return }
            withAnimation(.easeInOut(duration: 1).repeatForever(autoreverses: true)) { isPulsing = true }
        }
    }
}

private struct PreviewBranch: Shape {
    let drop: CGFloat
    let stopCenterY: CGFloat

    func path(in rect: CGRect) -> Path {
        let rail = CGPoint(x: RailMetrics.center, y: stopCenterY + drop)
        let stop = CGPoint(x: RailMetrics.center + 20, y: stopCenterY)
        return Path { path in
            path.move(to: rail)
            path.addCurve(
                to: stop,
                control1: CGPoint(x: rail.x, y: rail.y - drop * 0.52),
                control2: CGPoint(x: stop.x, y: stop.y + drop * 0.52)
            )
        }
    }
}

// MARK: - Runway

/// Domains on a shared scale from today to twelve months away.
struct RunwayScale: View {
    var body: some View {
        HStack(spacing: 0) {
            ForEach(Array(["Today", "3 mo", "6 mo", "9 mo", "1 yr"].enumerated()), id: \.offset) { index, label in
                Text(label)
                if index < 4 { Spacer(minLength: 0) }
            }
        }
        .font(.caption2)
        .foregroundStyle(AppTheme.textTertiary)
        .accessibilityHidden(true)
    }
}

struct RunwayLine: View {
    let daysLeft: Int?
    static let horizon: CGFloat = 365
    private static let stop: CGFloat = 13

    static func color(daysLeft: Int?) -> Color {
        guard let daysLeft else { return AppTheme.textTertiary }
        if daysLeft < 0 { return AppTheme.danger }
        return daysLeft <= 30 ? AppTheme.warning : AppTheme.lineRegistrars
    }

    var body: some View {
        GeometryReader { geometry in
            let color = Self.color(daysLeft: daysLeft)
            let travel = geometry.size.width - Self.stop
            let fraction = min(max(CGFloat(daysLeft ?? 0) / Self.horizon, 0), 1)
            let runsPastScale = (daysLeft ?? 0) > Int(Self.horizon)

            ZStack(alignment: .leading) {
                Capsule()
                    .fill(AppTheme.track)
                    .frame(height: AppTheme.lineWidth)
                if daysLeft != nil {
                    Capsule()
                        .fill(color)
                        .frame(
                            width: runsPastScale ? geometry.size.width : max(Self.stop, travel * fraction + Self.stop),
                            height: AppTheme.lineWidth
                        )
                    Circle().fill(color).frame(width: Self.stop, height: Self.stop)
                    if !runsPastScale, fraction > 0 {
                        Circle()
                            .fill(color)
                            .frame(width: Self.stop, height: Self.stop)
                            .offset(x: travel * fraction)
                    }
                }
            }
            .frame(maxHeight: .infinity)
        }
        .frame(height: Self.stop)
        .accessibilityHidden(true)
    }
}

extension RegistrarDomain {
    var expirySummary: String {
        guard let days = daysUntilExpiry else { return "No expiry date" }
        switch days {
        case ..<0: return "Expired"
        case 0: return "Today"
        case 1: return "1 day"
        default: return "\(days.formatted()) days"
        }
    }

    /// Only what needs a second look; a healthy domain stays quiet.
    var exceptions: [String] {
        var items: [String] = []
        if autoRenew == false { items.append("Auto-renew off") }
        if locked == false { items.append(items.isEmpty ? "Transfer lock off" : "transfer lock off") }
        return items
    }
}

struct RunwayRow: View {
    let domain: RegistrarDomain

    var body: some View {
        VStack(alignment: .leading, spacing: 9) {
            HStack(alignment: .firstTextBaseline, spacing: 12) {
                Text(domain.name)
                    .font(.headline)
                    .foregroundStyle(AppTheme.textPrimary)
                    .lineLimit(1)
                    .truncationMode(.middle)
                Spacer(minLength: 0)
                Text(domain.expirySummary)
                    .font(.subheadline.weight(.medium))
                    .foregroundStyle(needsAttention ? RunwayLine.color(daysLeft: domain.daysUntilExpiry) : AppTheme.textSecondary)
                    .fixedSize()
            }
            RunwayLine(daysLeft: domain.daysUntilExpiry)
            if !domain.exceptions.isEmpty {
                Text(domain.exceptions.joined(separator: ", "))
                    .font(.caption)
                    .foregroundStyle(AppTheme.textSecondary)
            }
        }
        .padding(.vertical, 13)
        .contentShape(Rectangle())
    }

    private var needsAttention: Bool {
        guard let days = domain.daysUntilExpiry else { return false }
        return days <= 30
    }
}

// MARK: - Numbers

struct LineMetric: Identifiable {
    let title: String
    let value: String
    var change: Double?
    var fallingIsGood = false
    let color: Color

    var id: String { title }
}

/// Up to three metrics side by side. With a selection it doubles as the metric
/// switch for the chart below it.
struct MetricTrio: View {
    let metrics: [LineMetric]
    var selection: Binding<String>?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        let layout = dynamicTypeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: 20))
            : AnyLayout(HStackLayout(alignment: .top, spacing: 14))
        layout {
            ForEach(metrics) { metric in
                if let selection {
                    Button {
                        withAnimation(reduceMotion ? nil : .snappy(duration: 0.28)) { selection.wrappedValue = metric.id }
                    } label: {
                        column(metric, isSelected: selection.wrappedValue == metric.id)
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(selection.wrappedValue == metric.id ? .isSelected : [])
                } else {
                    column(metric, isSelected: nil)
                }
            }
        }
    }

    private func column(_ metric: LineMetric, isSelected: Bool?) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            Capsule()
                .fill(metric.color.opacity(isSelected == false ? 0.35 : 1))
                .frame(maxWidth: isSelected == true ? .infinity : 24)
                .frame(height: AppTheme.lineWidth)
                .padding(.bottom, 12)
            Text(metric.title)
                .font(.caption.weight(.medium))
                .foregroundStyle(isSelected == true ? AppTheme.textPrimary : AppTheme.textSecondary)
                .lineLimit(1)
                .minimumScaleFactor(0.85)
            Text(metric.value)
                .font(.title2)
                .foregroundStyle(AppTheme.textPrimary)
                .contentTransition(.numericText())
                .lineLimit(1)
                .minimumScaleFactor(0.7)
                .padding(.top, 3)
            if let change = metric.change {
                let isGood = metric.fallingIsGood ? change <= 0 : change >= 0
                Text("\(change >= 0 ? "+" : "")\(change, format: .number.precision(.fractionLength(0)))%")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(isGood ? AppTheme.success : AppTheme.danger)
                    .padding(.top, 2)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}

/// A list entry whose line length is its share of the largest entry.
struct ShareRow: View {
    let label: String
    let value: String
    let fraction: Double
    var color: Color = AppTheme.lineHosting

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .firstTextBaseline, spacing: 12) {
                Text(label)
                    .font(.subheadline)
                    .foregroundStyle(AppTheme.textPrimary)
                    .lineLimit(1)
                    .truncationMode(.middle)
                Spacer(minLength: 0)
                Text(value)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(AppTheme.textPrimary)
                    .fixedSize()
            }
            ProportionLine(fraction: fraction, color: color)
        }
        .accessibilityElement(children: .combine)
    }
}

struct ProportionLine: View {
    let fraction: Double
    var color: Color = AppTheme.lineHosting
    var showsStop = false

    var body: some View {
        GeometryReader { geometry in
            let height: CGFloat = showsStop ? 13 : AppTheme.lineWidth
            let travel = geometry.size.width - height
            let position = travel * min(max(fraction, 0), 1)
            ZStack(alignment: .leading) {
                Capsule().fill(AppTheme.track).frame(height: AppTheme.lineWidth)
                Capsule().fill(color).frame(width: position + height, height: AppTheme.lineWidth)
                if showsStop {
                    Circle().fill(color).frame(width: height, height: height).offset(x: position)
                }
            }
            .frame(maxHeight: .infinity)
        }
        .frame(height: showsStop ? 13 : AppTheme.lineWidth)
        .accessibilityHidden(true)
    }
}

/// A 0–100 score shown as a stop along a track.
struct ScoreLine: View {
    let label: String
    let score: Double

    static func color(for score: Double) -> Color {
        if score >= 90 { return AppTheme.success }
        return score >= 50 ? AppTheme.warning : AppTheme.danger
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 9) {
            HStack(alignment: .firstTextBaseline) {
                Text(label)
                    .font(.subheadline)
                    .foregroundStyle(AppTheme.textPrimary)
                Spacer(minLength: 12)
                Text(score, format: .number.precision(.fractionLength(0)))
                    .font(.headline)
                    .foregroundStyle(AppTheme.textPrimary)
            }
            ProportionLine(fraction: score / 100, color: Self.color(for: score), showsStop: true)
        }
        .accessibilityElement(children: .combine)
    }
}

// MARK: - Logo lines

/// The logo's three lines, in its own 1024-point coordinate space.
enum LogoLine: CaseIterable {
    case hosting, registrars, sites

    var color: Color {
        switch self {
        case .hosting: AppTheme.lineHosting
        case .registrars: AppTheme.lineRegistrars
        case .sites: AppTheme.lineSites
        }
    }

    var start: CGPoint {
        switch self {
        case .hosting: CGPoint(x: 118, y: 277)
        case .registrars: CGPoint(x: 118, y: 497)
        case .sites: CGPoint(x: 118, y: 730)
        }
    }

    var path: Path {
        Path { path in
            path.move(to: start)
            switch self {
            case .hosting:
                path.addLine(to: CGPoint(x: 325, y: 277))
                path.addCurve(to: CGPoint(x: 515, y: 392), control1: CGPoint(x: 400, y: 277), control2: CGPoint(x: 455, y: 326))
                path.addCurve(to: CGPoint(x: 705, y: 502), control1: CGPoint(x: 575, y: 458), control2: CGPoint(x: 625, y: 502))
                path.addLine(to: CGPoint(x: 929, y: 502))
            case .registrars:
                path.addLine(to: CGPoint(x: 427, y: 497))
            case .sites:
                path.addLine(to: CGPoint(x: 350, y: 730))
                path.addCurve(to: CGPoint(x: 568, y: 602), control1: CGPoint(x: 440, y: 730), control2: CGPoint(x: 508, y: 662))
            }
        }
    }
}

struct LogoLinesMark: View {
    var width: CGFloat = 84

    var body: some View {
        Canvas { context, size in
            let scale = size.width / 884
            context.scaleBy(x: scale, y: scale)
            context.translateBy(x: -81, y: -239)
            for line in LogoLine.allCases {
                context.stroke(line.path, with: .color(line.color), style: StrokeStyle(lineWidth: 36, lineCap: .round, lineJoin: .round))
                context.fill(Path(ellipseIn: CGRect(x: line.start.x - 37, y: line.start.y - 37, width: 74, height: 74)), with: .color(line.color))
            }
            context.fill(Path(ellipseIn: CGRect(x: 892, y: 465, width: 74, height: 74)), with: .color(AppTheme.lineHosting))
        }
        .frame(width: width, height: width * 529 / 884)
        .accessibilityHidden(true)
    }
}

// MARK: - Workspace accents

extension AccountProvider {
    var accentColor: Color { AppTheme.lineHosting }
}

extension RegistrarProvider {
    var accentColor: Color { AppTheme.lineRegistrars }
}

extension SiteIntegrationProvider {
    var accentColor: Color { AppTheme.lineSites }
}

nonisolated extension String {
    /// Provider APIs return states such as `ACTIVE`; the app shows `Active`.
    var sentenceCased: String {
        guard count > 3, rangeOfCharacter(from: .lowercaseLetters) == nil else { return self }
        return replacingOccurrences(of: "_", with: " ").lowercased().capitalizedFirst
    }

    var capitalizedFirst: String {
        prefix(1).uppercased() + dropFirst()
    }
}
