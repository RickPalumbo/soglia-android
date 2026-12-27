package com.soglia.app.data.local.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.soglia.app.core.model.ActiveSession
import com.soglia.app.core.model.AppGroupPreset
import com.soglia.app.core.model.BlockRule
import com.soglia.app.core.model.BrainDumpNote
import com.soglia.app.core.model.ProtectionLevel
import com.soglia.app.core.model.RuleType
import com.soglia.app.core.model.TempUnlock
import com.soglia.app.core.model.UnlockSource
import com.soglia.app.core.model.WellnessReminder
import com.soglia.app.core.model.WellnessReminderIcon

@Entity(tableName = "block_rules")
data class BlockRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val ruleType: RuleType,
    val protectionLevel: ProtectionLevel,
    val enabled: Boolean,
    val targetPackages: Set<String>,
    val presetGroup: AppGroupPreset,
    val startMinutesOfDay: Int,
    val endMinutesOfDay: Int,
    val daysOfWeekMask: Int,
    val dailyLimitMinutes: Int,
    val dailyOpenLimit: Int,
    val emergencyPassesAllowed: Int,
    val createdAtEpochMs: Long
) {
    fun toDomain(): BlockRule = BlockRule(
        id = id,
        name = name,
        ruleType = ruleType,
        protectionLevel = protectionLevel,
        enabled = enabled,
        targetPackages = targetPackages,
        presetGroup = presetGroup,
        startMinutesOfDay = startMinutesOfDay,
        endMinutesOfDay = endMinutesOfDay,
        daysOfWeekMask = daysOfWeekMask,
        dailyLimitMinutes = dailyLimitMinutes,
        dailyOpenLimit = dailyOpenLimit,
        emergencyPassesAllowed = emergencyPassesAllowed,
        createdAtEpochMs = createdAtEpochMs
    )

    companion object {
        fun fromDomain(rule: BlockRule): BlockRuleEntity = BlockRuleEntity(
            id = rule.id,
            name = rule.name,
            ruleType = rule.ruleType,
            protectionLevel = rule.protectionLevel,
            enabled = rule.enabled,
            targetPackages = rule.targetPackages,
            presetGroup = rule.presetGroup,
            startMinutesOfDay = rule.startMinutesOfDay,
            endMinutesOfDay = rule.endMinutesOfDay,
            daysOfWeekMask = rule.daysOfWeekMask,
            dailyLimitMinutes = rule.dailyLimitMinutes,
            dailyOpenLimit = rule.dailyOpenLimit,
            emergencyPassesAllowed = rule.emergencyPassesAllowed,
            createdAtEpochMs = rule.createdAtEpochMs
        )
    }
}

@Entity(tableName = "active_sessions")
data class ActiveSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val label: String,
    val protectionLevel: ProtectionLevel,
    val targetPackages: Set<String>,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val startElapsedRealtimeMs: Long,
    val durationMs: Long,
    val isPomodoro: Boolean,
    val pomodoroWorkMinutes: Int,
    val pomodoroBreakMinutes: Int,
    val blockDuringPomodoroBreak: Boolean,
    val emergencyPassesTotal: Int,
    val emergencyPassesUsed: Int,
    val isActive: Boolean,
    val endedEarly: Boolean,
    val enableDnd: Boolean
) {
    fun toDomain(): ActiveSession = ActiveSession(
        id = id,
        label = label,
        protectionLevel = protectionLevel,
        targetPackages = targetPackages,
        startEpochMs = startEpochMs,
        endEpochMs = endEpochMs,
        startElapsedRealtimeMs = startElapsedRealtimeMs,
        durationMs = durationMs,
        isPomodoro = isPomodoro,
        pomodoroWorkMinutes = pomodoroWorkMinutes,
        pomodoroBreakMinutes = pomodoroBreakMinutes,
        blockDuringPomodoroBreak = blockDuringPomodoroBreak,
        emergencyPassesTotal = emergencyPassesTotal,
        emergencyPassesUsed = emergencyPassesUsed,
        isActive = isActive,
        endedEarly = endedEarly,
        enableDnd = enableDnd
    )

    companion object {
        fun fromDomain(s: ActiveSession): ActiveSessionEntity = ActiveSessionEntity(
            id = s.id,
            label = s.label,
            protectionLevel = s.protectionLevel,
            targetPackages = s.targetPackages,
            startEpochMs = s.startEpochMs,
            endEpochMs = s.endEpochMs,
            startElapsedRealtimeMs = s.startElapsedRealtimeMs,
            durationMs = s.durationMs,
            isPomodoro = s.isPomodoro,
            pomodoroWorkMinutes = s.pomodoroWorkMinutes,
            pomodoroBreakMinutes = s.pomodoroBreakMinutes,
            blockDuringPomodoroBreak = s.blockDuringPomodoroBreak,
            emergencyPassesTotal = s.emergencyPassesTotal,
            emergencyPassesUsed = s.emergencyPassesUsed,
            isActive = s.isActive,
            endedEarly = s.endedEarly,
            enableDnd = s.enableDnd
        )
    }
}

