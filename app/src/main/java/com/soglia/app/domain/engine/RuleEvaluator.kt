package com.soglia.app.domain.engine

import com.soglia.app.core.model.ActiveSession
import com.soglia.app.core.model.BlockDecision
import com.soglia.app.core.model.BlockReasonKind
import com.soglia.app.core.model.BlockRule
import com.soglia.app.core.model.EncouragementTier
import com.soglia.app.core.model.PomodoroPhase
import com.soglia.app.core.model.ProtectionLevel
import com.soglia.app.core.model.RuleType
import com.soglia.app.core.model.TempUnlock
import com.soglia.app.core.model.UnifiedActiveBlock
import com.soglia.app.core.model.UnlockSource
import com.soglia.app.core.model.UpcomingScheduleInfo
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Pure Kotlin deterministic rule evaluator.
 * Zero Android framework imports so all edge cases are strictly unit-tested on JVM.
 */
object RuleEvaluator {

    const val EMERGENCY_PASS_DURATION_MS = 5 * 60 * 1000L
    const val LIGHT_UNLOCK_DURATION_MS = 5 * 60 * 1000L
    const val STANDARD_UNLOCK_DURATION_MS = 5 * 60 * 1000L

    data class EvaluationInput(
        val packageName: String,
        val nowEpochMs: Long,
        val nowElapsedMs: Long,
        val zoneId: ZoneId,
        val systemWhitelist: Set<String>,
        val userAlwaysAllowed: Set<String>,
        val activeSessions: List<ActiveSession>,
        val rules: List<BlockRule>,
        val todayUsageMinutesByPackage: Map<String, Int>,
        val todayOpenCountByPackage: Map<String, Int>,
        val tempUnlocks: Map<String, TempUnlock>,
        val dailyResetHour: Int = 0
    )

    private data class Candidate(
        val id: Long,
        val label: String,
        val isSession: Boolean,
        val protectionLevel: ProtectionLevel,
        val blockUntilEpochMs: Long,
        val emergencyPassesTotal: Int = 0,
        val emergencyPassesUsed: Int = 0
    )

    fun evaluate(input: EvaluationInput): BlockDecision {
        val pkg = input.packageName
        if (pkg.isBlank() || pkg in input.systemWhitelist || pkg in input.userAlwaysAllowed) {
            return BlockDecision.Allowed
        }

        val candidates = mutableListOf<Candidate>()
        val nextResetEpochMs = computeNextDailyResetEpochMs(
            nowEpochMs = input.nowEpochMs,
            zoneId = input.zoneId,
            resetHour = input.dailyResetHour
        )

        // 1. Immediate / Pomodoro active sessions
        for (session in input.activeSessions) {
            if (!isSessionCurrentlyActive(session, input.nowEpochMs, input.nowElapsedMs)) continue
            if (pkg !in session.targetPackages) continue

            if (session.isPomodoro && !session.blockDuringPomodoroBreak) {
                val phase = computePomodoroPhase(session, input.nowEpochMs, input.nowElapsedMs)
                if (phase?.isBreak == true) continue
            }

            val effectiveEnd = effectiveSessionEndEpochMs(session, input.nowEpochMs, input.nowElapsedMs)
            candidates += Candidate(
                id = session.id,
                label = session.label,
                isSession = true,
                protectionLevel = session.protectionLevel,
                blockUntilEpochMs = effectiveEnd,
                emergencyPassesTotal = session.emergencyPassesTotal,
                emergencyPassesUsed = session.emergencyPassesUsed
            )
        }

        // 2. Recurring / Limit rules
        val nowZoned = Instant.ofEpochMilli(input.nowEpochMs).atZone(input.zoneId)
        for (rule in input.rules) {
            if (!rule.enabled) continue
            if (pkg !in rule.targetPackages) continue

            when (rule.ruleType) {
                RuleType.SCHEDULE -> {
                    val scheduleEndEpoch = activeScheduleEndEpochMs(rule, nowZoned) ?: continue
                    candidates += Candidate(
                        id = rule.id,
                        label = rule.name,
                        isSession = false,
                        protectionLevel = rule.protectionLevel,
                        blockUntilEpochMs = scheduleEndEpoch,
                        emergencyPassesTotal = rule.emergencyPassesAllowed,
                        emergencyPassesUsed = 0
                    )
                }

                RuleType.TIME_LIMIT -> {
                    val used = input.todayUsageMinutesByPackage[pkg] ?: 0
                    if (rule.dailyLimitMinutes >= 0 && used >= rule.dailyLimitMinutes) {
                        candidates += Candidate(
                            id = rule.id,
                            label = rule.name,
                            isSession = false,
                            protectionLevel = rule.protectionLevel,
                            blockUntilEpochMs = nextResetEpochMs
                        )
                    }
                }

                RuleType.OPEN_LIMIT -> {
                    val opens = input.todayOpenCountByPackage[pkg] ?: 0
                    if (rule.dailyOpenLimit >= 0 && opens >= rule.dailyOpenLimit) {
                        candidates += Candidate(
                            id = rule.id,
                            label = rule.name,
                            isSession = false,
                            protectionLevel = rule.protectionLevel,
                            blockUntilEpochMs = nextResetEpochMs
                        )
                    }
                }
            }
        }

        if (candidates.isEmpty()) return BlockDecision.Allowed

        // Conflict resolution: highest protection level wins; end time is the furthest expiry across all active candidates.
        val winningLevel = candidates.maxOf { it.protectionLevel }
        val furthestEndEpochMs = candidates.maxOf { it.blockUntilEpochMs }

        // Prefer an active session at the winning level so Emergency Pass counts are accurate.
        val representative = candidates
            .filter { it.protectionLevel == winningLevel }
            .sortedWith(compareByDescending<Candidate> { it.isSession }.thenByDescending { it.blockUntilEpochMs })
            .first()

        // Temporary unlocks check
        val unlock = input.tempUnlocks[pkg]
        if (unlock != null && isTempUnlockActive(unlock, input.nowEpochMs, input.nowElapsedMs)) {
            val overridesWinningLevel = when (unlock.source) {
                UnlockSource.EMERGENCY_PASS -> true
                UnlockSource.LIGHT_PAUSE, UnlockSource.STANDARD_FRICTION -> winningLevel != ProtectionLevel.HARD
            }
            if (overridesWinningLevel) {
                return BlockDecision.Allowed
            }
        }

        val remainingMs = (furthestEndEpochMs - input.nowEpochMs).coerceAtLeast(0L)
        return BlockDecision.Blocked(
            packageName = pkg,
            protectionLevel = winningLevel,
            sourceId = representative.id,
            sourceLabel = representative.label,
            isSession = representative.isSession,
            blockUntilEpochMs = furthestEndEpochMs,
            remainingMs = remainingMs,
            emergencyPassesTotal = representative.emergencyPassesTotal,
            emergencyPassesUsed = representative.emergencyPassesUsed,
            reasonKind = BlockReasonKind.RULE
        )
    }

