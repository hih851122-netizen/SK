package com.example.system

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import java.util.Calendar

object DeviceControlManager {
    const val CHANNEL_REMINDERS = "sk_ai_reminders"
    const val CHANNEL_ALARMS = "sk_ai_alarms"
    const val CHANNEL_AGENT = "sk_ai_agent"

    fun ensureNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channels = listOf(
                NotificationChannel(
                    CHANNEL_REMINDERS,
                    "SK AI Reminders & Secretary",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Daily briefings, reminders, and task notifications" },
                NotificationChannel(
                    CHANNEL_ALARMS,
                    "SK AI Alarms",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply { description = "Wake-up alarms and urgent alerts" },
                NotificationChannel(
                    CHANNEL_AGENT,
                    "SK AI Autonomous Agent",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Background agent progress and completion updates" }
            )
            channels.forEach { manager.createNotificationChannel(it) }
        }
    }

    fun showNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String
    ) {
        ensureNotificationChannels(context)
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId, notification)
    }

    fun openWifiSettings(context: Context): Result<String> = runCatching {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        "Opened Wi-Fi settings panel."
    }

    fun openBluetoothSettings(context: Context): Result<String> = runCatching {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        "Opened Bluetooth settings."
    }

    fun openNotificationSettings(context: Context): Result<String> = runCatching {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Opened notification settings for SK AI."
    }

    fun openSystemCamera(context: Context): Result<String> = runCatching {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        "Launched system camera."
    }

    fun openWebsite(context: Context, rawUrl: String): Result<String> = runCatching {
        val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
            rawUrl
        } else {
            "https://$rawUrl"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        "Opened $normalized"
    }

    fun openDialer(context: Context, phoneNumber: String = ""): Result<String> = runCatching {
        val uri = if (phoneNumber.isBlank()) Uri.parse("tel:") else Uri.parse("tel:${Uri.encode(phoneNumber)}")
        val intent = Intent(Intent.ACTION_DIAL, uri)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        "Opened Phone Dialer (zero-permission intent)."
    }

    fun shareTextMessage(context: Context, message: String, chooserTitle: String = "Send via"): Result<String> = runCatching {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
        "Opened Android share sheet for confirmed message."
    }

    fun launchSmartHomeAssistant(context: Context): Result<String> = runCatching {
        val pm = context.packageManager
        val homeIntent = pm.getLaunchIntentForPackage("com.google.android.apps.chromecast.app")
        if (homeIntent != null) {
            homeIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(homeIntent)
            "Opened Google Home app."
        } else {
            val voiceIntent = Intent(Intent.ACTION_VOICE_COMMAND)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(voiceIntent)
            "Launched device voice/smart-home handler."
        }
    }

    fun scheduleAlarm(
        context: Context,
        hour: Int,
        minute: Int,
        label: String
    ): Result<String> = runCatching {
        ensureNotificationChannels(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        val reqCode = (hour * 100 + minute + label.hashCode()) and 0x7FFFFFFF
        val intent = Intent(context, SkAiAlarmReceiver::class.java).apply {
            putExtra("alarm_title", label.ifBlank { "SK AI Alarm" })
            putExtra("alarm_time", String.format("%02d:%02d", hour, minute))
        }
        val pending = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val exactAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else true

        if (exactAllowed) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pending)
            "Exact alarm scheduled for ${String.format("%02d:%02d", hour, minute)}."
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pending)
            // Also offer system Clock alarm intent
            runCatching {
                val sysAlarm = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                    putExtra(AlarmClock.EXTRA_HOUR, hour)
                    putExtra(AlarmClock.EXTRA_MINUTES, minute)
                    putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "SK AI Alarm" })
                    putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(sysAlarm)
            }
            "Scheduled inexact alarm (Exact Alarm permission not granted; also sent to system Clock)."
        }
    }

    fun openExactAlarmSettings(context: Context): Result<String> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Opened Exact Alarm permission settings."
        } else {
            "Exact alarms do not require special permission on this Android version."
        }
    }
}
