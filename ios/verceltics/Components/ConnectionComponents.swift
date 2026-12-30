import SwiftUI

/// The page every service uses to connect: who it is, what to do, the fields,
/// then one button. The steps sit on the workspace's line because they are an
/// order to follow.
struct ConnectionForm<Mark: View, Content: View>: View {
    let title: String
    let subtitle: String
    var error: String?
    let onBack: () -> Void
    @ViewBuilder let mark: () -> Mark
    @ViewBuilder let content: () -> Content

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                Button(action: onBack) {
                    Image(systemName: "chevron.left")
                        .font(.system(size: 17, weight: .semibold))
                        .frame(width: 44, height: 44)
                        .background(AppTheme.surface, in: Circle())
                }
                .buttonStyle(PressScaleButtonStyle())
                .foregroundStyle(AppTheme.textPrimary)
                .accessibilityLabel("Back")
                .accessibilityIdentifier("connect.back")

                mark()
                    .frame(width: 60, height: 60)
                    .background(AppTheme.surfaceRaised, in: Circle())
                    .padding(.top, 26)

                Text(title)
                    .font(.largeTitle)
                    .foregroundStyle(AppTheme.textPrimary)
                    .fixedSize(horizontal: false, vertical: true)
                    .accessibilityAddTraits(.isHeader)
                    .padding(.top, 18)
                Text(subtitle)
                    .font(.body)
                    .foregroundStyle(AppTheme.textSecondary)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 8)

                if let error {
                    AppFeedbackBanner(title: "Couldn’t connect", message: error, tint: AppTheme.danger)
                        .padding(.top, 24)
                }

                VStack(alignment: .leading, spacing: 20) {
                    content()
                }
                .padding(.top, 32)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 24)
            .padding(.top, 14)
            .padding(.bottom, 44)
        }
        .scrollDismissesKeyboard(.interactively)
    }
}

/// Numbered steps joined by the workspace's line.
struct ConnectionSteps: View {
    let title: String
    let steps: [String]
    var color: Color = AppTheme.lineHosting
    var numberColor: Color = AppTheme.onSignal

    private static let stop: CGFloat = 30

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text(title)
                .font(.title3)
                .foregroundStyle(AppTheme.textPrimary)
                .accessibilityAddTraits(.isHeader)

            VStack(alignment: .leading, spacing: 0) {
                ForEach(Array(steps.enumerated()), id: \.offset) { index, step in
                    let isLast = index == steps.count - 1
                    HStack(alignment: .firstTextBaseline, spacing: 14) {
                        Text("\(index + 1)")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(numberColor)
                            .frame(width: Self.stop, height: Self.stop)
                            .background(color, in: Circle())
                        Text(step)
                            .font(.body)
                            .foregroundStyle(AppTheme.textPrimary)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .padding(.bottom, isLast ? 0 : 16)
                    .background(alignment: .topLeading) {
                        if !isLast {
                            Rectangle()
                                .fill(color)
                                .frame(width: AppTheme.lineWidth)
                                .frame(maxHeight: .infinity)
                                .padding(.leading, (Self.stop - AppTheme.lineWidth) / 2)
                                .padding(.top, Self.stop / 2)
                                .padding(.bottom, -Self.stop / 2)
                        }
                    }
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel("Step \(index + 1), \(step)")
                }
            }
        }
    }
}

/// Where the credential goes, in the quietest text on the page.
struct ConnectionPrivacyNote: View {
    let text: String

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 10) {
            Image(systemName: "lock")
                .font(.footnote.weight(.semibold))
                .accessibilityHidden(true)
            Text(text)
                .font(.footnote)
                .fixedSize(horizontal: false, vertical: true)
        }
        .foregroundStyle(AppTheme.textSecondary)
    }
}

/// A labelled input. The field turns into an outlined shape only while typing.
struct AppInputField: View {
    let title: String
    var placeholder = "Enter value"
    @Binding var text: String
    var isSecure = false
    var isFocused = false

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title)
                .font(.subheadline.weight(.medium))
                .foregroundStyle(AppTheme.textSecondary)
            Group {
                if isSecure {
                    SecureField(placeholder, text: $text)
                } else {
                    TextField(placeholder, text: $text)
                }
            }
            .textFieldStyle(.plain)
            .font(.mono(size: 16))
            .foregroundStyle(AppTheme.textPrimary)
            .padding(.horizontal, 16)
            .frame(minHeight: 54)
            .background(AppTheme.surface, in: shape)
            .overlay { shape.strokeBorder(AppTheme.signal, lineWidth: isFocused ? 2 : 0) }
            .autocorrectionDisabled()
            .textInputAutocapitalization(.never)
            .animation(.easeOut(duration: 0.15), value: isFocused)
            .accessibilityLabel(title)
        }
    }

    private var shape: RoundedRectangle {
        RoundedRectangle(cornerRadius: AppTheme.controlRadius, style: .continuous)
    }
}

/// A primary button that keeps its size while it works.
struct AppWorkingButton: View {
    let title: String
    var isWorking = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .opacity(isWorking ? 0 : 1)
                .overlay {
                    if isWorking { ProgressView().tint(AppTheme.onSignal) }
                }
        }
        .buttonStyle(AppPrimaryButtonStyle())
        .accessibilityLabel(isWorking ? "\(title), working" : title)
    }
}

/// An external page the person needs for the next step.
struct AppExternalLinkButton: View {
    let title: String
    let url: URL?

    var body: some View {
        Button {
            if let url { UIApplication.shared.open(url) }
        } label: {
            HStack(spacing: 8) {
                Text(title)
                Image(systemName: "arrow.up.right")
                    .font(.footnote.weight(.semibold))
                    .accessibilityHidden(true)
            }
        }
        .buttonStyle(AppSecondaryButtonStyle(fillsWidth: true))
        .disabled(url == nil)
    }
}
