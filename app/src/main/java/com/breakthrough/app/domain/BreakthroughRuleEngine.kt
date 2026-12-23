package com.breakthrough.app.domain

data class CallEvaluationInput(
    val activeMode: FocusMode,
    val rawPhoneNumber: String,
    val vipRuleEnabled: Boolean,
    val vipNormalizedNumbers: Set<String>,
    val repeatCallEnabled: Boolean,
    val repeatCallThreshold: Int,
    val repeatCallWindowMinutes: Int,
    val recentAttemptTimestampsMs: List<Long>,
    val nowMs: Long
)

data class CallDecision(
    val allowThrough: Boolean,
    val reason: BreakthroughReason,
    val normalizedNumber: String
)

data class NotificationEvaluationInput(
    val activeMode: FocusMode,
    val packageName: String,
    val selfPackageName: String,
    val senderOrTitle: String,
    val bodyText: String,
    val isOngoingOrSystem: Boolean,
    val vipRuleEnabled: Boolean,
    val vipNames: Set<String>,
    val keywordRuleEnabled: Boolean,
    val urgentKeywords: List<String>,
    val digestEnabled: Boolean
)

data class NotificationDecision(
    val allowThrough: Boolean,
    val silenceIntoDigest: Boolean,
    val reason: BreakthroughReason,
    val matchedDetail: String? = null
)

object BreakthroughRuleEngine {

    fun normalizePhoneNumber(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length > 10) digits.takeLast(10) else digits
    }

    fun evaluateIncomingCall(input: CallEvaluationInput): CallDecision {
        val normalized = normalizePhoneNumber(input.rawPhoneNumber)
        if (!input.activeMode.isQuietActive) {
            return CallDecision(
                allowThrough = true,
                reason = BreakthroughReason.NORMAL_MODE,
                normalizedNumber = normalized
            )
        }

        if (input.vipRuleEnabled && normalized.isNotEmpty() && input.vipNormalizedNumbers.contains(normalized)) {
            return CallDecision(
                allowThrough = true,
                reason = BreakthroughReason.VIP_CONTACT,
                normalizedNumber = normalized
            )
        }

        if (input.repeatCallEnabled && normalized.isNotEmpty()) {
            val windowStartMs = input.nowMs - (input.repeatCallWindowMinutes.coerceAtLeast(1) * 60_000L)
            val recentCount = input.recentAttemptTimestampsMs.count { it in windowStartMs..input.nowMs }
            if (recentCount + 1 >= input.repeatCallThreshold.coerceAtLeast(2)) {
                return CallDecision(
                    allowThrough = true,
                    reason = BreakthroughReason.REPEAT_CALL,
                    normalizedNumber = normalized
                )
            }
        }

        return CallDecision(
            allowThrough = false,
            reason = BreakthroughReason.SILENCED_BY_FOCUS,
            normalizedNumber = normalized
        )
    }

    fun evaluateNotification(input: NotificationEvaluationInput): NotificationDecision {
        if (!input.activeMode.isQuietActive) {
            return NotificationDecision(
                allowThrough = true,
                silenceIntoDigest = false,
                reason = BreakthroughReason.NORMAL_MODE
            )
        }

        if (input.packageName == input.selfPackageName || input.isOngoingOrSystem) {
            return NotificationDecision(
                allowThrough = true,
                silenceIntoDigest = false,
                reason = BreakthroughReason.NORMAL_MODE
            )
        }

        val combinedText = "${input.senderOrTitle} ${input.bodyText}".trim()

        if (input.vipRuleEnabled && input.senderOrTitle.isNotBlank()) {
            val matchedVip = input.vipNames.firstOrNull { vip ->
                vip.isNotBlank() && input.senderOrTitle.contains(vip, ignoreCase = true)
            }
            if (matchedVip != null) {
                return NotificationDecision(
                    allowThrough = true,
                    silenceIntoDigest = false,
                    reason = BreakthroughReason.VIP_CONTACT,
                    matchedDetail = matchedVip
                )
            }
        }

        if (input.keywordRuleEnabled && combinedText.isNotBlank()) {
            val matchedKeyword = input.urgentKeywords.firstOrNull { kw ->
                kw.isNotBlank() && combinedText.contains(kw.trim(), ignoreCase = true)
            }
            if (matchedKeyword != null) {
                return NotificationDecision(
                    allowThrough = true,
                    silenceIntoDigest = false,
                    reason = BreakthroughReason.URGENT_KEYWORD,
                    matchedDetail = matchedKeyword
                )
            }
        }

        return NotificationDecision(
            allowThrough = false,
            silenceIntoDigest = input.digestEnabled,
            reason = BreakthroughReason.SILENCED_BY_FOCUS
        )
    }
}
