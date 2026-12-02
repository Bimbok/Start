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
import dev.bimbok.start.data.preferences.SettingsManager
import dev.bimbok.start.data.repository.TodoRepository
import dev.bimbok.start.notifications.FocusTimerManager
import dev.bimbok.start.notifications.FocusTimerState
import dev.bimbok.start.notifications.NotificationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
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
        val categories: List<String>,
        val selectedFilter: TaskFilter,
        val selectedCategory: String?,
        val searchQuery: String
    ) : TodoUiState
    data class Error(val message: String) : TodoUiState
}

@HiltViewModel
class TodoViewModel @Inject constructor(
    private val repository: TodoRepository,
    private val notificationHelper: NotificationHelper,
    private val settingsManager: SettingsManager,
    private val focusTimerManager: FocusTimerManager
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(TaskFilter.ALL)
    private val selectedCategory = MutableStateFlow<String?>(null)
    private val searchQuery = MutableStateFlow("")

    val focusTimerState: StateFlow<FocusTimerState> = focusTimerManager.state
    val completionHistory: StateFlow<Map<Long, Int>> = settingsManager.completionHistory

    init {
        refreshRepeatingTasks()
    }

    val uiState: StateFlow<TodoUiState> = combine(
        repository.allTasks,
        selectedFilter,
        selectedCategory,
        searchQuery
    ) { tasks, filter, category, query ->
        val categories = tasks
            .mapNotNull { it.task.category.trim().takeIf(String::isNotEmpty) }
            .distinct()
            .sorted()

        val activeCategory = category?.takeIf { it in categories }
        val trimmed = query.trim()

        val matchingTasks = tasks.filter { item ->
            val matchesCategory = activeCategory == null || item.task.category == activeCategory
            val matchesQuery = trimmed.isEmpty() ||
                item.task.title.contains(trimmed, ignoreCase = true) ||
                item.task.description.contains(trimmed, ignoreCase = true) ||
                item.task.category.contains(trimmed, ignoreCase = true) ||
                item.subTasks.any { it.title.contains(trimmed, ignoreCase = true) }
            matchesCategory && matchesQuery
        }

        val sortedActive = matchingTasks
            .filter { !it.task.isCompleted }
            .sortedWith(activeTaskComparator)
        val sortedCompleted = matchingTasks
            .filter { it.task.isCompleted }
            .sortedByDescending { it.task.updatedAt }

        val today = LocalDate.now()
        val endOfToday = RepeatSchedule.endOfDay(System.currentTimeMillis())
        val (visibleActive, visibleCompleted) = when (filter) {
            TaskFilter.ALL -> sortedActive to sortedCompleted
            TaskFilter.TODAY -> {
                sortedActive.filter { isForToday(it.task, today, endOfToday) } to
                    sortedCompleted.filter { isForToday(it.task, today, endOfToday) }
            }
            TaskFilter.ACTIVE -> sortedActive to emptyList()
            TaskFilter.DONE -> emptyList<TaskWithSubtasks>() to sortedCompleted
        }

        TodoUiState.Success(
            allTasks = tasks,
            activeTasks = visibleActive,
            completedTasks = visibleCompleted,
            categories = categories,
            selectedFilter = filter,
            selectedCategory = activeCategory,
            searchQuery = query
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TodoUiState.Loading
    )

    private fun isForToday(task: Task, today: LocalDate, endOfToday: Long): Boolean {
        val scheduledToday = task.repeatInterval != RepeatInterval.NONE &&
            RepeatSchedule.isScheduledOnDay(today, task.repeatInterval, task.repeatDaysMask)
        return scheduledToday || (task.dueDate != null && task.dueDate <= endOfToday)
    }

    fun refreshRepeatingTasks() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val todayStart = RepeatSchedule.startOfDay(now)
            repository.getRepeatingTasks().forEach { task ->
                val brokenStreak = if (RepeatSchedule.isStreakBroken(task, now)) 0 else task.streak
                if (RepeatSchedule.shouldResetForNewPeriod(task, now)) {
                    val nextDue = task.dueDate?.let {
                        RepeatSchedule.currentPeriodDueDate(it, task.repeatInterval, task.repeatDaysMask, now)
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
                        if (it < todayStart) {
                            RepeatSchedule.currentPeriodDueDate(it, task.repeatInterval, task.repeatDaysMask, now)
                        } else it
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

    fun setCategoryFilter(category: String?) {
        selectedCategory.value = category
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun addTask(
        title: String,
        description: String,
        priority: Priority = Priority.MEDIUM,
        category: String = "",
        isPinned: Boolean = false,
        dueDate: Long? = null,
        repeatInterval: RepeatInterval = RepeatInterval.NONE,
        repeatDaysMask: Int = 0,
        subTaskTitles: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            val task = Task(
                title = title.trim(),
                description = description.trim(),
                priority = priority,
                category = category.trim(),
                isPinned = isPinned,
                dueDate = dueDate,
                repeatInterval = repeatInterval,
                repeatDaysMask = repeatDaysMask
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
                settingsManager.recordCompletion(RepeatSchedule.epochDay(now))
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

    fun togglePin(task: Task) {
        viewModelScope.launch {
            repository.updateTask(task.copy(isPinned = !task.isPinned))
        }
    }

    fun postponeTask(task: Task) {
        viewModelScope.launch {
            val newDue = RepeatSchedule.postponeToTomorrow(task.dueDate)
            val updated = task.copy(dueDate = newDue, updatedAt = System.currentTimeMillis())
            repository.updateTask(updated)
            notificationHelper.cancelTaskReminder(task.id)
            if (!updated.isCompleted) {
                notificationHelper.scheduleTaskReminder(updated)
            }
        }
    }

    fun restoreTaskOnly(task: Task) {
        viewModelScope.launch {
            repository.updateTask(task)
            notificationHelper.cancelTaskReminder(task.id)
            if (!task.isCompleted || task.repeatInterval != RepeatInterval.NONE) {
                notificationHelper.scheduleTaskReminder(task.copy(isCompleted = false))
            }
        }
    }

    fun duplicateTask(item: TaskWithSubtasks) {
        val src = item.task
        addTask(
            title = "${src.title} (Copy)",
            description = src.description,
            priority = src.priority,
            category = src.category,
            isPinned = false,
            dueDate = src.dueDate,
            repeatInterval = src.repeatInterval,
            repeatDaysMask = src.repeatDaysMask,
            subTaskTitles = item.subTasks.map { it.title }
        )
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            repository.deleteTask(task)
            notificationHelper.cancelTaskReminder(task.id)
            if (focusTimerState.value.taskId == task.id) {
                focusTimerManager.stop()
            }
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
        category: String = "",
        isPinned: Boolean = false,
        dueDate: Long? = null,
        repeatInterval: RepeatInterval = RepeatInterval.NONE,
        repeatDaysMask: Int = 0
    ) {
        viewModelScope.launch {
            val updatedTask = task.copy(
                title = title.trim(),
                description = description.trim(),
                priority = priority,
                category = category.trim(),
                isPinned = isPinned,
                dueDate = dueDate,
                repeatInterval = repeatInterval,
                repeatDaysMask = repeatDaysMask,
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

    fun startFocus(task: Task, minutes: Int = 25) {
        focusTimerManager.start(task.id, task.title, minutes)
    }

    fun toggleFocusPause() {
        focusTimerManager.togglePause()
    }

    fun stopFocus() {
        focusTimerManager.stop()
    }

    companion object {
        private val activeTaskComparator = Comparator<TaskWithSubtasks> { a, b ->
            val pinCmp = b.task.isPinned.compareTo(a.task.isPinned)
            if (pinCmp != 0) return@Comparator pinCmp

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