    /**
     * Computes remaining session duration with monotonic clock tamper protection.
     * If the user sets the wall clock forward while the device has not rebooted,
     * the monotonic clock prevents premature termination.
     */
    fun effectiveSessionRemainingMs(
        session: ActiveSession,
        nowEpochMs: Long,
        nowElapsedMs: Long
    ): Long {
        if (!session.isActive) return 0L
        val wallRemaining = session.endEpochMs - nowEpochMs
        val monotonicRemaining = if (
            session.startElapsedRealtimeMs > 0L &&
            nowElapsedMs >= session.startElapsedRealtimeMs
        ) {
            (session.startElapsedRealtimeMs + session.durationMs) - nowElapsedMs
        } else {
            // Device rebooted (elapsedRealtime reset) or unit test without monotonic anchor
            wallRemaining
        }
        return maxOf(wallRemaining, monotonicRemaining).coerceAtLeast(0L)
    }

    fun effectiveSessionEndEpochMs(
        session: ActiveSession,
        nowEpochMs: Long,
        nowElapsedMs: Long
    ): Long {
        val remaining = effectiveSessionRemainingMs(session, nowEpochMs, nowElapsedMs)
        return nowEpochMs + remaining
    }

    fun isSessionCurrentlyActive(
        session: ActiveSession,
        nowEpochMs: Long,
        nowElapsedMs: Long
    ): Boolean = session.isActive && effectiveSessionRemainingMs(session, nowEpochMs, nowElapsedMs) > 0L

    fun isTempUnlockActive(
        unlock: TempUnlock,
        nowEpochMs: Long,
        nowElapsedMs: Long
    ): Boolean {
        val wallValid = nowEpochMs < unlock.expiresAtEpochMs
        val monotonicValid = if (unlock.expiresAtElapsedMs > 0L && nowElapsedMs > 0L) {
            // Detect reboot: if current elapsedRealtime is way smaller than expected window, fall back to wall clock
            val looksPreReboot = nowElapsedMs <= unlock.expiresAtElapsedMs
            val likelyRebooted = (unlock.expiresAtElapsedMs - nowElapsedMs) > (EMERGENCY_PASS_DURATION_MS * 2)
            if (likelyRebooted) wallValid else looksPreReboot
        } else {
            true
        }
        return wallValid && monotonicValid
    }

