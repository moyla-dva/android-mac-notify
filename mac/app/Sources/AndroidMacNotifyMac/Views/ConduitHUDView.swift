import AppKit
import SwiftUI
import UniformTypeIdentifiers

enum ConduitHUDItem: Equatable {
    case verificationCode(id: String, sender: String, code: String, autoCopied: Bool)
    case receivedFile(id: String, fileName: String, detail: String, filePath: String)
    case sharedLink(id: String, source: String, displayText: String, primaryActionTitle: String, hasCopyAction: Bool)
    case statusNotice(id: String, title: String, detail: String, badge: String)

    var id: String {
        switch self {
        case let .verificationCode(id, _, _, _),
             let .receivedFile(id, _, _, _),
             let .sharedLink(id, _, _, _, _),
             let .statusNotice(id, _, _, _):
            return id
        }
    }

    var autoDismissDuration: Duration {
        switch self {
        case .verificationCode:
            return .seconds(5)
        case .receivedFile:
            return .seconds(7)
        case .sharedLink:
            return .seconds(6)
        case .statusNotice:
            return .seconds(3.5)
        }
    }
}

struct ConduitHUDView: View {
    let item: ConduitHUDItem
    let onPrimaryAction: () -> Void
    let onSecondaryAction: () -> Void
    let onHoverChanged: (Bool) -> Void

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var hasEntered = false
    @State private var notchGlowOpacity: Double = 0
    @State private var countdownProgress: CGFloat = 1.0
    @State private var imageThumbnail: NSImage?
    @State private var cachedFileExists = false

    var body: some View {
        Group {
            switch item {
            case let .verificationCode(_, sender, code, autoCopied):
                otpContent(sender: sender, code: code, autoCopied: autoCopied)
            case let .receivedFile(_, fileName, detail, filePath):
                fileContent(fileName: fileName, detail: detail, filePath: filePath)
            case let .sharedLink(_, source, displayText, primaryActionTitle, hasCopyAction):
                linkContent(
                    source: source,
                    displayText: displayText,
                    primaryActionTitle: primaryActionTitle,
                    hasCopyAction: hasCopyAction
                )
            case let .statusNotice(_, title, detail, badge):
                statusNoticeContent(title: title, detail: detail, badge: badge)
            }
        }
        .background(
            VisualEffectView(material: .hudWindow, blendingMode: .behindWindow, state: .active)
                .overlay(Color.black.opacity(0.32))
                .overlay(alignment: .top) {
                    // Subtle notch radial emerald light bloom on arrival (Notch Light Animation craft)
                    RadialGradient(
                        colors: [
                            RelayMacTheme.accent.opacity(0.24 * notchGlowOpacity),
                            RelayMacTheme.accent.opacity(0.06 * notchGlowOpacity),
                            Color.clear
                        ],
                        center: .top,
                        startRadius: 2,
                        endRadius: 110
                    )
                    .allowsHitTesting(false)
                }
        )
        .clipShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                .strokeBorder(
                    Color.white.opacity(0.16 + 0.08 * notchGlowOpacity),
                    lineWidth: 1
                )
        )
        .overlay(alignment: .bottom) {
            if case .verificationCode = item {
                GeometryReader { proxy in
                    Rectangle()
                        .fill(RelayMacTheme.accent.opacity(0.85))
                        .frame(width: max(0, proxy.size.width * countdownProgress), height: 2)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
                .frame(height: 2)
                .padding(.horizontal, 18)
                .padding(.bottom, 1)
            }
        }
        .shadow(color: .black.opacity(0.42), radius: 22, x: 0, y: 12)
        .offset(y: (hasEntered || reduceMotion) ? 0 : -10)
        .scaleEffect((hasEntered || reduceMotion) ? 1.0 : 0.94)
        .opacity(hasEntered ? 1.0 : 0.0)
        .padding(14)
        .onHover { hovering in
            onHoverChanged(hovering)
        }
        .onAppear {
            countdownProgress = 1.0
            if reduceMotion {
                hasEntered = true
            } else {
                withAnimation(.spring(response: 0.34, dampingFraction: 0.78)) {
                    hasEntered = true
                }
                withAnimation(.easeOut(duration: 0.18)) {
                    notchGlowOpacity = 1.0
                }
                Task { @MainActor in
                    try? await Task.sleep(for: .milliseconds(220))
                    withAnimation(.easeOut(duration: 0.95)) {
                        notchGlowOpacity = 0.0
                    }
                }
            }
            if case .verificationCode = item {
                withAnimation(.linear(duration: 4.8)) {
                    countdownProgress = 0.0
                }
            }
        }
    }

