package com.breakthrough.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BreakthroughRuleEngineTest {

    @Test
    fun `normalizePhoneNumber strips formatting and country code`() {
        assertEquals("9876543210", BreakthroughRuleEngine.normalizePhoneNumber("+91 98765-43210"))
        assertEquals("9876543210", BreakthroughRuleEngine.normalizePhoneNumber("09876543210"))
        assertEquals("9876543210", BreakthroughRuleEngine.normalizePhoneNumber("9876543210"))
    }

    @Test
    fun `vip caller breaks through during focus mode`() {
        val decision = BreakthroughRuleEngine.evaluateIncomingCall(
            CallEvaluationInput(
                activeMode = FocusMode.FOCUS,
                rawPhoneNumber = "+91 98765 43210",
                vipRuleEnabled = true,
                vipNormalizedNumbers = setOf("9876543210"),
                repeatCallEnabled = true,
                repeatCallThreshold = 2,
                repeatCallWindowMinutes = 3,
                recentAttemptTimestampsMs = emptyList(),
                nowMs = 1_000_000L
            )
        )
        assertTrue(decision.allowThrough)
        assertEquals(BreakthroughReason.VIP_CONTACT, decision.reason)
    }

    @Test
    fun `repeat caller breaks through on second call within window`() {
        val now = 1_000_000L
        val decision = BreakthroughRuleEngine.evaluateIncomingCall(
            CallEvaluationInput(
                activeMode = FocusMode.SLEEP,
                rawPhoneNumber = "9123456789",
                vipRuleEnabled = true,
                vipNormalizedNumbers = emptySet(),
                repeatCallEnabled = true,
                repeatCallThreshold = 2,
                repeatCallWindowMinutes = 3,
                recentAttemptTimestampsMs = listOf(now - 90_000L), // 1.5 min ago
                nowMs = now
            )
        )
        assertTrue(decision.allowThrough)
        assertEquals(BreakthroughReason.REPEAT_CALL, decision.reason)
    }

    @Test
    fun `first call from non-vip is silenced in focus mode`() {
        val now = 1_000_000L
        val decision = BreakthroughRuleEngine.evaluateIncomingCall(
            CallEvaluationInput(
                activeMode = FocusMode.MEETING,
                rawPhoneNumber = "9123456789",
                vipRuleEnabled = true,
                vipNormalizedNumbers = emptySet(),
                repeatCallEnabled = true,
                repeatCallThreshold = 2,
                repeatCallWindowMinutes = 3,
                recentAttemptTimestampsMs = listOf(now - 10 * 60_000L), // 10 min ago (expired)
                nowMs = now
            )
        )
        assertFalse(decision.allowThrough)
        assertEquals(BreakthroughReason.SILENCED_BY_FOCUS, decision.reason)
    }

    @Test
    fun `urgent keyword notification breaks through focus mode`() {
        val decision = BreakthroughRuleEngine.evaluateNotification(
            NotificationEvaluationInput(
                activeMode = FocusMode.FOCUS,
                packageName = "com.google.android.apps.messaging",
                selfPackageName = "com.breakthrough.app",
                senderOrTitle = "HDFC Bank",
                bodyText = "Your OTP for transaction is 482910",
                isOngoingOrSystem = false,
                vipRuleEnabled = true,
                vipNames = emptySet(),
                keywordRuleEnabled = true,
                urgentKeywords = listOf("OTP", "emergency"),
                digestEnabled = true
            )
        )
        assertTrue(decision.allowThrough)
        assertFalse(decision.silenceIntoDigest)
        assertEquals(BreakthroughReason.URGENT_KEYWORD, decision.reason)
    }

    @Test
    fun `non-urgent notification is silenced into QuietHours digest`() {
        val decision = BreakthroughRuleEngine.evaluateNotification(
            NotificationEvaluationInput(
                activeMode = FocusMode.FOCUS,
                packageName = "com.whatsapp",
                selfPackageName = "com.breakthrough.app",
                senderOrTitle = "College Group",
                bodyText = "Anyone free for chai?",
                isOngoingOrSystem = false,
                vipRuleEnabled = true,
                vipNames = setOf("Mom"),
                keywordRuleEnabled = true,
                urgentKeywords = listOf("OTP", "emergency"),
                digestEnabled = true
            )
        )
        assertFalse(decision.allowThrough)
        assertTrue(decision.silenceIntoDigest)
        assertEquals(BreakthroughReason.SILENCED_BY_FOCUS, decision.reason)
    }
}
