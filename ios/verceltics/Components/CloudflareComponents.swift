import SwiftUI

enum CloudflareStyle {
    static let green = AppTheme.success
    static let red = AppTheme.danger
}

/// The heading inside a filled group.
struct CloudflareSectionHeader: View {
    let title: String
    let icon: String
    var count: Int?
    var actionTitle: String?
    var action: (() -> Void)?

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 10) {
            Text(title)
                .font(.headline)
                .foregroundStyle(AppTheme.textPrimary)
                .lineLimit(2)
                .accessibilityAddTraits(.isHeader)

            if let count {
                Text(count.formatted())
                    .font(.subheadline)
                    .foregroundStyle(AppTheme.textSecondary)
            }

            Spacer(minLength: 8)

            if let actionTitle, let action {
                Button(actionTitle, action: action)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(AppTheme.signal)
                    .buttonStyle(.plain)
                    .frame(minHeight: 44)
            }
        }
        .padding(.horizontal, 18)
        .padding(.top, 16)
        .padding(.bottom, 10)
    }
}

/// A heading on the page with its rows on one filled surface below it.
struct CloudflareGroup<Content: View>: View {
    private let title: String
    private let count: Int?
    private let actionTitle: String?
    private let action: (() -> Void)?
    private let content: Content

    init(
        title: String,
        count: Int? = nil,
        actionTitle: String? = nil,
        action: (() -> Void)? = nil,
        @ViewBuilder content: () -> Content
    ) {
        self.title = title
        self.count = count
        self.actionTitle = actionTitle
        self.action = action
        self.content = content()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .firstTextBaseline, spacing: 10) {
                Text(title)
                    .font(.title3)
                    .foregroundStyle(AppTheme.textPrimary)
                    .fixedSize(horizontal: false, vertical: true)
                    .accessibilityAddTraits(.isHeader)
                if let count {
                    Text(count.formatted())
                        .font(.subheadline)
                        .foregroundStyle(AppTheme.textSecondary)
                }
                Spacer(minLength: 8)
                if let actionTitle, let action {
                    Button(actionTitle, action: action)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(AppTheme.signal)
                        .buttonStyle(.plain)
                        .padding(.vertical, 12)
                        .contentShape(Rectangle())
                        .padding(.vertical, -12)
                }
            }
            VStack(spacing: 0) { content }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 4)
                .appSurface()
        }
    }
}

/// Under a page's large title: its state, what it is, a few totals, its actions.
struct CloudflareDetailHeader<Actions: View>: View {
    var subtitle: String?
    var status: String?
    var statusColor: Color = AppTheme.success
    var isLoading = false
    var metrics: [LineMetric] = []
    @ViewBuilder var actions: () -> Actions

