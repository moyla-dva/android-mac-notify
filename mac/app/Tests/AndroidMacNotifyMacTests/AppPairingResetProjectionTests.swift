import Testing
@testable import AndroidMacNotifyMac

struct AppPairingResetProjectionTests {
    @Test
    func testResetClearsPairingOwnedRuntimeState() {
        let projection = AppPairingResetProjector.reset()

        #expect(projection.pairedDeviceName == nil)
        #expect(projection.notificationsReceived == 0)
        #expect(projection.lastNotificationSummary == nil)
        #expect(projection.recentNotifications.isEmpty)
        #expect(projection.transientNotifications.isEmpty)
        #expect(projection.registeredDevices.isEmpty)
        #expect(projection.pendingPairingRequests.isEmpty)
        #expect(projection.statusCard == nil)
        #expect(projection.sharedFileReceiveStatus == nil)
        #expect(projection.pendingOutboundFiles.isEmpty)
        #expect(projection.transientActionSummaries.isEmpty)
        #expect(projection.actionFeedbackMessage == nil)
        #expect(projection.lastActionResult == nil)
        #expect(projection.actionResultsById.isEmpty)
        #expect(projection.connectionState == .unpaired)
    }
}
