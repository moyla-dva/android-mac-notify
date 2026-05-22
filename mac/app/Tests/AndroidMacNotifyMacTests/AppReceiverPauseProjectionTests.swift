import Testing
@testable import AndroidMacNotifyMac

struct AppReceiverPauseProjectionTests {
    @Test
    func testPausedProjectsReceiverPauseAndConnectionStateWhenPaired() {
        let projection = AppReceiverPauseProjector.paused(pairedDeviceName: "OCE-AN10")

        #expect(projection.isReceiverPaused == true)
        #expect(projection.connectionState == .macReceiverPaused(deviceName: "OCE-AN10"))
        #expect(projection.actionFeedbackMessage == "Mac 已暂停接收")
    }

    @Test
    func testPausedWithoutPairedDeviceKeepsConnectionStateUnchanged() {
        let projection = AppReceiverPauseProjector.paused(pairedDeviceName: nil)

        #expect(projection.isReceiverPaused == true)
        #expect(projection.connectionState == nil)
        #expect(projection.actionFeedbackMessage == "Mac 已暂停接收")
    }

    @Test
    func testResumedOnlyProjectsReceiverAndFeedback() {
        let projection = AppReceiverPauseProjector.resumed()

        #expect(projection.isReceiverPaused == false)
        #expect(projection.connectionState == nil)
        #expect(projection.actionFeedbackMessage == "Mac 已恢复接收")
    }

    @Test
    func testRestoredAfterRestartDoesNotEmitFeedback() {
        let projection = AppReceiverPauseProjector.restoredAfterRestart(pairedDeviceName: "OCE-AN10")

        #expect(projection.isReceiverPaused == true)
        #expect(projection.connectionState == .macReceiverPaused(deviceName: "OCE-AN10"))
        #expect(projection.actionFeedbackMessage == nil)
    }
}
