import AppKit
import Combine
import SwiftUI

@MainActor
final class StatusBarController: NSObject {
    static let shared = StatusBarController()

    private var statusItem: NSStatusItem?
    private var dropTargetView: StatusBarDropTargetView?
    private var popover: NSPopover?
    private let hudPresenter = ConduitHUDPanelPresenter()
    private var isDragHoveringStatusItem = false
    private var lastPopoverCloseTime: TimeInterval = 0
    private weak var appState: AppState?
    private var cancellables: Set<AnyCancellable> = []

    func configure(appState: AppState) {
        self.appState = appState
        cancellables.removeAll()

        if statusItem == nil {
            statusItem = NSStatusBar.system.statusItem(withLength: NSStatusItem.variableLength)
        }
        statusItem?.isVisible = true

        if popover == nil {
            let popover = NSPopover()
            popover.behavior = .transient
            popover.appearance = NSAppearance(named: .darkAqua)
            popover.delegate = self
            self.popover = popover
        }

        let hostingController = NSHostingController(
            rootView: StatusMenuView(
                appState: appState,
                onChooseOutboundFiles: { [weak self] in
                    Task { @MainActor [weak self] in
                        self?.presentOutboundFileChooser()
                    }
                },
                onShowMainWindow: { [weak self] in
                    Task { @MainActor [weak self] in
                        self?.presentMainWindow()
                    }
                },
                onQuit: {
                    NSApplication.shared.terminate(nil)
                }
            )
        )
        hostingController.sizingOptions = .preferredContentSize
        hostingController.view.appearance = NSAppearance(named: .darkAqua)
        popover?.contentViewController = hostingController

        if let button = statusItem?.button {
            installDropTarget(on: button)
        }

        appState.objectWillChange.sink { [weak self] _ in
            Task { @MainActor [weak self] in
                self?.updateStatusItem()
            }
        }
        .store(in: &cancellables)

        appState.actionPromptPublisher.sink { [weak self] summary in
            Task { @MainActor [weak self] in
                self?.presentHUD(for: summary)
            }
        }
        .store(in: &cancellables)

        appState.actionCompletedPublisher.sink { [weak self] result in
            Task { @MainActor [weak self] in
                self?.hudPresenter.dismiss(ifMatchingID: result.sourceEventId)
            }
        }
        .store(in: &cancellables)

        appState.hudNoticePublisher.sink { [weak self] item in
            Task { @MainActor [weak self] in
                self?.hudPresenter.show(item: item, onPrimaryAction: {})
            }
        }
        .store(in: &cancellables)

        updateStatusItem()
    }

    private func updateStatusItem() {
        guard let button = statusItem?.button else {
            return
        }

        let isOnline: Bool
        if case .connected = appState?.connectionState {
            isOnline = true
        } else {
            isOnline = false
        }

        button.image = Self.makeConduitGlyphImage(
            isOnline: isOnline,
            isDragging: isDragHoveringStatusItem
        )
        button.imagePosition = isDragHoveringStatusItem ? .imageLeft : .imageOnly
        button.title = isDragHoveringStatusItem ? " 发送" : ""
        button.contentTintColor = nil
        button.toolTip = "Android Mac Notify · \(appState?.connectionState.title ?? "未启动")（可拖入文件发给手机）"
        statusItem?.length = NSStatusItem.variableLength
        statusItem?.isVisible = true
    }

    private func installDropTarget(on button: NSStatusBarButton) {
        dropTargetView?.removeFromSuperview()
        let overlay = StatusBarDropTargetView(
            frame: button.bounds,
            onPrimaryClick: { [weak self] in
                self?.togglePopoverFromPrimaryClick()
            },
            onSecondaryClick: { [weak self] in
                self?.openContextMenuFromSecondaryClick()
            },
            onFilesDropped: { [weak self] urls in
                self?.handleDroppedFiles(urls)
            },
            onDragHoverChanged: { [weak self] hovering in
                self?.isDragHoveringStatusItem = hovering
                self?.updateStatusItem()
            }
        )
        overlay.autoresizingMask = [.width, .height]
        button.addSubview(overlay)
        dropTargetView = overlay
    }

