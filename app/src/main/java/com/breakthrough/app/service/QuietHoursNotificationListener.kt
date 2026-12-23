package com.breakthrough.app.service

import android.app.Notification
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.breakthrough.app.BreakthroughApp
import com.breakthrough.app.data.BreakthroughLogEntity
import com.breakthrough.app.data.DigestItemEntity
import com.breakthrough.app.domain.BreakthroughRuleEngine
import com.breakthrough.app.domain.NotificationEvaluationInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class QuietHoursNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val app = applicationContext as? BreakthroughApp ?: return
        val notification = sbn.notification ?: return
        val extras = notification.extras

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
            (notification.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0

        CoroutineScope(Dispatchers.IO).launch {
            val settings = app.settingsRepository.getCurrentSettings()
            if (!settings.activeMode.isQuietActive) return@launch

            val dao = app.database.dao()
            val vipNames = dao.getAllVipContacts().map { it.name }.toSet()
            val keywords = dao.getEnabledKeywords().map { it.keyword }

            val decision = BreakthroughRuleEngine.evaluateNotification(
                NotificationEvaluationInput(
                    activeMode = settings.activeMode,
                    packageName = sbn.packageName,
                    selfPackageName = packageName,
                    senderOrTitle = title,
                    bodyText = text,
                    isOngoingOrSystem = isOngoing,
                    vipRuleEnabled = settings.vipRuleEnabled,
                    vipNames = vipNames,
                    keywordRuleEnabled = settings.keywordRuleEnabled,
                    urgentKeywords = keywords,
                    digestEnabled = settings.digestEnabled
                )
            )

            if (sbn.packageName == packageName || isOngoing) return@launch

            val appLabel = resolveAppLabel(sbn.packageName)
            val nowMs = System.currentTimeMillis()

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
