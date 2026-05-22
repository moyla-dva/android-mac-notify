import Foundation
import NaturalLanguage

/// macOS Native Notification Category
enum NotificationCategory: String, Codable, Sendable {
    case verificationCode = "verification_code"
    case delivery = "delivery"
    case chat = "chat"
    case marketing = "marketing"
    case normal = "normal"
}

/// Local NLP-based classification and text tagger service
final class NotificationNLPClassifier: @unchecked Sendable {
    static let shared = NotificationNLPClassifier()

    private let classifierModel: NLModel?

    private init() {
        // Look for a custom compiled text classifier (.mlmodelc) trained using Create ML in the application bundle
        if let modelURL = Bundle.main.url(forResource: "NotificationIntentClassifier", withExtension: "mlmodelc") {
            self.classifierModel = try? NLModel(contentsOf: modelURL)
        } else {
            self.classifierModel = nil
        }
    }

    /// Classify an inbound notification based on title, body text, and application name.
    func classify(title: String, text: String, appName: String) -> NotificationCategory {
        let combined = "\(appName) \(title) \(text)".trimmingCharacters(in: .whitespacesAndNewlines)
        guard !combined.isEmpty else {
            return .normal
        }

        // 1. Use the machine learning model if available in the app bundle
        if let model = classifierModel,
           let predictedLabel = model.predictedLabel(for: combined),
           let category = NotificationCategory(rawValue: predictedLabel) {
            return category
        }

        // 2. Fall back to smart semantic rules and tagging
        return ruleBasedClassification(title: title, text: text, appName: appName)
    }

    /// Extract named entities from a notification text (e.g. personal names, locations, organizations)
    func extractEntities(from text: String) -> [String: String] {
        let tagger = NLTagger(tagSchemes: [.nameType])
        tagger.string = text
        let options: NLTagger.Options = [.omitWhitespace, .omitPunctuation, .joinNames]

        var results: [String: String] = [:]
        tagger.enumerateTags(in: text.startIndex..<text.endIndex, unit: .word, scheme: .nameType, options: options) { tag, tokenRange in
            guard let tag = tag else { return true }
            let value = String(text[tokenRange])
            switch tag {
            case .personalName:
                results["person"] = value
            case .placeName:
                results["location"] = value
            case .organizationName:
                results["organization"] = value
            default:
                break
            }
            return true
        }
        return results
    }

    private func ruleBasedClassification(title: String, text: String, appName: String) -> NotificationCategory {
        let normalizedTitle = title.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let normalizedText = text.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let normalizedAppName = appName.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let combined = "\(normalizedAppName) \(normalizedTitle) \(normalizedText)"

        // 1. Verification code keyword and digit detection
        let verificationKeywords = [
            "验证码", "校验码", "动态码", "动态密码", "登录码", "短信码", "安全码", "提取码",
            "verification code", "security code", "otp", "code"
        ]
        let hasVerificationKeyword = verificationKeywords.contains { combined.contains($0) }
        let digitPattern = #"\b\d{4,8}\b"#
        let hasDigits = combined.range(of: digitPattern, options: .regularExpression) != nil

        if hasVerificationKeyword && hasDigits {
            return .verificationCode
        }

        let chatApps = [
            "微信", "wechat", "qq", "tim", "telegram", "org.telegram", "com.tencent.mm",
            "钉钉", "dingtalk", "飞书", "lark", "信使"
        ]
        let isChatApp = chatApps.contains { normalizedAppName.contains($0) }

        // 2. High confidence marketing noise detection
        let marketingKeywords = [
            "金币", "奖励", "红包", "优惠", "秒杀", "福利", "促销", "会员", "抽奖", "领券",
            "特惠", "限时立省", "大放送", "点击领取", "点击查看", "超值爆款", "狂欢", "直播间",
            "抢购", "代金券", "免费领", "借呗", "额度", "贷款", "理财", "年化", "收益"
        ]
        let marketingMatchCount = marketingKeywords.filter { combined.contains($0) }.count
        let resourcePromotionKeywords = [
            "破解软件", "破解版", "破解资源", "资源分享", "资源搜索", "暗网资源",
            "免费下载", "下载地址", "网盘下载", "蓝奏云", "夸克盘", "白嫖", "vpn"
        ]
        let resourcePromotionMatchCount = resourcePromotionKeywords.filter { combined.contains($0) }.count

        let deliveryApps = ["美团", "meituan", "饿了么", "ele.me", "淘宝", "taobao", "京东", "jd", "拼多多", "pinduoduo"]
        let isDeliveryApp = deliveryApps.contains { normalizedAppName.contains($0) }

        if marketingMatchCount >= 2 ||
            resourcePromotionMatchCount >= 2 ||
            (isDeliveryApp && marketingMatchCount >= 1) ||
            (isChatApp && resourcePromotionMatchCount >= 1 && marketingMatchCount >= 1) {
            return .marketing
        }

        // 3. Logistics & Food Delivery status detection
        let deliveryKeywords = [
            "外卖", "骑手", "配送员", "配送中", "正在配送", "送达", "已送达", "预计送达",
            "取餐", "备餐", "商家已接单", "餐品", "淘宝闪购", "京东到家", "快递", "取件码",
            "包裹", "已寄出", "物流", "派送", "丰巢", "驿站"
        ]
        let hasDeliveryKeyword = deliveryKeywords.contains { combined.contains($0) }

        if isDeliveryApp || hasDeliveryKeyword {
            return .delivery
        }

        // 4. Instant Messaging (Chat) detection
        if isChatApp {
            return .chat
        }

        return .normal
    }
}
