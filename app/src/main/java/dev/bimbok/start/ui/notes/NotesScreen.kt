package dev.bimbok.start.ui.notes

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.bimbok.start.data.local.entities.Note
import dev.bimbok.start.ui.components.AppIcons
import dev.bimbok.start.ui.components.EmptyStateView
import dev.bimbok.start.ui.components.FormatUtils
import dev.bimbok.start.ui.components.PinnedBadge
import dev.bimbok.start.ui.components.StartBottomSheet
import dev.bimbok.start.ui.components.StartCard
import dev.bimbok.start.ui.components.StartFab
import dev.bimbok.start.ui.components.StartPrimaryButton
import dev.bimbok.start.ui.components.StartSnackbarHost
import dev.bimbok.start.ui.components.StartTextField
import dev.bimbok.start.ui.components.StartTopBar
import dev.bimbok.start.ui.components.showUndoSnackbar
import dev.bimbok.start.ui.notes.viewmodel.NotesUiState
import dev.bimbok.start.ui.notes.viewmodel.NotesViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    viewModel: NotesViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showSheet by remember { mutableStateOf(false) }
    var editingNoteId by remember { mutableStateOf<Long?>(null) }
    var isViewMode by remember { mutableStateOf(false) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    fun showMessage(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        }
    }

    fun deleteWithUndo(note: Note) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        viewModel.deleteNote(note)
        showUndoSnackbar(
            scope = scope,
            snackbarHostState = snackbarHostState,
            message = "Note deleted",
            onUndo = { viewModel.restoreNote(note) }
        )
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        snackbarHost = { StartSnackbarHost(snackbarHostState) },
        topBar = {
            StartTopBar(
                title = "NOTES",
                scrollBehavior = scrollBehavior,
                subtitleContent = {
                    val total = (uiState as? NotesUiState.Success)?.allNotes?.size ?: 0
                    if (total > 0) {
                        Text(
                            text = if (total == 1) "1 note" else "$total notes",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                is NotesUiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                is NotesUiState.Success -> {
                    if (state.allNotes.isEmpty()) {
                        EmptyStateView(
                            title = "NO NOTES FOUND",
                            subtitle = "TAP TO CAPTURE YOUR IDEAS",
                            onClick = {
                                editingNoteId = null
                                isViewMode = false
                                showSheet = true
                            }
                        )
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StartTextField(
                                    value = state.searchQuery,
                                    onValueChange = viewModel::setSearchQuery,
                                    label = "Search notes",
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    leadingIcon = {
                                        Icon(Icons.Default.Search, contentDescription = null)
                                    },
                                    trailingIcon = if (state.searchQuery.isNotEmpty()) {
                                        {
                                            IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                                            }
                                        }
                                    } else null
                                )

                                IconButton(onClick = viewModel::toggleLayout) {
                                    Icon(
                                        imageVector = if (state.isGridView) AppIcons.ViewAgenda else AppIcons.GridView,
                                        contentDescription = if (state.isGridView) "Switch to list" else "Switch to grid"
                                    )
                                }
                            }

                            if (state.notes.isEmpty()) {
                                EmptyStateView(
                                    title = "NO MATCHES",
                                    subtitle = "TAP TO CLEAR SEARCH",
                                    onClick = { viewModel.setSearchQuery("") }
                                )
                            } else if (state.isGridView) {
                                LazyVerticalStaggeredGrid(
                                    columns = StaggeredGridCells.Fixed(2),
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 160.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalItemSpacing = 12.dp
                                ) {
                                    items(state.notes, key = { it.id }) { note ->
                                        NoteCard(
                                            note = note,
                                            onClick = {
                                                editingNoteId = note.id
                                                isViewMode = true
                                                showSheet = true
                                            },
                                            onLongClick = { deleteWithUndo(note) }
                                        )
                                    }
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 160.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(state.notes, key = { it.id }) { note ->
                                        NoteCard(
                                            note = note,
                                            onClick = {
                                                editingNoteId = note.id
                                                isViewMode = true
                                                showSheet = true
                                            },
                                            onLongClick = { deleteWithUndo(note) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                is NotesUiState.Error -> {
                    Text(
                        text = state.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }

            StartFab(contentDescription = "Add Note") {
                editingNoteId = null
                isViewMode = false
                showSheet = true
            }
        }
    }

    if (showSheet) {
        val liveNote = (uiState as? NotesUiState.Success)
            ?.allNotes
            ?.firstOrNull { it.id == editingNoteId }

        NoteBottomSheet(
            note = liveNote,
            isViewMode = isViewMode,
            onDismiss = {
                showSheet = false
                editingNoteId = null
                isViewMode = false
            },
            onEditMode = { isViewMode = false },
            onTogglePin = { note -> viewModel.togglePin(note) },
            onCopy = { note ->
                clipboard.setText(AnnotatedString(note.shareText()))
                showMessage("Copied to clipboard")
            },
            onShare = { note ->
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, note.title)
                    putExtra(Intent.EXTRA_TEXT, note.shareText())
                }
                context.startActivity(Intent.createChooser(intent, "Share Note"))
            },
            onConvertToTask = { note ->
                viewModel.convertToTask(note)
                showSheet = false
                editingNoteId = null
                showMessage("Added to Tasks")
            },
            onSave = { title, content, isPinned ->
                if (liveNote != null) {
                    viewModel.updateNote(liveNote.copy(title = title, content = content, isPinned = isPinned))
                } else {
                    viewModel.addNote(title, content, isPinned)
                }
                showSheet = false
                editingNoteId = null
            },
            sheetState = sheetState
        )
    }
}

@Composable
private fun NoteCard(
    note: Note,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val words = remember(note.content) { FormatUtils.countWords(note.content) }
    val dateText = remember(note.updatedAt) { FormatUtils.formatNoteDate(note.updatedAt) }

    StartCard(
        onClick = onClick,
        onLongClick = onLongClick
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (note.isPinned) {
                PinnedBadge()
            }
            if (note.title.isNotEmpty()) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = note.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 8,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
                Text(
                    text = "${words}w",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteBottomSheet(
    note: Note? = null,
    isViewMode: Boolean = false,
    onDismiss: () -> Unit,
    onEditMode: () -> Unit,
    onTogglePin: (Note) -> Unit,
    onCopy: (Note) -> Unit,
    onShare: (Note) -> Unit,
    onConvertToTask: (Note) -> Unit,
    onSave: (String, String, Boolean) -> Unit,
    sheetState: SheetState
) {
    val focusManager = LocalFocusManager.current
    val contentFocusRequester = remember { FocusRequester() }

    var title by remember(note?.id) { mutableStateOf(note?.title ?: "") }
    var content by remember(note?.id) { mutableStateOf(note?.content ?: "") }
    var isPinned by remember(note?.id, note?.isPinned) { mutableStateOf(note?.isPinned ?: false) }

    val words = remember(content) { FormatUtils.countWords(content) }
    val chars = content.length

    LaunchedEffect(note?.id, isViewMode) {
        if (note == null && !isViewMode) {
            contentFocusRequester.requestFocus()
        }
    }

    StartBottomSheet(
        title = if (note == null) "NEW NOTE" else if (isViewMode) "VIEW NOTE" else "EDIT NOTE",
        isViewMode = isViewMode,
        useGradientTitle = note == null || isViewMode,
        sheetState = sheetState,
        onDismiss = onDismiss,
        onEditMode = onEditMode
    ) {
        if (isViewMode && note != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (note.isPinned) {
                    PinnedBadge()
                }
                Text(
                    text = "${FormatUtils.formatNoteDate(note.updatedAt)} · $words words · $chars chars",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = note.isPinned,
                    onClick = { onTogglePin(note) },
                    label = { Text(if (note.isPinned) "Pinned" else "Pin") },
                    leadingIcon = {
                        Icon(AppIcons.PushPin, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                )
                AssistChip(
                    onClick = { onCopy(note) },
                    label = { Text("Copy") },
                    leadingIcon = {
                        Icon(AppIcons.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                )
                AssistChip(
                    onClick = { onShare(note) },
                    label = { Text("Share") },
                    leadingIcon = {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                )
                AssistChip(
                    onClick = { onConvertToTask(note) },
                    label = { Text("To Task") },
                    leadingIcon = {
                        Icon(AppIcons.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (title.isNotEmpty()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            FilterChip(
                selected = isPinned,
                onClick = { isPinned = !isPinned },
                label = { Text(if (isPinned) "Pinned to top" else "Pin note") },
                leadingIcon = {
                    Icon(AppIcons.PushPin, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            )

            StartTextField(
                value = title,
                onValueChange = { title = it },
                label = "Title (Optional)",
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
                value = content,
                onValueChange = { content = it },
                label = "Your ideas...",
                modifier = Modifier
                    .heightIn(min = 180.dp, max = 360.dp)
                    .focusRequester(contentFocusRequester),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
            )

            Text(
                text = "$words words · $chars chars",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            StartPrimaryButton(
                text = if (note == null) "SAVE" else "UPDATE",
                enabled = content.isNotBlank(),
                onClick = { onSave(title, content, isPinned) }
            )
        }
    }
}

private fun Note.shareText(): String =
    if (title.isBlank()) content else "$title\n\n$content"
