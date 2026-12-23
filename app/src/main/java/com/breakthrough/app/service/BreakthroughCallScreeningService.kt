package com.breakthrough.app.service

import android.telecom.Call
import android.telecom.CallScreeningService
import com.breakthrough.app.BreakthroughApp
import com.breakthrough.app.data.BreakthroughLogEntity
import com.breakthrough.app.data.RecentCallAttemptEntity
import com.breakthrough.app.domain.BreakthroughRuleEngine
import com.breakthrough.app.domain.CallEvaluationInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BreakthroughCallScreeningService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        val app = applicationContext as? BreakthroughApp
        if (app == null || callDetails.callDirection == Call.Details.DIRECTION_OUTGOING) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val rawNumber = callDetails.handle?.schemeSpecificPart.orEmpty()
        val nowMs = System.currentTimeMillis()

        CoroutineScope(Dispatchers.IO).launch {
            val dao = app.database.dao()
            val settings = app.settingsRepository.getCurrentSettings()
            val normalized = BreakthroughRuleEngine.normalizePhoneNumber(rawNumber)
            if (app.focusModeManager.wasCallRecentlyHandled(normalized, nowMs)) {
                respondToCall(callDetails, CallResponse.Builder().build())
                return@launch
            }
            app.focusModeManager.markCallHandled(normalized, nowMs)
            val vipNumbers = dao.getAllVipContacts().map { it.normalizedNumber }.toSet()
            val windowStart = nowMs - (settings.repeatCallWindowMinutes * 60_000L)
            val recentAttempts = if (normalized.isNotEmpty()) {
                dao.getRecentCallTimestamps(normalized, windowStart)
            } else {
                emptyList()
            }

            val decision = BreakthroughRuleEngine.evaluateIncomingCall(
                CallEvaluationInput(
                    activeMode = settings.activeMode,
                    rawPhoneNumber = rawNumber,
                    vipRuleEnabled = settings.vipRuleEnabled,
                    vipNormalizedNumbers = vipNumbers,
                    repeatCallEnabled = settings.repeatCallEnabled,
                    repeatCallThreshold = settings.repeatCallCount,
                    repeatCallWindowMinutes = settings.repeatCallWindowMinutes,
                    recentAttemptTimestampsMs = recentAttempts,
                    nowMs = nowMs
                )
            )

            if (normalized.isNotEmpty()) {
                dao.insertCallAttempt(
                    RecentCallAttemptEntity(normalizedNumber = normalized, timestampMs = nowMs)
                )
                dao.pruneOldCallAttempts(nowMs - 24 * 60 * 60_000L)
            }

            if (settings.activeMode.isQuietActive) {
                dao.insertLog(
                    BreakthroughLogEntity(
                        timestampMs = nowMs,
                        type = "CALL",
                        source = rawNumber.ifBlank { "Unknown caller" },
                        summary = decision.reason.label,
                        outcome = if (decision.allowThrough) "BREAKTHROUGH" else "SILENCED",
                        reason = decision.reason.label
                    )
                )
            }

            if (settings.activeMode.isQuietActive && decision.allowThrough) {
                app.focusModeManager.temporarilyLiftDndForBreakthroughCall()
            }

            val response = CallResponse.Builder()
                .setDisallowCall(false)
                .setSilenceCall(settings.activeMode.isQuietActive && !decision.allowThrough)
                .build()

            respondToCall(callDetails, response)
        }
    }
}
