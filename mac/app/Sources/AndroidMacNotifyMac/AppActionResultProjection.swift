import Foundation

struct AppActionResultProjection: Equatable {
    let actionResultsById: [String: ActionResult]
    let lastActionResult: ActionResult
    let actionFeedbackMessage: String?
    let completedActionResult: ActionResult?
}

struct AppActionResultLoadProjection: Equatable {
    let actionResultsById: [String: ActionResult]?
    let lastError: String?
}

struct AppActionResultPersistenceErrorProjection: Equatable {
    let lastError: String
}

enum AppActionResultProjector {
    static func sourceMismatch(action: ActionCandidate, executedAt: Int64) -> ActionResult {
        ActionResult(
            actionId: action.actionId,
            sourceEventId: action.sourceEventId,
            status: .failed,
            executedAt: executedAt,
            message: "动作和通知不匹配"
        )
    }

    static func record(
        _ result: ActionResult,
        currentResultsById: [String: ActionResult]
    ) -> AppActionResultProjection {
        var nextResultsById = currentResultsById
        nextResultsById[result.actionId] = result

        return AppActionResultProjection(
            actionResultsById: nextResultsById,
            lastActionResult: result,
            actionFeedbackMessage: result.message,
            completedActionResult: result.status == .success ? result : nil
        )
    }

    static func load(_ outcome: AppActionResultLoadOutcome) -> AppActionResultLoadProjection {
        switch outcome {
        case let .loaded(resultsById):
            return AppActionResultLoadProjection(
                actionResultsById: resultsById,
                lastError: nil
            )
        case let .failed(message):
            return AppActionResultLoadProjection(
                actionResultsById: nil,
                lastError: message
            )
        }
    }

    static func persistenceFailed(_ message: String) -> AppActionResultPersistenceErrorProjection {
        AppActionResultPersistenceErrorProjection(lastError: message)
    }
}
