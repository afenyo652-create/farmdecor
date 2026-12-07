package com.farmdecor.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class TaskReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        return try {
        val ctx = applicationContext
        val manager = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "farm_task_reminders"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(NotificationChannel(channelId, "Farm task reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Reminders for scheduled farm activities"
            })
        }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return Result.success()
        val now = System.currentTimeMillis()
        val earliest = now - TimeUnit.HOURS.toMillis(24)
        val prefs = ctx.getSharedPreferences("task_reminder_state", Context.MODE_PRIVATE)
        val tasks = FarmDb.get(ctx).dao().tasksOnce()
        // Keep only deduplication markers for current, incomplete tasks. This removes
        // stale keys after tasks are deleted, completed or rescheduled.
        val activeReminderKeys = tasks.filter { !it.completed }.mapTo(mutableSetOf()) { "${it.id}_${it.dueDate}" }
        prefs.edit().apply {
            prefs.all.keys.filter { it !in activeReminderKeys }.forEach(::remove)
        }.apply()
        tasks.filter { !it.completed && it.reminderEnabled && it.dueDate in earliest..now }.forEach { task ->
            val key = "${task.id}_${task.dueDate}"
            if (!prefs.getBoolean(key, false)) {
                val day = SimpleDateFormat("EEE, d MMM · HH:mm", Locale.getDefault()).format(Date(task.dueDate))
                val notification = NotificationCompat.Builder(ctx, channelId)
                    .setSmallIcon(R.drawable.ic_launcher)
                    .setContentTitle("Farm task due: ${task.title}")
                    .setContentText("${task.category} · $day")
                    .setStyle(NotificationCompat.BigTextStyle().bigText("${task.title}\n${task.category} · $day"))
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setContentIntent(openTaskIntent(ctx, task.id))
                    .build()
                // A tag preserves the full Long task ID; narrowing it to Int could collide.
                manager.notify("farm_task_${task.id}", 0, notification)
                prefs.edit().putBoolean(key, true).apply()
            }
        }
        Result.success()
        } catch (_: Exception) { Result.retry() }
    }
}

fun scheduleTaskReminders(context: Context) {
    val request = PeriodicWorkRequestBuilder<TaskReminderWorker>(15, TimeUnit.MINUTES).build()
    WorkManager.getInstance(context).enqueueUniquePeriodicWork("farmdecor_task_reminders", ExistingPeriodicWorkPolicy.KEEP, request)
}

const val EXTRA_OPEN_TASK_ID = "open_task_id"

/** Tapping a reminder opens Farm Decor on the reminders list instead of doing nothing. */
fun openTaskIntent(ctx: Context, taskId: Long): PendingIntent {
    val intent = Intent(ctx, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP; putExtra(EXTRA_OPEN_TASK_ID, taskId) }
    return PendingIntent.getActivity(ctx, (taskId % Int.MAX_VALUE).toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}
