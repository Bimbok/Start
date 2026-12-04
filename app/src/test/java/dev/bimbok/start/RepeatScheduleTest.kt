package dev.bimbok.start

import dev.bimbok.start.data.local.entities.RepeatInterval
import dev.bimbok.start.data.local.entities.Task
import dev.bimbok.start.data.local.models.RepeatSchedule
import dev.bimbok.start.ui.components.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.util.Calendar

class RepeatScheduleTest {

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 9, minute: Int = 0): Long =
        Calendar.getInstance().apply {
            set(year, month - 1, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun dailyTask_resetsOnNextDay_butNotSameDay() {
        val completedYesterday = Task(
            id = 1,
            title = "Solve 2-3 coding questions",
            repeatInterval = RepeatInterval.DAILY,
            isCompleted = true,
            updatedAt = millis(2026, 12, 1, 22, 0)
        )
        val todayMorning = millis(2026, 12, 2, 8, 0)
        assertTrue(RepeatSchedule.shouldResetForNewPeriod(completedYesterday, todayMorning))

        val completedToday = completedYesterday.copy(updatedAt = millis(2026, 12, 2, 9, 30))
        val todayNight = millis(2026, 12, 2, 23, 0)
        assertFalse(RepeatSchedule.shouldResetForNewPeriod(completedToday, todayNight))
    }

    @Test
    fun weeklyTask_resetsOnlyAfterSevenDays() {
        val completed = Task(
            id = 2,
            title = "Weekly review",
            repeatInterval = RepeatInterval.WEEKLY,
            isCompleted = true,
            updatedAt = millis(2026, 12, 1, 10, 0)
        )
        assertFalse(RepeatSchedule.shouldResetForNewPeriod(completed, millis(2026, 12, 5, 10, 0)))
        assertTrue(RepeatSchedule.shouldResetForNewPeriod(completed, millis(2026, 12, 8, 8, 0)))
    }

    @Test
    fun nextOccurrence_advancesToTomorrowAtSameTime() {
        val todayNinePm = millis(2026, 12, 2, 21, 0)
        val endOfToday = RepeatSchedule.endOfDay(millis(2026, 12, 2, 10, 0))
        val next = RepeatSchedule.nextOccurrence(todayNinePm, RepeatInterval.DAILY, afterMillis = endOfToday)
        assertEquals(millis(2026, 12, 3, 21, 0), next)
    }

    @Test
    fun currentPeriodDueDate_catchesUpMissedDaysToToday() {
        val threeDaysAgoNinePm = millis(2026, 11, 29, 21, 0)
        val nowMorning = millis(2026, 12, 2, 9, 0)
        val caughtUp = RepeatSchedule.currentPeriodDueDate(threeDaysAgoNinePm, RepeatInterval.DAILY, now = nowMorning)
        assertEquals(millis(2026, 12, 2, 21, 0), caughtUp)
    }

    @Test
    fun todayAtSameTimeIfFuture_restoresTodayReminderWhenUncheckedEarly() {
        val tomorrowNinePm = millis(2026, 12, 3, 21, 0)
        val todayMorning = millis(2026, 12, 2, 10, 0)
        val restored = RepeatSchedule.todayAtSameTimeIfFuture(tomorrowNinePm, todayMorning)
        assertEquals(millis(2026, 12, 2, 21, 0), restored)
    }

    @Test
    fun countWords_handlesWhitespaceWithoutRegex() {
        assertEquals(0, FormatUtils.countWords("   \n\t "))
        assertEquals(1, FormatUtils.countWords("hello"))
        assertEquals(4, FormatUtils.countWords("  solve   two\ncoding\tproblems  "))
    }

    @Test
    fun applyCompletion_incrementsStreakConsecutivelyAndAvoidsSameDayDoubleCount() {
        val day1 = RepeatSchedule.epochDay(millis(2026, 12, 1, 10, 0))
        val task = Task(
            id = 5,
            title = "Daily CP",
            repeatInterval = RepeatInterval.DAILY,
            streak = 3,
            lastCompletedDay = day1,
            dueDate = millis(2026, 12, 2, 21, 0)
        )
        val day2Now = millis(2026, 12, 2, 11, 0)
        val completedDay2 = RepeatSchedule.applyCompletion(task, day2Now)
        assertEquals(4, completedDay2.streak)
        assertEquals(RepeatSchedule.epochDay(day2Now), completedDay2.lastCompletedDay)

        // Toggling again later on the same day keeps streak at 4
        val laterDay2 = RepeatSchedule.applyCompletion(completedDay2.copy(isCompleted = false), millis(2026, 12, 2, 18, 0))
        assertEquals(4, laterDay2.streak)

        // Missing a day breaks streak
        assertTrue(RepeatSchedule.isStreakBroken(completedDay2, millis(2026, 12, 4, 8, 0)))
        assertFalse(RepeatSchedule.isStreakBroken(completedDay2, millis(2026, 12, 3, 8, 0)))
    }

    @Test
    fun checklistParser_parsesAndTogglesLines() {
        assertEquals(false to "first", FormatUtils.parseChecklistLine("- [ ] first"))
        assertEquals(false to "first", FormatUtils.parseChecklistLine("- [] first"))
        assertEquals(true to "second", FormatUtils.parseChecklistLine("- [x] second"))
        assertEquals(null, FormatUtils.parseChecklistLine("plain note line"))

        val toggled = FormatUtils.toggleChecklistAtLine("- [ ] first\n- [x] second", 0)
        assertEquals("- [x] first\n- [x] second", toggled)
    }

    @Test
    fun weekdaysAndCustomMask_preserveWeekendStreaksAndSkipOffDays() {
        // 2026-12-04 is Friday, 2026-12-07 is Monday
        val friday = millis(2026, 12, 4, 18, 0)
        val monday = millis(2026, 12, 7, 9, 0)
        val weekdayTask = Task(
            id = 10,
            title = "Standup",
            repeatInterval = RepeatInterval.WEEKDAYS,
            streak = 5,
            lastCompletedDay = RepeatSchedule.epochDay(friday),
            isCompleted = true,
            updatedAt = friday
        )

        assertFalse(RepeatSchedule.isStreakBroken(weekdayTask, monday))
        assertTrue(RepeatSchedule.shouldResetForNewPeriod(weekdayTask, monday))
        // Saturday should not reset a WEEKDAYS task
        assertFalse(RepeatSchedule.shouldResetForNewPeriod(weekdayTask, millis(2026, 12, 5, 9, 0)))

        // Custom Mon + Wed + Fri mask
        val mwfMask = RepeatSchedule.dayBit(DayOfWeek.MONDAY) or
            RepeatSchedule.dayBit(DayOfWeek.WEDNESDAY) or
            RepeatSchedule.dayBit(DayOfWeek.FRIDAY)
        val nextAfterFriday = RepeatSchedule.nextOccurrence(
            dueDate = friday,
            interval = RepeatInterval.CUSTOM,
            repeatDaysMask = mwfMask,
            afterMillis = RepeatSchedule.endOfDay(friday)
        )
        assertEquals(millis(2026, 12, 7, 18, 0), nextAfterFriday)
        assertEquals("M W F", RepeatSchedule.formatSummary(RepeatInterval.CUSTOM, mwfMask))
    }

    @Test
    fun monthlyAndPostponeAndCountdown_workCorrectly() {
        val jan31 = millis(2026, 1, 31, 9, 0)
        val febNext = RepeatSchedule.nextOccurrence(
            dueDate = jan31,
            interval = RepeatInterval.MONTHLY,
            afterMillis = jan31
        )
        assertEquals(millis(2026, 2, 28, 9, 0), febNext)

        val today = millis(2026, 12, 2, 10, 0)
        assertEquals(millis(2026, 12, 3, 9, 0), RepeatSchedule.postponeToTomorrow(null, today))
        assertEquals("24:31", FormatUtils.formatCountdown(24 * 60 + 31))
    }

    @Test
    fun isForToday_excludesPostponedAndFutureWeeklyTasks() {
        val wednesday = millis(2026, 12, 2, 10, 0)
        val today = java.time.LocalDate.of(2026, 12, 2)
        val endOfToday = RepeatSchedule.endOfDay(wednesday)

        val postponedDaily = Task(
            id = 20,
            title = "Postponed daily",
            repeatInterval = RepeatInterval.DAILY,
            dueDate = millis(2026, 12, 3, 9, 0)
        )
        assertFalse(RepeatSchedule.isForToday(postponedDaily, today, endOfToday))

        val futureWeekly = Task(
            id = 21,
            title = "Weekly review",
            repeatInterval = RepeatInterval.WEEKLY,
            dueDate = millis(2026, 12, 6, 9, 0)
        )
        assertFalse(RepeatSchedule.isForToday(futureWeekly, today, endOfToday))

        val completedTodayDaily = RepeatSchedule.applyCompletion(
            postponedDaily.copy(dueDate = millis(2026, 12, 2, 21, 0)),
            wednesday
        )
        assertTrue(RepeatSchedule.isForToday(completedTodayDaily, today, endOfToday))
    }
}