    private var cornerRadius: CGFloat {
        switch item {
        case .receivedFile:
            return 18
        case .verificationCode, .sharedLink, .statusNotice:
            return 999
        }
    }

    private func otpContent(sender: String, code: String, autoCopied: Bool) -> some View {
        HStack(spacing: 14) {
            Text(sender)
                .font(.system(size: 12, weight: .medium))
                .foregroundStyle(RelayMacTheme.secondaryText)
                .lineLimit(1)

            Text(VerificationCodeFormatter.groupedDisplay(code))
                .font(.system(size: 19, weight: .semibold, design: .monospaced))
                .monospacedDigit()
                .tracking(1.0)
                .foregroundStyle(.white)
                .textSelection(.enabled)

            if autoCopied {
                Button(action: onPrimaryAction) {
                    HStack(spacing: 5) {
                        Image(systemName: "checkmark")
                            .font(.system(size: 10, weight: .bold))
                            .foregroundStyle(RelayMacTheme.accent)
                        Text("已复制 ⌘V")
                            .font(.system(size: 11.5, weight: .medium))
                            .foregroundStyle(RelayMacTheme.primaryText)
                    }
                    .padding(.horizontal, 10)
                    .padding(.vertical, 5)
                    .background(Color.white.opacity(0.10), in: Capsule())
                }
                .buttonStyle(ConduitTactileButtonStyle())
            } else {
                Button("复制", action: onPrimaryAction)
                    .buttonStyle(ConduitPrimaryPillButtonStyle())
            }
        }
        .padding(.leading, 18)
        .padding(.trailing, 10)
        .padding(.vertical, 10)
    }

    private func fileContent(fileName: String, detail: String, filePath: String) -> some View {
        let fileURL = URL(fileURLWithPath: filePath)
        let isImage = ConduitImagePreviewSupport.isSupportedImagePath(filePath)

        return HStack(spacing: 12) {
            if let imageThumbnail {
                Image(nsImage: imageThumbnail)
                    .resizable()
                    .aspectRatio(contentMode: .fill)
                    .frame(width: 42, height: 42)
                    .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: 10, style: .continuous)
                            .stroke(Color.white.opacity(0.18), lineWidth: 1)
                    )
            } else {
                Image(nsImage: NSWorkspace.shared.icon(forFile: filePath))
                    .resizable()
                    .aspectRatio(contentMode: .fit)
                    .frame(width: 34, height: 34)
                    .padding(3)
                    .background(Color.white.opacity(0.08), in: RoundedRectangle(cornerRadius: 10, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: 10, style: .continuous)
                            .stroke(Color.white.opacity(0.12), lineWidth: 1)
                    )
            }

            VStack(alignment: .leading, spacing: 2) {
                Text(fileName)
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(.white)
                    .lineLimit(1)
                    .truncationMode(.middle)

                Text(detail)
                    .font(.system(size: 11))
                    .monospacedDigit()
                    .foregroundStyle(RelayMacTheme.secondaryText)
                    .lineLimit(1)
            }
            .frame(maxWidth: 180, alignment: .leading)

            if isImage && cachedFileExists {
                Button("复制图片", action: onSecondaryAction)
                    .buttonStyle(ConduitPrimaryPillButtonStyle())
            }

