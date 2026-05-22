import Testing
@testable import AndroidMacNotifyMac

struct AppCommandResultProjectionTests {
    @Test
    func testSuccessfulCommandProjectsFeedbackAndCompletedEvent() {
        let result = AppCommandResult(feedbackMessage: "已在 Finder 中显示文件")

        let projection = AppCommandResultProjector.project(result)

        #expect(projection.actionFeedbackMessage == "已在 Finder 中显示文件")
        #expect(projection.errorMessage == nil)
        #expect(projection.completedCommandResult == result)
    }

    @Test
    func testFailedCommandProjectsFeedbackAndErrorWithoutCompletedEvent() {
        let result = AppCommandResult(
            feedbackMessage: "打开保存位置失败",
            errorMessage: "没有权限"
        )

        let projection = AppCommandResultProjector.project(result)

        #expect(projection.actionFeedbackMessage == "打开保存位置失败")
        #expect(projection.errorMessage == "没有权限")
        #expect(projection.completedCommandResult == nil)
    }
}