    fun computePomodoroPhase(
        session: ActiveSession,
        nowEpochMs: Long,
        nowElapsedMs: Long
    ): PomodoroPhase? {
        if (!session.isPomodoro) return null
        val workMs = session.pomodoroWorkMinutes.coerceAtLeast(1) * 60_000L
        val breakMs = session.pomodoroBreakMinutes.coerceAtLeast(1) * 60_000L
        val cycleMs = workMs + breakMs

        val elapsedInSession = if (
            session.startElapsedRealtimeMs > 0L &&
            nowElapsedMs >= session.startElapsedRealtimeMs
        ) {
            nowElapsedMs - session.startElapsedRealtimeMs
        } else {
            (nowEpochMs - session.startEpochMs).coerceAtLeast(0L)
        }

        val cycleIndex = (elapsedInSession / cycleMs).toInt()
        val posInCycle = elapsedInSession % cycleMs
        return if (posInCycle < workMs) {
            PomodoroPhase(isBreak = false, remainingMs = workMs - posInCycle, cycleIndex = cycleIndex)
        } else {
            PomodoroPhase(isBreak = true, remainingMs = cycleMs - posInCycle, cycleIndex = cycleIndex)
        }
    }

    /**
     * Returns (startEpochMs, endEpochMs) when the schedule is active at [nowZoned], or null if inactive.
     * Properly handles overnight ranges (e.g., 23:00 -> 07:30) and DST transitions via ZonedDateTime.
     */
    fun activeScheduleBoundsEpochMs(rule: BlockRule, nowZoned: ZonedDateTime): Pair<Long, Long>? {
        if (rule.ruleType != RuleType.SCHEDULE || !rule.enabled) return null
        val startMin = rule.startMinutesOfDay.coerceIn(0, 1439)
        val endMin = rule.endMinutesOfDay.coerceIn(0, 1439)
        if (startMin == endMin) return null // zero-length ambiguous schedule

        val currentMin = nowZoned.hour * 60 + nowZoned.minute
        val todayBit = BlockRule.dayBit(nowZoned.dayOfWeek.value)
        val yesterdayBit = BlockRule.dayBit(nowZoned.minusDays(1).dayOfWeek.value)

        return if (startMin < endMin) {
            // Same-day schedule
            val dayActive = (rule.daysOfWeekMask and todayBit) != 0
            if (dayActive && currentMin in startMin until endMin) {
                val start = zonedAtMinutes(nowZoned.toLocalDate(), startMin, nowZoned.zone).toInstant().toEpochMilli()
                val end = zonedAtMinutes(nowZoned.toLocalDate(), endMin, nowZoned.zone).toInstant().toEpochMilli()
                start to end
            } else {
                null
            }
        } else {
            // Overnight schedule spanning midnight (e.g. 23:00 -> 07:30)
            val startedToday = (rule.daysOfWeekMask and todayBit) != 0 && currentMin >= startMin
            val startedYesterday = (rule.daysOfWeekMask and yesterdayBit) != 0 && currentMin < endMin
            when {
                startedToday -> {
                    val start = zonedAtMinutes(nowZoned.toLocalDate(), startMin, nowZoned.zone).toInstant().toEpochMilli()
                    val end = zonedAtMinutes(nowZoned.toLocalDate().plusDays(1), endMin, nowZoned.zone).toInstant().toEpochMilli()
                    start to end
                }
                startedYesterday -> {
                    val start = zonedAtMinutes(nowZoned.toLocalDate().minusDays(1), startMin, nowZoned.zone).toInstant().toEpochMilli()
                    val end = zonedAtMinutes(nowZoned.toLocalDate(), endMin, nowZoned.zone).toInstant().toEpochMilli()
                    start to end
                }
                else -> null
            }
        }
    }

    /**
     * Returns the exact epoch ms when the schedule ends if active at [nowZoned], or null if inactive.
     */
    fun activeScheduleEndEpochMs(rule: BlockRule, nowZoned: ZonedDateTime): Long? =
        activeScheduleBoundsEpochMs(rule, nowZoned)?.second

    private fun zonedAtMinutes(date: LocalDate, minutesOfDay: Int, zoneId: ZoneId): ZonedDateTime {
        val time = LocalTime.of(minutesOfDay / 60, minutesOfDay % 60)
        return ZonedDateTime.of(date, time, zoneId)
    }

