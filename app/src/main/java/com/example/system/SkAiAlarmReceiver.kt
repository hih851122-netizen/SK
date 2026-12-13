package com.example.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class SkAiAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("alarm_title") ?: "SK AI Alarm"
        val time = intent.getStringExtra("alarm_time") ?: ""
        DeviceControlManager.showNotification(
            context = context,
            channelId = DeviceControlManager.CHANNEL_ALARMS,
            notificationId = (System.currentTimeMillis() % 100000).toInt(),
            title = "⏰ $title",
            body = if (time.isNotBlank()) "Scheduled alert for $time — Tap to open SK AI." else "SK AI reminder alert."
        )
    }
}