    private func presentHUD(for summary: LocalNotificationSummary) {
        guard let appState else {
            return
        }

        if let code = summary.verificationCode {
            let sender = summary.verificationSenderLabel ?? summary.displayAppName
            let copyAction = summary.visibleActionCandidates.first(where: { $0.kind == .copyVerificationCode })
            hudPresenter.show(
                item: .verificationCode(
                    id: summary.eventId,
                    sender: sender,
                    code: code,
                    autoCopied: appState.autoCopyVerificationCodes
                ),
                onPrimaryAction: { [weak appState] in
                    if let copyAction {
                        appState?.execute(action: copyAction, from: summary)
                    }
                }
            )
            return
        }

        if summary.isSharedFileReceipt,
           let fileAction = summary.visibleActionCandidates.first(where: { $0.fileValue != nil }),
           let file = fileAction.fileValue {
            let revealAction = summary.visibleActionCandidates.first(where: { $0.kind == .revealFile }) ?? fileAction
            hudPresenter.show(
                item: .receivedFile(
                    id: summary.eventId,
                    fileName: file.fileName,
                    detail: "已保存 · 手机发来",
                    filePath: file.path
                ),
                onPrimaryAction: { [weak appState] in
                    appState?.execute(action: revealAction, from: summary)
                },
                onSecondaryAction: { [weak appState] in
                    appState?.copyReceivedImageToClipboard(atPath: file.path, fileName: file.fileName)
                }
            )
            return
        }

        if let linkAction = summary.visibleActionCandidates.first(where: { $0.kind == .openLink }) {
            let copyAction = summary.visibleActionCandidates.first(where: { $0.kind == .copyText })
            let displayURL = Self.compactURLDisplay(linkAction.linkURLString ?? summary.primaryPreview)
            hudPresenter.show(
                item: .sharedLink(
                    id: summary.eventId,
                    source: "↗ 手机分享",
                    displayText: displayURL,
                    primaryActionTitle: "打开",
                    hasCopyAction: copyAction != nil
                ),
                onPrimaryAction: { [weak appState] in
                    appState?.execute(action: linkAction, from: summary)
                },
                onSecondaryAction: { [weak appState] in
                    if let copyAction {
                        appState?.execute(action: copyAction, from: summary)
                    }
                }
            )
            return
        }

        if let copyTextAction = summary.visibleActionCandidates.first(where: { $0.kind == .copyText }) {
            hudPresenter.show(
                item: .sharedLink(
                    id: summary.eventId,
                    source: "手机分享",
                    displayText: summary.primaryPreview,
                    primaryActionTitle: "复制",
                    hasCopyAction: false
                ),
                onPrimaryAction: { [weak appState] in
                    appState?.execute(action: copyTextAction, from: summary)
                }
            )
        }
    }

    private func handleDroppedFiles(_ urls: [URL]) {
        appState?.enqueueOutboundFiles(urls)
    }

    private func togglePopoverFromPrimaryClick() {
        guard let button = statusItem?.button, let popover else {
            return
        }
        if popover.isShown {
            popover.performClose(nil)
            return
        }
        // Prevent transient popover auto-close on mouseDown from immediately re-opening on the same click
        if CACurrentMediaTime() - lastPopoverCloseTime < 0.22 {
            return
        }
        hudPresenter.dismiss()
        appState?.refreshLaunchAtLoginStatus()
        popover.show(relativeTo: button.bounds, of: button, preferredEdge: .minY)
    }

    private func openContextMenuFromSecondaryClick() {
        guard let button = statusItem?.button, let popover else {
            return
        }
        popover.performClose(nil)
        showContextMenu(for: button)
    }

    private func performWindowActionAfterClosingPopover(_ action: @escaping @MainActor () -> Void) {
        let shouldDelay = popover?.isShown == true
        popover?.performClose(nil)

        Task { @MainActor in
            if shouldDelay {
                try? await Task.sleep(for: .milliseconds(80))
            }
            NSApplication.shared.activate(ignoringOtherApps: true)
            action()
            NSApplication.shared.activate(ignoringOtherApps: true)
        }
    }

    private func presentMainWindow() {
        performWindowActionAfterClosingPopover {
            MainWindowPresenter.show(appState: self.appState)
        }
    }

    private func presentOutboundFileChooser() {
        performWindowActionAfterClosingPopover {
            self.appState?.chooseOutboundFilesForAndroid()
        }
    }

