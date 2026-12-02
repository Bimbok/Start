package dev.bimbok.start.data.local.models

import dev.bimbok.start.data.local.entities.Note
import dev.bimbok.start.data.local.entities.Priority
import dev.bimbok.start.data.local.entities.RepeatInterval
import dev.bimbok.start.data.local.entities.SubTask
import dev.bimbok.start.data.local.entities.Task
import org.json.JSONArray
import org.json.JSONObject

object BackupJson {

    fun encode(tasks: List<Task>, notes: List<Note>, subTasks: List<SubTask>): String {
        return JSONObject().apply {
            put("tasks", JSONArray().apply {
                tasks.forEach { task ->
                    put(JSONObject().apply {
                        put("id", task.id)
                        put("title", task.title)
                        put("description", task.description)
                        put("priority", task.priority.name)
                        put("dueDate", task.dueDate ?: JSONObject.NULL)
                        put("repeatInterval", task.repeatInterval.name)
                        put("streak", task.streak)
                        put("lastCompletedDay", task.lastCompletedDay)
                        put("isCompleted", task.isCompleted)
                        put("createdAt", task.createdAt)
                        put("updatedAt", task.updatedAt)
                    })
                }
            })
            put("notes", JSONArray().apply {
                notes.forEach { note ->
                    put(JSONObject().apply {
                        put("id", note.id)
                        put("title", note.title)
                        put("content", note.content)
                        put("isPinned", note.isPinned)
                        put("createdAt", note.createdAt)
                        put("updatedAt", note.updatedAt)
                    })
                }
            })
            put("subTasks", JSONArray().apply {
                subTasks.forEach { sub ->
                    put(JSONObject().apply {
                        put("id", sub.id)
                        put("taskId", sub.taskId)
                        put("title", sub.title)
                        put("isCompleted", sub.isCompleted)
                    })
                }
            })
        }.toString()
    }

    fun decode(json: String): Triple<List<Task>, List<Note>, List<SubTask>> {
        val root = JSONObject(json)

        val tasksArray = root.optJSONArray("tasks") ?: JSONArray()
        val tasks = List(tasksArray.length()) { index ->
            val obj = tasksArray.getJSONObject(index)
            val priorityName = obj.optString("priority", Priority.MEDIUM.name)
            val priority = runCatching { Priority.valueOf(priorityName) }.getOrDefault(Priority.MEDIUM)
            val repeatName = obj.optString("repeatInterval", RepeatInterval.NONE.name)
            val repeatInterval = runCatching { RepeatInterval.valueOf(repeatName) }.getOrDefault(RepeatInterval.NONE)
            Task(
                id = obj.getLong("id"),
                title = obj.getString("title"),
                description = obj.optString("description", ""),
                priority = priority,
                dueDate = if (obj.isNull("dueDate")) null else obj.getLong("dueDate"),
                repeatInterval = repeatInterval,
                streak = obj.optInt("streak", 0),
                lastCompletedDay = obj.optLong("lastCompletedDay", 0L),
                isCompleted = obj.optBoolean("isCompleted", false),
                createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
            )
        }

        val notesArray = root.optJSONArray("notes") ?: JSONArray()
        val notes = List(notesArray.length()) { index ->
            val obj = notesArray.getJSONObject(index)
            Note(
                id = obj.getLong("id"),
                title = obj.optString("title", ""),
                content = obj.getString("content"),
                isPinned = obj.optBoolean("isPinned", false),
                createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
            )
        }

        val subTasksArray = root.optJSONArray("subTasks") ?: JSONArray()
        val subTasks = List(subTasksArray.length()) { index ->
            val obj = subTasksArray.getJSONObject(index)
            SubTask(
                id = obj.getLong("id"),
                taskId = obj.getLong("taskId"),
                title = obj.getString("title"),
                isCompleted = obj.optBoolean("isCompleted", false)
            )
        }

        return Triple(tasks, notes, subTasks)
    }
}
