import Foundation

struct AppSharedFileSaveDirectoryProjection: Equatable {
    let sharedFileSaveDirectoryPath: String?
    let serverDirectoryURL: URL?
    let actionFeedbackMessage: String
}

enum AppSharedFileSaveDirectoryProjector {
    static func updated(storedPath: String?) -> AppSharedFileSaveDirectoryProjection {
        AppSharedFileSaveDirectoryProjection(
            sharedFileSaveDirectoryPath: storedPath,
            serverDirectoryURL: storedPath.map { URL(fileURLWithPath: $0, isDirectory: true) },
            actionFeedbackMessage: storedPath == nil ? "已恢复默认保存位置" : "已更新文件保存位置"
        )
    }
}
