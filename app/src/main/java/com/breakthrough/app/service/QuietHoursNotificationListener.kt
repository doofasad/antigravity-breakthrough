package com.breakthrough.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.breakthrough.app.BreakthroughApp
import com.breakthrough.app.data.BreakthroughLogEntity
import com.breakthrough.app.data.DigestItemEntity
import com.breakthrough.app.data.RecentCallAttemptEntity
import com.breakthrough.app.domain.BreakthroughRuleEngine
import com.breakthrough.app.domain.BreakthroughReason
import com.breakthrough.app.domain.NotificationEvaluationInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class QuietHoursNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val app = applicationContext as? BreakthroughApp ?: return
        if (sbn.packageName == packageName) return
        val notification = sbn.notification ?: return
        val extras = notification.extras

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
            (notification.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
        val isCallCategory = notification.category == Notification.CATEGORY_CALL

        CoroutineScope(Dispatchers.IO).launch {
            val settings = app.settingsRepository.getCurrentSettings()
            if (!settings.activeMode.isQuietActive) return@launch

            val dao = app.database.dao()
            val nowMs = System.currentTimeMillis()

            // Handle ongoing incoming call notifications as a call-detection backup
            if (isCallCategory && isOngoing) {
                kotlinx.coroutines.delay(300L)
                val checkMs = System.currentTimeMillis()
                if (app.focusModeManager.wasCallRecentlyHandled(checkMs)) {
                    return@launch
                }
                app.focusModeManager.markCallHandled(checkMs)

                val callerKey = BreakthroughRuleEngine.normalizePhoneNumber(title)
                    .ifEmpty { title.trim().lowercase() }
                    .ifEmpty { "__any_caller__" }

                val vipContacts = dao.getAllVipContacts()
                val isVip = settings.vipRuleEnabled && vipContacts.any { vip ->
                    (vip.normalizedNumber.isNotEmpty() && callerKey == vip.normalizedNumber) ||
                        (title.isNotBlank() && title.contains(vip.name, ignoreCase = true))
                }

                val windowStart = nowMs - (settings.repeatCallWindowMinutes * 60_000L)
                val recentCount = dao.getRecentCallTimestamps(callerKey, windowStart).size
                val isRepeat = settings.repeatCallEnabled && (recentCount + 1 >= settings.repeatCallCount)

                dao.insertCallAttempt(RecentCallAttemptEntity(normalizedNumber = callerKey, timestampMs = nowMs))
                dao.pruneOldCallAttempts(nowMs - 24 * 60 * 60_000L)

                val allowThrough = isVip || isRepeat
                val reason = when {
                    isVip -> BreakthroughReason.VIP_CONTACT
                    isRepeat -> BreakthroughReason.REPEAT_CALL
                    else -> BreakthroughReason.SILENCED_BY_FOCUS
                }

                dao.insertLog(
                    BreakthroughLogEntity(
                        timestampMs = nowMs,
                        type = "CALL",
                        source = title.ifBlank { "Incoming call" },
                        summary = reason.label,
                        outcome = if (allowThrough) "BREAKTHROUGH" else "SILENCED",
                        reason = reason.label
                    )
                )
                if (allowThrough) {
                    app.focusModeManager.temporarilyLiftDndForBreakthroughCall(playFallbackRingtone = true)
                }
                return@launch
            }

            if (isOngoing) return@launch

            val vipNames = dao.getAllVipContacts().map { it.name }.toSet()
            val keywords = dao.getEnabledKeywords().map { it.keyword }

            val decision = BreakthroughRuleEngine.evaluateNotification(
                NotificationEvaluationInput(
                    activeMode = settings.activeMode,
                    packageName = sbn.packageName,
                    selfPackageName = packageName,
                    senderOrTitle = title,
                    bodyText = text,
                    isOngoingOrSystem = false,
                    vipRuleEnabled = settings.vipRuleEnabled,
                    vipNames = vipNames,
                    keywordRuleEnabled = settings.keywordRuleEnabled,
                    urgentKeywords = keywords,
                    digestEnabled = settings.digestEnabled
                )
            )

            val appLabel = resolveAppLabel(sbn.packageName)

            if (decision.allowThrough) {
                dao.insertLog(
                    BreakthroughLogEntity(
                        timestampMs = nowMs,
                        type = "NOTIFICATION",
                        source = "$appLabel • ${title.ifBlank { "Alert" }}",
                        summary = decision.matchedDetail ?: decision.reason.label,
                        outcome = "BREAKTHROUGH",
                        reason = decision.reason.label
                    )
                )
            } else if (decision.silenceIntoDigest) {
                runCatching { cancelNotification(sbn.key) }
                dao.insertDigestItem(
                    DigestItemEntity(
                        timestampMs = nowMs,
                        packageName = sbn.packageName,
                        appLabel = appLabel,
                        title = title.ifBlank { appLabel },
                        text = text,
                        delivered = false
                    )
                )
                dao.insertLog(
                    BreakthroughLogEntity(
                        timestampMs = nowMs,
                        type = "NOTIFICATION",
                        source = "$appLabel • ${title.ifBlank { "Notification" }}",
                        summary = text.take(80),
                        outcome = "SILENCED",
                        reason = "Held for QuietHours Digest"
                    )
                )
            }
        }
    }

    private fun resolveAppLabel(pkg: String): String {
        return runCatching {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(pkg.substringAfterLast('.'))
    }
}
