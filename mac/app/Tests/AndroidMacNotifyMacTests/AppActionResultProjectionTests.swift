import Testing
@testable import AndroidMacNotifyMac

struct AppActionResultProjectionTests {
    @Test
    func testSourceMismatchBuildsFailedResult() {
        let action = actionCandidate(
            actionId: "act-copy",
            sourceEventId: "event-old",
            kind: .copyText
        )

        let result = AppActionResultProjector.sourceMismatch(action: action, executedAt: 123)

        #expect(result.actionId == "act-copy")
        #expect(result.sourceEventId == "event-old")
        #expect(result.status == .failed)
        #expect(result.executedAt == 123)
        #expect(result.message == "动作和通知不匹配")
    }

    @Test
    func testRecordStoresLatestResultAndPublishesSuccessfulAction() {
        let oldResult = actionResult(
            actionId: "act-old",
            sourceEventId: "event-old",
            status: .success,
            message: "旧结果"
        )
        let newResult = actionResult(
            actionId: "act-new",
            sourceEventId: "event-new",
            status: .success,
            message: "已复制验证码"
        )

        let projection = AppActionResultProjector.record(
            newResult,
            currentResultsById: [oldResult.actionId: oldResult]
        )

        #expect(projection.actionResultsById == [
            oldResult.actionId: oldResult,
            newResult.actionId: newResult,
        ])
        #expect(projection.lastActionResult == newResult)
        #expect(projection.actionFeedbackMessage == "已复制验证码")
        #expect(projection.completedActionResult == newResult)
    }

    @Test
    func testFailedResultDoesNotPublishCompletedAction() {
        let failedResult = actionResult(
            actionId: "act-failed",
            sourceEventId: "event-code",
            status: .failed,
            message: "复制验证码失败"
        )

        let projection = AppActionResultProjector.record(
            failedResult,
            currentResultsById: [:]
        )

        #expect(projection.actionResultsById == [failedResult.actionId: failedResult])
        #expect(projection.lastActionResult == failedResult)
        #expect(projection.actionFeedbackMessage == "复制验证码失败")
        #expect(projection.completedActionResult == nil)
    }

    @Test
    func testRecordingSameActionIdReplacesPreviousResult() {
        let failedResult = actionResult(
            actionId: "act-code",
            sourceEventId: "event-code",
            status: .failed,
            message: "第一次失败"
        )
        let successResult = actionResult(
            actionId: "act-code",
            sourceEventId: "event-code",
            status: .success,
            message: "第二次成功"
        )

        let projection = AppActionResultProjector.record(
            successResult,
            currentResultsById: [failedResult.actionId: failedResult]
        )

        #expect(projection.actionResultsById == [successResult.actionId: successResult])
        #expect(projection.lastActionResult == successResult)
        #expect(projection.completedActionResult == successResult)
    }

    @Test
    func testLoadedPersistedResultsProjectsResultsWithoutError() {
        let result = actionResult(
            actionId: "act-loaded",
            sourceEventId: "event-loaded",
            status: .success,
            message: nil
        )

        let projection = AppActionResultProjector.load(.loaded([result.actionId: result]))

        #expect(projection.actionResultsById == [result.actionId: result])
        #expect(projection.lastError == nil)
    }

    @Test
    func testFailedPersistedResultLoadProjectsErrorWithoutReplacingResults() {
        let projection = AppActionResultProjector.load(.failed("动作结果读取失败"))

        #expect(projection.actionResultsById == nil)
        #expect(projection.lastError == "动作结果读取失败")
    }

    @Test
    func testPersistenceFailureProjectsLastError() {
        let projection = AppActionResultProjector.persistenceFailed("动作结果保存失败")

        #expect(projection.lastError == "动作结果保存失败")
    }

    private func actionResult(
        actionId: String,
        sourceEventId: String,
        status: ActionExecutionStatus,
        message: String?
    ) -> ActionResult {
        ActionResult(
            actionId: actionId,
            sourceEventId: sourceEventId,
            status: status,
            executedAt: 100,
            message: message
        )
    }

    private func actionCandidate(
        actionId: String,
        sourceEventId: String,
        kind: ActionKind
    ) -> ActionCandidate {
        ActionCandidate(
            actionId: actionId,
            sourceEventId: sourceEventId,
            kind: kind,
            title: kind.displayTitle,
            value: "测试文本",
            priority: .medium,
            payload: .text(value: "测试文本")
        )
    }
}
