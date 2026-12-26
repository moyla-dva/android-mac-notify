import Foundation

/// Converts an inbound Android shared text/link payload into an actionable
/// Mac relay summary using the shared ActionClassifier pipeline.
enum SharedTextEventFactory {
    static let sourceAppPackage = "com.vainve.androidmacnotify.share.text"
    static let sourceAppName = "手机分享"

    static func summary(
        deviceId: String,
        text: String,
        sharedAt: Int64,
        eventId: String? = nil
    ) -> LocalNotificationSummary? {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else {
            return nil
        }

        let resolvedEventId = eventId ?? "share_text_\(sharedAt)_\(UUID().uuidString.prefix(8))"
        let eventPayload = NotificationEventPayload(
            eventId: resolvedEventId,
            deviceId: deviceId,
            appPackage: sourceAppPackage,
            appName: sourceAppName,
            title: "",
            text: trimmed,
            postedAt: sharedAt,
            notificationKey: resolvedEventId
        )
        let inboundEvent = EventIngest.notificationEvent(from: eventPayload, receivedAt: sharedAt)

        var candidates = ActionClassifier.candidates(for: inboundEvent)
        if !candidates.contains(where: { $0.kind == .copyText }) {
            candidates.append(
                ActionCandidate(
                    actionId: "act_\(resolvedEventId)_copy-text",
                    sourceEventId: resolvedEventId,
                    kind: .copyText,
                    title: "复制文本",
                    value: String(trimmed.prefix(1_000)),
                    priority: .low,
                    payload: .text(value: String(trimmed.prefix(1_000)))
                )
            )
        }

        let sortedCandidates = candidates.sorted { lhs, rhs in
            if lhs.priority == rhs.priority {
                return lhs.actionId < rhs.actionId
            }
            return lhs.priority > rhs.priority
        }

        let visibleCandidates = sortedCandidates.filter(\.isUserVisible)
        let hasLink = visibleCandidates.contains { $0.kind == .openLink }
        let verificationContext = visibleCandidates.first(where: { $0.kind == .copyVerificationCode }).flatMap { action -> VerificationCodeContext? in
            guard let code = action.verificationCode else {
                return nil
            }
            return VerificationCodeContext(code: code, senderLabel: action.verificationSenderLabel)
        }

        let title: String
        if verificationContext != nil {
            title = "来自手机的验证码"
        } else if hasLink {
            title = "来自手机的链接"
        } else {
            title = "来自手机的文本"
        }

        let ruleDecision = RuleDecision(
            shouldPresentSystemNotification: true,
            historyPolicy: .record,
            visibleActionIds: visibleCandidates.map(\.actionId),
            defaultActionId: visibleCandidates.first?.actionId,
            reasonCodes: ["shared_text_handoff", "event:\(resolvedEventId)"],
            primarySurface: .actionInbox,
            secondarySurfaces: [.systemNotification, .history],
            interruptionLevel: .notify,
            persistencePolicy: .record,
            statusCardPolicy: nil,
            privacyLevel: .standard
        )

        return LocalNotificationSummary(
            eventId: resolvedEventId,
            deviceId: deviceId,
            appPackage: sourceAppPackage,
            appName: sourceAppName,
            title: title,
            text: trimmed,
            receivedAt: sharedAt,
            verificationContext: verificationContext,
            actionCandidates: sortedCandidates,
            ruleDecision: ruleDecision
        )
    }
}
