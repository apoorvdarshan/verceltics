import SwiftUI
import Charts

/// Traffic over time. The metric trio on top is also the chart's switch.
struct AnalyticsTrend: View {
    let analytics: AnalyticsData
    let chartHeight: CGFloat
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var selectedMetricID = Metric.visitors.rawValue
    @State private var selectedPoint: ChartPoint?

    private enum Metric: String, CaseIterable, Identifiable {
        case visitors = "Visitors"
        case pageViews = "Page views"
        case bounceRate = "Bounce rate"

        var id: Self { self }
        var color: Color {
            switch self {
            case .visitors: AppTheme.lineHosting
            case .pageViews: AppTheme.lineRegistrars
            case .bounceRate: AppTheme.lineSites
            }
        }
    }

    struct ChartPoint: Identifiable, Equatable {
        let date: Date
        let value: Int
        var id: Date { date }
    }

    private var selectedMetric: Metric { Metric(rawValue: selectedMetricID) ?? .visitors }

    private var hasBounceRate: Bool {
        analytics.overview?.bounceRate != nil || analytics.timeseries.contains { $0.bounceRate != nil }
    }

    private var metrics: [LineMetric] {
        var items = [
            LineMetric(
                title: Metric.visitors.rawValue,
                value: compact(analytics.overview?.devices ?? 0),
                change: analytics.visitorsChange,
                color: Metric.visitors.color
            ),
            LineMetric(
                title: Metric.pageViews.rawValue,
                value: compact(analytics.overview?.total ?? 0),
                change: analytics.pageViewsChange,
                color: Metric.pageViews.color
            ),
        ]
        if hasBounceRate {
            items.append(LineMetric(
                title: Metric.bounceRate.rawValue,
                value: (analytics.overview?.bounceRate).map { "\($0)%" } ?? "None",
                change: analytics.bounceRateChange,
                fallingIsGood: true,
                color: Metric.bounceRate.color
            ))
        }
        return items
    }

    private var points: [ChartPoint] {
        let raw = analytics.timeseries.compactMap { point -> ChartPoint? in
            guard let date = point.date else { return nil }
            let value: Int? = switch selectedMetric {
            case .visitors: point.devices
            case .pageViews: point.total
            case .bounceRate: point.bounceRate
            }
            guard let value else { return nil }
            return ChartPoint(date: date, value: value)
        }
        // Hourly data becomes one stop per day.
        return raw.count > 48 ? aggregateDaily(raw) : raw
    }

    private func aggregateDaily(_ points: [ChartPoint]) -> [ChartPoint] {
        let calendar = Calendar.current
        let days = Dictionary(grouping: points) { calendar.startOfDay(for: $0.date) }
        return days.map { day, points in
            let sum = points.reduce(0) { $0 + $1.value }
            return ChartPoint(date: day, value: selectedMetric == .bounceRate ? sum / points.count : sum)
        }
        .sorted { $0.date < $1.date }
    }

    var body: some View {
        let points = points
        VStack(alignment: .leading, spacing: 24) {
            MetricTrio(metrics: metrics, selection: $selectedMetricID)
            if points.count < 2 {
                Text("Not enough \(selectedMetric.rawValue.lowercased()) data to draw a line yet.")
                    .font(.footnote)
                    .foregroundStyle(AppTheme.textSecondary)
                    .padding(.vertical, 24)
            } else {
                VStack(alignment: .leading, spacing: 10) {
                    caption(points)
                    chart(points)
                        .frame(height: chartHeight)
                }
            }
        }
        .onChange(of: selectedMetricID) { _, _ in selectedPoint = nil }
    }

