package dev.bimbok.start.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import dev.bimbok.start.data.local.entities.Task
import dev.bimbok.start.notifications.receiver.ReminderReceiver

class NotificationHelper(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleTaskReminder(task: Task) {
        val dueDate = task.dueDate ?: return
        if (task.isCompleted || dueDate <= System.currentTimeMillis()) return

        val pendingIntent = reminderPendingIntent(
            taskId = task.id,
            title = task.title,
            description = task.description
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            // Fall back to inexact idle-allowed alarm instead of dropping or throwing from non-Activity context
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, dueDate, pendingIntent)
            return
        }

        alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            dueDate,
            pendingIntent
        )
    }

    fun cancelTaskReminder(taskId: Long) {
        alarmManager.cancel(reminderPendingIntent(taskId = taskId))
    }

    private fun reminderPendingIntent(
        taskId: Long,
        title: String = "",
        description: String = ""
    ): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("taskId", taskId)
            putExtra("title", title)
            putExtra("description", description)
        }
        return PendingIntent.getBroadcast(
            context,
            taskId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
