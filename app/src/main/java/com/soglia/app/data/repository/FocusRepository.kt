package com.soglia.app.data.repository

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.soglia.app.core.model.ActiveSession
import com.soglia.app.core.model.AppSettingsState
import com.soglia.app.core.model.BlockRule
import com.soglia.app.core.model.ProtectionLevel
import com.soglia.app.core.model.TempUnlock
import com.soglia.app.core.model.UnlockSource
import com.soglia.app.core.time.ClockProvider
import com.soglia.app.core.util.NotificationHelper
import com.soglia.app.data.local.db.ActiveSessionDao
import com.soglia.app.data.local.db.ActiveSessionEntity
import com.soglia.app.data.local.db.AppOpenEventDao
import com.soglia.app.data.local.db.AppOpenEventEntity
import com.soglia.app.data.local.db.BlockRuleDao
import com.soglia.app.data.local.db.BlockRuleEntity
import com.soglia.app.data.local.db.TempUnlockDao
import com.soglia.app.data.local.db.TempUnlockEntity
import com.soglia.app.data.local.prefs.SogliaPreferences
import com.soglia.app.data.system.AlarmScheduler
import com.soglia.app.data.system.DndController
import com.soglia.app.data.system.GrayscaleController
import com.soglia.app.domain.engine.RuleEvaluator
import com.soglia.app.widget.SogliaGlanceWidget
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FocusRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val blockRuleDao: BlockRuleDao,
    private val activeSessionDao: ActiveSessionDao,
    private val appOpenEventDao: AppOpenEventDao,
    private val tempUnlockDao: TempUnlockDao,
    private val preferences: SogliaPreferences,
    private val clockProvider: ClockProvider,
    private val alarmScheduler: AlarmScheduler,
    private val dndController: DndController,
    private val grayscaleController: GrayscaleController,
    private val notificationHelper: NotificationHelper
) {
    val settingsFlow: Flow<AppSettingsState> = preferences.settingsFlow

    val rulesFlow: Flow<List<BlockRule>> = blockRuleDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val activeSessionsFlow: Flow<List<ActiveSession>> = activeSessionDao.observeActive().map { list ->
        val nowEpoch = clockProvider.nowEpochMs()
        val nowElapsed = clockProvider.elapsedRealtimeMs()
        list.map { it.toDomain() }
            .filter { RuleEvaluator.isSessionCurrentlyActive(it, nowEpoch, nowElapsed) }
    }

    suspend fun currentSettings(): AppSettingsState = preferences.getSnapshot()

    suspend fun getActiveSessionsSnapshot(): List<ActiveSession> {
        val nowEpoch = clockProvider.nowEpochMs()
        val nowElapsed = clockProvider.elapsedRealtimeMs()
        val raw = activeSessionDao.getActiveOnce().map { it.toDomain() }
        val active = mutableListOf<ActiveSession>()
        for (s in raw) {
            if (RuleEvaluator.isSessionCurrentlyActive(s, nowEpoch, nowElapsed)) {
                active += s
            } else {
                activeSessionDao.markEnded(s.id, endedEarly = false)
            }
        }
        return active
    }

    suspend fun hasActiveHardMode(): Boolean {
        val nowEpoch = clockProvider.nowEpochMs()
        val nowElapsed = clockProvider.elapsedRealtimeMs()
        val zoneId = clockProvider.zoneId()
        val sessions = getActiveSessionsSnapshot()
        if (sessions.any { it.protectionLevel == ProtectionLevel.HARD }) return true

        val nowZoned = Instant.ofEpochMilli(nowEpoch).atZone(zoneId)
        return getEnabledRulesSnapshot().any {
            it.protectionLevel == ProtectionLevel.HARD &&
                RuleEvaluator.activeScheduleEndEpochMs(it, nowZoned) != null
        }
    }

    suspend fun getEnabledRulesSnapshot(): List<BlockRule> =
        blockRuleDao.getEnabledOnce().map { it.toDomain() }

    suspend fun getTempUnlocksSnapshot(): Map<String, TempUnlock> {
        val nowEpoch = clockProvider.nowEpochMs()
        tempUnlockDao.deleteExpired(nowEpoch)
        val nowElapsed = clockProvider.elapsedRealtimeMs()
        return tempUnlockDao.getAllOnce()
            .map { it.toDomain() }
            .filter { RuleEvaluator.isTempUnlockActive(it, nowEpoch, nowElapsed) }
            .associateBy { it.packageName }
    }

    suspend fun startSession(
        label: String,
        durationMinutes: Int,
        targetPackages: Set<String>,
        protectionLevel: ProtectionLevel,
        isPomodoro: Boolean,
        pomodoroWorkMinutes: Int,
        pomodoroBreakMinutes: Int,
        blockDuringPomodoroBreak: Boolean,
        emergencyPassesTotal: Int,
        enableDnd: Boolean
    ): ActiveSession {
        val nowEpoch = clockProvider.nowEpochMs()
        val nowElapsed = clockProvider.elapsedRealtimeMs()
        val durationMs = durationMinutes.coerceAtLeast(1) * 60_000L

        val draft = ActiveSession(
            id = 0L,
            label = label,
            protectionLevel = protectionLevel,
            targetPackages = targetPackages,
            startEpochMs = nowEpoch,
            endEpochMs = nowEpoch + durationMs,
            startElapsedRealtimeMs = nowElapsed,
            durationMs = durationMs,
            isPomodoro = isPomodoro,
            pomodoroWorkMinutes = pomodoroWorkMinutes,
            pomodoroBreakMinutes = pomodoroBreakMinutes,
            blockDuringPomodoroBreak = blockDuringPomodoroBreak,
            emergencyPassesTotal = emergencyPassesTotal,
            emergencyPassesUsed = 0,
            isActive = true,
            endedEarly = false,
            enableDnd = enableDnd
        )
        val id = activeSessionDao.insert(ActiveSessionEntity.fromDomain(draft))
        val saved = draft.copy(id = id)

        alarmScheduler.scheduleSessionExpiry(saved)
        if (enableDnd) dndController.enableFocusDnd()
        val settings = preferences.getSnapshot()
        if (settings.enableGrayscaleInFocus) grayscaleController.setGrayscale(true)
        updateStreakForToday()
        refreshWidgetsSafely()
        return saved
    }

    suspend fun endSessionEarly(sessionId: Long): Boolean {
        val entity = activeSessionDao.getById(sessionId) ?: return false
        val session = entity.toDomain()
        val nowEpoch = clockProvider.nowEpochMs()
        val nowElapsed = clockProvider.elapsedRealtimeMs()
        if (!RuleEvaluator.canCancelSession(session, nowEpoch, nowElapsed)) {
            return false
        }
        activeSessionDao.markEnded(sessionId, endedEarly = true)
        alarmScheduler.cancelSessionAlarms(sessionId)
        syncSystemModesWithActiveSessions()
        refreshWidgetsSafely()
        return true
    }

    suspend fun handleSessionExpired(sessionId: Long) {
        val entity = activeSessionDao.getById(sessionId) ?: return
        val session = entity.toDomain()
        val nowEpoch = clockProvider.nowEpochMs()
        val nowElapsed = clockProvider.elapsedRealtimeMs()
        if (RuleEvaluator.isSessionCurrentlyActive(session, nowEpoch, nowElapsed)) {
            // Wall clock was moved forward; reschedule with monotonic remaining time!
            alarmScheduler.scheduleSessionExpiry(session)
            return
        }
        activeSessionDao.markEnded(sessionId, endedEarly = false)
        notificationHelper.showSessionEndedNotification()
        syncSystemModesWithActiveSessions()
        refreshWidgetsSafely()
    }

    suspend fun handlePomodoroTransition(sessionId: Long) {
        val entity = activeSessionDao.getById(sessionId) ?: return
        val session = entity.toDomain()
        val nowEpoch = clockProvider.nowEpochMs()
        val nowElapsed = clockProvider.elapsedRealtimeMs()
        if (!RuleEvaluator.isSessionCurrentlyActive(session, nowEpoch, nowElapsed)) return
        val phase = RuleEvaluator.computePomodoroPhase(session, nowEpoch, nowElapsed) ?: return
        notificationHelper.showPomodoroPhaseNotification(
            isBreak = phase.isBreak,
            minutes = if (phase.isBreak) session.pomodoroBreakMinutes else session.pomodoroWorkMinutes
        )
        alarmScheduler.scheduleNextPomodoroPhase(session)
        refreshWidgetsSafely()
    }

    suspend fun reconcileActiveSessions() {
        val active = getActiveSessionsSnapshot()
        active.forEach { alarmScheduler.scheduleSessionExpiry(it) }
        syncSystemModesWithActiveSessions()
        refreshWidgetsSafely()
    }

    private suspend fun syncSystemModesWithActiveSessions() {
        val remaining = getActiveSessionsSnapshot()
        if (remaining.none { it.enableDnd }) {
            dndController.restorePreviousDnd()
        }
        val settings = preferences.getSnapshot()
        if (remaining.isEmpty() && settings.enableGrayscaleInFocus) {
            grayscaleController.setGrayscale(false)
        }
    }

    suspend fun grantTempUnlock(packageName: String, source: UnlockSource): Boolean {
        val nowEpoch = clockProvider.nowEpochMs()
        val nowElapsed = clockProvider.elapsedRealtimeMs()
        val durationMs = when (source) {
            UnlockSource.LIGHT_PAUSE -> RuleEvaluator.LIGHT_UNLOCK_DURATION_MS
            UnlockSource.STANDARD_FRICTION -> RuleEvaluator.STANDARD_UNLOCK_DURATION_MS
            UnlockSource.EMERGENCY_PASS -> RuleEvaluator.EMERGENCY_PASS_DURATION_MS
        }
        val unlock = TempUnlock(
            packageName = packageName,
            expiresAtEpochMs = nowEpoch + durationMs,
            expiresAtElapsedMs = if (nowElapsed > 0L) nowElapsed + durationMs else 0L,
            source = source
        )
        tempUnlockDao.upsert(TempUnlockEntity.fromDomain(unlock))
        return true
    }

    suspend fun consumeEmergencyPass(sessionId: Long, packageName: String): Boolean {
        val entity = activeSessionDao.getById(sessionId) ?: return false
        val session = entity.toDomain()
        val result = RuleEvaluator.consumeEmergencyPass(
            session = session,
            packageName = packageName,
            nowEpochMs = clockProvider.nowEpochMs(),
            nowElapsedMs = clockProvider.elapsedRealtimeMs()
        ) ?: return false

        activeSessionDao.upsert(ActiveSessionEntity.fromDomain(result.first))
        tempUnlockDao.upsert(TempUnlockEntity.fromDomain(result.second))
        refreshWidgetsSafely()
        return true
    }

    suspend fun saveRule(rule: BlockRule): Result<Long> {
        val nowEpoch = clockProvider.nowEpochMs()
        val nowElapsed = clockProvider.elapsedRealtimeMs()
        val zoneId = clockProvider.zoneId()
        val sessions = getActiveSessionsSnapshot()

        if (rule.id != 0L) {
            val existing = blockRuleDao.getById(rule.id)?.toDomain()
            if (existing != null && !RuleEvaluator.canModifyOrDeleteRule(existing, sessions, nowEpoch, nowElapsed, zoneId)) {
                return Result.failure(IllegalStateException("Rule is locked by Hard Mode"))
            }
        }
        val savedRule = if (rule.createdAtEpochMs == 0L) rule.copy(createdAtEpochMs = nowEpoch) else rule
        val id = blockRuleDao.upsert(BlockRuleEntity.fromDomain(savedRule))
        return Result.success(id)
    }

    suspend fun setRuleEnabled(rule: BlockRule, enabled: Boolean): Result<Unit> {
        val nowEpoch = clockProvider.nowEpochMs()
        val nowElapsed = clockProvider.elapsedRealtimeMs()
        val zoneId = clockProvider.zoneId()
        if (!enabled && !RuleEvaluator.canModifyOrDeleteRule(rule, getActiveSessionsSnapshot(), nowEpoch, nowElapsed, zoneId)) {
            return Result.failure(IllegalStateException("Rule is locked by Hard Mode"))
        }
        blockRuleDao.setEnabled(rule.id, enabled)
        return Result.success(Unit)
    }

    suspend fun deleteRule(rule: BlockRule): Result<Unit> {
        val nowEpoch = clockProvider.nowEpochMs()
        val nowElapsed = clockProvider.elapsedRealtimeMs()
        val zoneId = clockProvider.zoneId()
        if (!RuleEvaluator.canModifyOrDeleteRule(rule, getActiveSessionsSnapshot(), nowEpoch, nowElapsed, zoneId)) {
            return Result.failure(IllegalStateException("Rule is locked by Hard Mode"))
        }
        blockRuleDao.delete(BlockRuleEntity.fromDomain(rule))
        return Result.success(Unit)
    }

    suspend fun recordAppOpenEvent(packageName: String, dayBucketKey: String, wasBlocked: Boolean) {
        appOpenEventDao.insert(
            AppOpenEventEntity(
                packageName = packageName,
                timestampEpochMs = clockProvider.nowEpochMs(),
                dayBucketKey = dayBucketKey,
                wasBlocked = wasBlocked
            )
        )
    }

    suspend fun getOpenCountForPackage(packageName: String, dayBucketKey: String): Int =
        appOpenEventDao.countAllowedOpensForDay(packageName, dayBucketKey)

    suspend fun recordReclaimedAttempt(minutesEstimate: Int) {
        val settings = preferences.getSnapshot()
        val bucket = RuleEvaluator.currentDayBucketKey(
            clockProvider.nowEpochMs(),
            clockProvider.zoneId(),
            settings.dailyResetHour
        )
        preferences.incrementReclaimedToday(bucket, minutesEstimate)
    }

    suspend fun getTodayFocusedMinutes(): Int {
        val settings = preferences.getSnapshot()
        val zone = clockProvider.zoneId()
        val nowZoned = Instant.ofEpochMilli(clockProvider.nowEpochMs()).atZone(zone)
        val startOfDayMs = nowZoned.toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
        val totalMs = activeSessionDao.sumPlannedDurationSince(startOfDayMs)
        return (totalMs / 60_000L).toInt().coerceAtLeast(0)
    }

    private suspend fun updateStreakForToday() {
        val settings = preferences.getSnapshot()
        val todayIso = LocalDate.now(clockProvider.zoneId()).toString()
        val yesterdayIso = LocalDate.now(clockProvider.zoneId()).minusDays(1).toString()
        val nextStreak = when (settings.lastStreakDateIso) {
            todayIso -> settings.currentStreakDays.coerceAtLeast(1)
            yesterdayIso -> settings.currentStreakDays + 1
            else -> 1
        }
        preferences.updateStreak(nextStreak, todayIso)
    }

    suspend fun setOnboardingComplete(complete: Boolean) = preferences.setOnboardingComplete(complete)
    suspend fun setDistractingPackages(packages: Set<String>) = preferences.setDistractingPackages(packages)
    suspend fun setAlwaysAllowedPackages(packages: Set<String>) = preferences.setAlwaysAllowedPackages(packages)
    suspend fun setBlockYoutubeShorts(enabled: Boolean) = preferences.setBlockYoutubeShorts(enabled)
    suspend fun setBlockInstagramReels(enabled: Boolean) = preferences.setBlockInstagramReels(enabled)
    suspend fun setBlockBrowserDomains(enabled: Boolean) = preferences.setBlockBrowserDomains(enabled)
    suspend fun setBlockedDomains(domains: Set<String>) = preferences.setBlockedDomains(domains)
    suspend fun setHardModeSettingsGuard(enabled: Boolean) = preferences.setHardModeSettingsGuard(enabled)
    suspend fun setEnableDndByDefault(enabled: Boolean) = preferences.setEnableDndByDefault(enabled)
    suspend fun setEnableGrayscaleInFocus(enabled: Boolean) = preferences.setEnableGrayscaleInFocus(enabled)
    suspend fun setDailyResetHour(hour: Int) = preferences.setDailyResetHour(hour)

    suspend fun cleanupOldEvents() {
        val thirtyDaysAgo = clockProvider.nowEpochMs() - 30L * 24 * 60 * 60 * 1000L
        appOpenEventDao.deleteOlderThan(thirtyDaysAgo)
    }

    suspend fun refreshWidgetsSafely() {
        runCatching { SogliaGlanceWidget().updateAll(context) }
    }
}
