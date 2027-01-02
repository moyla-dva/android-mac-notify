package com.vainve.androidmacnotify.notify

import android.app.Notification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidNotificationRelayGateTest {
    @Test
    fun smsVerificationCodeMustRelay() {
        val decision = decide(
            packageName = "com.android.mms",
            title = "1069",
            text = "您的验证码是 482913，5 分钟内有效。",
        )

        assertTrue(decision.shouldRelay)
        assertEquals(AndroidNotificationRelayDecisionReason.RelayActionSignal, decision.reason)
    }

    @Test
    fun smsVerificationCodeTouchingChineseKeywordMustRelay() {
        val decision = decide(
            packageName = "com.android.mms",
            title = "10691039870000000112",
            text = "...登录，验证码727520，切勿将验证码泄露于他人，本条验证码有效期15分钟。",
        )

        assertTrue(decision.shouldRelay)
        assertEquals(AndroidNotificationRelayDecisionReason.RelayActionSignal, decision.reason)
    }

    @Test
    fun smsVerificationKeywordWithoutCodeDoesNotRelay() {
        val input = input(
            packageName = "com.android.mms",
            title = "1069",
            text = "您的验证码已发送，请稍后查看。",
        )
        val decision = AndroidNotificationRelayGate.decide(input)
        val signals = AndroidNotificationRelayGate.signals(input)

        assertFalse(decision.shouldRelay)
        assertEquals(AndroidNotificationRelayDecisionReason.NoExecutableRelayAction, decision.reason)
        assertTrue(signals.hasVerificationKeyword)
        assertTrue(signals.hasCodeToken)
    }

    @Test
    fun smsVerificationCodeInTextIsNotConfusedWithNumericSender() {
        val decision = decide(
            packageName = "com.android.mms",
            title = "1069",
            text = "…您的验证码是 004488，请于15分钟内正确输入。",
        )

        assertTrue(decision.shouldRelay)
        assertEquals(AndroidNotificationRelayDecisionReason.RelayActionSignal, decision.reason)
    }

    @Test
    fun nonVerificationNotificationsDoNotRelay() {
        val cases = listOf(
            input("org.telegram.messenger", "朋友", "今天晚上吃饭吗"),
            input("com.tencent.mm", "朋友", "资料在 https://example.com/doc 这里"),
            input("com.sankuai.meituan.takeoutnew", "美团外卖", "骑手正在配送，预计 10 分钟送达。"),
            input("com.taobao.taobao", "五一特惠限时立省", "会员福利大放送，领券低至 7.9 元。"),
            input("com.xingin.xhs", "小红书", "开始用 Codex 辅助开发后，我写代码的方式"),
            input("com.example.bank", "服务提醒", "请查看新的账户消息。"),
            input("com.example.docs", "文档链接", "打开 https://example.com/code/123456 继续处理。"),
        )

        for (caseInput in cases) {
            val decision = AndroidNotificationRelayGate.decide(caseInput)
            assertFalse("Expected no relay for ${caseInput.packageName}", decision.shouldRelay)
            assertEquals(AndroidNotificationRelayDecisionReason.NoExecutableRelayAction, decision.reason)
        }
    }

    @Test
    fun ongoingNotificationNeverRelaysEvenWithCode() {
        val ongoing = decide(
            packageName = "com.android.mms",
            title = "同步中",
            text = "验证码 123456",
            category = Notification.CATEGORY_PROGRESS,
            isOngoing = true,
        )

        assertFalse(ongoing.shouldRelay)
        assertEquals(AndroidNotificationRelayDecisionReason.OngoingSystemState, ongoing.reason)
    }

    @Test
    fun pickupAndCloudExtractCodesDoNotRelay() {
        val cases = listOf(
            input("com.android.mms", "菜鸟驿站", "【菜鸟驿站】请凭取件码 482913 到快递柜取件。"),
            input("com.android.mms", "丰巢", "【丰巢】验证码 663321，请前往快递柜取件。"),
            input("com.android.mms", "点餐提醒", "您的取餐码是 2048，请凭码取餐。"),
            input("com.google.android.apps.messaging", "网盘通知", "文件提取码AB12，请妥善保管。"),
        )

        for (caseInput in cases) {
            val decision = AndroidNotificationRelayGate.decide(caseInput)
            assertFalse("Expected pickup/extract code not to relay: ${caseInput.text}", decision.shouldRelay)
            assertEquals(AndroidNotificationRelayDecisionReason.NonOtpPickupCode, decision.reason)
        }
    }

    @Test
    fun emptyNotificationDoesNotRelay() {
        val decision = decide(
            packageName = "com.android.mms",
            title = "   ",
            text = "",
        )

        assertFalse(decision.shouldRelay)
        assertEquals(AndroidNotificationRelayDecisionReason.EmptyContent, decision.reason)
    }

    private fun decide(
        packageName: String,
        title: String,
        text: String,
        category: String? = null,
        isOngoing: Boolean = false,
    ): AndroidNotificationRelayDecision {
        return AndroidNotificationRelayGate.decide(input(packageName, title, text, category, isOngoing))
    }

    private fun input(
        packageName: String,
        title: String,
        text: String,
        category: String? = null,
        isOngoing: Boolean = false,
    ): AndroidNotificationRelayInput {
        return AndroidNotificationRelayInput(
            packageName = packageName,
            title = title,
            text = text,
            category = category,
            isOngoing = isOngoing,
        )
    }
}
