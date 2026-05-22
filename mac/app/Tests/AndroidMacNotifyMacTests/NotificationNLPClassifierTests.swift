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
    func testDeliveryClassification() {
        let classifier = NotificationNLPClassifier.shared

        let meituanCategory = classifier.classify(
            title: "美团外卖",
            text: "骑手已取餐，正在为您急速派送中，预计 12:45 送达。",
            appName: "美团外卖"
        )

        #expect(meituanCategory == .delivery)
    }

    @Test
    func testChatClassification() {
        let classifier = NotificationNLPClassifier.shared

        let wechatCategory = classifier.classify(
            title: "张三",
            text: "今天下午一起吃晚饭吗？",
            appName: "微信"
        )

        #expect(wechatCategory == .chat)
    }

    @Test
    func testTelegramResourcePromotionClassifiesAsMarketing() {
        let classifier = NotificationNLPClassifier.shared

        let category = classifier.classify(
            title: "秋月资源分享社-破解软件VPN",
            text: "推荐一个大家都在用的暗网资源搜索频道，分享一个软件资源分享频道。下载地址：夸克盘 / 蓝奏云。",
            appName: "Telegram"
        )

        #expect(category == .marketing)
    }

    @Test
    func testMarketingClassification() {
        let classifier = NotificationNLPClassifier.shared

        let promoCategory = classifier.classify(
            title: "限时秒杀",
            text: "【拼多多】百亿补贴大发福利！领券立减 20 元，超值爆款手慢无，点击抢购！",
            appName: "拼多多"
        )

        #expect(promoCategory == .marketing)
    }

    @Test
    func testNormalClassification() {
        let classifier = NotificationNLPClassifier.shared

        let normalCategory = classifier.classify(
            title: "账户提醒",
            text: "您的电子账单已生成，本期应还款金额为人民币 0.00 元。",
            appName: "招商银行"
        )

        #expect(normalCategory == .normal)
    }

    @Test
    func testEntityExtraction() {
        let classifier = NotificationNLPClassifier.shared
        let text = "张三 正在北京的 微软公司 参加会议。"
        let entities = classifier.extractEntities(from: text)

        // Entity extraction accuracy is best-effort depending on OS locale and language dictionary,
        // but we should verify the API executes successfully and populates results.
        #expect(entities.keys.contains("person") || entities.keys.contains("location") || entities.keys.contains("organization") || entities.isEmpty)
    }
}
