package com.breakthrough.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.breakthrough.app.BreakthroughApp
import com.breakthrough.app.domain.FocusMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ModeAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext as? BreakthroughApp ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.focusModeManager.activateMode(FocusMode.NORMAL, null)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
