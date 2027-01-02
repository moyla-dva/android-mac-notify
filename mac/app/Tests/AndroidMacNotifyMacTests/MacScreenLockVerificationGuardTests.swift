import Combine
import Foundation
import Testing
@testable import AndroidMacNotifyMac

@MainActor
struct MacScreenLockVerificationGuardTests {
    @Test
    func testVerificationCodeIsSuppressedWhenScreenIsLocked() {
        let clipboard = LockedGuardMockClipboard(initial: "existing-work")
        let coordinator = VerificationClipboardCoordinator(
            clipboard: clipboard,
            expirationDelay: .seconds(60)
        )
        let appState = AppState(
            verificationClipboardCoordinator: coordinator,
            screenLockChecker: StubScreenLockChecker(locked: true)
        )
        appState.setAutoCopyVerificationCodes(true)

        var promptedEventIds: [String] = []
        let cancellable = appState.actionPromptPublisher.sink { summary in
            promptedEventIds.append(summary.eventId)
        }
        defer { cancellable.cancel() }

        let summary = verificationSummary(eventId: "evt-locked-otp", code: "482913")
        appState.handle(serverEvent: .notificationAccepted(summary))

        #expect(clipboard.currentString() == "existing-work")
        #expect(clipboard.writeCount == 0)
        #expect(promptedEventIds.isEmpty)
        #expect(appState.notificationsReceived == 0)
        #expect(appState.transientNotifications.isEmpty)
    }

    @Test
    func testVerificationCodeIsDeliveredWhenScreenIsUnlocked() {
        let clipboard = LockedGuardMockClipboard(initial: "existing-work")
        let coordinator = VerificationClipboardCoordinator(
            clipboard: clipboard,
            expirationDelay: .seconds(60)
        )
        let appState = AppState(
            verificationClipboardCoordinator: coordinator,
            screenLockChecker: StubScreenLockChecker(locked: false)
        )
        appState.setAutoCopyVerificationCodes(true)

        var promptedEventIds: [String] = []
        let cancellable = appState.actionPromptPublisher.sink { summary in
            promptedEventIds.append(summary.eventId)
        }
        defer { cancellable.cancel() }

        let summary = verificationSummary(eventId: "evt-unlocked-otp", code: "482913")
        appState.handle(serverEvent: .notificationAccepted(summary))

        #expect(clipboard.currentString() == "482913")
        #expect(clipboard.writeCount == 1)
        #expect(promptedEventIds == ["evt-unlocked-otp"])
        #expect(appState.notificationsReceived == 1)
    }

    private func verificationSummary(eventId: String, code: String) -> LocalNotificationSummary {
        var store = LocalNotificationIngestStore()
        let payload = NotificationEventPayload(
            eventId: eventId,
            deviceId: "android-test",
            appPackage: "com.android.mms",
            appName: "短信",
            title: "1069",
            text: "您的验证码是 \(code)，5 分钟内有效。",
            postedAt: 1_000,
            notificationKey: "key-\(eventId)"
        )
        return store.ingest(payload: payload, receivedAt: 1_500).acceptedSummary!
    }
}

private struct StubScreenLockChecker: ScreenLockChecking {
    let locked: Bool
    func isScreenLocked() -> Bool { locked }
}

@MainActor
private final class LockedGuardMockClipboard: VerificationClipboardAccessing {
    private(set) var changeCount: Int = 1
    private(set) var writeCount: Int = 0
    private var value: String?

    init(initial: String?) {
        self.value = initial
    }

    func currentString() -> String? { value }

    func writeString(_ value: String) -> Bool {
        self.value = value
        self.changeCount += 1
        self.writeCount += 1
        return true
    }

    func clearContents() {
        value = nil
        changeCount += 1
    }
}
