package com.soglia.app.feature.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soglia.app.core.util.PermissionChecker
import com.soglia.app.data.repository.AnalyticsRepository
import com.soglia.app.data.repository.AnalyticsSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AnalyticsUiState(
    val snapshot: AnalyticsSnapshot? = null,
    val usageStatsGranted: Boolean = false,
    val loading: Boolean = true
)

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val analyticsRepository: AnalyticsRepository,
    val permissionChecker: PermissionChecker
) : ViewModel() {

    private val _uiState = MutableStateFlow(AnalyticsUiState())
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh(force: Boolean = false) {
        viewModelScope.launch {
            val granted = permissionChecker.isUsageStatsGranted()
            _uiState.update { it.copy(usageStatsGranted = granted, loading = true) }
            val data = runCatching { analyticsRepository.loadAnalyticsSnapshot(forceRefresh = force) }.getOrNull()
            _uiState.update { it.copy(snapshot = data, loading = false) }
        }
    }
}
