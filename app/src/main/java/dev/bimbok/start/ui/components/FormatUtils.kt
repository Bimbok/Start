package dev.bimbok.start.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

object FormatUtils {
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMM yy", Locale.getDefault())
    private val monthDayFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    private val monthDayTimeFormatter = DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.getDefault())
    private val fullDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

    fun formatMonthYear(yearMonth: YearMonth): String = yearMonth.format(monthYearFormatter)

    fun showDateTimePicker(
        context: Context,
        initialMillis: Long = System.currentTimeMillis(),
        onPicked: (Long) -> Unit
    ) {
        val zone = ZoneId.systemDefault()
        val current = Instant.ofEpochMilli(initialMillis).atZone(zone).toLocalDateTime()
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                TimePickerDialog(
                    context,
                    { _, hour, minute ->
                        val pickedMillis = LocalDateTime.of(year, month + 1, dayOfMonth, hour, minute)
                            .atZone(zone)
                            .toInstant()
                            .toEpochMilli()
                        onPicked(pickedMillis)
                    },
                    current.hour,
                    current.minute,
                    false
                ).show()
            },
            current.year,
            current.monthValue - 1,
            current.dayOfMonth
        ).show()
    }

    fun formatClock(hour: Int, minute: Int): String =
        String.format(Locale.getDefault(), "%02d:%02d", hour, minute)

    fun formatCountdown(totalSeconds: Int): String {
        val mins = totalSeconds / 60
        val secs = totalSeconds % 60
        return String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
    }

    fun last7Days(): List<Pair<Long, String>> {
        val today = LocalDate.now()
        return (6 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val label = date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault())
            date.toEpochDay() to label
        }
    }

    fun formatTime(millis: Long): String {
        val dt = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDateTime()
        return dt.format(timeFormatter)
    }

    fun formatDueDate(millis: Long): String {
        val zone = ZoneId.systemDefault()
        val dt = Instant.ofEpochMilli(millis).atZone(zone).toLocalDateTime()
        val today = LocalDate.now(zone)
        val date = dt.toLocalDate()
        return when (date) {
            today -> "Today ${dt.format(timeFormatter)}"
            today.plusDays(1) -> "Tomorrow ${dt.format(timeFormatter)}"
            else -> dt.format(monthDayTimeFormatter)
        }
    }

    fun formatNoteDate(millis: Long): String {
        val zone = ZoneId.systemDefault()
        val dt = Instant.ofEpochMilli(millis).atZone(zone).toLocalDateTime()
        val today = LocalDate.now(zone)
        val date = dt.toLocalDate()
        return when {
            date == today -> "Today ${dt.format(timeFormatter)}"
            date == today.minusDays(1) -> "Yesterday"
            date.year == today.year -> dt.format(monthDayFormatter)
            else -> dt.format(fullDateFormatter)
        }
    }

    fun countWords(text: String): Int {
        var count = 0
        var inWord = false
        for (ch in text) {
            if (ch.isWhitespace()) {
                inWord = false
            } else if (!inWord) {
                inWord = true
                count++
            }
        }
        return count
    }

    fun parseChecklistLine(line: String): Pair<Boolean, String>? = when {
        line.startsWith("- [ ] ") -> false to line.drop(6)
        line.startsWith("- [] ") -> false to line.drop(5)
        line.startsWith("- [x] ", ignoreCase = true) -> true to line.drop(6)
        else -> null
    }

    fun toggleChecklistAtLine(content: String, targetIndex: Int): String =
        content.split('\n').mapIndexed { index, line ->
            if (index != targetIndex) {
                line
            } else {
                when {
                    line.startsWith("- [ ] ") -> "- [x] " + line.drop(6)
                    line.startsWith("- [] ") -> "- [x] " + line.drop(5)
                    line.startsWith("- [x] ", ignoreCase = true) -> "- [ ] " + line.drop(6)
                    else -> line
                }
            }
        }.joinToString("\n")
}
