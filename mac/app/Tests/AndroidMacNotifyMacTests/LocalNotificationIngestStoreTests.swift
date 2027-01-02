import Foundation
import Testing
@testable import AndroidMacNotifyMac

struct LocalNotificationIngestStoreTests {
    @Test
    func testIngestStoresRecordableNotificationAndDeduplicatesRepeat() {
        var store = LocalNotificationIngestStore()
        let payload = notificationPayload(
            eventId: "event-1",
            appPackage: "com.example.browser",
            appName: "Browser",
            title: "Continue",
            text: "https://example.com"
        )

        let first = store.ingest(payload: payload, receivedAt: 1_000)
        let second = store.ingest(payload: payload, receivedAt: 2_000)

        #expect(first.response.accepted)
        #expect(!first.response.deduplicated)
        #expect(first.acceptedSummary?.eventId == "event-1")
        #expect(store.storedSummaries.map(\.eventId) == ["event-1"])
        #expect(second.response.deduplicated)
        #expect(second.acceptedSummary == nil)
        #expect(store.storedSummaries.map(\.eventId) == ["event-1"])
    }

    @Test
    func testVerificationCodeIsAcceptedButNotStoredInHistory() {
        var store = LocalNotificationIngestStore()
        let payload = notificationPayload(
            eventId: "event-code",
            appPackage: "com.android.mms",
            appName: "短信",
            title: "登录验证码",
            text: "验证码 123456，5 分钟内有效"
        )

        let result = store.ingest(payload: payload, receivedAt: 1_000)

        #expect(result.acceptedSummary?.verificationCode == "123456")
        #expect(store.storedSummaries.isEmpty)
    }

    @Test
    func testNumericSenderSmsVerificationCodeCreatesCopyCodeAction() {
        var store = LocalNotificationIngestStore()
        let payload = notificationPayload(
            eventId: "event-numeric-sender-code",
            appPackage: "com.android.mms",
            appName: "com.android.mms",
            title: "106814270015948",
            text: "…您的验证码是 004488，请于15分钟内正确输入。"
        )

        let result = store.ingest(payload: payload, receivedAt: 1_000)

        #expect(result.acceptedSummary?.verificationCode == "004488")
        #expect(result.acceptedSummary?.visibleActionCandidates.map(\.kind) == [.copyVerificationCode])
        #expect(store.storedSummaries.isEmpty)
    }

    @Test
    func testDecisionTextCanCreateVerificationCodeActionWithoutPersistingBody() {
        var store = LocalNotificationIngestStore()
        let payload = notificationPayload(
            eventId: "event-decision-text-code",
            appPackage: "com.android.mms",
            appName: "短信",
            title: "1069",
            text: "",
            decisionText: "1069\n登录，验证码778899，切勿将验证码泄露于他人。"
        )

        let result = store.ingest(payload: payload, receivedAt: 1_000)
        let summary = result.acceptedSummary

        #expect(summary?.text == "")
        #expect(summary?.verificationCode == "778899")
        #expect(summary?.visibleActionCandidates.map(\.kind) == [.copyVerificationCode])
        #expect(summary?.routesToActionInbox == true)
        #expect(summary.map(NotificationPresenter.shouldPresent(summary:)) == true)
        #expect(store.storedSummaries.isEmpty)
    }

    @Test
    func testNonVerificationNotificationIsNotPersistedToHistory() {
        var store = LocalNotificationIngestStore()
        let payload = notificationPayload(
            eventId: "event-non-verification",
            appPackage: "com.sankuai.meituan.takeoutnew",
            appName: "美团外卖",
            title: "美团外卖",
            text: "骑手正在配送，预计 10 分钟送达。"
        )

        let result = store.ingest(payload: payload, receivedAt: 1_000)
        let summary = result.acceptedSummary

        #expect(summary?.ruleDecision.reasonCodes.contains("nlp_category:normal") == true)
        #expect(summary?.ruleDecision.interruptionLevel == InterruptionLevel.none)
        #expect(summary?.ruleDecision.shouldPresentSystemNotification == false)
        #expect(summary?.routesToActionInbox == false)
        #expect(summary.map(NotificationPresenter.shouldPresent(summary:)) == false)
        #expect(store.storedSummaries.isEmpty)
    }

    @Test
    func testStaleVerificationCodeOlderThanTwoMinutesIsSilentlyDropped() {
        var store = LocalNotificationIngestStore()
        let postedAt: Int64 = 1_000_000
        let staleReceivedAt = postedAt + LocalNotificationIngestStore.maxVerificationCodeAgeMillis + 1
        let payload = notificationPayload(
            eventId: "event-stale-code",
            appPackage: "com.android.mms",
            appName: "短信",
            title: "登录验证码",
            text: "您的验证码是 654321，5 分钟内有效",
            postedAt: postedAt
        )

        let result = store.ingest(payload: payload, receivedAt: staleReceivedAt)
        let duplicate = store.ingest(payload: payload, receivedAt: staleReceivedAt + 1_000)

        #expect(result.response.accepted)
        #expect(!result.response.deduplicated)
        #expect(result.acceptedSummary == nil)
        #expect(duplicate.response.deduplicated)
        #expect(duplicate.acceptedSummary == nil)
        #expect(store.storedSummaries.isEmpty)
    }

    @Test
    func testVerificationCodeAtTwoMinuteBoundaryIsStillAccepted() {
        var store = LocalNotificationIngestStore()
        let postedAt: Int64 = 1_000_000
        let boundaryReceivedAt = postedAt + LocalNotificationIngestStore.maxVerificationCodeAgeMillis
        let payload = notificationPayload(
            eventId: "event-boundary-code",
            appPackage: "com.android.mms",
            appName: "短信",
            title: "登录验证码",
            text: "您的验证码是 654321，5 分钟内有效",
            postedAt: postedAt
        )

        let result = store.ingest(payload: payload, receivedAt: boundaryReceivedAt)

        #expect(result.acceptedSummary?.verificationCode == "654321")
    }

    @Test
    func testReplacePersistedSummariesRebuildsDedupIndex() {
        var store = LocalNotificationIngestStore()
        let payload = notificationPayload(
            eventId: "event-1",
            appPackage: "com.example.browser",
            appName: "Browser",
            title: "Continue",
            text: "https://example.com"
        )
        let summary = store.ingest(payload: payload, receivedAt: 1_000).acceptedSummary!

        var restoredStore = LocalNotificationIngestStore()
        let didPrune = restoredStore.replacePersistedSummaries([summary], now: 2_000)
        let duplicate = restoredStore.ingest(payload: payload, receivedAt: 3_000)

        #expect(!didPrune)
        #expect(duplicate.response.deduplicated)
        #expect(restoredStore.storedSummaries.map(\.eventId) == ["event-1"])
    }

    private func notificationPayload(
        eventId: String,
        appPackage: String,
        appName: String,
        title: String,
        text: String,
        decisionText: String? = nil,
        postedAt: Int64 = 100
    ) -> NotificationEventPayload {
        NotificationEventPayload(
            eventId: eventId,
            deviceId: "android-test",
            appPackage: appPackage,
            appName: appName,
            title: title,
            text: text,
            decisionText: decisionText,
            postedAt: postedAt,
            notificationKey: "key-\(eventId)"
        )
    }
}