    /// The busiest day, or the day under the finger.
    @ViewBuilder
    private func caption(_ points: [ChartPoint]) -> some View {
        let peak = points.max { $0.value < $1.value }
        if let point = selectedPoint ?? peak {
            HStack(alignment: .firstTextBaseline, spacing: 7) {
                Text(formatted(point.value))
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(AppTheme.textPrimary)
                    .contentTransition(.numericText())
                Text(selectedPoint == nil ? "at the peak on \(dayText(point.date))" : "on \(dayText(point.date))")
                    .font(.subheadline)
                    .foregroundStyle(AppTheme.textSecondary)
            }
            .animation(reduceMotion ? nil : .snappy(duration: 0.18), value: selectedPoint)
        }
    }

    private func dayText(_ date: Date) -> String {
        date.formatted(.dateTime.month(.abbreviated).day())
    }

    private func chart(_ points: [ChartPoint]) -> some View {
        let color = selectedMetric.color
        let stop = selectedPoint ?? points.last
        return Chart {
            ForEach(points) { point in
                LineMark(
                    x: .value("Date", point.date),
                    y: .value(selectedMetric.rawValue, point.value)
                )
                .foregroundStyle(color)
                .interpolationMethod(.monotone)
                .lineStyle(StrokeStyle(lineWidth: 4, lineCap: .round, lineJoin: .round))
            }
            if let stop {
                PointMark(
                    x: .value("Date", stop.date),
                    y: .value(selectedMetric.rawValue, stop.value)
                )
                .symbol {
                    AppChartStop(color: color)
                }
            }
        }
        .chartXScale(range: .plotDimension(startPadding: 4, endPadding: 12))
        .chartYScale(domain: 0...yLimit(points))
        .chartXAxis {
            AxisMarks(preset: .aligned, values: .automatic(desiredCount: 4)) {
                AxisValueLabel(format: .dateTime.month(.abbreviated).day())
                    .foregroundStyle(AppTheme.textTertiary)
                    .font(.caption2)
            }
        }
        .chartYAxis {
            AxisMarks(position: .trailing, values: .automatic(desiredCount: 3)) { value in
                AxisGridLine(stroke: StrokeStyle(lineWidth: 1))
                    .foregroundStyle(AppTheme.divider)
                AxisValueLabel {
                    if let number = value.as(Int.self), number > 0 {
                        Text(selectedMetric == .bounceRate ? "\(number)%" : compact(number))
                            .foregroundStyle(AppTheme.textTertiary)
                            .font(.caption2)
                    }
                }
            }
        }
        .chartOverlay { proxy in
            GeometryReader { geometry in
                Rectangle().fill(.clear).contentShape(Rectangle())
                    .gesture(
                        DragGesture(minimumDistance: 8)
                            .onChanged { value in
                                guard let plotFrame = proxy.plotFrame else { return }
                                let x = value.location.x - geometry[plotFrame].origin.x
                                guard let date: Date = proxy.value(atX: x) else { return }
                                selectedPoint = points.min {
                                    abs($0.date.timeIntervalSince(date)) < abs($1.date.timeIntervalSince(date))
                                }
                            }
                            .onEnded { _ in selectedPoint = nil }
                    )
            }
        }
        .sensoryFeedback(.selection, trigger: selectedPoint)
        .animation(reduceMotion ? nil : .snappy(duration: 0.3), value: selectedMetricID)
    }

    /// Headroom so the 4-point line and its stop never touch the top edge.
    private func yLimit(_ points: [ChartPoint]) -> Int {
        max(1, Int(Double(points.map(\.value).max() ?? 1) * 1.12))
    }

    private func formatted(_ value: Int) -> String {
        selectedMetric == .bounceRate ? "\(value)%" : value.formatted()
    }

    private func compact(_ value: Int) -> String {
        value < 10_000 ? value.formatted() : value.formatted(.number.notation(.compactName).precision(.fractionLength(0...1)))
    }
}

/// The stop a chart line ends on.
struct AppChartStop: View {
    let color: Color

    var body: some View {
        Circle()
            .fill(color)
            .frame(width: 13, height: 13)
            .padding(RailMetrics.gap)
            .background(AppTheme.canvas, in: Circle())
    }
}
