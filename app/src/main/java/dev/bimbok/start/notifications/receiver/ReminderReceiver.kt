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
                val notificationHelper = entryPoint.notificationHelper()

                if (intent.action == ACTION_MARK_DONE && taskId > 0L) {
                    val notificationManager =
                        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    notificationManager.cancel(taskId.toInt())

                    val task = repository.getTaskEntityById(taskId)
                    if (task != null) {
                        val now = System.currentTimeMillis()
                        val nextDue = if (task.repeatInterval != RepeatInterval.NONE && task.dueDate != null) {
                            RepeatSchedule.nextOccurrence(task.dueDate, task.repeatInterval, RepeatSchedule.endOfDay(now))
                        } else {
                            task.dueDate
                        }
                        val updated = task.copy(
                            isCompleted = true,
                            dueDate = nextDue,
                            updatedAt = now
                        )
                        repository.updateTask(updated)
                        if (task.repeatInterval != RepeatInterval.NONE && nextDue != null) {
                            notificationHelper.scheduleTaskReminder(updated.copy(isCompleted = false))
                        }
                    } else {
                        repository.setTaskCompleted(taskId, true)
                    }
                    return@launch
                }

                val task = if (taskId > 0L) repository.getTaskEntityById(taskId) else null
                if (task != null && task.isCompleted) return@launch

                if (entryPoint.settingsManager().isNotificationsEnabled()) {
                    val title = task?.title ?: intent.getStringExtra("title") ?: "Task Reminder"
                    val description = (task?.description ?: intent.getStringExtra("description"))
                        .orEmpty()
                        .ifBlank { "You have a task to start!" }
                    showNotification(context, taskId, title, description)
                }

                // If repeating, advance dueDate to next day/week and schedule the next reminder automatically
                if (task != null && task.repeatInterval != RepeatInterval.NONE && task.dueDate != null) {
                    val now = System.currentTimeMillis()
                    val nextDue = RepeatSchedule.nextOccurrence(task.dueDate, task.repeatInterval, now)
                    val updated = task.copy(dueDate = nextDue)
                    repository.updateTask(updated)
                    notificationHelper.scheduleTaskReminder(updated)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showNotification(
        context: Context,
        taskId: Long,
        title: String,
        description: String
    ) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        notificationManager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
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

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(description)
            .setContentIntent(openAppIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)

        if (taskId > 0L) {
            val donePendingIntent = PendingIntent.getBroadcast(
                context,
                taskId.toInt() + 100_000,
                Intent(context, ReminderReceiver::class.java).apply {
                    action = ACTION_MARK_DONE
                    putExtra("taskId", taskId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Mark Done", donePendingIntent)
        }

        val notificationId = if (taskId > 0L) taskId.toInt() else System.currentTimeMillis().toInt()
        notificationManager.notify(notificationId, builder.build())
    }

    companion object {
        private const val CHANNEL_ID = "task_reminders"
        const val ACTION_MARK_DONE = "dev.bimbok.start.ACTION_MARK_DONE"
    }
}
