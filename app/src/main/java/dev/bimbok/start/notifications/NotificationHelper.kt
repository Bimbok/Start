package dev.bimbok.start.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import dev.bimbok.start.MainActivity
import dev.bimbok.start.R
import dev.bimbok.start.data.local.entities.Task
import dev.bimbok.start.notifications.receiver.ReminderReceiver
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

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

    fun scheduleMorningDigest(hour: Int, minute: Int) {
        val zone = ZoneId.systemDefault()
        val now = LocalDateTime.now(zone)
        var target = LocalDateTime.of(LocalDate.now(zone), LocalTime.of(hour, minute))
        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        val triggerMillis = target.atZone(zone).toInstant().toEpochMilli()
        scheduleAt(triggerMillis, digestPendingIntent())
    }

    fun cancelMorningDigest() {
        alarmManager.cancel(digestPendingIntent())
    }

    fun showSimpleNotification(
        notificationId: Int,
        title: String,
        body: String
    ) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Task Reminders", NotificationManager.IMPORTANCE_HIGH)
        )
        val openAppIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(openAppIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        manager.notify(notificationId, notification)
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

    private fun digestPendingIntent(): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_MORNING_DIGEST
        }
        return PendingIntent.getBroadcast(
            context,
            DIGEST_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val CHANNEL_ID = "task_reminders"
        private const val SNOOZE_REQUEST_OFFSET = 500_000
        private const val DIGEST_REQUEST_CODE = 900_001
    }
}
