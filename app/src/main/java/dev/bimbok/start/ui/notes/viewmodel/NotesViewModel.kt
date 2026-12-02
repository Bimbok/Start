package dev.bimbok.start.ui.notes.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.bimbok.start.data.local.entities.Note
import dev.bimbok.start.data.local.entities.Task
import dev.bimbok.start.data.repository.TodoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface NotesUiState {
    data object Loading : NotesUiState
    data class Success(
        val allNotes: List<Note>,
        val notes: List<Note>,
        val searchQuery: String,
        val isGridView: Boolean
    ) : NotesUiState
    data class Error(val message: String) : NotesUiState
}

@HiltViewModel
class NotesViewModel @Inject constructor(
    private val repository: TodoRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val isGridView = MutableStateFlow(true)

    val uiState: StateFlow<NotesUiState> = combine(
        repository.allNotes,
        searchQuery,
        isGridView
    ) { allNotes, query, grid ->
        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) {
            allNotes
        } else {
            allNotes.filter {
                it.title.contains(trimmed, ignoreCase = true) ||
                    it.content.contains(trimmed, ignoreCase = true)
            }
        }
        NotesUiState.Success(
            allNotes = allNotes,
            notes = filtered,
            searchQuery = query,
            isGridView = grid
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = NotesUiState.Loading
    )

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun toggleLayout() {
        isGridView.value = !isGridView.value
    }

    fun addNote(title: String, content: String, isPinned: Boolean = false) {
        viewModelScope.launch {
            repository.insertNote(
                Note(
                    title = title.trim(),
                    content = content.trim(),
                    isPinned = isPinned
                )
            )
        }
    }

    fun updateNote(note: Note) {
        viewModelScope.launch {
            repository.updateNote(
                note.copy(
                    title = note.title.trim(),
                    content = note.content.trim(),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun togglePin(note: Note) {
        viewModelScope.launch {
            repository.updateNote(note.copy(isPinned = !note.isPinned))
        }
    }

    fun deleteNote(note: Note) {
        viewModelScope.launch {
            repository.deleteNote(note)
        }
    }

    fun restoreNote(note: Note) {
        viewModelScope.launch {
            repository.insertNote(note)
        }
    }

    fun convertToTask(note: Note) {
        viewModelScope.launch {
            val taskTitle = note.title.trim().ifEmpty {
                note.content.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(60) ?: "Note Task"
            }
            val taskDesc = if (note.title.isNotBlank()) note.content.trim() else ""
            repository.insertTask(Task(title = taskTitle, description = taskDesc))
        }
    }
}
