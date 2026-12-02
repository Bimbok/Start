package dev.bimbok.start.ui.todo

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.bimbok.start.data.local.entities.Task
import dev.bimbok.start.ui.components.AppIcons
import dev.bimbok.start.ui.components.ConfirmDialog
import dev.bimbok.start.ui.components.EmptyStateView
import dev.bimbok.start.ui.components.StartBottomSheet
import dev.bimbok.start.ui.components.StartFab
import dev.bimbok.start.ui.components.StartPrimaryButton
import dev.bimbok.start.ui.components.StartTextField
import dev.bimbok.start.ui.components.StartTopBar
import dev.bimbok.start.ui.components.TaskItem
import dev.bimbok.start.ui.theme.getDynamicGradient
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoScreen(
    viewModel: TodoViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val sheetState = rememberModalBottomSheetState()
    val haptic = LocalHapticFeedback.current
    var showBottomSheet by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<Task?>(null) }
    var isViewMode by remember { mutableStateOf(false) }
    var taskToDelete by remember { mutableStateOf<Task?>(null) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    taskToDelete?.let { task ->
        ConfirmDialog(
            title = "DELETE TASK",
            message = "Are you sure you want to delete '${task.title}'?",
            onConfirm = {
                viewModel.deleteTask(task)
                taskToDelete = null
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            },
            onDismiss = { taskToDelete = null }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            containerColor = Color.Transparent,
            topBar = {
                StartTopBar(
                    title = "START",
                    scrollBehavior = scrollBehavior,
                    subtitleContent = {
                        val tasks = (uiState as? TodoUiState.Success)?.tasks.orEmpty()
                        if (tasks.isNotEmpty()) {
                            val progress = tasks.count { it.task.isCompleted }.toFloat() / tasks.size
                            Box(
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .width(80.dp)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progress)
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
                        if (state.tasks.isEmpty()) {
                            EmptyStateView(
                                title = "NO TASKS FOUND",
                                subtitle = "TAP TO START YOUR JOURNEY",
                                onClick = {
                                    editingTask = null
                                    isViewMode = false
                                    showBottomSheet = true
                                }
                            )
                        } else {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 180.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(state.tasks, key = { it.task.id }) { taskWithSubtasks ->
                                    TaskItem(
                                        modifier = Modifier.animateItem(
                                            placementSpec = spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessLow
                                            )
                                        ),
                                        taskWithSubtasks = taskWithSubtasks,
                                        onToggleCompletion = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.toggleTaskCompletion(taskWithSubtasks.task, it)
                                        },
                                        onDeleteRequest = { taskToDelete = taskWithSubtasks.task },
                                        onEdit = {
                                            editingTask = taskWithSubtasks.task
                                            isViewMode = false
                                            showBottomSheet = true
                                        },
                                        onClick = {
                                            editingTask = taskWithSubtasks.task
                                            isViewMode = true
                                            showBottomSheet = true
                                        }
                                    )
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
                    editingTask = null
                    isViewMode = false
                    showBottomSheet = true
                }
            }
        }

        if (showBottomSheet) {
            TaskBottomSheet(
                task = editingTask,
                isViewMode = isViewMode,
                onDismiss = {
                    showBottomSheet = false
                    editingTask = null
                    isViewMode = false
                },
                onEditMode = { isViewMode = false },
                onConfirm = { title, desc, dueDate ->
                    val currentTask = editingTask
                    if (currentTask != null) {
                        viewModel.updateTask(currentTask, title, desc, dueDate)
                    } else {
                        viewModel.addTask(title, desc, dueDate)
                    }
                    showBottomSheet = false
                    editingTask = null
                },
                sheetState = sheetState
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskBottomSheet(
    task: Task? = null,
    isViewMode: Boolean = false,
    onDismiss: () -> Unit,
    onEditMode: () -> Unit,
    onConfirm: (String, String, Long?) -> Unit,
    sheetState: SheetState
) {
    val context = LocalContext.current
    var title by remember(task) { mutableStateOf(task?.title ?: "") }
    var description by remember(task) { mutableStateOf(task?.description ?: "") }
    var dueDate by remember(task) { mutableStateOf(task?.dueDate) }
    val dateFormatter = remember { SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()) }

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

    StartBottomSheet(
        title = if (task == null) "START NEW" else if (isViewMode) "TASK DETAILS" else "EDIT TASK",
        isViewMode = isViewMode,
        useGradientTitle = task == null || isViewMode,
        sheetState = sheetState,
        onDismiss = onDismiss,
        onEditMode = onEditMode
    ) {
        if (isViewMode) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                dueDate?.let {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = AppIcons.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "REMINDER: ${dateFormatter.format(it)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        } else {
            StartTextField(value = title, onValueChange = { title = it }, label = "Task Title")
            StartTextField(value = description, onValueChange = { description = it }, label = "Notes")

            Surface(
                onClick = { showDateTimePicker() },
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
                    Text(
                        text = dueDate?.let { dateFormatter.format(it) } ?: "SET REMINDER",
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

            StartPrimaryButton(
                text = if (task == null) "START" else "SAVE",
                enabled = title.isNotBlank(),
                onClick = { onConfirm(title, description, dueDate) }
            )
        }
    }
}
