package dev.bimbok.start.ui.todo

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.bimbok.start.data.local.dao.TaskWithSubtasks
import dev.bimbok.start.data.local.entities.Priority
import dev.bimbok.start.data.local.entities.RepeatInterval
import dev.bimbok.start.data.local.entities.SubTask
import dev.bimbok.start.ui.components.AppIcons
import dev.bimbok.start.ui.components.CircleCheckbox
import dev.bimbok.start.ui.components.ConfirmDialog
import dev.bimbok.start.ui.components.EmptyStateView
import dev.bimbok.start.ui.components.FormatUtils
import dev.bimbok.start.ui.components.MetaBadge
import dev.bimbok.start.ui.components.PriorityBadge
import dev.bimbok.start.ui.components.StartBottomSheet
import dev.bimbok.start.ui.components.StartFab
import dev.bimbok.start.ui.components.StartPrimaryButton
import dev.bimbok.start.ui.components.StartSnackbarHost
import dev.bimbok.start.ui.components.StartTextField
import dev.bimbok.start.ui.components.StartTopBar
import dev.bimbok.start.ui.components.TaskItem
import dev.bimbok.start.ui.components.showUndoSnackbar
import dev.bimbok.start.ui.theme.getDynamicGradient
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoScreen(
    openNewTaskSheet: Boolean = false,
    onConsumedLaunch: () -> Unit = {},
    viewModel: TodoViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshRepeatingTasks()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var showBottomSheet by remember { mutableStateOf(false) }
    var editingTaskId by remember { mutableStateOf<Long?>(null) }
    var isViewMode by remember { mutableStateOf(false) }
    var showCompleted by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showClearCompletedDialog by remember { mutableStateOf(false) }

    LaunchedEffect(openNewTaskSheet) {
        if (openNewTaskSheet) {
            editingTaskId = null
            isViewMode = false
            showBottomSheet = true
            onConsumedLaunch()
        }
    }

    if (showClearCompletedDialog) {
        ConfirmDialog(
            title = "CLEAR COMPLETED",
            message = "Delete all completed one-time tasks? Repeating habits will be kept.",
            confirmText = "CLEAR",
            onConfirm = {
                viewModel.clearCompletedTasks()
                showClearCompletedDialog = false
            },
            onDismiss = { showClearCompletedDialog = false }
        )
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    fun deleteWithUndo(item: TaskWithSubtasks) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        viewModel.deleteTask(item.task)
        showUndoSnackbar(
            scope = scope,
            snackbarHostState = snackbarHostState,
            message = "Deleted '${item.task.title}'",
            onUndo = { viewModel.restoreTask(item) }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            containerColor = Color.Transparent,
            snackbarHost = { StartSnackbarHost(snackbarHostState) },
            topBar = {
                StartTopBar(
                    title = "START",
                    scrollBehavior = scrollBehavior,
                    subtitleContent = {
                        val allTasks = (uiState as? TodoUiState.Success)?.allTasks.orEmpty()
                        if (allTasks.isNotEmpty()) {
                            val completed = allTasks.count { it.task.isCompleted }
                            val animatedProgress by animateFloatAsState(
                                targetValue = completed.toFloat() / allTasks.size,
                                label = "progress"
                            )
                            Text(
                                text = "$completed of ${allTasks.size} done",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Box(
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .width(96.dp)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animatedProgress)
                                        .fillMaxHeight()
                                        .background(Brush.linearGradient(getDynamicGradient()))
                                )
                            }
                        }
                    }
                )
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                when (val state = uiState) {
                    is TodoUiState.Loading -> {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }
                    is TodoUiState.Success -> {
                        if (state.allTasks.isEmpty()) {
                            EmptyStateView(
                                title = "NO TASKS FOUND",
                                subtitle = "TAP TO START YOUR JOURNEY",
                                onClick = {
                                    editingTaskId = null
                                    isViewMode = false
                                    showBottomSheet = true
                                }
                            )
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        TaskFilter.entries.forEach { filter ->
                                            FilterChip(
                                                selected = state.selectedFilter == filter,
                                                onClick = { viewModel.setFilter(filter) },
                                                label = { Text(filter.label) }
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            if (showSearch) viewModel.setSearchQuery("")
                                            showSearch = !showSearch
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (showSearch) Icons.Default.Close else Icons.Default.Search,
                                            contentDescription = "Search tasks"
                                        )
                                    }
                                }

                                if (showSearch || state.searchQuery.isNotEmpty()) {
                                    StartTextField(
                                        value = state.searchQuery,
                                        onValueChange = viewModel::setSearchQuery,
                                        label = "Search tasks...",
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                                        singleLine = true,
                                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                        trailingIcon = if (state.searchQuery.isNotEmpty()) {
                                            {
                                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                                }
                                            }
                                        } else null
                                    )
                                }

                                if (state.activeTasks.isEmpty() && state.completedTasks.isEmpty()) {
                                    EmptyStateView(
                                        title = if (state.searchQuery.isNotBlank()) "NO MATCHES" else "NOTHING HERE",
                                        subtitle = if (state.searchQuery.isNotBlank()) {
                                            "TAP TO CLEAR SEARCH"
                                        } else {
                                            "NO ${state.selectedFilter.label.uppercase()} TASKS · TAP FOR ALL"
                                        },
                                        onClick = {
                                            if (state.searchQuery.isNotBlank()) {
                                                viewModel.setSearchQuery("")
                                            } else {
                                                viewModel.setFilter(TaskFilter.ALL)
                                            }
                                        }
                                    )
                                } else {
                                    LazyColumn(
                                        state = listState,
                                        contentPadding = PaddingValues(
                                            start = 20.dp,
                                            end = 20.dp,
                                            top = 8.dp,
                                            bottom = 160.dp
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        taskItems(
                                            tasks = state.activeTasks,
                                            onToggle = { item, done ->
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                viewModel.toggleTaskCompletion(item.task, done)
                                            },
                                            onDelete = ::deleteWithUndo,
                                            onEdit = { item ->
                                                editingTaskId = item.task.id
                                                isViewMode = false
                                                showBottomSheet = true
                                            },
                                            onClick = { item ->
                                                editingTaskId = item.task.id
                                                isViewMode = true
                                                showBottomSheet = true
                                            }
                                        )

                                        if (state.completedTasks.isNotEmpty()) {
                                            val showDirectly = state.selectedFilter == TaskFilter.DONE
                                            val hasClearable = state.completedTasks.any { it.task.repeatInterval == RepeatInterval.NONE }
                                            if (!showDirectly) {
                                                item(key = "completed_header") {
                                                    CompletedHeader(
                                                        count = state.completedTasks.size,
                                                        expanded = showCompleted,
                                                        canClear = hasClearable,
                                                        onClear = { showClearCompletedDialog = true },
                                                        onToggle = { showCompleted = !showCompleted }
                                                    )
                                                }
                                            } else if (hasClearable) {
                                                item(key = "clear_done_action") {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.End
                                                    ) {
                                                        TextButton(onClick = { showClearCompletedDialog = true }) {
                                                            Text("CLEAR COMPLETED", fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                }
                                            }
                                            if (showDirectly || showCompleted) {
                                                taskItems(
                                                    tasks = state.completedTasks,
                                                    onToggle = { item, done ->
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        viewModel.toggleTaskCompletion(item.task, done)
                                                    },
                                                    onDelete = ::deleteWithUndo,
                                                    onEdit = { item ->
                                                        editingTaskId = item.task.id
                                                        isViewMode = false
                                                        showBottomSheet = true
                                                    },
                                                    onClick = { item ->
                                                        editingTaskId = item.task.id
                                                        isViewMode = true
                                                        showBottomSheet = true
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    is TodoUiState.Error -> {
                        Text(
                            text = "Error: ${state.message}",
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }

                StartFab(contentDescription = "Add Task") {
                    editingTaskId = null
                    isViewMode = false
                    showBottomSheet = true
                }
            }
        }

        if (showBottomSheet) {
            val liveTask = (uiState as? TodoUiState.Success)
                ?.allTasks
                ?.firstOrNull { it.task.id == editingTaskId }

            TaskBottomSheet(
                taskWithSubtasks = liveTask,
                isViewMode = isViewMode,
                onDismiss = {
                    showBottomSheet = false
                    editingTaskId = null
                    isViewMode = false
                },
                onEditMode = { isViewMode = false },
                onConfirm = { title, desc, priority, dueDate, repeatInterval, draftSubTasks ->
                    if (liveTask != null) {
                        viewModel.updateTask(liveTask.task, title, desc, priority, dueDate, repeatInterval)
                    } else {
                        viewModel.addTask(title, desc, priority, dueDate, repeatInterval, draftSubTasks)
                    }
                    showBottomSheet = false
                    editingTaskId = null
                },
                onAddSubTask = { taskId, title -> viewModel.addSubTask(taskId, title) },
                onToggleSubTask = { sub, done -> viewModel.toggleSubTask(sub, done) },
                onDeleteSubTask = { sub -> viewModel.deleteSubTask(sub) },
                sheetState = sheetState
            )
        }
    }
}

private fun LazyListScope.taskItems(
    tasks: List<TaskWithSubtasks>,
    onToggle: (TaskWithSubtasks, Boolean) -> Unit,
    onDelete: (TaskWithSubtasks) -> Unit,
    onEdit: (TaskWithSubtasks) -> Unit,
    onClick: (TaskWithSubtasks) -> Unit
) {
    items(tasks, key = { it.task.id }) { item ->
        TaskItem(
            taskWithSubtasks = item,
            onToggleCompletion = { done -> onToggle(item, done) },
            onDelete = { onDelete(item) },
            onEdit = { onEdit(item) },
            onClick = { onClick(item) }
        )
    }
}

@Composable
private fun CompletedHeader(
    count: Int,
    expanded: Boolean,
    canClear: Boolean,
    onClear: () -> Unit,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "COMPLETED ($count)",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.5.sp
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (canClear && expanded) {
                TextButton(onClick = onClear) {
                    Text("CLEAR", fontWeight = FontWeight.Bold)
                }
            }
            Icon(
                imageVector = AppIcons.ChevronRight,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(if (expanded) 90f else 0f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskBottomSheet(
    taskWithSubtasks: TaskWithSubtasks?,
    isViewMode: Boolean,
    onDismiss: () -> Unit,
    onEditMode: () -> Unit,
    onConfirm: (String, String, Priority, Long?, RepeatInterval, List<String>) -> Unit,
    onAddSubTask: (Long, String) -> Unit,
    onToggleSubTask: (SubTask, Boolean) -> Unit,
    onDeleteSubTask: (SubTask) -> Unit,
    sheetState: SheetState
) {
    val task = taskWithSubtasks?.task
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val titleFocusRequester = remember { FocusRequester() }

    var title by remember(task?.id) { mutableStateOf(task?.title ?: "") }
    var description by remember(task?.id) { mutableStateOf(task?.description ?: "") }
    var priority by remember(task?.id) { mutableStateOf(task?.priority ?: Priority.MEDIUM) }
    var dueDate by remember(task?.id) { mutableStateOf(task?.dueDate) }
    var repeatInterval by remember(task?.id) { mutableStateOf(task?.repeatInterval ?: RepeatInterval.NONE) }
    var newStepText by remember(task?.id) { mutableStateOf("") }
    val draftSteps = remember(task?.id) { mutableStateListOf<String>() }

    LaunchedEffect(task?.id, isViewMode) {
        if (task == null && !isViewMode) {
            titleFocusRequester.requestFocus()
        }
    }

    fun showTimeOnlyPicker() {
        val current = Calendar.getInstance()
        dueDate?.let { current.timeInMillis = it }
        TimePickerDialog(
            context,
            { _, hourOfDay, minute ->
                val now = Calendar.getInstance()
                val picked = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, hourOfDay)
                    set(Calendar.MINUTE, minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    if (timeInMillis <= now.timeInMillis) {
                        add(Calendar.DAY_OF_YEAR, 1)
                    }
                }
                dueDate = picked.timeInMillis
            },
            current.get(Calendar.HOUR_OF_DAY),
            current.get(Calendar.MINUTE),
            false
        ).show()
    }

    fun showDateTimePicker() {
        val calendar = Calendar.getInstance()
        dueDate?.let { calendar.timeInMillis = it }

        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                calendar.set(year, month, dayOfMonth)
                TimePickerDialog(
                    context,
                    { _, hourOfDay, minute ->
                        calendar.set(Calendar.HOUR_OF_DAY, hourOfDay)
                        calendar.set(Calendar.MINUTE, minute)
                        calendar.set(Calendar.SECOND, 0)
                        dueDate = calendar.timeInMillis
                    },
                    calendar.get(Calendar.HOUR_OF_DAY),
                    calendar.get(Calendar.MINUTE),
                    false
                ).show()
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    fun submitStep() {
        val trimmed = newStepText.trim()
        if (trimmed.isEmpty()) return
        if (task != null) {
            onAddSubTask(task.id, trimmed)
        } else {
            draftSteps.add(trimmed)
        }
        newStepText = ""
    }

    StartBottomSheet(
        title = if (task == null) "START NEW" else if (isViewMode) "TASK DETAILS" else "EDIT TASK",
        isViewMode = isViewMode,
        useGradientTitle = task == null || isViewMode,
        sheetState = sheetState,
        onDismiss = onDismiss,
        onEditMode = onEditMode
    ) {
        if (isViewMode && taskWithSubtasks != null) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PriorityBadge(priority = priority, showSuffix = true)
                    if (repeatInterval != RepeatInterval.NONE) {
                        MetaBadge(
                            text = repeatInterval.label.uppercase(),
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        if (taskWithSubtasks.task.streak > 0) {
                            MetaBadge(
                                text = "${taskWithSubtasks.task.streak}D STREAK",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (description.isNotEmpty()) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                dueDate?.let { due ->
                    val isOverdue = !taskWithSubtasks.task.isCompleted && due < System.currentTimeMillis()
                    val color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = AppIcons.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = color
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${if (isOverdue) "OVERDUE" else "REMINDER"}: ${FormatUtils.formatDueDate(due)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = color
                        )
                    }
                }
                if (taskWithSubtasks.subTasks.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "STEPS (${taskWithSubtasks.subTasks.count { it.isCompleted }}/${taskWithSubtasks.subTasks.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Black
                    )
                    taskWithSubtasks.subTasks.forEach { sub ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleSubTask(sub, !sub.isCompleted) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircleCheckbox(
                                checked = sub.isCompleted,
                                onCheckedChange = { onToggleSubTask(sub, it) },
                                size = 20.dp
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = sub.title,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (sub.isCompleted) TextDecoration.LineThrough else null,
                                color = if (sub.isCompleted) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
            }
        } else {
            StartTextField(
                value = title,
                onValueChange = { title = it },
                label = "Task Title",
                modifier = Modifier.focusRequester(titleFocusRequester),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                )
            )

            StartTextField(
                value = description,
                onValueChange = { description = it },
                label = "Notes",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
            )

            ChipSelectorRow(
                label = "PRIORITY",
                options = Priority.entries,
                selected = priority,
                optionLabel = { it.name },
                onSelect = { priority = it }
            )

            ChipSelectorRow(
                label = "REPEAT",
                options = RepeatInterval.entries,
                selected = repeatInterval,
                optionLabel = { it.label },
                onSelect = { repeatInterval = it }
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "STEPS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )

                if (taskWithSubtasks != null) {
                    taskWithSubtasks.subTasks.forEach { sub ->
                        StepEditRow(
                            title = sub.title,
                            onRemove = { onDeleteSubTask(sub) }
                        )
                    }
                } else {
                    draftSteps.forEachIndexed { index, stepTitle ->
                        StepEditRow(
                            title = stepTitle,
                            onRemove = { draftSteps.removeAt(index) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StartTextField(
                        value = newStepText,
                        onValueChange = { newStepText = it },
                        label = "Add step...",
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { submitStep() })
                    )
                    IconButton(
                        onClick = { submitStep() },
                        enabled = newStepText.isNotBlank()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Step")
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = {
                        if (repeatInterval != RepeatInterval.NONE) showTimeOnlyPicker() else showDateTimePicker()
                    },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        val reminderLabel = dueDate?.let { due ->
                            val time = FormatUtils.formatTime(due)
                            when (repeatInterval) {
                                RepeatInterval.DAILY -> "DAILY AT $time"
                                RepeatInterval.WEEKLY -> "WEEKLY · ${FormatUtils.formatDueDate(due)}"
                                RepeatInterval.NONE -> FormatUtils.formatDueDate(due)
                            }
                        } ?: if (repeatInterval != RepeatInterval.NONE) "SET ${repeatInterval.label.uppercase()} TIME" else "SET REMINDER"
                        Text(
                            text = reminderLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (dueDate == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.weight(1f))
                        if (dueDate != null) {
                            IconButton(onClick = { dueDate = null }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = { dueDate = presetMillis(addDays = 0, hour = 18) },
                        label = { Text("Today 6 PM") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { dueDate = presetMillis(addDays = 1, hour = 9) },
                        label = { Text("Tmrw 9 AM") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { showDateTimePicker() },
                        label = { Text("Custom") }
                    )
                }
            }

            StartPrimaryButton(
                text = if (task == null) "START" else "SAVE",
                enabled = title.isNotBlank(),
                onClick = { onConfirm(title, description, priority, dueDate, repeatInterval, draftSteps.toList()) }
            )
        }
    }
}

@Composable
private fun <T> ChipSelectorRow(
    label: String,
    options: List<T>,
    selected: T,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { option ->
                FilterChip(
                    selected = selected == option,
                    onClick = { onSelect(option) },
                    label = { Text(optionLabel(option)) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StepEditRow(
    title: String,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.small)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onRemove, modifier = Modifier.size(24.dp)) {
            Icon(Icons.Default.Close, contentDescription = "Remove step", modifier = Modifier.size(16.dp))
        }
    }
}

private fun presetMillis(addDays: Int, hour: Int): Long {
    val now = Calendar.getInstance()
    return Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, addDays)
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        if (addDays == 0 && timeInMillis <= now.timeInMillis) {
            add(Calendar.DAY_OF_YEAR, 1)
        }
    }.timeInMillis
}
