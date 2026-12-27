package com.soglia.app.feature.braindump

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soglia.app.core.model.BrainDumpNote
import com.soglia.app.data.repository.BrainDumpRepository
import com.soglia.app.data.repository.FocusRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BrainDumpUiState(
    val notes: List<BrainDumpNote> = emptyList(),
    val isSessionActive: Boolean = false
)

@HiltViewModel
class BrainDumpViewModel @Inject constructor(
    private val brainDumpRepository: BrainDumpRepository,
    focusRepository: FocusRepository
) : ViewModel() {

    val uiState: StateFlow<BrainDumpUiState> = combine(
        brainDumpRepository.notesFlow,
        focusRepository.activeSessionsFlow
    ) { notes, sessions ->
        BrainDumpUiState(
            notes = notes,
            isSessionActive = sessions.isNotEmpty()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = BrainDumpUiState()
    )

    fun addNote(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch { brainDumpRepository.addNote(text) }
    }

    fun toggleResolved(note: BrainDumpNote) {
        viewModelScope.launch { brainDumpRepository.setResolved(note.id, !note.isResolved) }
    }

    fun deleteNote(note: BrainDumpNote) {
        viewModelScope.launch { brainDumpRepository.deleteNote(note.id) }
    }
}
