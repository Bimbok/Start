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

        scheduleAt(
            dueDate = dueDate,
            pendingIntent = reminderPendingIntent(
                requestCode = task.id.toInt(),
                taskId = task.id,
                title = task.title,
                description = task.description
            )
        )
    }

    fun scheduleSnoozeReminder(
        taskId: Long,
        title: String,
        description: String,
        triggerAtMillis: Long
    ) {
        scheduleAt(
            dueDate = triggerAtMillis,
            pendingIntent = reminderPendingIntent(
                requestCode = taskId.toInt() + SNOOZE_REQUEST_OFFSET,
                taskId = taskId,
                title = title,
                description = description
            )
        )
    }

    fun cancelTaskReminder(taskId: Long) {
        alarmManager.cancel(reminderPendingIntent(requestCode = taskId.toInt(), taskId = taskId))
        alarmManager.cancel(reminderPendingIntent(requestCode = taskId.toInt() + SNOOZE_REQUEST_OFFSET, taskId = taskId))
    }

    private fun scheduleAt(dueDate: Long, pendingIntent: PendingIntent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, dueDate, pendingIntent)
            return
        }
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, dueDate, pendingIntent)
    }

    private fun reminderPendingIntent(
        requestCode: Int,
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
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        private const val SNOOZE_REQUEST_OFFSET = 500_000
    }
}
