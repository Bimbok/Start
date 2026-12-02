package dev.bimbok.start.data.local.models

import dev.bimbok.start.data.local.entities.RepeatInterval
import dev.bimbok.start.data.local.entities.Task
import java.time.Instant
import java.time.ZoneId
import java.util.Calendar

object RepeatSchedule {

    fun epochDay(millis: Long): Long =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

    fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun endOfDay(millis: Long): Long = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis

    fun shouldResetForNewPeriod(task: Task, now: Long = System.currentTimeMillis()): Boolean {
        if (!task.isCompleted || task.repeatInterval == RepeatInterval.NONE) return false
        val completedDay = startOfDay(task.updatedAt)
        val today = startOfDay(now)
        return when (task.repeatInterval) {
            RepeatInterval.NONE -> false
            RepeatInterval.DAILY -> today > completedDay
            RepeatInterval.WEEKLY -> today >= addDays(completedDay, 7)
        }
    }

    fun isStreakBroken(task: Task, now: Long = System.currentTimeMillis()): Boolean {
        if (task.repeatInterval == RepeatInterval.NONE || task.streak <= 0 || task.lastCompletedDay <= 0L) {
            return false
        }
        val today = epochDay(now)
        val gap = today - task.lastCompletedDay
        return when (task.repeatInterval) {
            RepeatInterval.NONE -> false
            RepeatInterval.DAILY -> gap > 1L
            RepeatInterval.WEEKLY -> gap > 7L
        }
    }

    fun applyCompletion(task: Task, now: Long = System.currentTimeMillis()): Task {
        val nextDue = task.dueDate?.let { due ->
            if (task.repeatInterval != RepeatInterval.NONE) {
                nextOccurrence(due, task.repeatInterval, endOfDay(now))
            } else {
                due
            }
        }

        if (task.repeatInterval == RepeatInterval.NONE) {
            return task.copy(isCompleted = true, dueDate = nextDue, updatedAt = now)
        }

        val today = epochDay(now)
        val newStreak = when {
            task.lastCompletedDay == today -> maxOf(1, task.streak)
            task.repeatInterval == RepeatInterval.DAILY && task.lastCompletedDay == today - 1L -> task.streak + 1
            task.repeatInterval == RepeatInterval.WEEKLY && (today - task.lastCompletedDay) in 1L..7L -> task.streak + 1
            else -> 1
        }
        return task.copy(
            isCompleted = true,
            dueDate = nextDue,
            streak = newStreak,
            lastCompletedDay = today,
            updatedAt = now
        )
    }

    fun nextOccurrence(
        dueDate: Long,
        interval: RepeatInterval,
        afterMillis: Long
    ): Long {
        val step = interval.stepDays()
        if (step <= 0) return dueDate
        val cal = Calendar.getInstance().apply { timeInMillis = dueDate }
        while (cal.timeInMillis <= afterMillis) {
            cal.add(Calendar.DAY_OF_YEAR, step)
        }
        return cal.timeInMillis
    }

    fun currentPeriodDueDate(
        dueDate: Long,
        interval: RepeatInterval,
        now: Long = System.currentTimeMillis()
    ): Long {
        val step = interval.stepDays()
        if (step <= 0) return dueDate
        val todayStart = startOfDay(now)
        val cal = Calendar.getInstance().apply { timeInMillis = dueDate }
        while (cal.timeInMillis < todayStart) {
            cal.add(Calendar.DAY_OF_YEAR, step)
        }
        return cal.timeInMillis
    }

    fun todayAtSameTimeIfFuture(
        dueDate: Long,
        now: Long = System.currentTimeMillis()
    ): Long {
        val src = Calendar.getInstance().apply { timeInMillis = dueDate }
        val todayAtTime = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, src.get(Calendar.HOUR_OF_DAY))
            set(Calendar.MINUTE, src.get(Calendar.MINUTE))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return if (todayAtTime > now && todayAtTime < dueDate) todayAtTime else dueDate
    }

    private fun addDays(millis: Long, days: Int): Long = Calendar.getInstance().apply {
        timeInMillis = millis
        add(Calendar.DAY_OF_YEAR, days)
    }.timeInMillis

    private fun RepeatInterval.stepDays(): Int = when (this) {
        RepeatInterval.NONE -> 0
        RepeatInterval.DAILY -> 1
        RepeatInterval.WEEKLY -> 7
    }
}
