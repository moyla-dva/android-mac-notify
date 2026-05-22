import Testing
@testable import AndroidMacNotifyMac

struct AppConnectionFreshnessProjectionTests {
    @Test
    func testUnchangedConnectionDoesNotRequestDiagnosticWrite() {
        let projection = AppConnectionFreshnessProjector.project(
            nextConnection: AppConnectionProjection(
                pairedDeviceName: "OCE-AN10",
                connectionState: .connected(deviceName: "OCE-AN10")
            ),
            currentPairedDeviceName: "OCE-AN10",
            currentConnectionState: .connected(deviceName: "OCE-AN10")
        )

        #expect(projection.pairedDeviceName == "OCE-AN10")
        #expect(projection.connectionState == .connected(deviceName: "OCE-AN10"))
        #expect(projection.shouldWriteDiagnosticState == false)
    }

    @Test
    func testChangedConnectionStateRequestsDiagnosticWrite() {
        let projection = AppConnectionFreshnessProjector.project(
            nextConnection: AppConnectionProjection(
                pairedDeviceName: "OCE-AN10",
                connectionState: .disconnectedRetrying
            ),
            currentPairedDeviceName: "OCE-AN10",
            currentConnectionState: .connected(deviceName: "OCE-AN10")
        )

        #expect(projection.pairedDeviceName == "OCE-AN10")
        #expect(projection.connectionState == .disconnectedRetrying)
        #expect(projection.shouldWriteDiagnosticState == true)
    }

    @Test
    func testChangedPairedDeviceRequestsDiagnosticWrite() {
        let projection = AppConnectionFreshnessProjector.project(
            nextConnection: AppConnectionProjection(
                pairedDeviceName: "New Phone",
                connectionState: .connected(deviceName: "New Phone")
            ),
            currentPairedDeviceName: "Old Phone",
            currentConnectionState: .connected(deviceName: "Old Phone")
        )

        #expect(projection.pairedDeviceName == "New Phone")
        #expect(projection.connectionState == .connected(deviceName: "New Phone"))
        #expect(projection.shouldWriteDiagnosticState == true)
    }
}
