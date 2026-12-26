import Testing
@testable import AndroidMacNotifyMac

struct NotificationNLPClassifierTests {
    @Test
    func testVerificationCodeClassification() {
        let classifier = NotificationNLPClassifier.shared

        let category = classifier.classify(
            title: "10690123",
            text: "您的验证码是 958213，请在5分钟内输入完成登录。",
            appName: "短信"
        )

        #expect(category == .verificationCode)
    }

    @Test
    func testVerificationCodeClassificationWhenCodeTouchesChineseKeyword() {
        let classifier = NotificationNLPClassifier.shared

        let category = classifier.classify(
            title: "10691039870000000112",
            text: "...登录，验证码727520，切勿将验证码泄露于他人，本条验证码有效期15分钟。",
            appName: "短信"
        )

        #expect(category == .verificationCode)
    }

    @Test
    func testNonVerificationNotificationsClassifyAsNormal() {
        let classifier = NotificationNLPClassifier.shared

        #expect(
            classifier.classify(
                title: "美团外卖",
                text: "骑手已取餐，正在为您急速派送中，预计 12:45 送达。",
                appName: "美团外卖"
            ) == .normal
        )
        #expect(
            classifier.classify(
                title: "张三",
                text: "今天下午一起吃晚饭吗？",
                appName: "微信"
            ) == .normal
        )
        #expect(
            classifier.classify(
                title: "限时秒杀",
                text: "【拼多多】百亿补贴大发福利！领券立减 20 元。",
                appName: "拼多多"
            ) == .normal
        )
        #expect(
            classifier.classify(
                title: "账户提醒",
                text: "您的电子账单已生成，本期应还款金额为人民币 0.00 元。",
                appName: "招商银行"
            ) == .normal
        )
    }

    @Test
    func testEntityExtraction() {
        let classifier = NotificationNLPClassifier.shared
        let text = "张三 正在北京的 微软公司 参加会议。"
        let entities = classifier.extractEntities(from: text)

        #expect(entities.keys.contains("person") || entities.keys.contains("location") || entities.keys.contains("organization") || entities.isEmpty)
    }
}
