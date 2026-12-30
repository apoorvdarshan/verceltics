import SwiftUI
import RevenueCat

struct PaywallView: View {
    @Environment(PaywallManager.self) private var paywall
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.dismiss) private var dismiss
    @State private var selectedPackage: Package?
    @State private var isPurchasing = false
    @State private var isRestoring = false
    @State private var isEligibleForTrial = false
    @State private var transactionAlert: TransactionAlert?

    private var subscribeButtonLabel: String {
        if paywall.isLoading { return "Loading plans" }
        guard let package = selectedPackage else { return "Choose a plan" }
        switch package.storeProduct.productIdentifier {
        case PaywallManager.lifetimeProductID:
            return "Buy lifetime access"
        case PaywallManager.yearlyProductID where isEligibleForTrial:
            return "Start \(trialBadgeText)"
        case PaywallManager.yearlyProductID:
            return "Subscribe yearly"
        case PaywallManager.monthlyProductID:
            return "Subscribe monthly"
        default:
            return "Unlock Pro"
        }
    }

    private var purchaseDisclosure: String {
        if paywall.isLoading {
            return "Loading current prices and eligibility from the App Store."
        }
        guard let package = selectedPackage else {
            return "Choose a plan to open Pro details and tools across every workspace."
        }
        let price = package.localizedPriceString
        switch package.storeProduct.productIdentifier {
        case PaywallManager.lifetimeProductID:
            return "\(price) one-time purchase. No renewal."
        case PaywallManager.yearlyProductID where isEligibleForTrial:
            return "\(trialBadgeText.capitalized), then \(price) per year. Renews annually until canceled."
        case PaywallManager.yearlyProductID:
            return "\(price) per year. Renews annually until canceled."
        case PaywallManager.monthlyProductID:
            return "\(price) per month. Renews monthly until canceled."
        default:
            return "Payment is charged to your Apple Account."
        }
    }

    private var selectedPlanName: String {
        guard let package = selectedPackage else { return "Select a plan" }
        switch package.storeProduct.productIdentifier {
        case PaywallManager.lifetimeProductID:
            return "Lifetime access"
        case PaywallManager.yearlyProductID where isEligibleForTrial:
            return "Yearly, \(trialBadgeText)"
        case PaywallManager.yearlyProductID:
            return "Yearly access"
        case PaywallManager.monthlyProductID:
            return "Monthly access"
        default:
            return "Verceltics Pro"
        }
    }

    private var selectedPricePeriod: String {
        guard let package = selectedPackage else { return "" }
        switch package.storeProduct.productIdentifier {
        case PaywallManager.lifetimeProductID:
            return "one-time"
        case PaywallManager.yearlyProductID:
            return "per year"
        case PaywallManager.monthlyProductID:
            return "per month"
        default:
            return ""
        }
    }

    /// Reads the actual trial duration from RevenueCat's StoreKit product so
    /// the paywall stays in sync with App Store Connect.
    private var trialBadgeText: String {
        guard let intro = paywall.yearlyPackage?.storeProduct.introductoryDiscount,
              intro.paymentMode == .freeTrial else { return "free trial" }
        let period = intro.subscriptionPeriod
        let duration: String
        switch period.unit {
        case .day:
            duration = "\(period.value)-day"
        case .week:
            duration = period.value == 1 ? "7-day" : "\(period.value)-week"
        case .month:
            duration = "\(period.value)-month"
        case .year:
            duration = "\(period.value)-year"
        @unknown default: return "free trial"
        }
        return "\(duration) free trial"
    }

    var body: some View {
        NavigationStack {
            ZStack {
                AppTheme.canvas.ignoresSafeArea()

                ScrollView {
                    Group {
                        if dynamicTypeSize.isAccessibilitySize {
                            compactPaywallLayout
                        } else {
                            ViewThatFits(in: .horizontal) {
                                regularPaywallLayout
                                    .frame(minWidth: 800)
                                compactPaywallLayout
                            }
                        }
                    }
                    .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
                    .padding(.top, 18)
                    .padding(.bottom, 28)
                    .frame(maxWidth: horizontalSizeClass == .regular ? 980 : 620)
                    .frame(maxWidth: .infinity)
                }
            }
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button { dismiss() } label: {
                        Image(systemName: "xmark")
                            .font(.caption.weight(.bold))
                            .foregroundStyle(AppTheme.textPrimary)
                            .frame(width: 36, height: 36)
                            .background(AppTheme.surfaceRaised, in: Circle())
                    }
                    .buttonStyle(PressScaleButtonStyle())
                    .disabled(isPurchasing || isRestoring)
                    .accessibilityLabel("Close")
                    .accessibilityHint(
                        isPurchasing || isRestoring
                            ? "Available when the App Store transaction finishes"
                            : "Dismiss Verceltics Pro"
                    )
                }
            }
            .safeAreaInset(edge: .bottom) {
                if paywall.isLoading || selectedPackage != nil {
                    purchaseBar
                }
            }
            .alert(item: $transactionAlert) { alert in
                Alert(
                    title: Text(alert.title),
                    message: Text(alert.message),
                    dismissButton: .default(Text("OK"))
                )
            }
        }
        .task {
            await loadPlans()
        }
        .onChange(of: paywall.hasActiveSubscription) { _, isActive in
            if isActive { dismiss() }
        }
        .interactiveDismissDisabled(isPurchasing || isRestoring)
    }

    private var regularPaywallLayout: some View {
        HStack(alignment: .top, spacing: 56) {
            VStack(alignment: .leading, spacing: 32) {
                hero
                ProviderLines()
                benefits
            }
            .frame(minWidth: 380, maxWidth: .infinity)

            VStack(alignment: .leading, spacing: 28) {
                plans
                purchaseFooter
            }
            .frame(minWidth: 360, maxWidth: .infinity)
        }
    }

    private var compactPaywallLayout: some View {
        VStack(alignment: .leading, spacing: 32) {
            hero
            ProviderLines()
            plans
            benefits
            purchaseFooter
        }
    }

    private var hero: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Open the whole stack.")
                .font(.largeTitle)
                .foregroundStyle(AppTheme.textPrimary)
                .fixedSize(horizontal: false, vertical: true)
                .accessibilityAddTraits(.isHeader)

            Text("Verceltics Pro opens every project, domain, report and provider tool behind the lists you already see.")
                .font(.body)
                .foregroundStyle(AppTheme.textSecondary)
                .lineSpacing(3)
                .fixedSize(horizontal: false, vertical: true)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var benefits: some View {
        VStack(alignment: .leading, spacing: 18) {
            ProBenefitRow(
                title: "The full tools of every provider",
                subtitle: "Dashboards, reports, API catalogs and actions that ask before they change anything."
            )
            ProBenefitRow(
                title: "Your credentials stay with you",
                subtitle: "They live in this device’s Keychain and go straight to each provider’s API."
            )
        }
    }

    @ViewBuilder
    private var plans: some View {
        VStack(alignment: .leading, spacing: 12) {
            VStack(alignment: .leading, spacing: 4) {
                Text("Choose a plan")
                    .font(.title3)
                    .foregroundStyle(AppTheme.textPrimary)
                    .accessibilityAddTraits(.isHeader)
                Text("They all open the same features.")
                    .font(.subheadline)
                    .foregroundStyle(AppTheme.textSecondary)
            }
            .padding(.bottom, 4)

            if paywall.isLoading {
                HStack(spacing: 10) {
                    ProgressView().tint(AppTheme.signal)
                    Text("Loading plans from the App Store")
                        .font(.subheadline)
                        .foregroundStyle(AppTheme.textSecondary)
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 28)
                .appSurface()
            } else if paywall.yearlyPackage == nil,
                      paywall.monthlyPackage == nil,
                      paywall.lifetimePackage == nil {
                AppFeedbackBanner(
                    title: "Plans unavailable",
                    message: paywall.error ?? "The App Store did not return any plans. Check your connection and try again.",
                    icon: "exclamationmark.triangle.fill",
                    tint: AppTheme.warning,
                    actionTitle: "Try again"
                ) {
                    Task { await loadPlans() }
                }
            } else {
                VStack(spacing: 10) {
                    if let yearly = paywall.yearlyPackage {
                        PlanCard(
                            label: "Yearly",
                            price: yearly.localizedPriceString,
                            detail: "per year",
                            isSelected: selectedPackage?.identifier == yearly.identifier,
                            badge: isEligibleForTrial ? trialBadgeText : "Best value",
                            showTrial: isEligibleForTrial
                        ) { selectedPackage = yearly }
                    }

                    if let monthly = paywall.monthlyPackage {
                        PlanCard(
                            label: "Monthly",
                            price: monthly.localizedPriceString,
                            detail: "per month",
                            isSelected: selectedPackage?.identifier == monthly.identifier,
                            badge: nil,
                            showTrial: false
                        ) { selectedPackage = monthly }
                    }

                    if let lifetime = paywall.lifetimePackage {
                        PlanCard(
                            label: "Lifetime",
                            price: lifetime.localizedPriceString,
                            detail: "one-time, no renewal",
                            isSelected: selectedPackage?.identifier == lifetime.identifier,
                            badge: "One-time",
                            showTrial: false
                        ) { selectedPackage = lifetime }
                    }
                }
            }
        }
    }

    private var purchaseFooter: some View {
        VStack(alignment: .leading, spacing: 10) {
            Button {
                isRestoring = true
                transactionAlert = nil
                Task {
                    await paywall.restorePurchases()
                    if let error = paywall.error {
                        transactionAlert = TransactionAlert(
                            title: "Restore couldn’t be completed",
                            message: error
                        )
                    } else if !paywall.hasActiveSubscription {
                        transactionAlert = TransactionAlert(
                            title: "No purchase found",
                            message: "No active Verceltics Pro purchase was found for this Apple Account."
                        )
                    }
                    isRestoring = false
                }
            } label: {
                HStack(spacing: 7) {
                    Text("Restore purchases")
                        .font(.subheadline.weight(.semibold))
                    if isRestoring {
                        ProgressView().controlSize(.small)
                    }
                }
                .foregroundStyle(AppTheme.signal)
                .frame(minHeight: 44)
                .contentShape(Rectangle())
            }
            .disabled(isRestoring || isPurchasing)

            HStack(spacing: 22) {
                if let privacyURL = URL(string: "https://verceltics.com/privacy"),
                   let termsURL = URL(string: "https://verceltics.com/terms") {
                    Link("Privacy Policy", destination: privacyURL)
                    Link("Terms of Use", destination: termsURL)
                }
            }
            .font(.subheadline)
            .foregroundStyle(AppTheme.textSecondary)

            Text("Purchases are handled by Apple. Subscriptions can be managed in your Apple Account settings.")
                .font(.footnote)
                .foregroundStyle(AppTheme.textTertiary)
                .fixedSize(horizontal: false, vertical: true)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var purchaseBar: some View {
        VStack(spacing: 8) {
            if let package = selectedPackage, !dynamicTypeSize.isAccessibilitySize {
                ViewThatFits(in: .horizontal) {
                    HStack(alignment: .firstTextBaseline, spacing: 8) {
                        selectedPlanLabel
                        Spacer(minLength: 8)
                        selectedPrice(package)
                    }
                    VStack(alignment: .leading, spacing: 3) {
                        selectedPlanLabel
                        selectedPrice(package)
                    }
                }
                .accessibilityElement(children: .combine)
            }

            Button {
                guard let package = selectedPackage else { return }
                isPurchasing = true
                transactionAlert = nil
                Task {
                    let succeeded = await paywall.purchase(package)
                    if !succeeded, let error = paywall.error {
                        transactionAlert = TransactionAlert(
                            title: "Purchase couldn’t be completed",
                            message: error
                        )
                    }
                    isPurchasing = false
                }
            } label: {
                HStack(spacing: 10) {
                    if isPurchasing || paywall.isLoading {
                        ProgressView().tint(AppTheme.onSignal)
                    }
                    Text(subscribeButtonLabel)
                }
            }
            .buttonStyle(AppPrimaryButtonStyle())
            .disabled(paywall.isLoading || selectedPackage == nil || isPurchasing || isRestoring)
            .accessibilityLabel(isPurchasing ? "Completing purchase" : subscribeButtonLabel)
            .accessibilityValue(isPurchasing ? "In progress" : purchaseDisclosure)

            Text(purchaseDisclosure)
                .font(.caption)
                .foregroundStyle(AppTheme.textSecondary)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
        }
        .padding(.horizontal, AppLayout.pagePadding(for: horizontalSizeClass))
        .padding(.top, 12)
        .padding(.bottom, 8)
        .frame(maxWidth: horizontalSizeClass == .regular ? 720 : 620)
        .frame(maxWidth: .infinity)
        .background(AppTheme.canvas.ignoresSafeArea(edges: .bottom))
        .overlay(alignment: .top) {
            Rectangle().fill(AppTheme.divider).frame(height: 1)
        }
    }

    private var selectedPlanLabel: some View {
        Text(selectedPlanName)
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(AppTheme.textPrimary)
    }

    private func selectedPrice(_ package: Package) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 6) {
            Text(package.localizedPriceString)
                .font(.title3.weight(.bold))
                .foregroundStyle(AppTheme.textPrimary)
            Text(selectedPricePeriod)
                .font(.caption.weight(.semibold))
                .foregroundStyle(AppTheme.textSecondary)
        }
    }

    @MainActor
    private func loadPlans() async {
        await paywall.loadProducts()
        if selectedPackage == nil {
            selectedPackage = paywall.yearlyPackage ?? paywall.monthlyPackage ?? paywall.lifetimePackage
        }
        isEligibleForTrial = await paywall.isEligibleForTrial(paywall.yearlyPackage)
    }
}

