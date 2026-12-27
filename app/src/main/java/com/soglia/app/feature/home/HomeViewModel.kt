package com.soglia.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.soglia.app.core.model.ActiveSession
import com.soglia.app.core.model.AppSettingsState
import com.soglia.app.core.model.BlockRule
import com.soglia.app.core.model.PermissionSnapshot
import com.soglia.app.core.model.PomodoroPhase
import com.soglia.app.core.model.ProtectionLevel
import com.soglia.app.core.model.UnifiedActiveBlock
import com.soglia.app.core.model.UpcomingScheduleInfo
import com.soglia.app.core.model.WellnessReminder
import com.soglia.app.core.time.ClockProvider
import com.soglia.app.core.util.PermissionChecker
import com.soglia.app.data.repository.AnalyticsRepository
import com.soglia.app.data.repository.BrainDumpRepository
import com.soglia.app.data.repository.FocusRepository
import com.soglia.app.data.repository.WellnessRepository
import com.soglia.app.domain.engine.RuleEvaluator
import com.soglia.app.domain.usecase.StartQuickSessionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val settings: AppSettingsState = AppSettingsState(),
    val activeSessions: List<ActiveSession> = emptyList(),
    val rules: List<BlockRule> = emptyList(),
    val unifiedActiveBlock: UnifiedActiveBlock? = null,
    val upcomingSchedule: UpcomingScheduleInfo? = null,
    val pomodoroPhase: PomodoroPhase? = null,
    val nextWellnessReminder: WellnessReminder? = null,
    val focusScore: Int = 50,
    val reclaimedMinutesToday: Int = 0,
    val unresolvedNotesCount: Int = 0,
    val permissions: PermissionSnapshot = PermissionSnapshot(
        false, false, false, false, false, false, false, false, false
    ),
    val showQuickSheet: Boolean = false,
    val sessionPendingFrictionEnd: ActiveSession? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val focusRepository: FocusRepository,
    private val brainDumpRepository: BrainDumpRepository,
    private val analyticsRepository: AnalyticsRepository,
    private val wellnessRepository: WellnessRepository,
    private val startQuickSessionUseCase: StartQuickSessionUseCase,
    val permissionChecker: PermissionChecker,
    private val clockProvider: ClockProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState(permissions = permissionChecker.getSnapshot()))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { wellnessRepository.ensureDefaultsSeeded() }

        viewModelScope.launch {
            combine(
                focusRepository.settingsFlow,
                focusRepository.activeSessionsFlow,
                focusRepository.rulesFlow,
                brainDumpRepository.unresolvedCountFlow,
                wellnessRepository.remindersFlow
            ) { settings, sessions, rules, noteCount, reminders ->
                HomeSourceBundle(settings, sessions, rules, noteCount, reminders)
            }.collect { bundle ->
                val nowEpoch = clockProvider.nowEpochMs()
                val nowElapsed = clockProvider.elapsedRealtimeMs()
                val zone = clockProvider.zoneId()

                val unified = RuleEvaluator.computeUnifiedActiveBlock(
                    nowEpochMs = nowEpoch,
                    nowElapsedMs = nowElapsed,
                    zoneId = zone,
                    activeSessions = bundle.sessions,
                    rules = bundle.rules
                )
                val upcoming = if (unified == null) {
                    RuleEvaluator.computeNextUpcomingSchedule(nowEpoch, zone, bundle.rules)
                } else null
                val pomoPhase = unified?.primarySession?.let {
                    RuleEvaluator.computePomodoroPhase(it, nowEpoch, nowElapsed)
                }
                val nextReminder = bundle.reminders
                    .filter { it.enabled }
                    .minByOrNull { if (it.nextTriggerEpochMs > 0L) it.nextTriggerEpochMs else Long.MAX_VALUE }
                    ?: bundle.reminders.firstOrNull()

                val dayBucket = RuleEvaluator.currentDayBucketKey(nowEpoch, zone, bundle.settings.dailyResetHour)
                val reclaimed = if (bundle.settings.reclaimedDateIso == dayBucket) bundle.settings.reclaimedMinutesToday else 0

                _uiState.update {
                    it.copy(
                        settings = bundle.settings,
                        activeSessions = bundle.sessions,
                        rules = bundle.rules,
                        unifiedActiveBlock = unified,
                        upcomingSchedule = upcoming,
                        pomodoroPhase = pomoPhase,
                        nextWellnessReminder = nextReminder,
                        reclaimedMinutesToday = reclaimed,
                        unresolvedNotesCount = bundle.noteCount
                    )
                }
            }
        }

        // Live 1-second UI ticker covering BOTH manual sessions AND active scheduled blocks
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                val snapshot = _uiState.value
                val nowEpoch = clockProvider.nowEpochMs()
                val nowElapsed = clockProvider.elapsedRealtimeMs()
                val zone = clockProvider.zoneId()

                val unified = RuleEvaluator.computeUnifiedActiveBlock(
                    nowEpochMs = nowEpoch,
                    nowElapsedMs = nowElapsed,
                    zoneId = zone,
                    activeSessions = snapshot.activeSessions,
                    rules = snapshot.rules
                )
                val upcoming = if (unified == null) {
                    RuleEvaluator.computeNextUpcomingSchedule(nowEpoch, zone, snapshot.rules)
                } else null
                val pomoPhase = unified?.primarySession?.let {
                    RuleEvaluator.computePomodoroPhase(it, nowEpoch, nowElapsed)
                }

                // Cleanly finalize expired manual sessions
                snapshot.activeSessions.forEach { s ->
                    if (RuleEvaluator.effectiveSessionRemainingMs(s, nowEpoch, nowElapsed) == 0L) {
                        focusRepository.handleSessionExpired(s.id)
                    }
                }

                _uiState.update {
                    it.copy(
                        unifiedActiveBlock = unified,
                        upcomingSchedule = upcoming,
                        pomodoroPhase = pomoPhase
                    )
                }
            }
        }

        refreshMetrics()
    }

    fun refreshOnResume() {
        _uiState.update { it.copy(permissions = permissionChecker.getSnapshot()) }
        refreshMetrics()
    }

    private fun refreshMetrics() {
        viewModelScope.launch {
            val score = runCatching { analyticsRepository.getQuickFocusScore().score }.getOrDefault(50)
            _uiState.update { it.copy(focusScore = score) }
        }
    }

    fun setQuickSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showQuickSheet = visible) }
    }

    fun quickStartPreset(minutes: Int, onNeedApps: () -> Unit = {}) {
        val targets = _uiState.value.settings.distractingPackages
        if (targets.isEmpty()) {
            onNeedApps()
            return
        }
        startQuickSession(
            durationMinutes = minutes,
            protectionLevel = ProtectionLevel.STANDARD,
            isPomodoro = minutes == 25,
            pomodoroWorkMinutes = 25,
            pomodoroBreakMinutes = 5,
            blockDuringBreak = true,
            emergencyPasses = 0,
            enableDnd = _uiState.value.settings.enableDndByDefault
        )
    }

    fun completeWellnessReminder(reminder: WellnessReminder) {
        viewModelScope.launch { wellnessRepository.markCompletedToday(reminder.id) }
    }

    fun startQuickSession(
        durationMinutes: Int,
        protectionLevel: ProtectionLevel,
        isPomodoro: Boolean,
        pomodoroWorkMinutes: Int,
        pomodoroBreakMinutes: Int,
        blockDuringBreak: Boolean,
        emergencyPasses: Int,
        enableDnd: Boolean,
        onError: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val targets = _uiState.value.settings.distractingPackages
            val label = if (isPomodoro) "Pomodoro $pomodoroWorkMinutes/$pomodoroBreakMinutes" else "Focus ${durationMinutes}m"
            val result = startQuickSessionUseCase(
                label = label,
                durationMinutes = durationMinutes,
                targetPackages = targets,
                protectionLevel = protectionLevel,
                isPomodoro = isPomodoro,
                pomodoroWorkMinutes = pomodoroWorkMinutes,
                pomodoroBreakMinutes = pomodoroBreakMinutes,
                blockDuringPomodoroBreak = blockDuringBreak,
                emergencyPassesTotal = emergencyPasses,
                enableDnd = enableDnd
            )
            if (result.isSuccess) {
                _uiState.update { it.copy(showQuickSheet = false) }
                refreshMetrics()
            } else {
                onError()
            }
        }
    }

    fun requestEndSession(session: ActiveSession) {
        when (session.protectionLevel) {
            ProtectionLevel.HARD -> Unit
            ProtectionLevel.STANDARD -> _uiState.update { it.copy(sessionPendingFrictionEnd = session) }
            ProtectionLevel.LIGHT -> viewModelScope.launch {
                focusRepository.endSessionEarly(session.id)
            }
        }
    }

    fun dismissFrictionEnd() {
        _uiState.update { it.copy(sessionPendingFrictionEnd = null) }
    }

    fun confirmFrictionEnd() {
        val target = _uiState.value.sessionPendingFrictionEnd ?: return
        viewModelScope.launch {
            focusRepository.endSessionEarly(target.id)
            _uiState.update { it.copy(sessionPendingFrictionEnd = null) }
        }
    }

    private data class HomeSourceBundle(
        val settings: AppSettingsState,
        val sessions: List<ActiveSession>,
        val rules: List<BlockRule>,
        val noteCount: Int,
        val reminders: List<WellnessReminder>
    )
}