    private func showContextMenu(for button: NSStatusBarButton) {
        let menu = NSMenu()
        let stateTitle = appState?.connectionState.title ?? "未连接"
        let headerItem = NSMenuItem(title: stateTitle, action: nil, keyEquivalent: "")
        headerItem.isEnabled = false
        menu.addItem(headerItem)
        menu.addItem(.separator())

        let receiverTitle: String
        switch appState?.serverStatus {
        case .running:
            receiverTitle = appState?.isReceiverPaused == true ? "恢复接力" : "暂停接力"
        case .stopped, .failed, .none:
            receiverTitle = "开始接力"
        }
        menu.addItem(menuItem(title: receiverTitle, action: #selector(toggleReceiverFromMenu(_:))))
        menu.addItem(menuItem(title: "发送文件到手机...", action: #selector(chooseFilesFromMenu(_:))))
        menu.addItem(menuItem(title: "发送剪贴板到手机", action: #selector(sendClipboardFromMenu(_:))))
        menu.addItem(menuItem(title: "更多记录...", action: #selector(showMainWindowFromMenu(_:))))
        menu.addItem(.separator())
        menu.addItem(menuItem(title: "退出 Android Mac Notify", action: #selector(quitFromMenu(_:))))

        if let event = NSApp.currentEvent {
            NSMenu.popUpContextMenu(menu, with: event, for: button)
        } else {
            menu.popUp(positioning: nil, at: NSPoint(x: 0, y: button.bounds.minY), in: button)
        }
    }

    private func menuItem(title: String, action: Selector) -> NSMenuItem {
        let item = NSMenuItem(title: title, action: action, keyEquivalent: "")
        item.target = self
        return item
    }

    @objc private func toggleReceiverFromMenu(_ sender: NSMenuItem) {
        switch appState?.serverStatus {
        case .running:
            appState?.toggleReceiverPause()
        case .stopped, .failed, .none:
            appState?.startLocalServer()
        }
    }

    @objc private func chooseFilesFromMenu(_ sender: NSMenuItem) {
        appState?.chooseOutboundFilesForAndroid()
    }

    @objc private func sendClipboardFromMenu(_ sender: NSMenuItem) {
        appState?.sendClipboardTextToAndroid()
    }

    @objc private func showMainWindowFromMenu(_ sender: NSMenuItem) {
        presentMainWindow()
    }

    @objc private func quitFromMenu(_ sender: NSMenuItem) {
        NSApplication.shared.terminate(nil)
    }

    private static func compactURLDisplay(_ raw: String) -> String {
        guard let url = URL(string: raw), let host = url.host else {
            return raw
        }
        let path = url.path == "/" ? "" : url.path
        return "\(host)\(path)"
    }

    /// Minimal curved optical arc bridge icon matching Option A app icon.
    private static func makeConduitGlyphImage(isOnline: Bool, isDragging: Bool) -> NSImage {
        let size = NSSize(width: 24, height: 16)
        let image = NSImage(size: size, flipped: false) { _ in
            let leftCenter = NSPoint(x: 4.5, y: 6.2)
            let rightCenter = NSPoint(x: 19.5, y: 6.2)
            let control = NSPoint(x: 12.0, y: 13.8)
            let dotRadius: CGFloat = 2.4

            let baseColor = NSColor.labelColor
            let arcPath = NSBezierPath()
            arcPath.move(to: leftCenter)
            arcPath.curve(
                to: rightCenter,
                controlPoint1: NSPoint(x: 9.0, y: control.y),
                controlPoint2: NSPoint(x: 15.0, y: control.y)
            )
            arcPath.lineWidth = 1.65
            arcPath.lineCapStyle = .round
            baseColor.withAlphaComponent(isOnline || isDragging ? 0.72 : 0.34).setStroke()
            arcPath.stroke()

            baseColor.withAlphaComponent(0.95).setFill()
            NSBezierPath(
                ovalIn: NSRect(
                    x: leftCenter.x - dotRadius,
                    y: leftCenter.y - dotRadius,
                    width: dotRadius * 2,
                    height: dotRadius * 2
                )
            ).fill()

            let rightColor: NSColor
            if isDragging || isOnline {
                rightColor = NSColor(srgbRed: 0.204, green: 0.827, blue: 0.600, alpha: 1.0)
            } else {
                rightColor = baseColor.withAlphaComponent(0.36)
            }
            rightColor.setFill()
            NSBezierPath(
                ovalIn: NSRect(
                    x: rightCenter.x - dotRadius,
                    y: rightCenter.y - dotRadius,
                    width: dotRadius * 2,
                    height: dotRadius * 2
                )
            ).fill()
            return true
        }
        image.isTemplate = false
        return image
    }
}

extension StatusBarController: NSPopoverDelegate {
    func popoverDidClose(_ notification: Notification) {
        lastPopoverCloseTime = CACurrentMediaTime()
    }
}
