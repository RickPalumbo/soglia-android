package com.soglia.app.domain.engine

import com.soglia.app.core.model.WellnessReminder
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Pure Kotlin scheduler calculator for gentle wellness reminders (water, eyes, posture, breathe).
 * Respects quiet hours (including overnight ranges like 22:00 -> 08:00) and optional focus-only gating.
 */
object WellnessReminderCalculator {

    /**
     * Returns true if [hour] (0..23) falls inside [quietStartHour, quietEndHour).
     * When quietStartHour == quietEndHour, quiet hours are considered disabled.
     */
    fun isWithinQuietHours(hour: Int, quietStartHour: Int, quietEndHour: Int): Boolean {
        val h = hour.coerceIn(0, 23)
        val start = quietStartHour.coerceIn(0, 23)
        val end = quietEndHour.coerceIn(0, 23)
        if (start == end) return false
        return if (start < end) {
            h in start until end
        } else {
            // Overnight quiet window (e.g., 22:00 -> 08:00)
            h >= start || h < end
        }
    }

    /**
     * Computes the next trigger epoch ms for [reminder], pushing past quiet hours to [quietEndHour]:00.
     */
    fun computeNextTriggerEpochMs(
        reminder: WellnessReminder,
        nowEpochMs: Long,
        zoneId: ZoneId
    ): Long {
        val safeIntervalMin = reminder.intervalMinutes.coerceIn(5, 720)
        val rawNextEpochMs = nowEpochMs + safeIntervalMin * 60_000L
        val nextZoned = Instant.ofEpochMilli(rawNextEpochMs).atZone(zoneId)
        val quietEnd = reminder.quietEndHour.coerceIn(0, 23)

        if (!isWithinQuietHours(nextZoned.hour, reminder.quietStartHour, quietEnd)) {
            return rawNextEpochMs
        }

        // Advance to the next occurrence of quietEnd:00 strictly after nextZoned
        val todayQuietEnd = ZonedDateTime.of(
            nextZoned.toLocalDate(),
            LocalTime.of(quietEnd, 0),
            zoneId
        )
        val target = if (nextZoned.isBefore(todayQuietEnd)) todayQuietEnd else todayQuietEnd.plusDays(1)
        return target.toInstant().toEpochMilli()
    }

    /**
     * Determines whether a triggered reminder should deliver a notification right now.
     */
    fun shouldDeliverNow(
        reminder: WellnessReminder,
        isAnyBlockActive: Boolean,
        nowEpochMs: Long,
        zoneId: ZoneId
    ): Boolean {
        if (!reminder.enabled) return false
        val hour = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).hour
        if (isWithinQuietHours(hour, reminder.quietStartHour, reminder.quietEndHour)) return false
        if (reminder.onlyDuringFocus && !isAnyBlockActive) return false
        return true
    }
}