    /**
     * Aggregates all currently active manual/Pomodoro sessions AND active SCHEDULE rules
     * into a single unified live block summary for the Home 2.0 timer hero.
     */
    fun computeUnifiedActiveBlock(
        nowEpochMs: Long,
        nowElapsedMs: Long,
        zoneId: ZoneId,
        activeSessions: List<ActiveSession>,
        rules: List<BlockRule>
    ): UnifiedActiveBlock? {
        val nowZoned = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)

        val liveSessions = activeSessions.filter { session ->
            if (!isSessionCurrentlyActive(session, nowEpochMs, nowElapsedMs)) return@filter false
            if (session.isPomodoro && !session.blockDuringPomodoroBreak) {
                val phase = computePomodoroPhase(session, nowEpochMs, nowElapsedMs)
                if (phase?.isBreak == true) return@filter false
            }
            true
        }

        val liveSchedules = rules.mapNotNull { rule ->
            val bounds = activeScheduleBoundsEpochMs(rule, nowZoned) ?: return@mapNotNull null
            rule to bounds
        }

        if (liveSessions.isEmpty() && liveSchedules.isEmpty()) return null

        val sessionStarts = liveSessions.map { s ->
            val remaining = effectiveSessionRemainingMs(s, nowEpochMs, nowElapsedMs)
            val effectiveEnd = nowEpochMs + remaining
            (effectiveEnd - s.durationMs).coerceAtMost(nowEpochMs)
        }
        val sessionEnds = liveSessions.map { effectiveSessionEndEpochMs(it, nowEpochMs, nowElapsedMs) }

        val scheduleStarts = liveSchedules.map { it.second.first }
        val scheduleEnds = liveSchedules.map { it.second.second }

        val earliestStart = (sessionStarts + scheduleStarts).minOrNull() ?: nowEpochMs
        val furthestEnd = (sessionEnds + scheduleEnds).maxOrNull() ?: nowEpochMs

        val totalMs = (furthestEnd - earliestStart).coerceAtLeast(1L)
        val elapsedMs = (nowEpochMs - earliestStart).coerceAtLeast(0L)
        val remainingMs = (furthestEnd - nowEpochMs).coerceAtLeast(0L)
        val progress = (elapsedMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)

        val allLevels = liveSessions.map { it.protectionLevel } + liveSchedules.map { it.first.protectionLevel }
        val highestLevel = allLevels.maxByOrNull { it.severity } ?: ProtectionLevel.STANDARD

        val labels = (liveSessions.map { it.label } + liveSchedules.map { it.first.name }).distinct()
        val protectedApps = buildSet {
            liveSessions.forEach { addAll(it.targetPackages) }
            liveSchedules.forEach { addAll(it.first.targetPackages) }
        }

        val primarySession = liveSessions
            .sortedWith(compareByDescending<ActiveSession> { it.protectionLevel.severity }.thenByDescending { it.endEpochMs })
            .firstOrNull()

        val elapsedMinutes = elapsedMs / 60_000L
        val tier = when {
            elapsedMinutes < 10L -> EncouragementTier.STARTING
            elapsedMinutes < 30L -> EncouragementTier.FLOWING
            elapsedMinutes < 60L -> EncouragementTier.DEEP_FLOW
            else -> EncouragementTier.MASTER
        }

