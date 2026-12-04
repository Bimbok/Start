package dev.bimbok.start.data.local.models

import dev.bimbok.start.data.local.entities.RepeatInterval
import dev.bimbok.start.data.local.entities.Task
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object RepeatSchedule {

    const val WEEKDAYS_MASK = 0b0011111 // Mon..Fri

    fun dayBit(day: DayOfWeek): Int = 1 shl (day.value - 1)

    fun isDayEnabled(day: DayOfWeek, mask: Int): Boolean = (mask and dayBit(day)) != 0

    fun toggleDay(mask: Int, day: DayOfWeek): Int = mask xor dayBit(day)

    fun formatSummary(interval: RepeatInterval, mask: Int): String {
        if (interval != RepeatInterval.CUSTOM || mask == 0) return interval.label
        val shortNames = DayOfWeek.entries
            .filter { isDayEnabled(it, mask) }
            .joinToString(" ") { dayShortLabel(it) }
        return if (shortNames.isEmpty()) interval.label else shortNames
    }

    fun dayShortLabel(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "M"
        DayOfWeek.TUESDAY -> "T"
        DayOfWeek.WEDNESDAY -> "W"
        DayOfWeek.THURSDAY -> "Th"
        DayOfWeek.FRIDAY -> "F"
        DayOfWeek.SATURDAY -> "S"
        DayOfWeek.SUNDAY -> "Su"
    }

    fun epochDay(millis: Long): Long =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

    fun startOfDay(millis: Long): Long {
        val zone = ZoneId.systemDefault()
        return Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
            .atStartOfDay(zone).toInstant().toEpochMilli()
    }

    fun endOfDay(millis: Long): Long {
        val zone = ZoneId.systemDefault()
        return Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
            .plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
    }

    fun isScheduledOnDay(date: LocalDate, interval: RepeatInterval, mask: Int): Boolean = when (interval) {
        RepeatInterval.NONE -> false
        RepeatInterval.DAILY -> true
        RepeatInterval.WEEKDAYS -> isDayEnabled(date.dayOfWeek, WEEKDAYS_MASK)
        RepeatInterval.WEEKLY -> true
        RepeatInterval.MONTHLY -> true
        RepeatInterval.CUSTOM -> mask == 0 || isDayEnabled(date.dayOfWeek, mask)
    }

    fun isForToday(task: Task, today: LocalDate, endOfToday: Long): Boolean {
        if (task.dueDate != null) {
            if (task.dueDate <= endOfToday) return true
            return task.isCompleted && epochDay(task.updatedAt) == today.toEpochDay()
        }
        return task.repeatInterval != RepeatInterval.NONE &&
            isScheduledOnDay(today, task.repeatInterval, task.repeatDaysMask)
    }

    fun shouldResetForNewPeriod(task: Task, now: Long = System.currentTimeMillis()): Boolean {
        if (!task.isCompleted || task.repeatInterval == RepeatInterval.NONE) return false
        val zone = ZoneId.systemDefault()
        val completedDate = Instant.ofEpochMilli(task.updatedAt).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        if (!today.isAfter(completedDate)) return false

        return when (task.repeatInterval) {
            RepeatInterval.NONE -> false
            RepeatInterval.DAILY -> true
            RepeatInterval.WEEKDAYS, RepeatInterval.CUSTOM ->
                isScheduledOnDay(today, task.repeatInterval, task.repeatDaysMask)
            RepeatInterval.WEEKLY -> !today.isBefore(completedDate.plusWeeks(1))
            RepeatInterval.MONTHLY -> !today.isBefore(completedDate.plusMonths(1))
        }
    }

    fun isStreakBroken(task: Task, now: Long = System.currentTimeMillis()): Boolean {
        if (task.repeatInterval == RepeatInterval.NONE || task.streak <= 0 || task.lastCompletedDay <= 0L) {
            return false
        }
        val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
        val lastDate = LocalDate.ofEpochDay(task.lastCompletedDay)
        if (!today.isAfter(lastDate)) return false

        return when (task.repeatInterval) {
            RepeatInterval.NONE -> false
            RepeatInterval.DAILY -> today.toEpochDay() - task.lastCompletedDay > 1L
            RepeatInterval.WEEKDAYS, RepeatInterval.CUSTOM -> {
                var check = lastDate.plusDays(1)
                while (check.isBefore(today)) {
                    if (isScheduledOnDay(check, task.repeatInterval, task.repeatDaysMask)) {
                        return true
                    }
                    check = check.plusDays(1)
                }
                false
            }
            RepeatInterval.WEEKLY -> today.toEpochDay() - task.lastCompletedDay > 7L
            RepeatInterval.MONTHLY -> today.isAfter(lastDate.plusMonths(1))
        }
    }

    fun applyCompletion(task: Task, now: Long = System.currentTimeMillis()): Task {
        val nextDue = task.dueDate?.let { due ->
            if (task.repeatInterval != RepeatInterval.NONE) {
                nextOccurrence(due, task.repeatInterval, task.repeatDaysMask, endOfDay(now))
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
            task.lastCompletedDay > 0L && !isStreakBroken(task, now) -> task.streak + 1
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
        repeatDaysMask: Int = 0,
        afterMillis: Long
    ): Long {
        if (interval == RepeatInterval.NONE) return dueDate
        val zone = ZoneId.systemDefault()
        var dt = Instant.ofEpochMilli(dueDate).atZone(zone).toLocalDateTime()
        val afterDt = Instant.ofEpochMilli(afterMillis).atZone(zone).toLocalDateTime()

        when (interval) {
            RepeatInterval.DAILY -> {
                while (!dt.isAfter(afterDt)) dt = dt.plusDays(1)
            }
            RepeatInterval.WEEKLY -> {
                while (!dt.isAfter(afterDt)) dt = dt.plusWeeks(1)
            }
            RepeatInterval.MONTHLY -> {
                while (!dt.isAfter(afterDt)) dt = dt.plusMonths(1)
            }
            RepeatInterval.WEEKDAYS, RepeatInterval.CUSTOM -> {
                while (!dt.isAfter(afterDt) || !isScheduledOnDay(dt.toLocalDate(), interval, repeatDaysMask)) {
                    dt = dt.plusDays(1)
                }
            }
            RepeatInterval.NONE -> Unit
        }
        return dt.atZone(zone).toInstant().toEpochMilli()
    }

    fun currentPeriodDueDate(
        dueDate: Long,
        interval: RepeatInterval,
        repeatDaysMask: Int = 0,
        now: Long = System.currentTimeMillis()
    ): Long {
        if (interval == RepeatInterval.NONE) return dueDate
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        var dt = Instant.ofEpochMilli(dueDate).atZone(zone).toLocalDateTime()

        when (interval) {
            RepeatInterval.DAILY -> while (dt.toLocalDate().isBefore(today)) dt = dt.plusDays(1)
            RepeatInterval.WEEKLY -> while (dt.toLocalDate().isBefore(today)) dt = dt.plusWeeks(1)
            RepeatInterval.MONTHLY -> while (dt.toLocalDate().isBefore(today)) dt = dt.plusMonths(1)
            RepeatInterval.WEEKDAYS, RepeatInterval.CUSTOM -> {
                while (dt.toLocalDate().isBefore(today) || !isScheduledOnDay(dt.toLocalDate(), interval, repeatDaysMask)) {
                    dt = dt.plusDays(1)
                }
            }
            RepeatInterval.NONE -> Unit
        }
        return dt.atZone(zone).toInstant().toEpochMilli()
    }

    fun todayAtSameTimeIfFuture(
        dueDate: Long,
        now: Long = System.currentTimeMillis()
    ): Long {
        val zone = ZoneId.systemDefault()
        val srcTime = Instant.ofEpochMilli(dueDate).atZone(zone).toLocalTime()
        val todayAtTime = LocalDateTime.of(
            Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),
            srcTime
        ).atZone(zone).toInstant().toEpochMilli()
        return if (todayAtTime > now && todayAtTime < dueDate) todayAtTime else dueDate
    }

    fun postponeToTomorrow(
        dueDate: Long?,
        now: Long = System.currentTimeMillis()
    ): Long {
        val zone = ZoneId.systemDefault()
        val tomorrow = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1)
        val time = dueDate?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalTime() }
            ?: java.time.LocalTime.of(9, 0)
        val targetDate = if (dueDate != null) {
            val existingDate = Instant.ofEpochMilli(dueDate).atZone(zone).toLocalDate()
            if (existingDate.isAfter(tomorrow.minusDays(1))) existingDate.plusDays(1) else tomorrow
        } else {
            tomorrow
        }
        return LocalDateTime.of(targetDate, time).atZone(zone).toInstant().toEpochMilli()
    }
}
