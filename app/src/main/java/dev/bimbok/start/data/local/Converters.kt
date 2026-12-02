package dev.bimbok.start.data.local

import androidx.room.TypeConverter
import dev.bimbok.start.data.local.entities.KhataDirection
import dev.bimbok.start.data.local.entities.Priority
import dev.bimbok.start.data.local.entities.RepeatInterval

class Converters {
    @TypeConverter
    fun fromPriority(priority: Priority): String = priority.name

    @TypeConverter
    fun toPriority(priority: String): Priority =
        runCatching { Priority.valueOf(priority) }.getOrDefault(Priority.MEDIUM)

    @TypeConverter
    fun fromRepeatInterval(interval: RepeatInterval): String = interval.name

    @TypeConverter
    fun toRepeatInterval(interval: String): RepeatInterval =
        runCatching { RepeatInterval.valueOf(interval) }.getOrDefault(RepeatInterval.NONE)

    @TypeConverter
    fun fromKhataDirection(direction: KhataDirection): String = direction.name

    @TypeConverter
    fun toKhataDirection(direction: String): KhataDirection =
        runCatching { KhataDirection.valueOf(direction) }.getOrDefault(KhataDirection.OUT)
}
