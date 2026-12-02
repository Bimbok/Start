package dev.bimbok.start.data.local.dao

import androidx.room.*
import dev.bimbok.start.data.local.entities.*
import kotlinx.coroutines.flow.Flow

data class TaskWithSubtasks(
    @Embedded val task: Task,
    @Relation(
        parentColumn = "id",
        entityColumn = "taskId"
    )
    val subTasks: List<SubTask>
)

@Dao
interface TodoDao {
    @Transaction
    @Query("SELECT * FROM tasks ORDER BY createdAt DESC")
    fun getAllTasks(): Flow<List<TaskWithSubtasks>>

    @Transaction
    @Query("SELECT * FROM tasks WHERE id = :taskId")
    fun getTaskById(taskId: Long): Flow<TaskWithSubtasks?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: Task): Long

    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskEntityById(taskId: Long): Task?

    @Query("SELECT * FROM tasks WHERE isCompleted = 0")
    suspend fun getActiveTasksDirect(): List<Task>

    @Query("SELECT * FROM tasks WHERE dueDate IS NOT NULL AND (isCompleted = 0 OR repeatInterval != 'NONE')")
    suspend fun getTasksWithReminders(): List<Task>

    @Query("DELETE FROM tasks WHERE isCompleted = 1 AND repeatInterval = 'NONE'")
    suspend fun deleteCompletedOneTimeTasks()

    @Query("SELECT * FROM tasks WHERE repeatInterval != 'NONE'")
    suspend fun getRepeatingTasks(): List<Task>

    @Query("UPDATE subtasks SET isCompleted = 0 WHERE taskId = :taskId")
    suspend fun resetSubTasksForTask(taskId: Long)

    @Query("UPDATE tasks SET isCompleted = :isCompleted, updatedAt = :updatedAt WHERE id = :taskId")
    suspend fun updateTaskCompletion(taskId: Long, isCompleted: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Update
    suspend fun updateTask(task: Task)

    @Delete
    suspend fun deleteTask(task: Task)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubTask(subTask: SubTask)

    @Update
    suspend fun updateSubTask(subTask: SubTask)

    @Delete
    suspend fun deleteSubTask(subTask: SubTask)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: Note): Long

    @Update
    suspend fun updateNote(note: Note)

    @Delete
    suspend fun deleteNote(note: Note)

    @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAt DESC")
    fun getAllNotes(): Flow<List<Note>>

    @Query("DELETE FROM tasks")
    suspend fun deleteAllTasks()

    @Query("DELETE FROM notes")
    suspend fun deleteAllNotes()

    @Query("SELECT * FROM tasks")
    suspend fun getAllTasksDirect(): List<Task>

    @Query("SELECT * FROM notes")
    suspend fun getAllNotesDirect(): List<Note>

    @Query("SELECT * FROM subtasks")
    suspend fun getAllSubTasksDirect(): List<SubTask>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<Task>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotes(notes: List<Note>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubTasks(subTasks: List<SubTask>)

    @Query("SELECT * FROM khata_entries ORDER BY timestamp DESC, id DESC")
    fun getAllKhataEntries(): Flow<List<KhataEntry>>

    @Query("SELECT * FROM khata_entries ORDER BY timestamp DESC, id DESC")
    suspend fun getAllKhataEntriesDirect(): List<KhataEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertKhataEntry(entry: KhataEntry): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertKhataEntries(entries: List<KhataEntry>)

    @Update
    suspend fun updateKhataEntry(entry: KhataEntry)

    @Delete
    suspend fun deleteKhataEntry(entry: KhataEntry)

    @Query("DELETE FROM khata_entries")
    suspend fun deleteAllKhataEntries()
}
