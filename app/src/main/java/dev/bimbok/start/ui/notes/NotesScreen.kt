package dev.bimbok.start.ui.notes

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.bimbok.start.data.local.entities.Note
import dev.bimbok.start.ui.components.ConfirmDialog
import dev.bimbok.start.ui.components.EmptyStateView
import dev.bimbok.start.ui.components.StartBottomSheet
import dev.bimbok.start.ui.components.StartCard
import dev.bimbok.start.ui.components.StartFab
import dev.bimbok.start.ui.components.StartPrimaryButton
import dev.bimbok.start.ui.components.StartTextField
import dev.bimbok.start.ui.components.StartTopBar
import dev.bimbok.start.ui.notes.viewmodel.NotesUiState
import dev.bimbok.start.ui.notes.viewmodel.NotesViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    viewModel: NotesViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showSheet by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<Note?>(null) }
    var isViewMode by remember { mutableStateOf(false) }
    var noteToDelete by remember { mutableStateOf<Note?>(null) }
    val sheetState = rememberModalBottomSheetState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    noteToDelete?.let { note ->
        ConfirmDialog(
            title = "DELETE NOTE",
            message = "Are you sure you want to delete this note?",
            onConfirm = {
                viewModel.deleteNote(note)
                noteToDelete = null
            },
            onDismiss = { noteToDelete = null }
        )
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = { StartTopBar(title = "NOTES", scrollBehavior = scrollBehavior) }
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
                    if (state.notes.isEmpty()) {
                        EmptyStateView(
                            title = "NO NOTES FOUND",
                            subtitle = "TAP TO CAPTURE YOUR IDEAS",
                            onClick = {
                                editingNote = null
                                isViewMode = false
                                showSheet = true
                            }
                        )
                    } else {
                        LazyVerticalStaggeredGrid(
                            columns = StaggeredGridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 120.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalItemSpacing = 12.dp
                        ) {
                            items(state.notes, key = { it.id }) { note ->
                                NoteCard(
                                    note = note,
                                    onClick = {
                                        editingNote = note
                                        isViewMode = true
                                        showSheet = true
                                    },
                                    onLongClick = { noteToDelete = note }
                                )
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
                editingNote = null
                isViewMode = false
                showSheet = true
            }
        }
    }

    if (showSheet) {
        NoteBottomSheet(
            note = editingNote,
            isViewMode = isViewMode,
            onDismiss = {
                showSheet = false
                editingNote = null
                isViewMode = false
            },
            onEditMode = { isViewMode = false },
            onSave = { title, content ->
                val current = editingNote
                if (current != null) {
                    viewModel.updateNote(current.copy(title = title, content = content))
                } else {
                    viewModel.addNote(title, content)
                }
                showSheet = false
                editingNote = null
            },
            sheetState = sheetState
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteCard(
    note: Note,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    StartCard(
        modifier = Modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (note.title.isNotEmpty()) {
                Text(
                    text = note.title.uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = note.content,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 10,
                overflow = TextOverflow.Ellipsis
            )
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
    onSave: (String, String) -> Unit,
    sheetState: SheetState
) {
    var title by remember(note) { mutableStateOf(note?.title ?: "") }
    var content by remember(note) { mutableStateOf(note?.content ?: "") }

    StartBottomSheet(
        title = if (note == null) "NEW NOTE" else if (isViewMode) "VIEW NOTE" else "EDIT NOTE",
        isViewMode = isViewMode,
        useGradientTitle = note == null || isViewMode,
        sheetState = sheetState,
        onDismiss = onDismiss,
        onEditMode = onEditMode
    ) {
        if (isViewMode) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp, max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (title.isNotEmpty()) {
                    Text(
                        text = title.uppercase(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = content,
                    style = MaterialTheme.typography.bodyLarge,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            StartTextField(value = title, onValueChange = { title = it }, label = "Title (Optional)")
            StartTextField(
                value = content,
                onValueChange = { content = it },
                label = "Your ideas...",
                modifier = Modifier.heightIn(min = 200.dp, max = 400.dp)
            )
            StartPrimaryButton(
                text = if (note == null) "SAVE" else "UPDATE",
                enabled = content.isNotBlank(),
                onClick = { onSave(title, content) }
            )
        }
    }
}
