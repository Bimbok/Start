package dev.bimbok.start.ui.todo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.bimbok.start.data.local.dao.TaskWithSubtasks
import dev.bimbok.start.data.local.entities.Priority
import dev.bimbok.start.data.local.entities.RepeatInterval
import dev.bimbok.start.data.local.entities.SubTask
import dev.bimbok.start.data.local.entities.Task
import dev.bimbok.start.data.local.models.RepeatSchedule
import dev.bimbok.start.data.repository.TodoRepository
import dev.bimbok.start.notifications.NotificationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class TaskFilter(val label: String) {
    ALL("All"),
    TODAY("Today"),
    ACTIVE("Active"),
    DONE("Done")
}

sealed interface TodoUiState {
    data object Loading : TodoUiState
    data class Success(
        val allTasks: List<TaskWithSubtasks>,
        val activeTasks: List<TaskWithSubtasks>,
        val completedTasks: List<TaskWithSubtasks>,
        val selectedFilter: TaskFilter,
        val searchQuery: String
    ) : TodoUiState
    data class Error(val message: String) : TodoUiState
}

@HiltViewModel
class TodoViewModel @Inject constructor(
    private val repository: TodoRepository,
    private val notificationHelper: NotificationHelper
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(TaskFilter.ALL)
    private val searchQuery = MutableStateFlow("")

    init {
        refreshRepeatingTasks()
    }

    val uiState: StateFlow<TodoUiState> = combine(
        repository.allTasks,
        selectedFilter,
        searchQuery
    ) { tasks, filter, query ->
        val trimmed = query.trim()
        val matchingTasks = if (trimmed.isEmpty()) {
            tasks
        } else {
            tasks.filter { item ->
                item.task.title.contains(trimmed, ignoreCase = true) ||
                    item.task.description.contains(trimmed, ignoreCase = true) ||
                    item.subTasks.any { it.title.contains(trimmed, ignoreCase = true) }
            }
        }

        val sortedActive = matchingTasks
            .filter { !it.task.isCompleted }
            .sortedWith(activeTaskComparator)
        val sortedCompleted = matchingTasks
            .filter { it.task.isCompleted }
            .sortedByDescending { it.task.updatedAt }

        val endOfToday = RepeatSchedule.endOfDay(System.currentTimeMillis())
        val (visibleActive, visibleCompleted) = when (filter) {
            TaskFilter.ALL -> sortedActive to sortedCompleted
            TaskFilter.TODAY -> {
                sortedActive.filter {
                    it.task.repeatInterval == RepeatInterval.DAILY ||
                        (it.task.dueDate != null && it.task.dueDate <= endOfToday)
                } to sortedCompleted.filter {
                    it.task.repeatInterval == RepeatInterval.DAILY ||
                        (it.task.dueDate != null && it.task.dueDate <= endOfToday)
                }
            }
            TaskFilter.ACTIVE -> sortedActive to emptyList()
            TaskFilter.DONE -> emptyList<TaskWithSubtasks>() to sortedCompleted
        }

        TodoUiState.Success(
            allTasks = tasks,
            activeTasks = visibleActive,
            completedTasks = visibleCompleted,
            selectedFilter = filter,
            searchQuery = query
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TodoUiState.Loading
    )

    fun refreshRepeatingTasks() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val todayStart = RepeatSchedule.startOfDay(now)
            repository.getRepeatingTasks().forEach { task ->
                val brokenStreak = if (RepeatSchedule.isStreakBroken(task, now)) 0 else task.streak
                if (RepeatSchedule.shouldResetForNewPeriod(task, now)) {
                    val nextDue = task.dueDate?.let {
                        RepeatSchedule.currentPeriodDueDate(it, task.repeatInterval, now)
                    }
                    val resetTask = task.copy(
                        isCompleted = false,
                        dueDate = nextDue,
                        streak = brokenStreak,
                        updatedAt = now
                    )
                    repository.updateTask(resetTask)
                    repository.resetSubTasksForTask(task.id)
                    if (nextDue != null && nextDue > now) {
                        notificationHelper.scheduleTaskReminder(resetTask)
                    }
                } else if (!task.isCompleted && (
                        brokenStreak != task.streak ||
                            (task.dueDate != null && task.dueDate < todayStart)
                        )
                ) {
                    val nextDue = task.dueDate?.let {
                        if (it < todayStart) RepeatSchedule.currentPeriodDueDate(it, task.repeatInterval, now) else it
                    }
                    val updated = task.copy(dueDate = nextDue, streak = brokenStreak)
                    repository.updateTask(updated)
                    if (nextDue != null && nextDue > now) {
                        notificationHelper.scheduleTaskReminder(updated)
                    }
                }
            }
        }
    }

    fun setFilter(filter: TaskFilter) {
        selectedFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun addTask(
        title: String,
        description: String,
        priority: Priority = Priority.MEDIUM,
        dueDate: Long? = null,
        repeatInterval: RepeatInterval = RepeatInterval.NONE,
        subTaskTitles: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            val task = Task(
                title = title.trim(),
                description = description.trim(),
                priority = priority,
                dueDate = dueDate,
                repeatInterval = repeatInterval
            )
            val taskId = repository.insertTask(task)
            val cleanedSubTasks = subTaskTitles
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { SubTask(taskId = taskId, title = it) }
            if (cleanedSubTasks.isNotEmpty()) {
                repository.insertSubTasks(cleanedSubTasks)
            }
            if (dueDate != null) {
                notificationHelper.scheduleTaskReminder(task.copy(id = taskId))
            }

        }
    }

    fun toggleTaskCompletion(task: Task, isCompleted: Boolean) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            if (isCompleted) {
                val updated = RepeatSchedule.applyCompletion(task, now)
                repository.updateTask(updated)
                notificationHelper.cancelTaskReminder(task.id)
                if (updated.repeatInterval != RepeatInterval.NONE && updated.dueDate != null) {
                    notificationHelper.scheduleTaskReminder(updated.copy(isCompleted = false))
                }
            } else {
                val updatedDue = if (task.repeatInterval != RepeatInterval.NONE) {
                    task.dueDate?.let { RepeatSchedule.todayAtSameTimeIfFuture(it, now) }
                } else {
                    task.dueDate
                }
                val updated = task.copy(isCompleted = false, dueDate = updatedDue, updatedAt = now)
                repository.updateTask(updated)
                notificationHelper.cancelTaskReminder(task.id)
                notificationHelper.scheduleTaskReminder(updated)
            }

        }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            repository.deleteTask(task)
            notificationHelper.cancelTaskReminder(task.id)

        }
    }

    fun clearCompletedTasks() {
        viewModelScope.launch {
            repository.deleteCompletedOneTimeTasks()

        }
    }

    fun restoreTask(taskWithSubtasks: TaskWithSubtasks) {
        viewModelScope.launch {
            repository.insertTask(taskWithSubtasks.task)
            if (taskWithSubtasks.subTasks.isNotEmpty()) {
                repository.insertSubTasks(taskWithSubtasks.subTasks)
            }
            if (!taskWithSubtasks.task.isCompleted || taskWithSubtasks.task.repeatInterval != RepeatInterval.NONE) {
                notificationHelper.scheduleTaskReminder(taskWithSubtasks.task.copy(isCompleted = false))
            }

        }
    }

    fun updateTask(
        task: Task,
        title: String,
        description: String,
        priority: Priority,
        dueDate: Long? = null,
        repeatInterval: RepeatInterval = RepeatInterval.NONE
    ) {
        viewModelScope.launch {
            val updatedTask = task.copy(
                title = title.trim(),
                description = description.trim(),
                priority = priority,
                dueDate = dueDate,
                repeatInterval = repeatInterval,
                updatedAt = System.currentTimeMillis()
            )
            repository.updateTask(updatedTask)
            notificationHelper.cancelTaskReminder(task.id)
            if (dueDate != null && (!updatedTask.isCompleted || repeatInterval != RepeatInterval.NONE)) {
                notificationHelper.scheduleTaskReminder(updatedTask.copy(isCompleted = false))
            }

        }
    }

    fun addSubTask(taskId: Long, title: String) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.insertSubTask(SubTask(taskId = taskId, title = trimmed))
        }
    }

    fun toggleSubTask(subTask: SubTask, isCompleted: Boolean) {
        viewModelScope.launch {
            repository.updateSubTask(subTask.copy(isCompleted = isCompleted))
        }
    }

    fun deleteSubTask(subTask: SubTask) {
        viewModelScope.launch {
            repository.deleteSubTask(subTask)
        }
    }

    companion object {
        private val activeTaskComparator = Comparator<TaskWithSubtasks> { a, b ->
            val priorityCmp = b.task.priority.ordinal.compareTo(a.task.priority.ordinal)
            if (priorityCmp != 0) return@Comparator priorityCmp

            val dueA = a.task.dueDate ?: Long.MAX_VALUE
            val dueB = b.task.dueDate ?: Long.MAX_VALUE
            val dueCmp = dueA.compareTo(dueB)
            if (dueCmp != 0) return@Comparator dueCmp

            b.task.createdAt.compareTo(a.task.createdAt)
        }
    }
}
