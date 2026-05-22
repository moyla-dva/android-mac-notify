struct AppCommandResultProjection: Equatable {
    let actionFeedbackMessage: String
    let errorMessage: String?
    let completedCommandResult: AppCommandResult?
}

enum AppCommandResultProjector {
    static func project(_ result: AppCommandResult) -> AppCommandResultProjection {
        AppCommandResultProjection(
            actionFeedbackMessage: result.feedbackMessage,
            errorMessage: result.errorMessage,
            completedCommandResult: result.errorMessage == nil ? result : nil
        )
    }
}
