package com.soglia.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soglia.app.core.model.AppSettingsState
import com.soglia.app.core.model.PermissionSnapshot
import com.soglia.app.core.util.PermissionChecker
import com.soglia.app.data.repository.FocusRepository
import com.soglia.app.domain.engine.ModularContentFilter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val settings: AppSettingsState = AppSettingsState(),
    val permissions: PermissionSnapshot = PermissionSnapshot(
        false, false, false, false, false, false, false, false, false
    )
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val focusRepository: FocusRepository,
    val permissionChecker: PermissionChecker
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState(permissions = permissionChecker.getSnapshot()))
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            focusRepository.settingsFlow.collect { s ->
                _uiState.update { it.copy(settings = s) }
            }
        }
    }

    fun refreshPermissions() {
        _uiState.update { it.copy(permissions = permissionChecker.getSnapshot()) }
    }

    fun setHardModeSettingsGuard(enabled: Boolean) {
        viewModelScope.launch { focusRepository.setHardModeSettingsGuard(enabled) }
    }

    fun setEnableDndByDefault(enabled: Boolean) {
        viewModelScope.launch { focusRepository.setEnableDndByDefault(enabled) }
    }

    fun setBlockYoutubeShorts(enabled: Boolean) {
        viewModelScope.launch { focusRepository.setBlockYoutubeShorts(enabled) }
    }

    fun setBlockInstagramReels(enabled: Boolean) {
        viewModelScope.launch { focusRepository.setBlockInstagramReels(enabled) }
    }

    fun setBlockBrowserDomains(enabled: Boolean) {
        viewModelScope.launch { focusRepository.setBlockBrowserDomains(enabled) }
    }

    fun addBlockedDomain(raw: String) {
        val normalized = ModularContentFilter.normalizeDomain(raw)
        if (normalized.isBlank() || '.' !in normalized) return
        viewModelScope.launch {
            focusRepository.setBlockedDomains(_uiState.value.settings.blockedDomains + normalized)
        }
    }

    fun removeBlockedDomain(domain: String) {
        viewModelScope.launch {
            focusRepository.setBlockedDomains(_uiState.value.settings.blockedDomains - domain)
        }
    }

    fun setEnableGrayscaleInFocus(enabled: Boolean) {
        viewModelScope.launch { focusRepository.setEnableGrayscaleInFocus(enabled) }
    }

    fun setDailyResetHour(hour: Int) {
        viewModelScope.launch { focusRepository.setDailyResetHour(hour) }
    }
}
