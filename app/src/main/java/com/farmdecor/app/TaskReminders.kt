package com.farmdecor.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val TASK_REMINDER_PREFIX = "farm_task_reminder_"
private const val TASK_REMINDER_TAG = "farm_task_reminder"
private const val TASK_REMINDER_CHANNEL = "farm_task_reminders"
private const val TASK_ID_INPUT = "task_id"
private const val TASK_REMINDER_STATE = "task_reminder_state"

class TaskReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        return try {
        val ctx = applicationContext
        val taskId = inputData.getLong(TASK_ID_INPUT, -1L)
        if (taskId <= 0L) return Result.success()

        val task = FarmDb.get(ctx).dao().taskOnce(taskId)
        val manager = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notificationTag = "farm_task_$taskId"
        if (task == null || task.completed || !task.reminderEnabled) {
            manager.cancel(notificationTag, 0)
            return Result.success()
        }

        val now = System.currentTimeMillis()
        if (task.dueDate > now) {
            scheduleTaskReminder(ctx, task)
            return Result.success()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(NotificationChannel(TASK_REMINDER_CHANNEL, "Farm task reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Notifications when scheduled farm tasks are due"
            })
        }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return Result.success()
        }

        val prefs = ctx.getSharedPreferences(TASK_REMINDER_STATE, Context.MODE_PRIVATE)
        val key = "${task.id}_${task.dueDate}"
        if (!prefs.getBoolean(key, false)) {
            val date = SimpleDateFormat("EEE, d MMM · HH:mm", Locale.getDefault()).format(Date(task.dueDate))
            val notification = NotificationCompat.Builder(ctx, TASK_REMINDER_CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle("Farm task due: ${task.title}")
                .setContentText("${task.category} · $date")
                .setStyle(NotificationCompat.BigTextStyle().bigText("${task.title}\n${task.category} · $date"))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(openTaskIntent(ctx, task.id))
                .build()
            manager.notify(notificationTag, 0, notification)
            prefs.edit().putBoolean(key, true).apply()
        }
        Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

/**
 * Rebuild all pending task reminders from the database. This also removes obsolete
 * periodic work and cancels notifications for tasks that were completed, deleted,
 * rescheduled or switched off.
 */
suspend fun refreshTaskReminders(context: Context) {
    val ctx = context.applicationContext
    val work = WorkManager.getInstance(ctx)
    work.cancelUniqueWork("farmdecor_task_reminders")
    val manager = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val now = System.currentTimeMillis()
    val tasks = FarmDb.get(ctx).dao().tasksOnce()
    val activeTasksById = tasks.filter { !it.completed && it.reminderEnabled }.associateBy { it.id }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        manager.activeNotifications.filter { notification ->
            val taskId = notification.tag?.removePrefix("farm_task_")?.toLongOrNull()
            val task = taskId?.let(activeTasksById::get)
            notification.tag?.startsWith("farm_task_") == true && (task == null || task.dueDate > now)
        }.forEach { manager.cancel(it.tag, it.id) }
    }
    val prefs = ctx.getSharedPreferences(TASK_REMINDER_STATE, Context.MODE_PRIVATE)
    val activeKeys = tasks.filter { !it.completed && it.reminderEnabled }.mapTo(mutableSetOf()) { "${it.id}_${it.dueDate}" }
    prefs.edit().apply {
        prefs.all.keys.filter { it !in activeKeys }.forEach(::remove)
    }.apply()

    tasks.filter { !it.completed && it.reminderEnabled && it.dueDate >= now - TimeUnit.HOURS.toMillis(24) }
        .forEach { scheduleTaskReminder(ctx, it) }
    tasks.filter { it.completed || !it.reminderEnabled }.forEach { cancelTaskReminder(ctx, it.id) }
}

fun cancelTaskReminder(context: Context, taskId: Long) {
    if (taskId <= 0L) return
    WorkManager.getInstance(context).cancelUniqueWork(TASK_REMINDER_PREFIX + taskId)
    (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel("farm_task_$taskId", 0)
}

private fun scheduleTaskReminder(context: Context, task: FarmTask) {
    if (task.id <= 0L || task.completed || !task.reminderEnabled) return
    val delay = (task.dueDate - System.currentTimeMillis()).coerceAtLeast(0L)
    val request = OneTimeWorkRequestBuilder<TaskReminderWorker>()
        .setInputData(Data.Builder().putLong(TASK_ID_INPUT, task.id).build())
        .setInitialDelay(delay, TimeUnit.MILLISECONDS)
        .addTag(TASK_REMINDER_TAG)
        .build()
    WorkManager.getInstance(context).enqueueUniqueWork(
        TASK_REMINDER_PREFIX + task.id,
        androidx.work.ExistingWorkPolicy.REPLACE,
        request
    )
}

const val EXTRA_OPEN_TASK_ID = "open_task_id"

/** Tapping a reminder opens Farm Decor. A unique URI prevents PendingIntent collisions between task IDs. */
fun openTaskIntent(ctx: Context, taskId: Long): PendingIntent {
    val intent = Intent(ctx, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        data = Uri.parse("farmdecor://task/$taskId")
        putExtra(EXTRA_OPEN_TASK_ID, taskId)
    }
    return PendingIntent.getActivity(ctx, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}
