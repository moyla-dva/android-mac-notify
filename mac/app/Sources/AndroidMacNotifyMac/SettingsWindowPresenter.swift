import AppKit
import SwiftUI

@MainActor
enum SettingsWindowPresenter {
    private static var settingsWindow: NSWindow?
    private static var settingsWindowDelegate: SettingsWindowLifecycleDelegate?

    static func show(appState: AppState) {
        if let settingsWindow {
            if settingsWindow.isMiniaturized {
                settingsWindow.deminiaturize(nil)
            }
            bringWindowToFront(settingsWindow)
            return
        }

        let hostingController = NSHostingController(
            rootView: SettingsView(appState: appState)
                .frame(minWidth: 640, minHeight: 420)
        )
        let window = NSWindow(
            contentRect: NSRect(x: 0, y: 0, width: 760, height: 500),
            styleMask: [.titled, .closable, .miniaturizable, .resizable],
            backing: .buffered,
            defer: false
        )
        window.title = "设置 · Android Mac Notify"
        window.contentViewController = hostingController
        window.isReleasedWhenClosed = false
        window.identifier = NSUserInterfaceItemIdentifier("AndroidMacNotifySettingsWindow")
        window.collectionBehavior.insert(.moveToActiveSpace)
        window.setFrameAutosaveName("AndroidMacNotifySettingsWindowCompactV2")
        window.center()
        let lifecycleDelegate = SettingsWindowLifecycleDelegate()
        window.delegate = lifecycleDelegate
        settingsWindowDelegate = lifecycleDelegate
        settingsWindow = window
        bringWindowToFront(window)
    }

    fileprivate static func clearSettingsWindow(_ window: NSWindow?) {
        guard window == nil || window === settingsWindow else {
            return
        }
        settingsWindow = nil
        settingsWindowDelegate = nil
    }

    private static func bringWindowToFront(_ window: NSWindow) {
        NSApplication.shared.activate(ignoringOtherApps: true)
        window.makeKeyAndOrderFront(nil)
        window.orderFrontRegardless()
        NSApplication.shared.activate(ignoringOtherApps: true)
    }
}

private final class SettingsWindowLifecycleDelegate: NSObject, NSWindowDelegate {
    func windowWillClose(_ notification: Notification) {
        let window = notification.object as? NSWindow
        Task { @MainActor in
            SettingsWindowPresenter.clearSettingsWindow(window)
        }
    }
}

@MainActor
enum MainWindowPresenter {
    private static let mainWindowIdentifier = NSUserInterfaceItemIdentifier("AndroidMacNotifyMainWindow")
    private static var mainWindow: NSWindow?

    static func show(appState: AppState? = nil) {
        if let existingWindow = mainWindow
            ?? NSApplication.shared.windows.first(where: { $0.identifier == mainWindowIdentifier }) {
            mainWindow = existingWindow
            if existingWindow.isMiniaturized {
                existingWindow.deminiaturize(nil)
            }
            existingWindow.makeKeyAndOrderFront(nil)
            existingWindow.orderFrontRegardless()
            NSApplication.shared.activate(ignoringOtherApps: true)
            return
        }

        guard let appState else {
            return
        }

        let hostingController = NSHostingController(rootView: MainWindowView(appState: appState))
        let window = NSWindow(
            contentRect: NSRect(x: 0, y: 0, width: 660, height: 500),
            styleMask: [.titled, .closable, .miniaturizable, .resizable],
            backing: .buffered,
            defer: false
        )
        window.identifier = mainWindowIdentifier
        window.titleVisibility = .hidden
        window.titlebarAppearsTransparent = true
        window.styleMask.insert(.fullSizeContentView)
        window.title = "Android Mac Notify"
        window.contentViewController = hostingController
        window.isReleasedWhenClosed = false
        window.collectionBehavior.insert(.moveToActiveSpace)
        window.setFrameAutosaveName("AndroidMacNotifyMainWindow")
        window.center()
        mainWindow = window
        window.makeKeyAndOrderFront(nil)
        window.orderFrontRegardless()
        NSApplication.shared.activate(ignoringOtherApps: true)
    }
}