    var body: some View {
        VStack(alignment: .leading, spacing: 22) {
            HStack(spacing: 14) {
                if let subtitle {
                    Text(subtitle)
                        .font(.subheadline)
                        .foregroundStyle(AppTheme.textSecondary)
                        .lineLimit(1)
                        .truncationMode(.middle)
                }
                Spacer(minLength: 0)
                if isLoading {
                    ProgressView().controlSize(.small)
                } else if let status {
                    CloudflareStatusPill(text: status, color: statusColor)
                        .fixedSize()
                }
            }
            .frame(minHeight: 20)

            if !metrics.isEmpty { MetricTrio(metrics: metrics) }

            if Actions.self != EmptyView.self {
                HStack(spacing: 10) { actions() }
                    .buttonStyle(AppSecondaryButtonStyle(fillsWidth: true))
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                    .frame(maxWidth: 560)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

extension CloudflareDetailHeader where Actions == EmptyView {
    init(
        subtitle: String? = nil, status: String? = nil, statusColor: Color = AppTheme.success,
        isLoading: Bool = false, metrics: [LineMetric] = []
    ) {
        self.init(
            subtitle: subtitle, status: status, statusColor: statusColor,
            isLoading: isLoading, metrics: metrics
        ) { EmptyView() }
    }
}

/// The three dots at the end of a row.
struct CloudflareMoreLabel: View {
    var body: some View {
        Image(systemName: "ellipsis")
            .font(.body.weight(.semibold))
            .foregroundStyle(AppTheme.textSecondary)
            .frame(width: 44, height: 44)
            .contentShape(Rectangle())
    }
}

struct CloudflareResourceRow<Trailing: View>: View {
    let icon: String
    let title: String
    let subtitle: String?
    var tint: Color = AppTheme.textSecondary
    @ViewBuilder let trailing: () -> Trailing

    var body: some View {
        HStack(spacing: 12) {
            AppIconTile(icon: icon, tint: tint)

            VStack(alignment: .leading, spacing: 3) {
                Text(title)
                    .font(.headline)
                    .foregroundStyle(AppTheme.textPrimary)
                    .lineLimit(2)

                if let subtitle, !subtitle.isEmpty {
                    Text(subtitle)
                        .font(.footnote)
                        .foregroundStyle(AppTheme.textSecondary)
                        .lineLimit(2)
                        .truncationMode(.middle)
                }
            }

            Spacer(minLength: 8)
            trailing()
        }
        .padding(.horizontal, 18)
        .padding(.vertical, 13)
        .frame(minHeight: 60)
        .contentShape(Rectangle())
    }
}

struct CloudflareChevron: View {
    var body: some View {
        Image(systemName: "chevron.right")
            .font(.caption.weight(.semibold))
            .foregroundStyle(AppTheme.textTertiary)
    }
}

extension CloudflareResourceRow where Trailing == CloudflareChevron {
    init(icon: String, title: String, subtitle: String?, tint: Color = AppTheme.textSecondary) {
        self.init(icon: icon, title: title, subtitle: subtitle, tint: tint) {
            CloudflareChevron()
        }
    }
}

struct CloudflareStatusPill: View {
    let text: String
    var color: Color

    var body: some View {
        HStack(spacing: 7) {
            Circle()
                .fill(color)
                .frame(width: 8, height: 8)
            Text(text.sentenceCased.capitalizedFirst)
                .font(.caption.weight(.medium))
                .foregroundStyle(AppTheme.textSecondary)
                .lineLimit(1)
        }
    }
}

struct CloudflareMetricCard: View {
    let title: String
    let value: String
    let icon: String
    var accent: Color = AppTheme.lineHosting

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Capsule()
                .fill(accent)
                .frame(width: 24, height: AppTheme.lineWidth)
                .padding(.bottom, 12)
            Text(title)
                .font(.caption.weight(.medium))
                .foregroundStyle(AppTheme.textSecondary)
                .lineLimit(1)
            Text(value)
                .font(.title2)
                .foregroundStyle(AppTheme.textPrimary)
                .lineLimit(1)
                .minimumScaleFactor(0.65)
                .contentTransition(.numericText())
                .padding(.top, 3)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.vertical, 6)
        .accessibilityElement(children: .combine)
    }
}

struct CloudflareEmptySection: View {
    let icon: String
    let title: String
    let message: String

    var body: some View {
        VStack(alignment: .leading, spacing: 5) {
            Text(title)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(AppTheme.textPrimary)
            Text(message)
                .font(.footnote)
                .foregroundStyle(AppTheme.textSecondary)
                .fixedSize(horizontal: false, vertical: true)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(18)
    }
}

struct CloudflareLoadingView: View {
    var body: some View {
        AppDashboardLoadingView(accent: AppTheme.lineHosting)
    }
}

struct CloudflareErrorView: View {
    let message: String
    let retry: () -> Void

    var body: some View {
        AppEmptyState(
            icon: "exclamationmark.triangle.fill",
            title: "Cloudflare couldn’t load",
            message: message,
            actionTitle: "Try again", insetsFromEdge: true,
            action: retry
        )
    }
}

struct CloudflareEdgeHeader: View {
    let accountName: String
    let email: String
    let zones: Int
    let pages: Int
    let workers: Int

    var body: some View {
        VStack(alignment: .leading, spacing: 26) {
            HStack(spacing: RailMetrics.textInset) {
                RailStop(isRound: true) { ProviderMark(provider: .cloudflare, size: 24) }
                VStack(alignment: .leading, spacing: 2) {
                    Text(accountName)
                        .font(.headline)
                        .foregroundStyle(AppTheme.textPrimary)
                        .lineLimit(2)
                    Text(email)
                        .font(.footnote)
                        .foregroundStyle(AppTheme.textSecondary)
                        .lineLimit(1)
                        .truncationMode(.middle)
                }
            }

            MetricTrio(metrics: [
                LineMetric(title: "Zones", value: zones.formatted(), color: AppTheme.lineHosting),
                LineMetric(title: "Pages", value: pages.formatted(), color: AppTheme.lineRegistrars),
                LineMetric(title: "Workers", value: workers.formatted(), color: AppTheme.lineSites),
            ])
        }
    }
}

struct CloudflareWriteNotice: View {
    var body: some View {
        Text("Changes here are live. Anything destructive asks you to confirm first.")
            .font(.footnote)
            .foregroundStyle(AppTheme.textSecondary)
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity, alignment: .leading)
    }
}

struct CloudflareActionButton: View {
    let title: String
    let icon: String
    var role: ButtonRole?
    var isWorking = false
    let action: () -> Void

    private var tint: Color {
        role == .destructive ? AppTheme.danger : AppTheme.textPrimary
    }

    var body: some View {
        Button(role: role, action: action) {
            HStack(spacing: 8) {
                if isWorking {
                    ProgressView()
                        .controlSize(.small)
                        .tint(tint)
                } else {
                    Image(systemName: icon)
                        .font(.footnote.weight(.semibold))
                }
                Text(title)
                    .font(.subheadline.weight(.semibold))
            }
            .foregroundStyle(tint)
            .padding(.horizontal, 16)
            .frame(minHeight: 44)
            .background(AppTheme.surfaceRaised, in: Capsule())
        }
        .buttonStyle(PressScaleButtonStyle())
        .disabled(isWorking)
    }
}

struct CloudflareActionResultBanner: View {
    let message: String
    var isError = false

    var body: some View {
        AppFeedbackBanner(
            title: isError ? "That didn’t work" : "Done",
            message: message,
            tint: isError ? AppTheme.danger : AppTheme.success
        )
    }
}

struct CloudflareDetailRow: View {
    let icon: String
    let title: String
    let value: String
    var valueColor: Color = AppTheme.textPrimary

    var body: some View {
        AppDetailRow(title: title, value: value, valueColor: valueColor)
    }
}

struct CloudflareSearchEmptyView: View {
    let searchText: String

    var body: some View {
        CloudflareEmptySection(
            icon: "magnifyingglass",
            title: "No matches",
            message: "Nothing in this Cloudflare account matches “\(searchText)”."
        )
        .appSurface()
    }
}
