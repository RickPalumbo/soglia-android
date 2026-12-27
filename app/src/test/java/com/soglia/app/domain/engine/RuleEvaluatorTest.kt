package com.soglia.app.domain.engine

import com.soglia.app.core.model.ActiveSession
import com.soglia.app.core.model.BlockDecision
import com.soglia.app.core.model.BlockRule
import com.soglia.app.core.model.EncouragementTier
import com.soglia.app.core.model.ProtectionLevel
import com.soglia.app.core.model.RuleType
import com.soglia.app.core.model.TempUnlock
import com.soglia.app.core.model.UnlockSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class RuleEvaluatorTest {

    private val zone = ZoneId.of("Europe/Rome")
    private val socialPkg = "com.instagram.android"
    private val systemPkg = "com.android.systemui"
    private val allowedPkg = "com.google.android.apps.maps"

    private fun epochAt(date: LocalDate, hour: Int, minute: Int): Long =
        ZonedDateTime.of(date, LocalTime.of(hour, minute), zone).toInstant().toEpochMilli()

    private fun baseInput(
        pkg: String = socialPkg,
        nowEpochMs: Long = epochAt(LocalDate.of(2026, 12, 28), 15, 0), // Monday
        nowElapsedMs: Long = 10_000L,
        sessions: List<ActiveSession> = emptyList(),
        rules: List<BlockRule> = emptyList(),
        usage: Map<String, Int> = emptyMap(),
        opens: Map<String, Int> = emptyMap(),
        tempUnlocks: Map<String, TempUnlock> = emptyMap(),
        resetHour: Int = 0
    ) = RuleEvaluator.EvaluationInput(
        packageName = pkg,
        nowEpochMs = nowEpochMs,
        nowElapsedMs = nowElapsedMs,
        zoneId = zone,
        systemWhitelist = setOf(systemPkg, "com.soglia.app"),
        userAlwaysAllowed = setOf(allowedPkg),
        activeSessions = sessions,
        rules = rules,
        todayUsageMinutesByPackage = usage,
        todayOpenCountByPackage = opens,
        tempUnlocks = tempUnlocks,
        dailyResetHour = resetHour
    )

    @Test
    fun systemWhitelistAndAlwaysAllowedNeverBlocked() {
        val hardSession = ActiveSession(
            id = 1L,
            label = "Hard",
            protectionLevel = ProtectionLevel.HARD,
            targetPackages = setOf(systemPkg, allowedPkg, socialPkg),
            startEpochMs = 0L,
            endEpochMs = epochAt(LocalDate.of(2026, 12, 28), 18, 0),
            startElapsedRealtimeMs = 0L,
            durationMs = 3_600_000L
        )
        assertEquals(BlockDecision.Allowed, RuleEvaluator.evaluate(baseInput(pkg = systemPkg, sessions = listOf(hardSession))))
        assertEquals(BlockDecision.Allowed, RuleEvaluator.evaluate(baseInput(pkg = allowedPkg, sessions = listOf(hardSession))))
    }

    @Test
    fun overlappingRulesPickHighestProtectionLevelAndFurthestEndTime() {
        val monday = LocalDate.of(2026, 12, 28)
        val now = epochAt(monday, 15, 0)

        val lightLongRule = BlockRule(
            id = 10L,
            name = "Afternoon Light",
            ruleType = RuleType.SCHEDULE,
            protectionLevel = ProtectionLevel.LIGHT,
            targetPackages = setOf(socialPkg),
            startMinutesOfDay = 14 * 60,
            endMinutesOfDay = 20 * 60, // furthest expiry
            daysOfWeekMask = BlockRule.ALL_DAYS_MASK
        )
        val hardShortSession = ActiveSession(
            id = 20L,
            label = "Deep Focus",
            protectionLevel = ProtectionLevel.HARD,
            targetPackages = setOf(socialPkg),
            startEpochMs = epochAt(monday, 14, 30),
            endEpochMs = epochAt(monday, 16, 0),
            startElapsedRealtimeMs = 1_000L,
            durationMs = 90 * 60_000L,
            emergencyPassesTotal = 2,
            emergencyPassesUsed = 1
        )

        val decision = RuleEvaluator.evaluate(
            baseInput(nowEpochMs = now, nowElapsedMs = 31 * 60_000L, sessions = listOf(hardShortSession), rules = listOf(lightLongRule))
        ) as BlockDecision.Blocked

        assertEquals(ProtectionLevel.HARD, decision.protectionLevel)
        assertEquals(epochAt(monday, 20, 0), decision.blockUntilEpochMs)
        assertEquals("Deep Focus", decision.sourceLabel)
        assertTrue(decision.isSession)
        assertEquals(1, decision.emergencyPassesRemaining)
    }

    @Test
    fun overnightScheduleMatchesBeforeAndAfterMidnightOnCorrectDays() {
        val sleepRule = BlockRule(
            id = 1L,
            name = "Sonno",
            ruleType = RuleType.SCHEDULE,
            protectionLevel = ProtectionLevel.HARD,
            targetPackages = setOf(socialPkg),
            startMinutesOfDay = 23 * 60,
            endMinutesOfDay = 7 * 60 + 30,
            daysOfWeekMask = BlockRule.dayBit(1) // Monday night only
        )

        val mondayNight = ZonedDateTime.of(LocalDate.of(2026, 12, 28), LocalTime.of(23, 15), zone)
        val tuesdayEarly = ZonedDateTime.of(LocalDate.of(2026, 12, 29), LocalTime.of(6, 45), zone)
        val tuesdayMorningAfter = ZonedDateTime.of(LocalDate.of(2026, 12, 29), LocalTime.of(7, 30), zone)
        val mondayEarlyBefore = ZonedDateTime.of(LocalDate.of(2026, 12, 28), LocalTime.of(6, 45), zone)

        val expectedEnd = epochAt(LocalDate.of(2026, 12, 29), 7, 30)
        assertEquals(expectedEnd, RuleEvaluator.activeScheduleEndEpochMs(sleepRule, mondayNight))
        assertEquals(expectedEnd, RuleEvaluator.activeScheduleEndEpochMs(sleepRule, tuesdayEarly))
        assertNull(RuleEvaluator.activeScheduleEndEpochMs(sleepRule, tuesdayMorningAfter))
        assertNull(RuleEvaluator.activeScheduleEndEpochMs(sleepRule, mondayEarlyBefore))
    }

    @Test
    fun timeLimitAndOpenLimitTriggerAndRespectCustomResetHour() {
        val monday = LocalDate.of(2026, 12, 28)
        val nowLate = epochAt(monday, 2, 30) // Before 04:00 reset hour

        val timeRule = BlockRule(
            id = 2L,
            name = "30m Social",
            ruleType = RuleType.TIME_LIMIT,
            protectionLevel = ProtectionLevel.STANDARD,
            targetPackages = setOf(socialPkg),
            dailyLimitMinutes = 30
        )
        val openRule = BlockRule(
            id = 3L,
            name = "5 Opens",
            ruleType = RuleType.OPEN_LIMIT,
            protectionLevel = ProtectionLevel.HARD,
            targetPackages = setOf(socialPkg),
            dailyOpenLimit = 5
        )

        // Under both limits -> allowed
        assertEquals(
            BlockDecision.Allowed,
            RuleEvaluator.evaluate(
                baseInput(nowEpochMs = nowLate, rules = listOf(timeRule, openRule), usage = mapOf(socialPkg to 29), opens = mapOf(socialPkg to 4), resetHour = 4)
            )
        )

        // Open limit reached -> blocked with HARD until today 04:00
        val blocked = RuleEvaluator.evaluate(
            baseInput(nowEpochMs = nowLate, rules = listOf(timeRule, openRule), usage = mapOf(socialPkg to 35), opens = mapOf(socialPkg to 5), resetHour = 4)
        ) as BlockDecision.Blocked
        assertEquals(ProtectionLevel.HARD, blocked.protectionLevel)
        assertEquals(epochAt(monday, 4, 0), blocked.blockUntilEpochMs)
        assertEquals("2026-12-27", RuleEvaluator.currentDayBucketKey(nowLate, zone, resetHour = 4))
    }

    @Test
    fun emergencyPassDecrementsAndTemporaryUnlocksRespectHardMode() {
        val now = epochAt(LocalDate.of(2026, 12, 28), 10, 0)
        val session = ActiveSession(
            id = 5L,
            label = "Hard Study",
            protectionLevel = ProtectionLevel.HARD,
            targetPackages = setOf(socialPkg),
            startEpochMs = now - 60_000L,
            endEpochMs = now + 3_600_000L,
            startElapsedRealtimeMs = 10_000L,
            durationMs = 3_660_000L,
            emergencyPassesTotal = 1,
            emergencyPassesUsed = 0
        )

        // Light pause unlock MUST NOT bypass Hard Mode
        val lightUnlock = TempUnlock(socialPkg, now + 300_000L, 370_000L, UnlockSource.LIGHT_PAUSE)
        val stillBlocked = RuleEvaluator.evaluate(
            baseInput(nowEpochMs = now, nowElapsedMs = 70_000L, sessions = listOf(session), tempUnlocks = mapOf(socialPkg to lightUnlock))
        )
        assertTrue(stillBlocked is BlockDecision.Blocked)

        // Consume Emergency Pass -> succeeds once, unlocks for 5 min
        val passResult = RuleEvaluator.consumeEmergencyPass(session, socialPkg, now, 70_000L)
        assertNotNull(passResult)
        val (updatedSession, emergencyUnlock) = passResult!!
        assertEquals(1, updatedSession.emergencyPassesUsed)
        assertEquals(UnlockSource.EMERGENCY_PASS, emergencyUnlock.source)

        val allowedWithPass = RuleEvaluator.evaluate(
            baseInput(nowEpochMs = now + 10_000L, nowElapsedMs = 80_000L, sessions = listOf(updatedSession), tempUnlocks = mapOf(socialPkg to emergencyUnlock))
        )
        assertEquals(BlockDecision.Allowed, allowedWithPass)

        // Second pass attempt MUST fail
        assertNull(RuleEvaluator.consumeEmergencyPass(updatedSession, socialPkg, now + 20_000L, 90_000L))
    }

    @Test
    fun hardModeImmutabilityPreventsCancelAndOverlappingRuleEdit() {
        val monday = LocalDate.of(2026, 12, 28)
        val now = epochAt(monday, 11, 0)
        val hardSession = ActiveSession(
            id = 9L,
            label = "Locked",
            protectionLevel = ProtectionLevel.HARD,
            targetPackages = setOf(socialPkg),
            startEpochMs = now - 60_000L,
            endEpochMs = now + 1_800_000L,
            startElapsedRealtimeMs = 1_000L,
            durationMs = 1_860_000L
        )
        val overlappingRule = BlockRule(
            id = 12L,
            name = "Social Limit",
            ruleType = RuleType.TIME_LIMIT,
            protectionLevel = ProtectionLevel.LIGHT,
            targetPackages = setOf(socialPkg),
            dailyLimitMinutes = 20
        )

        assertFalse(RuleEvaluator.canCancelSession(hardSession, now, 61_000L))
        assertFalse(RuleEvaluator.canModifyOrDeleteRule(overlappingRule, listOf(hardSession), now, 61_000L, zone))

        // Wall-clock moved far forward does NOT prematurely end session thanks to monotonic guard
        val tamperedFutureNow = now + 10 * 3_600_000L
        assertTrue(RuleEvaluator.isSessionCurrentlyActive(hardSession, tamperedFutureNow, 61_000L))
        assertFalse(RuleEvaluator.canCancelSession(hardSession, tamperedFutureNow, 61_000L))

        // After monotonic time genuinely elapses, session ends and cancellation/edit is allowed
        val genuineEndElapsed = 1_000L + hardSession.durationMs + 5_000L
        assertFalse(RuleEvaluator.isSessionCurrentlyActive(hardSession, tamperedFutureNow, genuineEndElapsed))
        assertTrue(RuleEvaluator.canCancelSession(hardSession, tamperedFutureNow, genuineEndElapsed))
        assertTrue(RuleEvaluator.canModifyOrDeleteRule(overlappingRule, listOf(hardSession), tamperedFutureNow, genuineEndElapsed, zone))
    }

    @Test
    fun pomodoroPhaseRespectsBreakUnlockSetting() {
        val now = epochAt(LocalDate.of(2026, 12, 28), 10, 0)
        val pomoAllowInBreak = ActiveSession(
            id = 7L,
            label = "Pomodoro",
            protectionLevel = ProtectionLevel.STANDARD,
            targetPackages = setOf(socialPkg),
            startEpochMs = now,
            endEpochMs = now + 60 * 60_000L,
            startElapsedRealtimeMs = 1_000L,
            durationMs = 60 * 60_000L,
            isPomodoro = true,
            pomodoroWorkMinutes = 25,
            pomodoroBreakMinutes = 5,
            blockDuringPomodoroBreak = false
        )

        // At 10m -> work phase -> blocked
        assertTrue(
            RuleEvaluator.evaluate(baseInput(nowEpochMs = now + 10 * 60_000L, nowElapsedMs = 1_000L + 10 * 60_000L, sessions = listOf(pomoAllowInBreak)))
                is BlockDecision.Blocked
        )
        // At 26m -> break phase -> allowed when blockDuringPomodoroBreak = false
        assertEquals(
            BlockDecision.Allowed,
            RuleEvaluator.evaluate(baseInput(nowEpochMs = now + 26 * 60_000L, nowElapsedMs = 1_000L + 26 * 60_000L, sessions = listOf(pomoAllowInBreak)))
        )
        // At 31m -> cycle 2 work phase -> blocked again
        assertTrue(
            RuleEvaluator.evaluate(baseInput(nowEpochMs = now + 31 * 60_000L, nowElapsedMs = 1_000L + 31 * 60_000L, sessions = listOf(pomoAllowInBreak)))
                is BlockDecision.Blocked
        )
    }

    @Test
    fun unifiedActiveBlockCoversOvernightScheduleAndManualSession() {
        val tuesday = LocalDate.of(2026, 12, 29)
        val now = epochAt(tuesday, 6, 45)
        val sleepRule = BlockRule(
            id = 100L,
            name = "Sonno",
            ruleType = RuleType.SCHEDULE,
            protectionLevel = ProtectionLevel.STANDARD,
            targetPackages = setOf(socialPkg),
            startMinutesOfDay = 23 * 60,
            endMinutesOfDay = 7 * 60 + 30,
            daysOfWeekMask = BlockRule.ALL_DAYS_MASK
        )
        val morningBoost = ActiveSession(
            id = 200L,
            label = "Hard Boost",
            protectionLevel = ProtectionLevel.HARD,
            targetPackages = setOf(socialPkg, "com.google.android.youtube"),
            startEpochMs = epochAt(tuesday, 6, 30),
            endEpochMs = epochAt(tuesday, 7, 15),
            startElapsedRealtimeMs = 1_000L,
            durationMs = 45 * 60_000L
        )

        val unified = RuleEvaluator.computeUnifiedActiveBlock(
            nowEpochMs = now,
            nowElapsedMs = 1_000L + 15 * 60_000L,
            zoneId = zone,
            activeSessions = listOf(morningBoost),
            rules = listOf(sleepRule)
        )
        assertNotNull(unified)
        unified!!
        assertEquals(ProtectionLevel.HARD, unified.highestLevel)
        assertEquals(2, unified.protectedAppCount)
        assertEquals(epochAt(tuesday, 7, 30), unified.furthestEndEpochMs)
        assertEquals(epochAt(LocalDate.of(2026, 12, 28), 23, 0), unified.earliestStartEpochMs)
        assertEquals(EncouragementTier.MASTER, unified.encouragementTier)
        assertFalse(unified.isScheduledOnly)
        assertTrue(unified.progress in 0.85f..0.95f)
    }

    @Test
    fun nextUpcomingScheduleFindsEarliestFutureWindow() {
        val monday = LocalDate.of(2026, 12, 28)
        val now = epochAt(monday, 10, 0)
        val study = BlockRule(
            id = 1L,
            name = "Studio",
            ruleType = RuleType.SCHEDULE,
            startMinutesOfDay = 14 * 60,
            endMinutesOfDay = 18 * 60,
            daysOfWeekMask = BlockRule.ALL_DAYS_MASK
        )
        val sleep = BlockRule(
            id = 2L,
            name = "Sonno",
            ruleType = RuleType.SCHEDULE,
            startMinutesOfDay = 23 * 60,
            endMinutesOfDay = 7 * 60 + 30,
            daysOfWeekMask = BlockRule.ALL_DAYS_MASK
        )
        val next = RuleEvaluator.computeNextUpcomingSchedule(now, zone, listOf(sleep, study))
        assertNotNull(next)
        assertEquals("Studio", next!!.ruleName)
        assertTrue(next.isToday)
        assertEquals(epochAt(monday, 14, 0), next.startEpochMs)
    }
}
