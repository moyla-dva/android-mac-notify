import SwiftUI

@MainActor
private final class AndroidMacNotifyMacAppDelegate: NSObject, NSApplicationDelegate {
    static var appState: AppState?

    func applicationDidFinishLaunching(_ notification: Notification) {
        guard let appState = Self.appState else {
            return
        }
        NotificationPresenter.configure { eventId, actionIdentifier in
            Task { @MainActor in
                appState.executeNotificationAction(eventId: eventId, actionIdentifier: actionIdentifier)
            }
        }
        Task {
            await NotificationPresenter.requestAuthorization()
        }
        StatusBarController.shared.configure(appState: appState)
    }

    func applicationShouldTerminateAfterLastWindowClosed(_ sender: NSApplication) -> Bool {
        false
    }

    func application(_ application: NSApplication, open urls: [URL]) {
        guard let appState = Self.appState, !urls.isEmpty else {
            return
        }
        appState.enqueueOutboundFiles(urls)
    }
}

@main
struct AndroidMacNotifyMacApp: App {
    @NSApplicationDelegateAdaptor(AndroidMacNotifyMacAppDelegate.self) private var appDelegate
    @StateObject private var appState: AppState

    @MainActor
    init() {
        let appState = AppState()
        _appState = StateObject(wrappedValue: appState)
        AndroidMacNotifyMacAppDelegate.appState = appState
    }

    var body: some Scene {
        WindowGroup("Android Mac Notify", id: "main") {
            MainWindowView(appState: appState)
        }
        .defaultSize(width: 660, height: 500)
        .windowToolbarStyle(.unified)
        .commands {
            CommandGroup(replacing: .appSettings) {
                Button("设置...") {
                    SettingsWindowPresenter.show(appState: appState)
                }
                .keyboardShortcut(",", modifiers: .command)
            }

            CommandMenu("Notify") {
                Button("显示接力记录") {
                    MainWindowPresenter.show()
                }
                .keyboardShortcut("1", modifiers: .command)

                Button("打开设置") {
                    SettingsWindowPresenter.show(appState: appState)
                }
            }
        }

        Settings {
            SettingsView(appState: appState)
                .frame(minWidth: 420, minHeight: 280)
        }
    }
}
