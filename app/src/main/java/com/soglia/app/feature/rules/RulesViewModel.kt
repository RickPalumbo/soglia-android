package com.soglia.app.feature.rules

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soglia.app.core.model.ActiveSession
import com.soglia.app.core.model.AppGroupPreset
import com.soglia.app.core.model.BlockRule
import com.soglia.app.core.model.InstalledAppInfo
import com.soglia.app.core.model.ProtectionLevel
import com.soglia.app.core.model.RuleType
import com.soglia.app.core.time.ClockProvider
import com.soglia.app.core.util.InstalledAppsProvider
import com.soglia.app.data.repository.FocusRepository
import com.soglia.app.domain.engine.RuleEvaluator
import com.soglia.app.domain.usecase.DeleteRuleUseCase
import com.soglia.app.domain.usecase.SaveRuleUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RulesUiState(
    val rules: List<BlockRule> = emptyList(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val alwaysAllowedPackages: Set<String> = emptySet(),
    val distractingPackages: Set<String> = emptySet(),
    val activeSessions: List<ActiveSession> = emptyList(),
    val hasActiveHardLock: Boolean = false,
    val editingRule: BlockRule? = null,
    val lockedMessageFlag: Boolean = false
)

@HiltViewModel
class RulesViewModel @Inject constructor(
    private val focusRepository: FocusRepository,
    private val installedAppsProvider: InstalledAppsProvider,
    private val saveRuleUseCase: SaveRuleUseCase,
    private val deleteRuleUseCase: DeleteRuleUseCase,
    private val clockProvider: ClockProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(RulesUiState())
    val uiState: StateFlow<RulesUiState> = _uiState.asStateFlow()

    init {
        refreshInstalledApps()
        viewModelScope.launch {
            combine(
                focusRepository.rulesFlow,
                focusRepository.settingsFlow,
                focusRepository.activeSessionsFlow
            ) { rules, settings, sessions ->
                Triple(rules, settings, sessions)
            }.collect { (rules, settings, sessions) ->
                val hasHard = sessions.any { it.protectionLevel == ProtectionLevel.HARD }
                _uiState.update {
                    it.copy(
                        rules = rules,
                        alwaysAllowedPackages = settings.alwaysAllowedPackages,
                        distractingPackages = settings.distractingPackages,
                        activeSessions = sessions,
                        hasActiveHardLock = hasHard
                    )
                }
            }
        }
    }

    fun canModifyRule(rule: BlockRule): Boolean = RuleEvaluator.canModifyOrDeleteRule(
        rule = rule,
        activeSessions = _uiState.value.activeSessions,
        nowEpochMs = clockProvider.nowEpochMs(),
        nowElapsedMs = clockProvider.elapsedRealtimeMs(),
        zoneId = clockProvider.zoneId()
    )

    fun openNewRuleEditor(type: RuleType) {
        val defaultTargets = _uiState.value.distractingPackages
        val draft = BlockRule(
            name = when (type) {
                RuleType.SCHEDULE -> "Studio"
                RuleType.TIME_LIMIT -> "Limite giornaliero"
                RuleType.OPEN_LIMIT -> "Limite aperture"
            },
            ruleType = type,
            protectionLevel = ProtectionLevel.STANDARD,
            enabled = true,
            targetPackages = defaultTargets,
            presetGroup = AppGroupPreset.SOCIAL,
            startMinutesOfDay = if (type == RuleType.SCHEDULE) 14 * 60 else 0,
            endMinutesOfDay = if (type == RuleType.SCHEDULE) 18 * 60 else 0,
            daysOfWeekMask = BlockRule.WEEKDAYS_MASK,
            dailyLimitMinutes = 30,
            dailyOpenLimit = 5
        )
        _uiState.update { it.copy(editingRule = draft) }
    }

    fun openPresetSchedule(name: String, startMin: Int, endMin: Int, daysMask: Int, level: ProtectionLevel) {
        val targets = _uiState.value.distractingPackages
        val draft = BlockRule(
            name = name,
            ruleType = RuleType.SCHEDULE,
            protectionLevel = level,
            enabled = true,
            targetPackages = targets,
            presetGroup = AppGroupPreset.SOCIAL,
            startMinutesOfDay = startMin,
            endMinutesOfDay = endMin,
            daysOfWeekMask = daysMask
        )
        _uiState.update { it.copy(editingRule = draft) }
    }

    fun editRule(rule: BlockRule) {
        if (!canModifyRule(rule)) {
            _uiState.update { it.copy(lockedMessageFlag = true) }
            return
        }
        _uiState.update { it.copy(editingRule = rule) }
    }

    fun dismissEditor() {
        _uiState.update { it.copy(editingRule = null) }
    }

    fun clearLockedMessage() {
        _uiState.update { it.copy(lockedMessageFlag = false) }
    }

    fun saveRule(rule: BlockRule) {
        viewModelScope.launch {
            val result = saveRuleUseCase(rule)
            if (result.isFailure) {
                _uiState.update { it.copy(lockedMessageFlag = true) }
            }
            _uiState.update { it.copy(editingRule = null) }
        }
    }

    fun toggleRuleEnabled(rule: BlockRule, enabled: Boolean) {
        viewModelScope.launch {
            val result = focusRepository.setRuleEnabled(rule, enabled)
            if (result.isFailure) {
                _uiState.update { it.copy(lockedMessageFlag = true) }
            }
        }
    }

    fun deleteRule(rule: BlockRule) {
        viewModelScope.launch {
            val result = deleteRuleUseCase(rule)
            if (result.isFailure) {
                _uiState.update { it.copy(lockedMessageFlag = true) }
            }
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            val apps = installedAppsProvider.getLaunchableApps()
            _uiState.update { it.copy(installedApps = apps) }
        }
    }

    fun toggleDistractingPackage(packageName: String) {
        val state = _uiState.value
        val isRemoving = packageName in state.distractingPackages
        if (isRemoving) {
            val lockedByHard = state.activeSessions.any {
                it.protectionLevel == ProtectionLevel.HARD && packageName in it.targetPackages
            }
            if (lockedByHard) {
                _uiState.update { it.copy(lockedMessageFlag = true) }
                return
            }
        }
        viewModelScope.launch {
            val updatedDistracting = if (isRemoving) {
                state.distractingPackages - packageName
            } else {
                state.distractingPackages + packageName
            }
            focusRepository.setDistractingPackages(updatedDistracting)
            // Automatically remove from always-allowed if the user marks it distracting
            if (!isRemoving && packageName in state.alwaysAllowedPackages) {
                focusRepository.setAlwaysAllowedPackages(state.alwaysAllowedPackages - packageName)
            }
        }
    }

    fun selectGroupAsDistracting(preset: AppGroupPreset) {
        val state = _uiState.value
        val groupPkgs = state.installedApps
            .filter { it.suggestedGroup == preset }
            .map { it.packageName }
            .toSet()
        if (groupPkgs.isEmpty()) return
        viewModelScope.launch {
            focusRepository.setDistractingPackages(state.distractingPackages + groupPkgs)
            val overlap = state.alwaysAllowedPackages.intersect(groupPkgs)
            if (overlap.isNotEmpty()) {
                focusRepository.setAlwaysAllowedPackages(state.alwaysAllowedPackages - overlap)
            }
        }
    }

    fun toggleAlwaysAllowed(packageName: String) {
        viewModelScope.launch {
            val current = _uiState.value.alwaysAllowedPackages
            val updated = if (packageName in current) current - packageName else current + packageName
            focusRepository.setAlwaysAllowedPackages(updated)
        }
    }
}
