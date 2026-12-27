package com.soglia.app.core.model

enum class ProtectionLevel(val severity: Int) {
    LIGHT(1),
    STANDARD(2),
    HARD(3);

    companion object {
        fun maxOf(a: ProtectionLevel, b: ProtectionLevel): ProtectionLevel =
            if (a.severity >= b.severity) a else b
    }
}

enum class RuleType {
    SCHEDULE,
    TIME_LIMIT,
    OPEN_LIMIT
}

enum class AppGroupPreset {
    SOCIAL,
    VIDEO,
    GAMES,
    MESSAGING,
    CUSTOM
}

enum class UnlockSource {
    LIGHT_PAUSE,
    STANDARD_FRICTION,
    EMERGENCY_PASS
}

enum class BlockReasonKind {
    RULE,
    CONTENT_FILTER,
    SETTINGS_GUARD
}

data class BlockRule(
    val id: Long = 0L,
    val name: String,
    val ruleType: RuleType,
    val protectionLevel: ProtectionLevel = ProtectionLevel.STANDARD,
    val enabled: Boolean = true,
    val targetPackages: Set<String> = emptySet(),
    val presetGroup: AppGroupPreset = AppGroupPreset.CUSTOM,
    /** Minutes from midnight [0..1439] for SCHEDULE rules. */
    val startMinutesOfDay: Int = 9 * 60,
    /** Minutes from midnight [0..1439] for SCHEDULE rules. If < start, spans midnight. */
    val endMinutesOfDay: Int = 18 * 60,
    /** Bitmask Mon=1 (1<<0) .. Sun=64 (1<<6). */
    val daysOfWeekMask: Int = ALL_DAYS_MASK,
    val dailyLimitMinutes: Int = 30,
    val dailyOpenLimit: Int = 5,
    val emergencyPassesAllowed: Int = 1,
    val createdAtEpochMs: Long = 0L
) {
    val isOvernight: Boolean
        get() = ruleType == RuleType.SCHEDULE && startMinutesOfDay > endMinutesOfDay

    companion object {
        const val ALL_DAYS_MASK = 0b1111111
        const val WEEKDAYS_MASK = 0b0011111
        const val WEEKENDS_MASK = 0b1100000

        /** isoDayOfWeek: 1 = Monday .. 7 = Sunday */
        fun dayBit(isoDayOfWeek: Int): Int = 1 shl (isoDayOfWeek - 1)
    }
}

data class ActiveSession(
    val id: Long = 0L,
    val label: String,
    val protectionLevel: ProtectionLevel,
    val targetPackages: Set<String>,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val startElapsedRealtimeMs: Long,
    val durationMs: Long,
    val isPomodoro: Boolean = false,
    val pomodoroWorkMinutes: Int = 25,
    val pomodoroBreakMinutes: Int = 5,
    val blockDuringPomodoroBreak: Boolean = true,
    val emergencyPassesTotal: Int = 0,
    val emergencyPassesUsed: Int = 0,
    val isActive: Boolean = true,
    val endedEarly: Boolean = false,
    val enableDnd: Boolean = false
) {
    val emergencyPassesRemaining: Int
        get() = (emergencyPassesTotal - emergencyPassesUsed).coerceAtLeast(0)
}

data class TempUnlock(
    val packageName: String,
    val expiresAtEpochMs: Long,
    val expiresAtElapsedMs: Long,
    val source: UnlockSource
)

sealed interface BlockDecision {
    data object Allowed : BlockDecision

    data class Blocked(
        val packageName: String,
        val protectionLevel: ProtectionLevel,
        val sourceId: Long,
        val sourceLabel: String,
        val isSession: Boolean,
        val blockUntilEpochMs: Long,
        val remainingMs: Long,
        val emergencyPassesTotal: Int = 0,
        val emergencyPassesUsed: Int = 0,
        val reasonKind: BlockReasonKind = BlockReasonKind.RULE,
        val filterLabel: String? = null
    ) : BlockDecision {
        val emergencyPassesRemaining: Int
            get() = (emergencyPassesTotal - emergencyPassesUsed).coerceAtLeast(0)
    }
}

data class PomodoroPhase(
    val isBreak: Boolean,
    val remainingMs: Long,
    val cycleIndex: Int
)

