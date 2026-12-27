package com.soglia.app.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soglia.app.core.model.AppGroupPreset
import com.soglia.app.core.model.InstalledAppInfo
import com.soglia.app.core.model.PermissionSnapshot
import com.soglia.app.core.util.InstalledAppsProvider
import com.soglia.app.core.util.PermissionChecker
import com.soglia.app.data.repository.FocusRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingUiState(
    val step: Int = 0,
    val apps: List<InstalledAppInfo> = emptyList(),
    val selectedPackages: Set<String> = emptySet(),
    val permissions: PermissionSnapshot = PermissionSnapshot(
        false, false, false, false, false, false, false, false, false
    ),
    val showDisclosureDialog: Boolean = false
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val installedAppsProvider: InstalledAppsProvider,
    private val focusRepository: FocusRepository,
    val permissionChecker: PermissionChecker
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    init {
        refreshPermissions()
        viewModelScope.launch {
            val apps = installedAppsProvider.getLaunchableApps()
            // Pre-select Social & Video apps as helpful default
            val defaultDistracting = apps
                .filter { it.suggestedGroup == AppGroupPreset.SOCIAL || it.suggestedGroup == AppGroupPreset.VIDEO }
                .map { it.packageName }
                .toSet()
            _uiState.update { it.copy(apps = apps, selectedPackages = defaultDistracting) }
        }
    }

    fun nextStep() {
        _uiState.update { it.copy(step = (it.step + 1).coerceAtMost(2)) }
    }

    fun prevStep() {
        _uiState.update { it.copy(step = (it.step - 1).coerceAtLeast(0)) }
    }

    fun togglePackage(packageName: String) {
        _uiState.update { state ->
            val updated = if (packageName in state.selectedPackages) {
                state.selectedPackages - packageName
            } else {
                state.selectedPackages + packageName
            }
            state.copy(selectedPackages = updated)
        }
    }

    fun refreshPermissions() {
        _uiState.update { it.copy(permissions = permissionChecker.getSnapshot()) }
    }

    fun setDisclosureVisible(visible: Boolean) {
        _uiState.update { it.copy(showDisclosureDialog = visible) }
    }

    fun completeOnboarding(onDone: () -> Unit) {
        viewModelScope.launch {
            val apps = _uiState.value.apps
            val alwaysAllowedDefaults = apps.filter { app ->
                val haystack = "${app.packageName.lowercase()} ${app.appName.lowercase()}"
                InstalledAppsProvider.DEFAULT_ALWAYS_ALLOWED_HINTS.any { it in haystack }
            }.map { it.packageName }.toSet()

            focusRepository.setDistractingPackages(_uiState.value.selectedPackages)
            focusRepository.setAlwaysAllowedPackages(alwaysAllowedDefaults)
            focusRepository.setOnboardingComplete(true)
            onDone()
        }
    }
}
