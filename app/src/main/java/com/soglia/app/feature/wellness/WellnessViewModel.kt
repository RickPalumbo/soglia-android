package com.soglia.app.feature.wellness

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soglia.app.core.model.WellnessReminder
import com.soglia.app.core.model.WellnessReminderIcon
import com.soglia.app.data.repository.WellnessRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class WellnessViewModel @Inject constructor(
    private val wellnessRepository: WellnessRepository
) : ViewModel() {

    val reminders: StateFlow<List<WellnessReminder>> = wellnessRepository.remindersFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    init {
        viewModelScope.launch {
            wellnessRepository.ensureDefaultsSeeded()
        }
    }

    fun toggleEnabled(reminder: WellnessReminder, enabled: Boolean) {
        viewModelScope.launch { wellnessRepository.toggleEnabled(reminder.id, enabled) }
    }

    fun updateInterval(reminder: WellnessReminder, intervalMinutes: Int) {
        viewModelScope.launch {
            wellnessRepository.saveReminder(reminder.copy(intervalMinutes = intervalMinutes))
        }
    }

    fun toggleOnlyDuringFocus(reminder: WellnessReminder, onlyDuringFocus: Boolean) {
        viewModelScope.launch {
            wellnessRepository.saveReminder(reminder.copy(onlyDuringFocus = onlyDuringFocus))
        }
    }

    fun markCompleted(reminder: WellnessReminder) {
        viewModelScope.launch { wellnessRepository.markCompletedToday(reminder.id) }
    }

    fun createReminder(
        title: String,
        message: String,
        icon: WellnessReminderIcon,
        intervalMinutes: Int,
        onlyDuringFocus: Boolean
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return
        val cleanMessage = message.trim().ifBlank { "Piccola pausa consapevole per ricaricare la mente." }
        viewModelScope.launch {
            wellnessRepository.saveReminder(
                WellnessReminder(
                    title = cleanTitle,
                    message = cleanMessage,
                    icon = icon,
                    intervalMinutes = intervalMinutes.coerceIn(5, 360),
                    enabled = true,
                    onlyDuringFocus = onlyDuringFocus
                )
            )
        }
    }

    fun deleteReminder(reminder: WellnessReminder) {
        viewModelScope.launch { wellnessRepository.deleteReminder(reminder.id) }
    }
}
