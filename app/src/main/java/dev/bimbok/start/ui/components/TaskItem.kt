package dev.bimbok.start.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.bimbok.start.data.local.dao.TaskWithSubtasks
import dev.bimbok.start.data.local.entities.Priority
import dev.bimbok.start.data.local.entities.RepeatInterval
import dev.bimbok.start.data.local.models.RepeatSchedule

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskItem(
    taskWithSubtasks: TaskWithSubtasks,
    onToggleCompletion: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onPostpone: () -> Unit,
    onEdit: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val task = taskWithSubtasks.task
    val subTasks = taskWithSubtasks.subTasks
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.EndToStart -> {
                    onDelete()
                    true
                }
                SwipeToDismissBoxValue.StartToEnd -> {
                    onPostpone()
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = !task.isCompleted,
        backgroundContent = {
            val isDelete = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
            val isPostpone = dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd
            val color by animateColorAsState(
                targetValue = when {
                    isDelete -> MaterialTheme.colorScheme.errorContainer
                    isPostpone -> MaterialTheme.colorScheme.secondaryContainer
                    else -> Color.Transparent
                },
                label = "swipeColor"
            )
            val iconAlpha by animateFloatAsState(
                targetValue = if (isDelete || isPostpone) 1f else 0f,
                label = "iconAlpha"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 2.dp)
                    .background(color, MaterialTheme.shapes.large)
                    .padding(horizontal = 24.dp),
                contentAlignment = if (isPostpone) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                if (isPostpone) {
                    Icon(
                        imageVector = AppIcons.Schedule,
                        contentDescription = "Postpone to tomorrow",
                        tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = iconAlpha)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = iconAlpha)
                    )
                }
            }
        },
        modifier = modifier
    ) {
        StartCard(onClick = onClick, onLongClick = onEdit) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircleCheckbox(
                    checked = task.isCompleted,
                    onCheckedChange = onToggleCompletion
                )

                Spacer(modifier = Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!task.isCompleted && task.priority != Priority.MEDIUM) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(
                                        color = if (task.priority == Priority.HIGH) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        },
                                        shape = CircleShape
                                    )
                            )
                        }
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                            color = if (task.isCompleted) {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }

                    if (task.description.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = task.description,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val hasMeta = task.isPinned ||
                        task.category.isNotEmpty() ||
                        task.priority != Priority.MEDIUM ||
                        task.repeatInterval != RepeatInterval.NONE ||
                        task.streak > 0 ||
                        subTasks.isNotEmpty() ||
                        task.dueDate != null
                    if (hasMeta) {
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (task.isPinned) {
                                PinnedBadge()
                            }

                            if (task.category.isNotEmpty()) {
                                MetaBadge(
                                    text = task.category,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (task.repeatInterval != RepeatInterval.NONE) {
                                MetaBadge(
                                    text = RepeatSchedule.formatSummary(task.repeatInterval, task.repeatDaysMask),
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }

                            if (task.repeatInterval != RepeatInterval.NONE && task.streak > 0) {
                                MetaBadge(
                                    text = "${task.streak}d streak",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }

                            if (task.priority != Priority.MEDIUM) {
                                PriorityBadge(priority = task.priority)
                            }

                            if (subTasks.isNotEmpty()) {
                                val doneCount = subTasks.count { it.isCompleted }
                                MetaBadge(
                                    text = "$doneCount/${subTasks.size}",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }

                            task.dueDate?.let { due ->
                                val isOverdue = !task.isCompleted && due < System.currentTimeMillis()
                                val formatted = remember(due) { FormatUtils.formatDueDate(due) }
                                val badgeText = when {
                                    isOverdue -> "Overdue · $formatted"
                                    task.isCompleted && task.repeatInterval != RepeatInterval.NONE -> "Next · $formatted"
                                    else -> formatted
                                }
                                MetaBadge(
                                    text = badgeText,
                                    containerColor = if (isOverdue) {
                                        MaterialTheme.colorScheme.errorContainer
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    },
                                    contentColor = if (isOverdue) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
