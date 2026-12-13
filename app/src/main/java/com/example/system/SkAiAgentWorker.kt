package com.example.system

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

class SkAiAgentWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val goal = inputData.getString(KEY_GOAL) ?: "Scheduled SK AI Briefing"
        DeviceControlManager.showNotification(
            context = applicationContext,
            channelId = DeviceControlManager.CHANNEL_AGENT,
            notificationId = (System.currentTimeMillis() % 100000).toInt(),
            title = "SK AI Background Agent",
            body = "Scheduled workflow ready for review: $goal"
        )
        return Result.success()
    }

    companion object {
        const val KEY_GOAL = "agent_goal"

        fun scheduleGoalReminder(context: Context, goal: String, delayMinutes: Long = 15L) {
            val data = Data.Builder()
                .putString(KEY_GOAL, goal)
                .build()
            val req = OneTimeWorkRequestBuilder<SkAiAgentWorker>()
                .setInitialDelay(delayMinutes.coerceAtLeast(1L), TimeUnit.MINUTES)
                .setInputData(data)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueue(req)
        }
    }
}