data class FocusScoreBreakdown(
    val score: Int,
    val baseScore: Int,
    val focusBonus: Int,
    val streakBonus: Int,
    val distractionPenalty: Int,
    val focusedMinutes: Int,
    val distractingMinutes: Int,
    val streakDays: Int
)

data class BrainDumpNote(
    val id: Long = 0L,
    val content: String,
    val sourcePackage: String? = null,
    val reasonTag: String? = null,
    val createdAtEpochMs: Long,
    val isResolved: Boolean = false
)

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val suggestedGroup: AppGroupPreset
)

data class AppUsageSummary(
    val packageName: String,
    val appName: String,
    val usageMinutes: Int,
    val openCount: Int,
    val isDistracting: Boolean
)

data class DailyUsagePoint(
    val dateIso: String,
    val dayLabel: String,
    val focusedMinutes: Int,
    val distractingMinutes: Int,
    val reclaimedMinutes: Int,
    val focusScore: Int
)

data class PermissionSnapshot(
    val accessibilityEnabled: Boolean,
    val usageStatsGranted: Boolean,
    val overlayGranted: Boolean,
    val notificationsGranted: Boolean,
    val dndPolicyGranted: Boolean,
    val batteryUnrestricted: Boolean,
    val deviceAdminActive: Boolean,
    val exactAlarmsAllowed: Boolean,
    val writeSecureSettingsGranted: Boolean
) {
    val essentialMissingCount: Int
        get() = listOf(accessibilityEnabled, usageStatsGranted).count { !it }

    val recommendedMissingCount: Int
        get() = listOf(
            accessibilityEnabled,
            usageStatsGranted,
            overlayGranted,
            notificationsGranted,
            batteryUnrestricted
        ).count { !it }
}

data class AppSettingsState(
    val onboardingComplete: Boolean = false,
    val distractingPackages: Set<String> = emptySet(),
    val alwaysAllowedPackages: Set<String> = emptySet(),
    val blockYoutubeShorts: Boolean = false,
    val blockInstagramReels: Boolean = false,
    val blockBrowserDomains: Boolean = false,
    val blockedDomains: Set<String> = DEFAULT_BLOCKED_DOMAINS,
    val hardModeSettingsGuard: Boolean = true,
    val enableDndByDefault: Boolean = false,
    val enableGrayscaleInFocus: Boolean = false,
    val dailyResetHour: Int = 0,
    val currentStreakDays: Int = 0,
    val lastStreakDateIso: String = "",
    val defaultQuickMinutes: Int = 45,
    val reclaimedMinutesToday: Int = 0,
    val reclaimedDateIso: String = "",
    val blockedAttemptsToday: Int = 0
) {
    companion object {
        val DEFAULT_BLOCKED_DOMAINS = setOf(
            "instagram.com",
            "tiktok.com",
            "x.com",
            "twitter.com",
            "reddit.com",
            "facebook.com",
            "youtube.com"
        )
    }
}

// --- Soglia 2.0: Unified Active Block & Wellness Reminders ---

enum class EncouragementTier {
    STARTING,
    FLOWING,
    DEEP_FLOW,
    MASTER
}

data class UnifiedActiveBlock(
    val activeLabels: List<String>,
    val highestLevel: ProtectionLevel,
    val earliestStartEpochMs: Long,
    val furthestEndEpochMs: Long,
    val elapsedMs: Long,
    val remainingMs: Long,
    val progress: Float,
    val protectedAppCount: Int,
    val primarySession: ActiveSession?,
    val isScheduledOnly: Boolean,
    val encouragementTier: EncouragementTier
)

data class UpcomingScheduleInfo(
    val ruleName: String,
    val startEpochMs: Long,
    val isToday: Boolean
)

enum class WellnessReminderIcon {
    WATER,
    EYES,
    POSTURE,
    BREATHE,
    CUSTOM
}

data class WellnessReminder(
    val id: Long = 0L,
    val title: String,
    val message: String,
    val icon: WellnessReminderIcon = WellnessReminderIcon.WATER,
    val intervalMinutes: Int = 45,
    val enabled: Boolean = false,
    val onlyDuringFocus: Boolean = false,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 8,
    val completedTodayCount: Int = 0,
    val lastCompletedDateIso: String = "",
    val nextTriggerEpochMs: Long = 0L
)
