package com.breakthrough.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.breakthrough.app.data.BreakthroughDatabase
import com.breakthrough.app.data.SettingsRepository
import com.breakthrough.app.service.FocusModeManager

class BreakthroughApp : Application() {

    lateinit var database: BreakthroughDatabase
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var focusModeManager: FocusModeManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = BreakthroughDatabase.getInstance(this)
        settingsRepository = SettingsRepository(this)
        focusModeManager = FocusModeManager(this, database.dao(), settingsRepository)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        val digestChannel = NotificationChannel(
            CHANNEL_DIGEST,
            "QuietHours Digest",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Summary of notifications held quietly during Focus mode"
        }
        val alertChannel = NotificationChannel(
            CHANNEL_ALERTS,
            "Breakthrough Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Urgent call and keyword breakthrough alerts"
        }
        nm.createNotificationChannel(digestChannel)
        nm.createNotificationChannel(alertChannel)
    }

    companion object {
        const val CHANNEL_DIGEST = "breakthrough_digest"
        const val CHANNEL_ALERTS = "breakthrough_alerts"
    }
}