/// Every service the app connects to, as stops on its workspace's line.
struct ProviderLines: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @State private var progress: CGFloat = 0

    var body: some View {
        VStack(alignment: .leading, spacing: 22) {
            line(IntegrationCatalogSummary.lanes[0], color: AppTheme.lineHosting, delay: 0) {
                ForEach(AccountProvider.allCases) { provider in
                    stop { ProviderMark(provider: provider, size: 14) }
                }
            }
            line(IntegrationCatalogSummary.lanes[1], color: AppTheme.lineRegistrars, delay: 0.12) {
                ForEach(RegistrarProvider.allCases) { provider in
                    stop { RegistrarMark(provider: provider, size: 24) }
                }
            }
            line(IntegrationCatalogSummary.lanes[2], color: AppTheme.lineSites, delay: 0.24) {
                ForEach(SiteIntegrationProvider.allCases) { provider in
                    stop { SiteProviderMark(provider: provider, size: 14) }
                }
            }
        }
        .onAppear { progress = 1 }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Pro includes \(IntegrationCatalogSummary.accessibilitySummary)")
    }

    private func line<Stops: View>(
        _ lane: IntegrationCatalogLane,
        color: Color,
        delay: Double,
        @ViewBuilder stops: () -> Stops
    ) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .firstTextBaseline) {
                Text(lane.label)
                    .font(.headline)
                    .foregroundStyle(AppTheme.textPrimary)
                Spacer(minLength: 12)
                Text(lane.detail)
                    .font(.footnote)
                    .foregroundStyle(AppTheme.textSecondary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            HStack(spacing: 0) { stops() }
                .background(alignment: .leading) {
                    Capsule()
                        .fill(color)
                        .frame(height: AppTheme.lineWidth)
                        .scaleEffect(x: progress, anchor: .leading)
                        .animation(reduceMotion ? nil : .easeInOut(duration: 0.8).delay(delay), value: progress)
                }
        }
    }

    private func stop<Mark: View>(@ViewBuilder mark: () -> Mark) -> some View {
        mark()
            .frame(width: 26, height: 26)
            .background(AppTheme.surfaceRaised, in: Circle())
            .padding(2)
            .background(AppTheme.canvas, in: Circle())
            .frame(maxWidth: .infinity)
    }
}

