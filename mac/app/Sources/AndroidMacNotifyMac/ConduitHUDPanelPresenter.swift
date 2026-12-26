import AppKit
import SwiftUI

/// Presents transient, non-activating floating HUD pills beneath the macOS menu bar / notch.
@MainActor
final class ConduitHUDPanelPresenter {
    private var panel: NSPanel?
    private var dismissTask: Task<Void, Never>?
    private var isHovered = false
    private var activeItem: ConduitHUDItem?
    private var presentationID: UInt64 = 0

    func show(
        item: ConduitHUDItem,
        onPrimaryAction: @escaping () -> Void,
        onSecondaryAction: @escaping () -> Void = {}
    ) {
        presentationID &+= 1
        let currentID = presentationID
        activeItem = item
        dismissTask?.cancel()
        isHovered = false

        let hudView = ConduitHUDView(
            item: item,
            onPrimaryAction: { [weak self] in
                self?.dismissIfCurrent(currentID)
                onPrimaryAction()
            },
            onSecondaryAction: { [weak self] in
                self?.dismissIfCurrent(currentID)
                onSecondaryAction()
            },
            onHoverChanged: { [weak self] hovering in
                self?.handleHoverChanged(hovering)
            }
        )

        let hostingView = NSHostingView(rootView: hudView)
        hostingView.appearance = NSAppearance(named: .darkAqua)
        let fittingSize = hostingView.fittingSize

        let targetPanel = ensurePanel()
        targetPanel.contentView = hostingView
        targetPanel.setContentSize(fittingSize)
        positionTopCenter(panel: targetPanel, size: fittingSize)

        targetPanel.alphaValue = 0
        targetPanel.orderFrontRegardless()
        NSAnimationContext.runAnimationGroup { context in
            context.duration = 0.18
            context.timingFunction = CAMediaTimingFunction(name: .easeOut)
            targetPanel.animator().alphaValue = 1
        }

        scheduleAutoDismiss(after: item.autoDismissDuration, expectedID: currentID)
    }

    func dismiss(ifMatchingID itemID: String) {
        guard activeItem?.id == itemID else {
            return
        }
        dismiss()
    }

    func dismiss() {
        presentationID &+= 1
        let capturedID = presentationID
        dismissTask?.cancel()
        dismissTask = nil
        activeItem = nil
        isHovered = false

        guard let panel, panel.isVisible else {
            return
        }

        NSAnimationContext.runAnimationGroup({ context in
            context.duration = 0.16
            context.timingFunction = CAMediaTimingFunction(name: .easeOut)
            panel.animator().alphaValue = 0
        }, completionHandler: { [weak self, weak panel] in
            Task { @MainActor [weak self, weak panel] in
                guard let self, self.presentationID == capturedID, self.activeItem == nil else {
                    return
                }
                panel?.orderOut(nil)
                panel?.contentView = nil
            }
        })
    }

    private func dismissIfCurrent(_ expectedID: UInt64) {
        guard presentationID == expectedID else {
            return
        }
        dismiss()
    }

    private func handleHoverChanged(_ hovering: Bool) {
        isHovered = hovering
        if hovering {
            dismissTask?.cancel()
        } else if activeItem != nil {
            scheduleAutoDismiss(after: .seconds(2.2), expectedID: presentationID)
        }
    }

    private func scheduleAutoDismiss(after duration: Duration, expectedID: UInt64) {
        dismissTask?.cancel()
        dismissTask = Task { @MainActor [weak self] in
            try? await Task.sleep(for: duration)
            guard !Task.isCancelled, let self, !self.isHovered, self.presentationID == expectedID else {
                return
            }
            self.dismiss()
        }
    }

    private func ensurePanel() -> NSPanel {
        if let panel {
            return panel
        }

        let panel = NSPanel(
            contentRect: NSRect(x: 0, y: 0, width: 360, height: 80),
            styleMask: [.borderless, .nonactivatingPanel],
            backing: .buffered,
            defer: false
        )
        panel.level = .statusBar
        panel.backgroundColor = .clear
        panel.isOpaque = false
        panel.hasShadow = false
        panel.ignoresMouseEvents = false
        panel.isMovable = false
        panel.collectionBehavior = [.canJoinAllSpaces, .fullScreenAuxiliary, .transient]
        panel.hidesOnDeactivate = false
        self.panel = panel
        return panel
    }

    private func positionTopCenter(panel: NSPanel, size: NSSize) {
        let screen = NSScreen.main ?? NSScreen.screens.first
        guard let visibleFrame = screen?.visibleFrame else {
            return
        }
        let originX = visibleFrame.midX - (size.width / 2)
        let originY = visibleFrame.maxY - size.height - 2
        panel.setFrameOrigin(NSPoint(x: round(originX), y: round(originY)))
    }
}
