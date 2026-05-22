import Foundation

extension AppState {
    func executeNotificationAction(eventId: String, actionIdentifier: String) {
        let summary = notificationSummary(for: eventId)
        switch AppNotificationActionResolver.resolve(
            eventId: eventId,
            actionIdentifier: actionIdentifier,
            summary: summary
        ) {
        case let .failureMessage(message):
            actionFeedbackMessage = message
            writeDiagnosticState()
            return
        case let .resolved(action, summary):
            execute(action: action, from: summary)
        }
    }

    func execute(action: ActionCandidate, from summary: LocalNotificationSummary) {
        guard action.sourceEventId == summary.eventId else {
            record(
                actionResult: AppActionResultProjector.sourceMismatch(
                    action: action,
                    executedAt: Int64(Date().timeIntervalSince1970 * 1000)
                )
            )
            writeDiagnosticState()
            return
        }

        let result = ActionExecutor.execute(action)
        record(actionResult: result)
        writeDiagnosticState()
    }

    func visibleActionCandidates(
        for summary: LocalNotificationSummary,
        hidingCompletedActions: Bool
    ) -> [ActionCandidate] {
        AppActionProjection.visibleActionCandidates(
            for: summary,
            hidingCompletedActions: hidingCompletedActions,
            actionResultsById: actionResultsById
        )
    }

    func actionResult(for action: ActionCandidate) -> ActionResult? {
        AppActionProjection.actionResult(for: action, actionResultsById: actionResultsById)
    }

    func failedActionResults(for summary: LocalNotificationSummary) -> [ActionResult] {
        AppActionProjection.failedActionResults(for: summary, actionResultsById: actionResultsById)
    }

    func isActionCompleted(_ action: ActionCandidate) -> Bool {
        AppActionProjection.isActionCompleted(action, actionResultsById: actionResultsById)
    }

    func isEventHandled(_ summary: LocalNotificationSummary) -> Bool {
        AppActionProjection.isEventHandled(summary, actionResultsById: actionResultsById)
    }

    func areVisibleActionsCompleted(for summary: LocalNotificationSummary) -> Bool {
        AppActionProjection.areVisibleActionsCompleted(for: summary, actionResultsById: actionResultsById)
    }

    func pendingVisibleActionCount(for summary: LocalNotificationSummary) -> Int {
        AppActionProjection.pendingVisibleActionCount(for: summary, actionResultsById: actionResultsById)
    }

    func publishActionPromptIfNeeded(for summary: LocalNotificationSummary) {
        guard AppActionProjection.shouldPublishActionPrompt(
            for: summary,
            actionResultsById: actionResultsById
        ) else {
            return
        }
        actionPromptSubject.send(summary)
    }

    func loadPersistedActionResults() async {
        let projection = AppActionResultProjector.load(
            await actionResultPersistenceController.loadResultsById()
        )
        apply(actionResultLoadProjection: projection)
        writeDiagnosticState()
    }

    func persistActionResults() {
        let resultsById = actionResultsById
        Task { [weak self, actionResultPersistenceController] in
            if let message = await actionResultPersistenceController.save(resultsById) {
                await MainActor.run {
                    self?.apply(
                        actionResultPersistenceErrorProjection: AppActionResultProjector.persistenceFailed(message)
                    )
                    self?.writeDiagnosticState()
                }
            }
        }
    }

    func clearPersistedActionResults() async {
        if let message = await actionResultPersistenceController.clear() {
            apply(actionResultPersistenceErrorProjection: AppActionResultProjector.persistenceFailed(message))
        }
    }

    func notificationSummary(for eventId: String) -> LocalNotificationSummary? {
        if lastNotificationSummary?.eventId == eventId {
            return lastNotificationSummary
        }
        if let summary = transientActionSummaries[eventId] {
            return summary
        }
        return recentNotifications.first { $0.eventId == eventId }
    }

    private func record(actionResult: ActionResult) {
        let projection = AppActionResultProjector.record(
            actionResult,
            currentResultsById: actionResultsById
        )
        apply(actionResultProjection: projection)
        persistActionResults()
        if let completedActionResult = projection.completedActionResult {
            actionCompletedSubject.send(completedActionResult)
        }
    }

    private func apply(actionResultLoadProjection projection: AppActionResultLoadProjection) {
        if let actionResultsById = projection.actionResultsById {
            self.actionResultsById = actionResultsById
        }
        if let lastError = projection.lastError {
            self.lastError = lastError
        }
    }

    private func apply(actionResultPersistenceErrorProjection projection: AppActionResultPersistenceErrorProjection) {
        lastError = projection.lastError
    }
}
