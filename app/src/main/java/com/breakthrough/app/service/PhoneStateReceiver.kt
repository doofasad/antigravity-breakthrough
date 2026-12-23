package com.breakthrough.app.service

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.breakthrough.app.BreakthroughApp
import com.breakthrough.app.data.BreakthroughLogEntity
import com.breakthrough.app.data.RecentCallAttemptEntity
import com.breakthrough.app.domain.BreakthroughRuleEngine
import com.breakthrough.app.domain.CallEvaluationInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PhoneStateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val app = context.applicationContext as? BreakthroughApp ?: return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return

        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                @Suppress("DEPRECATION")
                val rawNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
                val hasCallLog = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_CALL_LOG
                ) == PackageManager.PERMISSION_GRANTED

                if (rawNumber.isNullOrBlank() && hasCallLog) {
                    // Android sends two RINGING broadcasts when READ_CALL_LOG is granted:
                    // one with null number and one with the actual number. Wait for the one with the number.
                    return
                }

                val pendingResult = goAsync()
                val nowMs = System.currentTimeMillis()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val effectiveRaw = rawNumber?.takeIf { it.isNotBlank() } ?: "Incoming call"
                        val normalized = if (!rawNumber.isNullOrBlank()) {
                            BreakthroughRuleEngine.normalizePhoneNumber(rawNumber)
                        } else {
                            "__any_caller__"
                        }

                        if (app.focusModeManager.wasCallRecentlyHandled(normalized, nowMs)) {
                            return@launch
                        }
                        app.focusModeManager.markCallHandled(normalized, nowMs)

                        val dao = app.database.dao()
                        val settings = app.settingsRepository.getCurrentSettings()
                        val vipNumbers = dao.getAllVipContacts().map { it.normalizedNumber }.toSet()
                        val windowStart = nowMs - (settings.repeatCallWindowMinutes * 60_000L)
                        val recentAttempts = dao.getRecentCallTimestamps(normalized, windowStart)

                        val decision = BreakthroughRuleEngine.evaluateIncomingCall(
                            CallEvaluationInput(
                                activeMode = settings.activeMode,
                                rawPhoneNumber = if (!rawNumber.isNullOrBlank()) rawNumber else normalized,
                                vipRuleEnabled = settings.vipRuleEnabled,
                                vipNormalizedNumbers = vipNumbers,
                                repeatCallEnabled = settings.repeatCallEnabled,
                                repeatCallThreshold = settings.repeatCallCount,
                                repeatCallWindowMinutes = settings.repeatCallWindowMinutes,
                                recentAttemptTimestampsMs = recentAttempts,
                                nowMs = nowMs
                            )
                        )

                        dao.insertCallAttempt(
                            RecentCallAttemptEntity(normalizedNumber = normalized, timestampMs = nowMs)
                        )
                        dao.pruneOldCallAttempts(nowMs - 24 * 60 * 60_000L)

                        if (settings.activeMode.isQuietActive) {
                            dao.insertLog(
                                BreakthroughLogEntity(
                                    timestampMs = nowMs,
                                    type = "CALL",
                                    source = effectiveRaw,
                                    summary = decision.reason.label,
                                    outcome = if (decision.allowThrough) "BREAKTHROUGH" else "SILENCED",
                                    reason = decision.reason.label
                                )
                            )
                            if (decision.allowThrough) {
                                app.focusModeManager.temporarilyLiftDndForBreakthroughCall(playFallbackRingtone = true)
                            }
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            TelephonyManager.EXTRA_STATE_OFFHOOK,
            TelephonyManager.EXTRA_STATE_IDLE -> {
                app.focusModeManager.stopFallbackRingtone()
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val current = app.settingsRepository.getCurrentSettings()
                        if (current.activeMode.isQuietActive) {
                            app.focusModeManager.applySystemDnd(current.activeMode)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}