private struct TransactionAlert: Identifiable {
    let id = UUID()
    let title: String
    let message: String
}

private struct ProBenefitRow: View {
    let title: String
    let subtitle: String

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title)
                .font(.headline)
                .foregroundStyle(AppTheme.textPrimary)
            Text(subtitle)
                .font(.subheadline)
                .foregroundStyle(AppTheme.textSecondary)
                .fixedSize(horizontal: false, vertical: true)
        }
    }
}

struct PlanCard: View {
    let label: String
    let price: String
    let detail: String
    let isSelected: Bool
    let badge: String?
    var showTrial = true
    let onTap: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        Button(action: onTap) {
            Group {
                if dynamicTypeSize.isAccessibilitySize {
                    VStack(alignment: .leading, spacing: 10) {
                        planTitle
                        priceDetail
                        selectionIcon
                    }
                } else {
                    HStack(spacing: 12) {
                        VStack(alignment: .leading, spacing: 6) {
                            planTitle
                            priceDetail
                        }
                        Spacer()
                        selectionIcon
                    }
                }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 16)
            .background(AppTheme.surface, in: RoundedRectangle(cornerRadius: AppTheme.panelRadius, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: AppTheme.panelRadius, style: .continuous)
                    .strokeBorder(AppTheme.signal, lineWidth: isSelected ? 2 : 0)
            }
            .contentShape(Rectangle())
            .animation(reduceMotion ? nil : .easeOut(duration: 0.18), value: isSelected)
        }
        .buttonStyle(PressScaleButtonStyle())
        .accessibilityElement(children: .combine)
        .accessibilityLabel(label)
        .accessibilityValue(
            "\(showTrial ? "Free trial, then " : "")\(price), \(detail)\(isSelected ? ", selected" : "")"
        )
        .accessibilityAddTraits(isSelected ? .isSelected : [])
        .accessibilityHint("Select \(label.lowercased()) access")
    }

    private var planTitle: some View {
        Group {
            if dynamicTypeSize.isAccessibilitySize {
                VStack(alignment: .leading, spacing: 6) {
                    planLabel
                    planBadge
                }
            } else {
                HStack(spacing: 8) {
                    planLabel
                    planBadge
                }
            }
        }
    }

    private var planLabel: some View {
        Text(label)
            .font(.headline)
            .foregroundStyle(AppTheme.textPrimary)
    }

    @ViewBuilder
    private var planBadge: some View {
        if let badge {
            Text(badge)
                .font(.footnote.weight(.semibold))
                .foregroundStyle(AppTheme.success)
        }
    }

    private var priceDetail: some View {
        ViewThatFits(in: .horizontal) {
            HStack(alignment: .firstTextBaseline, spacing: 6) {
                priceAmount
                billingDetail
            }
            VStack(alignment: .leading, spacing: 3) {
                priceAmount
                billingDetail
            }
        }
        .fixedSize(horizontal: false, vertical: true)
    }

    private var priceAmount: some View {
        Text(price)
            .font(.title3.weight(.bold))
            .foregroundStyle(AppTheme.textPrimary)
    }

    private var billingDetail: some View {
        Text(showTrial ? "\(detail) after trial" : detail)
            .font(.subheadline)
            .foregroundStyle(AppTheme.textSecondary)
    }

    private var selectionIcon: some View {
        Image(systemName: isSelected ? "checkmark.circle.fill" : "circle")
            .font(.title2)
            .foregroundStyle(isSelected ? AppTheme.signal : AppTheme.textTertiary)
            .contentTransition(.symbolEffect(.replace))
            .accessibilityHidden(true)
    }
}
