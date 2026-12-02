package dev.bimbok.start.data.local.models

import dev.bimbok.start.data.local.entities.RepeatInterval
import dev.bimbok.start.data.local.entities.Task
import java.util.Calendar

object RepeatSchedule {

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
