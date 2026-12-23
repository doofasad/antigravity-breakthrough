package com.breakthrough.app.service

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.app.NotificationCompat
import com.breakthrough.app.BreakthroughApp
import com.breakthrough.app.MainActivity
import com.breakthrough.app.data.BreakthroughDao
import com.breakthrough.app.data.SettingsRepository
import com.breakthrough.app.domain.FocusMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class FocusModeManager(
    private val context: Context,
    private val dao: BreakthroughDao,
    private val settingsRepository: SettingsRepository
) {
    private val notificationManager = context.getSystemService(NotificationManager::class.java)
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    @Volatile
    private var lastHandledNumber: String = ""
    @Volatile
    private var lastHandledAtMs: Long = 0L
    @Volatile
    private var activeRingtone: Ringtone? = null

    fun markCallHandled(normalizedNumber: String, nowMs: Long = System.currentTimeMillis()) {
        lastHandledNumber = normalizedNumber
        lastHandledAtMs = nowMs
    }

    fun wasCallRecentlyHandled(normalizedNumber: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        return normalizedNumber.isNotEmpty() &&
            normalizedNumber == lastHandledNumber &&
            (nowMs - lastHandledAtMs) < 5_000L
    }

    suspend fun activateMode(mode: FocusMode, durationMinutes: Int? = null) {
        val endsAtMs = if (mode.isQuietActive && durationMinutes != null && durationMinutes > 0) {
            System.currentTimeMillis() + durationMinutes * 60_000L
        } else {
            null
        }

        settingsRepository.setActiveMode(mode, endsAtMs)
        applySystemDnd(mode)

        if (endsAtMs != null) {
            scheduleModeEndAlarm(endsAtMs)
        } else {
            cancelModeEndAlarm()
        }

        if (!mode.isQuietActive) {
            deliverDigestIfAny()
        }
    }

    fun applySystemDnd(mode: FocusMode) {
        if (!notificationManager.isNotificationPolicyAccessGranted) return
        val filter = if (mode.isQuietActive) {
            NotificationManager.INTERRUPTION_FILTER_ALARMS
        } else {
            NotificationManager.INTERRUPTION_FILTER_ALL
        }
        runCatching {
            notificationManager.setInterruptionFilter(filter)
        }
        runCatching {
            audioManager?.ringerMode = if (mode.isQuietActive) {
                AudioManager.RINGER_MODE_SILENT
            } else {
                AudioManager.RINGER_MODE_NORMAL
            }
        }
    }

    fun temporarilyLiftDndForBreakthroughCall(playFallbackRingtone: Boolean = false) {
        if (!notificationManager.isNotificationPolicyAccessGranted) return
        runCatching {
            notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        }
        runCatching {
            audioManager?.ringerMode = AudioManager.RINGER_MODE_NORMAL
        }
        if (playFallbackRingtone) {
            startFallbackRingtone()
        }
        registerRestoreOnCallEnd()
    }

    fun startFallbackRingtone() {
        runCatching {
            activeRingtone?.stop()
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE) ?: return
            val ringtone = RingtoneManager.getRingtone(context, uri) ?: return
            ringtone.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            activeRingtone = ringtone
            ringtone.play()
        }
    }

    fun stopFallbackRingtone() {
        runCatching {
            activeRingtone?.stop()
            activeRingtone = null
        }
    }

    private fun registerRestoreOnCallEnd() {
        val telephonyManager = context.getSystemService(TelephonyManager::class.java) ?: return
        val mainHandler = Handler(Looper.getMainLooper())

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            var sawNonIdle = false
            val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                override fun onCallStateChanged(state: Int) {
                    if (state != TelephonyManager.CALL_STATE_IDLE) {
                        sawNonIdle = true
                    } else if (sawNonIdle) {
                        telephonyManager.unregisterTelephonyCallback(this)
                        restoreDndIfStillQuiet()
                    }
                }
            }
            runCatching {
                telephonyManager.registerTelephonyCallback(context.mainExecutor, callback)
                // Safety fallback: if call is missed/rejected before non-idle or stays idle, restore after 45s
                mainHandler.postDelayed({
                    runCatching { telephonyManager.unregisterTelephonyCallback(callback) }
                    restoreDndIfStillQuiet()
                }, 45_000L)
            }
        } else {
            @Suppress("DEPRECATION")
            var sawNonIdle = false
            @Suppress("DEPRECATION")
            val listener = object : PhoneStateListener() {
                @Deprecated("Deprecated in Java")
                override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                    if (state != TelephonyManager.CALL_STATE_IDLE) {
                        sawNonIdle = true
                    } else if (sawNonIdle) {
                        telephonyManager.listen(this, LISTEN_NONE)
                        restoreDndIfStillQuiet()
                    }
                }
            }
            @Suppress("DEPRECATION")
            runCatching {
                telephonyManager.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
                mainHandler.postDelayed({
                    @Suppress("DEPRECATION")
                    runCatching { telephonyManager.listen(listener, PhoneStateListener.LISTEN_NONE) }
                    restoreDndIfStillQuiet()
                }, 45_000L)
            }
        }
    }

    private fun restoreDndIfStillQuiet() {
        CoroutineScope(Dispatchers.IO).launch {
            val current = settingsRepository.getCurrentSettings()
            if (current.activeMode.isQuietActive) {
                applySystemDnd(current.activeMode)
            }
        }
    }

    suspend fun deliverDigestIfAny() {
        val pending = dao.getUndeliveredDigestItems()
        if (pending.isEmpty()) return

        val grouped = pending.groupBy { it.appLabel.ifBlank { it.packageName } }
        val summaryLine = grouped.entries.joinToString(", ") { (app, items) -> "${items.size} $app" }

        val openIntent = PendingIntent.getActivity(
            context,
            1001,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_tab", "log")
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val inbox = NotificationCompat.InboxStyle()
            .setBigContentTitle("QuietHours Digest (${pending.size} held)")
        pending.take(6).forEach { item ->
            inbox.addLine("${item.appLabel}: ${item.title}")
        }
        if (pending.size > 6) {
            inbox.setSummaryText("+${pending.size - 6} more inside Breakthrough")
        }

        val notification = NotificationCompat.Builder(context, BreakthroughApp.CHANNEL_DIGEST)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("QuietHours Digest (${pending.size} notifications)")
            .setContentText(summaryLine)
            .setStyle(inbox)
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .build()

        runCatching {
            notificationManager.notify(DIGEST_NOTIFICATION_ID, notification)
        }
        dao.markAllDigestDelivered()
    }

    private fun scheduleModeEndAlarm(triggerAtMs: Long) {
        val pendingIntent = modeAlarmPendingIntent()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
            }
        }
    }

    private fun cancelModeEndAlarm() {
        alarmManager.cancel(modeAlarmPendingIntent())
    }

    private fun modeAlarmPendingIntent(): PendingIntent {
        val intent = Intent(context, ModeAlarmReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            2001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        private const val DIGEST_NOTIFICATION_ID = 4201
    }
}
