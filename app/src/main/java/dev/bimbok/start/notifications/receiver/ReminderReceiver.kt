package dev.bimbok.start.notifications.receiver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.bimbok.start.MainActivity
import dev.bimbok.start.R
import dev.bimbok.start.data.local.entities.RepeatInterval
import dev.bimbok.start.data.local.models.RepeatSchedule
import dev.bimbok.start.data.preferences.SettingsManager
import dev.bimbok.start.data.repository.TodoRepository
import dev.bimbok.start.notifications.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface ReceiverEntryPoint {
        fun repository(): TodoRepository
        fun settingsManager(): SettingsManager
        fun notificationHelper(): NotificationHelper
    }

    override fun onReceive(context: Context, intent: Intent) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            ReceiverEntryPoint::class.java
        )
        val taskId = intent.getLongExtra("taskId", -1L)
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repository = entryPoint.repository()
                val settingsManager = entryPoint.settingsManager()
                val notificationHelper = entryPoint.notificationHelper()

                when (intent.action) {
                    Intent.ACTION_BOOT_COMPLETED -> {
                        val now = System.currentTimeMillis()
                        val todayStart = RepeatSchedule.startOfDay(now)
                        repository.getTasksWithReminders().forEach { task ->
                            val due = task.dueDate ?: return@forEach
                            val adjustedDue = if (task.repeatInterval != RepeatInterval.NONE && due < todayStart) {
                                RepeatSchedule.currentPeriodDueDate(due, task.repeatInterval, task.repeatDaysMask, now)
                            } else {
                                due
                            }
                            if (adjustedDue != due) {
                                repository.updateTask(task.copy(dueDate = adjustedDue))
                            }
                            if (adjustedDue > now) {
                                notificationHelper.scheduleTaskReminder(
                                    task.copy(dueDate = adjustedDue, isCompleted = false)
                                )
                            }
                        }
                        if (settingsManager.isDigestEnabled()) {
                            notificationHelper.scheduleMorningDigest(
                                settingsManager.digestHour.value,
                                settingsManager.digestMinute.value
                            )
                        }
                        return@launch
                    }

                    ACTION_MORNING_DIGEST -> {
                        if (!settingsManager.isDigestEnabled()) return@launch
                        if (settingsManager.isNotificationsEnabled()) {
                            val active = repository.getActiveTasksDirect()
                            if (active.isNotEmpty()) {
                                val topTitles = active
                                    .sortedByDescending { it.priority.ordinal }
                                    .take(3)
                                    .joinToString(" · ") { it.title }
                                val countLabel = if (active.size == 1) "1 active task" else "${active.size} active tasks"
                                notificationHelper.showSimpleNotification(
                                    notificationId = DIGEST_NOTIFICATION_ID,
                                    title = "Today's Plan: $countLabel",
                                    body = topTitles
                                )
                            }
                        }
                        notificationHelper.scheduleMorningDigest(
                            settingsManager.digestHour.value,
                            settingsManager.digestMinute.value
                        )
                        return@launch
                    }

                    ACTION_MARK_DONE -> {
                        if (taskId <= 0L) return@launch
                        cancelNotification(context, taskId)
                        val now = System.currentTimeMillis()
                        val task = repository.getTaskEntityById(taskId)
                        if (task != null) {
                            val completed = RepeatSchedule.applyCompletion(task, now)
                            repository.updateTask(completed)
                            settingsManager.recordCompletion(RepeatSchedule.epochDay(now))
                            if (task.repeatInterval != RepeatInterval.NONE && completed.dueDate != null) {
                                notificationHelper.scheduleTaskReminder(completed.copy(isCompleted = false))
                            }
                        } else {
                            repository.setTaskCompleted(taskId, true)
                        }
                        return@launch
                    }

                    ACTION_SNOOZE -> {
                        if (taskId <= 0L) return@launch
                        cancelNotification(context, taskId)
                        val task = repository.getTaskEntityById(taskId)
                        val title = task?.title ?: intent.getStringExtra("title") ?: "Task Reminder"
                        val description = (task?.description ?: intent.getStringExtra("description")).orEmpty()
                        notificationHelper.scheduleSnoozeReminder(
                            taskId = taskId,
                            title = title,
                            description = description,
                            triggerAtMillis = System.currentTimeMillis() + SNOOZE_MILLIS
                        )
                        return@launch
                    }
                }

                val task = if (taskId > 0L) repository.getTaskEntityById(taskId) else null
                if (task != null && task.isCompleted) return@launch

                if (settingsManager.isNotificationsEnabled()) {
                    val title = task?.title ?: intent.getStringExtra("title") ?: "Task Reminder"
                    val description = (task?.description ?: intent.getStringExtra("description"))
                        .orEmpty()
                        .ifBlank { "You have a task to start!" }
                    showTaskNotification(context, taskId, title, description)
                }

                if (task != null && task.repeatInterval != RepeatInterval.NONE && task.dueDate != null) {
                    val nextDue = RepeatSchedule.nextOccurrence(
                        dueDate = task.dueDate,
                        interval = task.repeatInterval,
                        repeatDaysMask = task.repeatDaysMask,
                        afterMillis = System.currentTimeMillis()
                    )
                    val updated = task.copy(dueDate = nextDue)
                    repository.updateTask(updated)
                    notificationHelper.scheduleTaskReminder(updated)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun cancelNotification(context: Context, taskId: Long) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(taskId.toInt())
    }

    private fun showTaskNotification(
        context: Context,
        taskId: Long,
        title: String,
        description: String
    ) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        notificationManager.createNotificationChannel(
            NotificationChannel(
                NotificationHelper.CHANNEL_ID,
                "Task Reminders",
                NotificationManager.IMPORTANCE_HIGH
            )
        )

        val openAppIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, NotificationHelper.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(description)
            .setContentIntent(openAppIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)

        if (taskId > 0L) {
            val doneIntent = PendingIntent.getBroadcast(
                context,
                taskId.toInt() + 100_000,
                Intent(context, ReminderReceiver::class.java).apply {
                    action = ACTION_MARK_DONE
                    putExtra("taskId", taskId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val snoozeIntent = PendingIntent.getBroadcast(
                context,
                taskId.toInt() + 200_000,
                Intent(context, ReminderReceiver::class.java).apply {
                    action = ACTION_SNOOZE
                    putExtra("taskId", taskId)
                    putExtra("title", title)
                    putExtra("description", description)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Mark Done", doneIntent)
            builder.addAction(0, "Snooze 30m", snoozeIntent)
        }

        val notificationId = if (taskId > 0L) taskId.toInt() else System.currentTimeMillis().toInt()
        notificationManager.notify(notificationId, builder.build())
    }

    companion object {
        private const val SNOOZE_MILLIS = 30 * 60 * 1000L
        private const val DIGEST_NOTIFICATION_ID = 900_003
        const val ACTION_MARK_DONE = "dev.bimbok.start.ACTION_MARK_DONE"
        const val ACTION_SNOOZE = "dev.bimbok.start.ACTION_SNOOZE"
        const val ACTION_MORNING_DIGEST = "dev.bimbok.start.ACTION_MORNING_DIGEST"
    }
}