        return UnifiedActiveBlock(
            activeLabels = labels,
            highestLevel = highestLevel,
            earliestStartEpochMs = earliestStart,
            furthestEndEpochMs = furthestEnd,
            elapsedMs = elapsedMs,
            remainingMs = remainingMs,
            progress = progress,
            protectedAppCount = protectedApps.size,
            primarySession = primarySession,
            isScheduledOnly = liveSessions.isEmpty(),
            encouragementTier = tier
        )
    }

    /**
     * Scans enabled SCHEDULE rules across the next 7 days to locate the earliest upcoming start.
     */
    fun computeNextUpcomingSchedule(
        nowEpochMs: Long,
        zoneId: ZoneId,
        rules: List<BlockRule>
    ): UpcomingScheduleInfo? {
        val scheduleRules = rules.filter {
            it.enabled && it.ruleType == RuleType.SCHEDULE && it.startMinutesOfDay != it.endMinutesOfDay
        }
        if (scheduleRules.isEmpty()) return null

        val nowZoned = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
        val today = nowZoned.toLocalDate()
        var best: UpcomingScheduleInfo? = null

        for (dayOffset in 0L..7L) {
            val candidateDate = today.plusDays(dayOffset)
            val dayBit = BlockRule.dayBit(candidateDate.dayOfWeek.value)
            for (rule in scheduleRules) {
                if ((rule.daysOfWeekMask and dayBit) == 0) continue
                val startMin = rule.startMinutesOfDay.coerceIn(0, 1439)
                val startEpoch = zonedAtMinutes(candidateDate, startMin, zoneId).toInstant().toEpochMilli()
                if (startEpoch <= nowEpochMs) continue
                if (best == null || startEpoch < best.startEpochMs) {
                    best = UpcomingScheduleInfo(
                        ruleName = rule.name,
                        startEpochMs = startEpoch,
                        isToday = dayOffset == 0L
                    )
                }
            }
            if (best != null) break
        }
        return best
    }

    /**
     * Returns the next daily reset boundary epoch ms after [nowEpochMs].
     */
    fun computeNextDailyResetEpochMs(
        nowEpochMs: Long,
        zoneId: ZoneId,
        resetHour: Int
    ): Long {
        val safeHour = resetHour.coerceIn(0, 23)
        val nowZoned = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
        val todayReset = ZonedDateTime.of(nowZoned.toLocalDate(), LocalTime.of(safeHour, 0), zoneId)
        val nextReset = if (nowZoned.isBefore(todayReset)) todayReset else todayReset.plusDays(1)
        return nextReset.toInstant().toEpochMilli()
    }

    /**
     * Returns the day-bucket ISO string respecting custom daily reset hour.
     * e.g., with resetHour = 4, 02:30 on Tuesday still belongs to Monday's bucket.
     */
    fun currentDayBucketKey(
        nowEpochMs: Long,
        zoneId: ZoneId,
        resetHour: Int
    ): String {
        val safeHour = resetHour.coerceIn(0, 23)
        val nowZoned = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
        val bucketDate = if (nowZoned.hour < safeHour) nowZoned.toLocalDate().minusDays(1) else nowZoned.toLocalDate()
        return bucketDate.toString()
    }

    /**
     * Hard Mode immutability: returns false when attempting to cancel an active Hard Mode session.
     */
    fun canCancelSession(
        session: ActiveSession,
        nowEpochMs: Long,
        nowElapsedMs: Long
    ): Boolean {
        if (!isSessionCurrentlyActive(session, nowEpochMs, nowElapsedMs)) return true
        return session.protectionLevel != ProtectionLevel.HARD
    }

    /**
     * Hard Mode immutability: returns false if modifying/deleting [rule] would weaken
     * an active Hard Mode session or an active Hard Mode rule.
     */
    fun canModifyOrDeleteRule(
        rule: BlockRule,
        activeSessions: List<ActiveSession>,
        nowEpochMs: Long,
        nowElapsedMs: Long,
        zoneId: ZoneId
    ): Boolean {
        val nowZoned = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
        // Cannot modify/delete a Hard Mode rule while it is actively blocking
        if (rule.protectionLevel == ProtectionLevel.HARD && rule.enabled) {
            if (rule.ruleType == RuleType.SCHEDULE && activeScheduleEndEpochMs(rule, nowZoned) != null) {
                return false
            }
        }
        // Cannot modify/delete any rule overlapping an active Hard Mode session
        val hasOverlappingHardSession = activeSessions.any { session ->
            session.protectionLevel == ProtectionLevel.HARD &&
                isSessionCurrentlyActive(session, nowEpochMs, nowElapsedMs) &&
                session.targetPackages.intersect(rule.targetPackages).isNotEmpty()
        }
        return !hasOverlappingHardSession
    }

    /**
     * Consumes one Emergency Pass from an active Hard Mode session.
     * Returns updated session and 5-minute TempUnlock, or null if exhausted/inactive.
     */
    fun consumeEmergencyPass(
        session: ActiveSession,
        packageName: String,
        nowEpochMs: Long,
        nowElapsedMs: Long
    ): Pair<ActiveSession, TempUnlock>? {
        if (!isSessionCurrentlyActive(session, nowEpochMs, nowElapsedMs)) return null
        if (session.emergencyPassesUsed >= session.emergencyPassesTotal) return null

        val updatedSession = session.copy(emergencyPassesUsed = session.emergencyPassesUsed + 1)
        val unlock = TempUnlock(
            packageName = packageName,
            expiresAtEpochMs = nowEpochMs + EMERGENCY_PASS_DURATION_MS,
            expiresAtElapsedMs = if (nowElapsedMs > 0L) nowElapsedMs + EMERGENCY_PASS_DURATION_MS else 0L,
            source = UnlockSource.EMERGENCY_PASS
        )
        return updatedSession to unlock
    }
}
