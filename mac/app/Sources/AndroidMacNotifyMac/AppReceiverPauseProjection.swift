import Foundation

struct AppReceiverPauseProjection: Equatable {
    let isReceiverPaused: Bool
    let connectionState: ConnectionState?
    let actionFeedbackMessage: String?
}

enum AppReceiverPauseProjector {
    static func paused(pairedDeviceName: String?) -> AppReceiverPauseProjection {
        AppReceiverPauseProjection(
            isReceiverPaused: true,
            connectionState: pairedDeviceName.map(ConnectionState.macReceiverPaused),
            actionFeedbackMessage: "Mac 已暂停接收"
        )
    }

    static func resumed() -> AppReceiverPauseProjection {
        AppReceiverPauseProjection(
            isReceiverPaused: false,
            connectionState: nil,
            actionFeedbackMessage: "Mac 已恢复接收"
        )
    }

    static func restoredAfterRestart(pairedDeviceName: String?) -> AppReceiverPauseProjection {
        AppReceiverPauseProjection(
            isReceiverPaused: true,
            connectionState: pairedDeviceName.map(ConnectionState.macReceiverPaused),
            actionFeedbackMessage: nil
        )
    }
}
