package com.breakthrough.app.service

import android.Manifest
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

data class PermissionStatus(
    val dndAccessGranted: Boolean,
    val callScreeningGranted: Boolean,
    val notificationListenerGranted: Boolean,
    val batteryOptimizationIgnored: Boolean,
    val contactsGranted: Boolean,
    val postNotificationsGranted: Boolean
) {
    val coreReady: Boolean
        get() = dndAccessGranted && callScreeningGranted
}

object PermissionHelper {

    fun checkAll(context: Context): PermissionStatus {
        val nm = context.getSystemService(NotificationManager::class.java)
        val pm = context.getSystemService(PowerManager::class.java)

        val dndGranted = nm.isNotificationPolicyAccessGranted

        val callScreeningGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            rm?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
        } else {
            true
        }

        val enabledListeners = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        val listenerComponent = ComponentName(context, QuietHoursNotificationListener::class.java)
        val listenerGranted = enabledListeners.contains(listenerComponent.flattenToString()) ||
            enabledListeners.contains(context.packageName)

        val batteryIgnored = pm.isIgnoringBatteryOptimizations(context.packageName)

        val contactsGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

        val postNotifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        return PermissionStatus(
            dndAccessGranted = dndGranted,
            callScreeningGranted = callScreeningGranted,
            notificationListenerGranted = listenerGranted,
            batteryOptimizationIgnored = batteryIgnored,
            contactsGranted = contactsGranted,
            postNotificationsGranted = postNotifGranted
        )
    }

    fun dndSettingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)

    fun notificationListenerSettingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    fun batteryOptimizationIntent(context: Context): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }

    fun appDetailsSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
}
