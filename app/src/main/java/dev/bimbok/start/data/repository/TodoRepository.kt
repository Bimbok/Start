package dev.bimbok.start.data.repository

import dev.bimbok.start.data.local.dao.TodoDao
import dev.bimbok.start.data.local.dao.TaskWithSubtasks
import dev.bimbok.start.data.local.entities.KhataEntry
import dev.bimbok.start.data.local.entities.Task
import dev.bimbok.start.data.local.entities.SubTask
import dev.bimbok.start.data.local.entities.Note
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TodoRepository @Inject constructor(
    private val todoDao: TodoDao
) {
    val allTasks: Flow<List<TaskWithSubtasks>> = todoDao.getAllTasks()

    fun getTaskById(taskId: Long): Flow<TaskWithSubtasks?> = todoDao.getTaskById(taskId)

    suspend fun insertTask(task: Task) = todoDao.insertTask(task)

    suspend fun updateTask(task: Task) = todoDao.updateTask(task)

    suspend fun setTaskCompleted(taskId: Long, isCompleted: Boolean) =
        todoDao.updateTaskCompletion(taskId, isCompleted)

    suspend fun getTaskEntityById(taskId: Long) = todoDao.getTaskEntityById(taskId)

    suspend fun getRepeatingTasks() = todoDao.getRepeatingTasks()

    suspend fun getActiveTasksDirect() = todoDao.getActiveTasksDirect()

    suspend fun getTasksWithReminders() = todoDao.getTasksWithReminders()

    suspend fun deleteCompletedOneTimeTasks() = todoDao.deleteCompletedOneTimeTasks()

    suspend fun resetSubTasksForTask(taskId: Long) = todoDao.resetSubTasksForTask(taskId)

    suspend fun insertSubTasks(subTasks: List<SubTask>) = todoDao.insertSubTasks(subTasks)

    suspend fun deleteTask(task: Task) = todoDao.deleteTask(task)

    suspend fun insertSubTask(subTask: SubTask) = todoDao.insertSubTask(subTask)

    suspend fun updateSubTask(subTask: SubTask) = todoDao.updateSubTask(subTask)

    suspend fun deleteSubTask(subTask: SubTask) = todoDao.deleteSubTask(subTask)

    // Notes
    val allNotes: Flow<List<Note>> = todoDao.getAllNotes()
    
    suspend fun insertNote(note: Note) = todoDao.insertNote(note)
    
    suspend fun updateNote(note: Note) = todoDao.updateNote(note)
    
    suspend fun deleteNote(note: Note) = todoDao.deleteNote(note)

    suspend fun deleteAllData() {
        todoDao.deleteAllTasks()
        todoDao.deleteAllNotes()
        todoDao.deleteAllKhataEntries()
    }

    suspend fun getAllTasksDirect() = todoDao.getAllTasksDirect()
    suspend fun getAllNotesDirect() = todoDao.getAllNotesDirect()
    suspend fun getAllSubTasksDirect() = todoDao.getAllSubTasksDirect()
    suspend fun getAllKhataEntriesDirect() = todoDao.getAllKhataEntriesDirect()

    val allKhataEntries: Flow<List<KhataEntry>> = todoDao.getAllKhataEntries()

    suspend fun insertKhataEntry(entry: KhataEntry) = todoDao.insertKhataEntry(entry)

    suspend fun insertKhataEntries(entries: List<KhataEntry>) = todoDao.insertKhataEntries(entries)

    suspend fun updateKhataEntry(entry: KhataEntry) = todoDao.updateKhataEntry(entry)

    suspend fun deleteKhataEntry(entry: KhataEntry) = todoDao.deleteKhataEntry(entry)

    suspend fun restoreData(
        tasks: List<Task>,
        notes: List<Note>,
        subTasks: List<SubTask>,
        khataEntries: List<KhataEntry> = emptyList()
    ) {
        todoDao.deleteAllTasks()
        todoDao.deleteAllNotes()
        todoDao.deleteAllKhataEntries()
        todoDao.insertTasks(tasks)
        todoDao.insertNotes(notes)
        todoDao.insertSubTasks(subTasks)
        todoDao.insertKhataEntries(khataEntries)
    }
}
