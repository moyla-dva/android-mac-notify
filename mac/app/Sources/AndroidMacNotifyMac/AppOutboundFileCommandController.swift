import AppKit
import Foundation

struct AppOutboundFileQueueUpdate: Equatable {
    let pendingOutboundFiles: [OutboundFileRecord]
    let feedbackMessage: String
}

@MainActor
final class AppOutboundFileCommandController {
    typealias FileChooser = @MainActor () -> [URL]?

    private let fileChooser: FileChooser

    init(fileChooser: @escaping FileChooser = AppOutboundFileCommandController.chooseFilesWithPanel) {
        self.fileChooser = fileChooser
    }

    func chooseFiles() -> [URL]? {
        fileChooser()
    }

    func enqueue(_ fileURLs: [URL], using localServer: LocalServer) async -> AppOutboundFileQueueUpdate? {
        guard !fileURLs.isEmpty else {
            return nil
        }

        let records = await localServer.enqueueOutboundFiles(fileURLs)
        let pendingFiles = await localServer.currentOutboundFiles()
        return AppOutboundFileQueueUpdate(
            pendingOutboundFiles: pendingFiles,
            feedbackMessage: records.isEmpty
                ? "没有可发送的文件"
                : "已加入 \(records.count) 个文件，等待手机接收"
        )
    }

    func delivered(_ file: OutboundFileRecord, using localServer: LocalServer) async -> AppOutboundFileQueueUpdate {
        let pendingFiles = await localServer.currentOutboundFiles()
        return AppOutboundFileQueueUpdate(
            pendingOutboundFiles: pendingFiles,
            feedbackMessage: "手机已接收 \(file.fileName)"
        )
    }

    private static func chooseFilesWithPanel() -> [URL]? {
        let panel = NSOpenPanel()
        panel.canChooseFiles = true
        panel.canChooseDirectories = false
        panel.allowsMultipleSelection = true
        panel.prompt = "加入发送队列"
        panel.message = "选择要让 Android 手机接收的文件"
        panel.level = .floating

        NSApplication.shared.activate(ignoringOtherApps: true)
        guard panel.runModal() == .OK else {
            return nil
        }

        return panel.urls
    }
}