            if cachedFileExists {
                HStack(spacing: 5) {
                    Image(systemName: "hand.draw")
                        .font(.system(size: 11, weight: .medium))
                    Text("拖走")
                        .font(.system(size: 11.5, weight: .medium))
                }
                .foregroundStyle(.white)
                .padding(.horizontal, 10)
                .padding(.vertical, 6)
                .background(Color.white.opacity(0.11), in: RoundedRectangle(cornerRadius: 10, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                        .stroke(Color.white.opacity(0.14), lineWidth: 1)
                )
                .help("按住拖入微信、浏览器或任意文件夹")
                .onDrag {
                    NSItemProvider(object: fileURL as NSURL)
                }
            }

            Button("定位", action: onPrimaryAction)
                .buttonStyle(ConduitGhostPillButtonStyle())
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 10)
        .conditionalFileDrag(fileURL: cachedFileExists ? fileURL : nil)
        .task(id: filePath) {
            let exists = FileManager.default.fileExists(atPath: filePath)
            cachedFileExists = exists
            if exists && isImage {
                let cgImage = await Task.detached(priority: .userInitiated) {
                    ConduitImagePreviewSupport.loadThumbnailCGImage(atPath: filePath, maxPixelSize: 128)
                }.value
                if let cgImage {
                    imageThumbnail = NSImage(
                        cgImage: cgImage,
                        size: NSSize(width: cgImage.width, height: cgImage.height)
                    )
                } else {
                    imageThumbnail = ConduitImagePreviewSupport.loadPreviewImage(atPath: filePath)
                }
            } else {
                imageThumbnail = nil
            }
        }
    }

    private func linkContent(
        source: String,
        displayText: String,
        primaryActionTitle: String,
        hasCopyAction: Bool
    ) -> some View {
        HStack(spacing: 12) {
            Text(source)
                .font(.system(size: 11.5, weight: .medium))
                .foregroundStyle(RelayMacTheme.secondaryText)
                .lineLimit(1)

            Text(displayText)
                .font(.system(size: 13, weight: .medium))
                .foregroundStyle(.white)
                .lineLimit(1)
                .truncationMode(.middle)
                .frame(maxWidth: 190, alignment: .leading)

            Button(primaryActionTitle, action: onPrimaryAction)
                .buttonStyle(ConduitPrimaryPillButtonStyle())

            if hasCopyAction {
                Button("复制", action: onSecondaryAction)
                    .buttonStyle(ConduitGhostPillButtonStyle())
            }
        }
        .padding(.leading, 16)
        .padding(.trailing, 10)
        .padding(.vertical, 8)
    }

    private func statusNoticeContent(title: String, detail: String, badge: String) -> some View {
        HStack(spacing: 12) {
            Text(title)
                .font(.system(size: 12, weight: .medium))
                .foregroundStyle(RelayMacTheme.secondaryText)

            Text(detail)
                .font(.system(size: 13, weight: .semibold))
                .foregroundStyle(.white)
                .lineLimit(1)
                .truncationMode(.middle)
                .frame(maxWidth: 180, alignment: .leading)

            HStack(spacing: 4) {
                Image(systemName: "checkmark")
                    .font(.system(size: 10, weight: .bold))
                    .foregroundStyle(RelayMacTheme.accent)
                Text(badge)
                    .font(.system(size: 11.5, weight: .medium))
                    .foregroundStyle(.white)
            }
            .padding(.horizontal, 10)
            .padding(.vertical, 5)
            .background(Color.white.opacity(0.10), in: Capsule())
        }
        .padding(.leading, 16)
        .padding(.trailing, 10)
        .padding(.vertical, 9)
    }
}

struct ConduitPrimaryPillButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.system(size: 12, weight: .semibold))
            .foregroundStyle(RelayMacTheme.primaryButtonInk)
            .padding(.horizontal, 12)
            .padding(.vertical, 6)
            .background(RelayMacTheme.primaryButtonBackground.opacity(configuration.isPressed ? 0.85 : 1), in: Capsule())
            .scaleEffect(configuration.isPressed ? 0.96 : 1.0)
            .animation(.easeOut(duration: 0.12), value: configuration.isPressed)
    }
}

struct ConduitGhostPillButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        HoverBody(configuration: configuration)
    }

    private struct HoverBody: View {
        let configuration: Configuration
        @State private var isHovered = false

        var body: some View {
            configuration.label
                .font(.system(size: 12, weight: .medium))
                .foregroundStyle(isHovered ? .white : RelayMacTheme.secondaryText)
                .padding(.horizontal, 10)
                .padding(.vertical, 5)
                .background(
                    Capsule()
                        .fill(Color.white.opacity(isHovered ? 0.12 : 0.05))
                )
                .overlay(
                    Capsule()
                        .stroke(Color.white.opacity(0.14), lineWidth: 1)
                )
                .scaleEffect(configuration.isPressed ? 0.96 : 1.0)
                .animation(.easeOut(duration: 0.12), value: configuration.isPressed)
                .animation(.easeOut(duration: 0.12), value: isHovered)
                .onHover { isHovered = $0 }
        }
    }
}

struct ConduitTactileButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.96 : 1.0)
            .animation(.easeOut(duration: 0.12), value: configuration.isPressed)
    }
}

extension View {
    @ViewBuilder
    func conditionalFileDrag(fileURL: URL?) -> some View {
        if let fileURL {
            onDrag {
                NSItemProvider(object: fileURL as NSURL)
            }
        } else {
            self
        }
    }
}
