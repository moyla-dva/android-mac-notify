import Foundation
import Testing
@testable import AndroidMacNotifyMac

@MainActor
private final class FakeVerificationClipboard: VerificationClipboardAccessing {
    var storedValue: String?
    var changeCount = 0
    var writeCount = 0
    var clearCount = 0

    func currentString() -> String? {
        storedValue
    }

    @discardableResult
    func writeString(_ value: String) -> Bool {
        writeCount += 1
        changeCount += 1
        storedValue = value
        return true
    }

    func clearContents() {
        clearCount += 1
        changeCount += 1
        storedValue = nil
    }
}

@MainActor
struct VerificationClipboardCoordinatorTests {
    @Test
    func testAutoCopyWritesCodeAndClearsAfterExpirationWhenUnchanged() async {
        let clipboard = FakeVerificationClipboard()
        let coordinator = VerificationClipboardCoordinator(
            clipboard: clipboard,
            expirationDelay: .milliseconds(30)
        )

        let feedback = coordinator.autoCopyIfNeeded(code: " 727520 ", enabled: true)

        #expect(feedback == "已自动复制验证码 727520，可直接 ⌘V 粘贴")
        #expect(clipboard.storedValue == "727520")
        #expect(clipboard.writeCount == 1)

        try? await Task.sleep(for: .milliseconds(80))

        #expect(clipboard.storedValue == nil)
        #expect(clipboard.clearCount == 1)
    }

    @Test
    func testAutoCopyDoesNotClearClipboardWhenUserCopiedDifferentText() async {
        let clipboard = FakeVerificationClipboard()
        let coordinator = VerificationClipboardCoordinator(
            clipboard: clipboard,
            expirationDelay: .milliseconds(30)
        )

        _ = coordinator.autoCopyIfNeeded(code: "482913", enabled: true)
        clipboard.storedValue = "user copied something else"

        try? await Task.sleep(for: .milliseconds(80))

        #expect(clipboard.storedValue == "user copied something else")
        #expect(clipboard.clearCount == 0)
    }

    @Test
    func testAutoCopyDisabledSkipsWriting() {
        let clipboard = FakeVerificationClipboard()
        let coordinator = VerificationClipboardCoordinator(
            clipboard: clipboard,
            expirationDelay: .milliseconds(30)
        )

        let feedback = coordinator.autoCopyIfNeeded(code: "998877", enabled: false)

        #expect(feedback == nil)
        #expect(clipboard.storedValue == nil)
        #expect(clipboard.writeCount == 0)
    }

    @Test
    func testNewerCodeReplacesEarlierExpirationTimer() async {
        let clipboard = FakeVerificationClipboard()
        let coordinator = VerificationClipboardCoordinator(
            clipboard: clipboard,
            expirationDelay: .milliseconds(60)
        )

        _ = coordinator.autoCopyIfNeeded(code: "111111", enabled: true)
        try? await Task.sleep(for: .milliseconds(25))
        _ = coordinator.autoCopyIfNeeded(code: "222222", enabled: true)
        try? await Task.sleep(for: .milliseconds(45))

        #expect(clipboard.storedValue == "222222")

        try? await Task.sleep(for: .milliseconds(50))

        #expect(clipboard.storedValue == nil)
    }

    @Test
    func testManualReCopyOfSameCodeIsNotClearedByEarlierAutoCopyTimer() async {
        let clipboard = FakeVerificationClipboard()
        let coordinator = VerificationClipboardCoordinator(
            clipboard: clipboard,
            expirationDelay: .milliseconds(40)
        )

        _ = coordinator.autoCopyIfNeeded(code: "727520", enabled: true)
        // Simulate user manually re-copying the exact same code (changeCount increments)
        clipboard.writeString("727520")

        try? await Task.sleep(for: .milliseconds(80))

        #expect(clipboard.storedValue == "727520")
        #expect(clipboard.clearCount == 0)
    }
}
