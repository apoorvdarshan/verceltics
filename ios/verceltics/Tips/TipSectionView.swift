import SwiftUI
import RevenueCat

private struct TipMeta {
    let icon: String
    let title: String
    let blurb: String
    let popular: Bool

    static func of(_ id: String) -> TipMeta {
        switch id {
        case TipStore.coffeeID: return .init(icon: "cup.and.saucer", title: "Coffee", blurb: "A little caffeine", popular: false)
        case TipStore.lunchID:  return .init(icon: "fork.knife", title: "Lunch", blurb: "Treat me to lunch", popular: true)
        case TipStore.bigID:    return .init(icon: "paperplane", title: "Big tip", blurb: "Really generous", popular: false)
        case TipStore.hugeID:   return .init(icon: "diamond", title: "Huge supporter", blurb: "You’re amazing", popular: false)
        default:                return .init(icon: "heart", title: "Tip", blurb: "Support development", popular: false)
        }
    }
}

/// The tip jar, inside About's list of sections.
struct TipSectionView: View {
    let store: TipStore

    var body: some View {
        SectionCard(title: "Support the developer") {
            content
        }
    }

    @ViewBuilder
    private var content: some View {
        if store.didTip {
            thankYou
        } else {
            explainer
            if store.isLoading {
                loadingRow
            } else if store.loadFailed {
                retryRow
            } else {
                ForEach(Array(store.products.enumerated()), id: \.element.productIdentifier) { idx, product in
                    tierRow(product)
                    if idx < store.products.count - 1 { rowDivider }
                }
            }
            if let msg = store.errorMessage {
                Text(msg)
                    .font(.footnote)
                    .foregroundStyle(AppTheme.danger)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.horizontal, 18)
                    .padding(.bottom, 16)
            }
        }
    }

    private var explainer: some View {
        Text("A one-time tip. It’s optional and unlocks nothing.")
            .font(.subheadline)
            .foregroundStyle(AppTheme.textSecondary)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 18)
            .padding(.top, 18)
            .padding(.bottom, 6)
    }

    private var rowDivider: some View {
        AppInsetDivider()
    }

    private func tierRow(_ product: StoreProduct) -> some View {
        let meta = TipMeta.of(product.productIdentifier)
        let busy = store.purchasingID == product.productIdentifier
        return Button {
            Task { await store.purchase(product) }
        } label: {
            HStack(spacing: 14) {
                Image(systemName: meta.icon)
                    .font(.system(size: 18, weight: .medium))
                    .foregroundStyle(AppTheme.textSecondary)
                    .frame(width: 24)
                    .accessibilityHidden(true)

                VStack(alignment: .leading, spacing: 2) {
                    Text(meta.title)
                        .font(.body.weight(.medium))
                        .foregroundStyle(AppTheme.textPrimary)
                    Text(meta.popular ? "\(meta.blurb). Most people pick this." : meta.blurb)
                        .font(.footnote)
                        .foregroundStyle(AppTheme.textSecondary)
                }

                Spacer(minLength: 8)

                Text(product.localizedPriceString)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(AppTheme.textPrimary)
                    .opacity(busy ? 0 : 1)
                    .overlay { if busy { ProgressView().controlSize(.small) } }
                    .padding(.horizontal, 14)
                    .frame(minWidth: 72, minHeight: 36)
                    .background(AppTheme.surfaceRaised, in: Capsule())
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .frame(minHeight: 62)
            .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleButtonStyle())
        .disabled(store.purchasingID != nil)
    }

    private var loadingRow: some View {
        HStack(spacing: 10) {
            ProgressView().controlSize(.small)
            Text("Loading tips")
                .font(.subheadline)
                .foregroundStyle(AppTheme.textSecondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(18)
    }

    private var retryRow: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Couldn’t load tips right now.")
                .font(.subheadline)
                .foregroundStyle(AppTheme.textPrimary)
            Button("Try again") { Task { await store.loadProducts() } }
                .buttonStyle(AppSecondaryButtonStyle())
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(18)
    }

    private var thankYou: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Thank you")
                .font(.title3)
                .foregroundStyle(AppTheme.textPrimary)
            Text("Your tip helps keep Verceltics going.")
                .font(.subheadline)
                .foregroundStyle(AppTheme.textSecondary)
            Button("Done") { store.didTip = false }
                .buttonStyle(AppSecondaryButtonStyle())
                .padding(.top, 8)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(18)
    }
}