@Entity(tableName = "brain_dump_notes")
data class BrainDumpEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val content: String,
    val sourcePackage: String?,
    val reasonTag: String?,
    val createdAtEpochMs: Long,
    val isResolved: Boolean
) {
    fun toDomain(): BrainDumpNote = BrainDumpNote(
        id = id,
        content = content,
        sourcePackage = sourcePackage,
        reasonTag = reasonTag,
        createdAtEpochMs = createdAtEpochMs,
        isResolved = isResolved
    )
}

@Entity(tableName = "daily_focus_logs")
data class DailyFocusLogEntity(
    @PrimaryKey val dateIso: String,
    val focusedMinutes: Int,
    val distractingMinutes: Int,
    val blockedAttemptsCount: Int,
    val reclaimedMinutes: Int,
    val focusScore: Int
)

@Entity(
    tableName = "app_open_events",
    indices = [Index(value = ["packageName", "dayBucketKey"])]
)
data class AppOpenEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    val timestampEpochMs: Long,
    val dayBucketKey: String,
    val wasBlocked: Boolean
)

@Entity(tableName = "temp_unlocks")
data class TempUnlockEntity(
    @PrimaryKey val packageName: String,
    val expiresAtEpochMs: Long,
    val expiresAtElapsedMs: Long,
    val source: UnlockSource
) {
    fun toDomain(): TempUnlock = TempUnlock(
        packageName = packageName,
        expiresAtEpochMs = expiresAtEpochMs,
        expiresAtElapsedMs = expiresAtElapsedMs,
        source = source
    )

    companion object {
        fun fromDomain(u: TempUnlock): TempUnlockEntity = TempUnlockEntity(
            packageName = u.packageName,
            expiresAtEpochMs = u.expiresAtEpochMs,
            expiresAtElapsedMs = u.expiresAtElapsedMs,
            source = u.source
        )
    }
}

@Entity(tableName = "wellness_reminders")
data class WellnessReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val message: String,
    val icon: WellnessReminderIcon,
    val intervalMinutes: Int,
    val enabled: Boolean,
    val onlyDuringFocus: Boolean,
    val quietStartHour: Int,
    val quietEndHour: Int,
    val completedTodayCount: Int,
    val lastCompletedDateIso: String,
    val nextTriggerEpochMs: Long
) {
    fun toDomain(): WellnessReminder = WellnessReminder(
        id = id,
        title = title,
        message = message,
        icon = icon,
        intervalMinutes = intervalMinutes,
        enabled = enabled,
        onlyDuringFocus = onlyDuringFocus,
        quietStartHour = quietStartHour,
        quietEndHour = quietEndHour,
        completedTodayCount = completedTodayCount,
        lastCompletedDateIso = lastCompletedDateIso,
        nextTriggerEpochMs = nextTriggerEpochMs
    )

    companion object {
        fun fromDomain(r: WellnessReminder): WellnessReminderEntity = WellnessReminderEntity(
            id = r.id,
            title = r.title,
            message = r.message,
            icon = r.icon,
            intervalMinutes = r.intervalMinutes,
            enabled = r.enabled,
            onlyDuringFocus = r.onlyDuringFocus,
            quietStartHour = r.quietStartHour,
            quietEndHour = r.quietEndHour,
            completedTodayCount = r.completedTodayCount,
            lastCompletedDateIso = r.lastCompletedDateIso,
            nextTriggerEpochMs = r.nextTriggerEpochMs
        )
    }
}
