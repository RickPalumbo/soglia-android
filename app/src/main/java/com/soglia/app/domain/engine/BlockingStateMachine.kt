package com.soglia.app.domain.engine

import com.soglia.app.core.model.ActiveSession
import com.soglia.app.core.model.AppSettingsState
import com.soglia.app.core.model.BlockDecision
import com.soglia.app.core.model.BlockRule
import com.soglia.app.core.model.TempUnlock
import com.soglia.app.core.time.ClockProvider
import com.soglia.app.core.util.SystemWhitelistProvider
import com.soglia.app.data.repository.AnalyticsRepository
import com.soglia.app.data.repository.FocusRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Event-driven coordinator called by SogliaAccessibilityService when a window changes.
 * Debounces open-count events (3s per package) to avoid double counting rapid relaunches.
 */
@Singleton
class BlockingStateMachine @Inject constructor(
    private val focusRepository: FocusRepository,
    private val analyticsRepository: AnalyticsRepository,
    private val systemWhitelistProvider: SystemWhitelistProvider,
    private val clockProvider: ClockProvider
) {
    @Volatile
    private var lastForegroundPackage: String? = null

    @Volatile
    private var lastOpenEventMs: Long = 0L

    @Volatile
    private var lastBlockedDispatchPkg: String? = null

    @Volatile
    private var lastBlockedDispatchMs: Long = 0L

    suspend fun evaluatePackage(
        packageName: String,
        recordOpenIfAllowedOrAttempt: Boolean = true
    ): BlockDecision {
        if (systemWhitelistProvider.isSystemProtected(packageName)) {
            if (packageName != lastForegroundPackage) {
                lastForegroundPackage = packageName
            }
            return BlockDecision.Allowed
        }

        val nowEpoch = clockProvider.nowEpochMs()
        val nowElapsed = clockProvider.elapsedRealtimeMs()
        val zoneId = clockProvider.zoneId()

        val settings: AppSettingsState = focusRepository.currentSettings()
        val sessions: List<ActiveSession> = focusRepository.getActiveSessionsSnapshot()
        val rules: List<BlockRule> = focusRepository.getEnabledRulesSnapshot()
        val tempUnlocks: Map<String, TempUnlock> = focusRepository.getTempUnlocksSnapshot()
        val dayBucket = RuleEvaluator.currentDayBucketKey(nowEpoch, zoneId, settings.dailyResetHour)

        // Lazy UsageStats query only if there is at least one enabled TIME_LIMIT rule covering this package
        val needsUsageLookup = rules.any {
            it.enabled && it.ruleType == com.soglia.app.core.model.RuleType.TIME_LIMIT && packageName in it.targetPackages
        }
        val usageMap = if (needsUsageLookup) {
            analyticsRepository.getTodayUsageMinutesMapCached()
        } else {
            emptyMap()
        }

        val needsOpenCountLookup = rules.any {
            it.enabled && it.ruleType == com.soglia.app.core.model.RuleType.OPEN_LIMIT && packageName in it.targetPackages
        }
        val currentOpens = if (needsOpenCountLookup) {
            focusRepository.getOpenCountForPackage(packageName, dayBucket)
        } else {
            0
        }

        val isNewTransition = packageName != lastForegroundPackage || (nowElapsed - lastOpenEventMs > OPEN_DEBOUNCE_MS)

        val decision = RuleEvaluator.evaluate(
            RuleEvaluator.EvaluationInput(
                packageName = packageName,
                nowEpochMs = nowEpoch,
                nowElapsedMs = nowElapsed,
                zoneId = zoneId,
                systemWhitelist = systemWhitelistProvider.getProtectedPackages(),
                userAlwaysAllowed = settings.alwaysAllowedPackages,
                activeSessions = sessions,
                rules = rules,
                todayUsageMinutesByPackage = usageMap,
                todayOpenCountByPackage = if (needsOpenCountLookup) mapOf(packageName to currentOpens) else emptyMap(),
                tempUnlocks = tempUnlocks,
                dailyResetHour = settings.dailyResetHour
            )
        )

        if (recordOpenIfAllowedOrAttempt && isNewTransition) {
            lastForegroundPackage = packageName
            lastOpenEventMs = nowElapsed
            val wasBlocked = decision is BlockDecision.Blocked
            focusRepository.recordAppOpenEvent(
                packageName = packageName,
                dayBucketKey = dayBucket,
                wasBlocked = wasBlocked
            )
            if (wasBlocked) {
                focusRepository.recordReclaimedAttempt(minutesEstimate = RECLAIMED_MINUTES_PER_BLOCK)
            }
        }

        return decision
    }

    fun shouldDispatchOverlayNow(packageName: String): Boolean {
        val now = clockProvider.elapsedRealtimeMs()
        if (packageName == lastBlockedDispatchPkg && (now - lastBlockedDispatchMs) < OVERLAY_COOLDOWN_MS) {
            return false
        }
        lastBlockedDispatchPkg = packageName
        lastBlockedDispatchMs = now
        return true
    }

    fun clearOverlayCooldown() {
        lastBlockedDispatchPkg = null
        lastBlockedDispatchMs = 0L
    }

    companion object {
        private const val OPEN_DEBOUNCE_MS = 3_000L
        private const val OVERLAY_COOLDOWN_MS = 600L
        private const val RECLAIMED_MINUTES_PER_BLOCK = 4
    }
}
