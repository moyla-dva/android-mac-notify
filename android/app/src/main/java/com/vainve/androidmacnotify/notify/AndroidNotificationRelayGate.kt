package com.vainve.androidmacnotify.notify

data class AndroidNotificationRelayInput(
    val packageName: String,
    val title: String,
    val text: String,
    val category: String?,
    val isOngoing: Boolean,
)

enum class AndroidNotificationRelayDecisionReason {
    EmptyContent,
    OngoingSystemState,
    NonOtpPickupCode,
    RelayActionSignal,
    NoExecutableRelayAction,
}

data class AndroidNotificationRelayDecision(
    val shouldRelay: Boolean,
    val reason: AndroidNotificationRelayDecisionReason,
)

data class AndroidNotificationRelaySignals(
    val hasVerificationKeyword: Boolean,
    val hasCodeToken: Boolean,
)

/**
 * Verification-code-only relay gate.
 *
 * Non-verification notifications (chat, food delivery, marketing, feeds) are
 * intentionally dropped on-device so the Mac stays quiet.
 */
object AndroidNotificationRelayGate {
    fun decide(input: AndroidNotificationRelayInput): AndroidNotificationRelayDecision {
        val title = input.title.trim()
        val text = input.text.trim()

        if (title.isBlank() && text.isBlank()) {
            return AndroidNotificationRelayDecision(false, AndroidNotificationRelayDecisionReason.EmptyContent)
        }
        if (input.isOngoing) {
            return AndroidNotificationRelayDecision(false, AndroidNotificationRelayDecisionReason.OngoingSystemState)
        }
        if (containsNonOtpServiceSignal(title, text)) {
            return AndroidNotificationRelayDecision(false, AndroidNotificationRelayDecisionReason.NonOtpPickupCode)
        }
        if (hasVerificationCodeSignal(title, text)) {
            return AndroidNotificationRelayDecision(true, AndroidNotificationRelayDecisionReason.RelayActionSignal)
        }

        return AndroidNotificationRelayDecision(false, AndroidNotificationRelayDecisionReason.NoExecutableRelayAction)
    }

    fun signals(input: AndroidNotificationRelayInput): AndroidNotificationRelaySignals {
        val title = input.title.trim().removingDetectedUrls()
        val text = input.text.trim().removingDetectedUrls()
        val combined = listOf(title, text)
            .filter { it.isNotBlank() }
            .joinToString(separator = " ")
        return AndroidNotificationRelaySignals(
            hasVerificationKeyword = verificationKeywordRegex.containsMatchIn(combined),
            hasCodeToken = containsCodeToken(combined),
        )
    }

    private fun hasVerificationCodeSignal(title: String, text: String): Boolean {
        val codeSearchTitle = title.removingDetectedUrls()
        val codeSearchText = text.removingDetectedUrls()
        val combined = listOf(codeSearchTitle, codeSearchText)
            .filter { it.isNotBlank() }
            .joinToString(separator = " ")
        if (combined.isBlank() || !verificationKeywordRegex.containsMatchIn(combined)) {
            return false
        }

        if (hasCodeAfterKeyword(combined)) {
            return true
        }

        return hasKeywordAndCodeInSameField(codeSearchText) ||
            hasKeywordAndCodeInSameField(codeSearchTitle)
    }

    private fun hasCodeAfterKeyword(value: String): Boolean {
        return verificationKeywordRegex.findAll(value).any { match ->
            val searchEnd = minOf(value.length, match.range.last + 1 + 32)
            val afterKeyword = value.substring(match.range.last + 1, searchEnd)
            containsCodeToken(afterKeyword)
        }
    }

    private fun hasKeywordAndCodeInSameField(value: String): Boolean {
        return verificationKeywordRegex.containsMatchIn(value) && containsCodeToken(value)
    }

    private fun containsCodeToken(value: String): Boolean {
        return digitCodeRegex.containsMatchIn(value) ||
            alphaNumericCodeRegex.findAll(value).any { token ->
                token.value.any(Char::isDigit)
            }
    }

    private fun String.removingDetectedUrls(): String {
        return replace(fullUrlRegex, " ").replace(bareDomainRegex, " ")
    }

    private fun containsNonOtpServiceSignal(title: String, text: String): Boolean {
        val combined = listOf(title, text)
            .filter { it.isNotBlank() }
            .joinToString(separator = " ")
        return combined.isNotBlank() && nonOtpExclusionRegex.containsMatchIn(combined)
    }

    private val verificationKeywordRegex = Regex(
        pattern = "(验证码|校验码|动态码|动态密码|登录码|短信码|安全码|\\bverification\\s+code\\b|\\bsecurity\\s+code\\b|\\bone[- ]time\\s+code\\b|\\botp\\b|\\bcode\\b)",
        option = RegexOption.IGNORE_CASE,
    )
    private val nonOtpExclusionRegex = Regex(
        pattern = "(取件码|取货码|取餐码|提货码|提取码|菜鸟驿站|丰巢|快递柜|自提柜|凭码取件|凭码取餐)",
        option = RegexOption.IGNORE_CASE,
    )
    private val digitCodeRegex = Regex(
        pattern = "(?<!\\d)\\d{4,8}(?!\\d)",
    )
    private val alphaNumericCodeRegex = Regex(
        pattern = "(?<![a-z0-9])[a-z0-9]{4,8}(?![a-z0-9])",
        option = RegexOption.IGNORE_CASE,
    )
    private val fullUrlRegex = Regex(
        pattern = "https?://[^\\s<>\"']+",
        option = RegexOption.IGNORE_CASE,
    )
    private val bareDomainRegex = Regex(
        pattern = "(www\\.[^\\s<>\"']+|\\b[a-z0-9][a-z0-9.-]+\\.(com|cn|net|org|io|app|dev|me)(?:/[^\\s<>\"']*)?)",
        option = RegexOption.IGNORE_CASE,
    )
}
