package com.soglia.app.domain.engine

import com.soglia.app.core.model.WellnessReminder
import com.soglia.app.core.model.WellnessReminderIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class WellnessReminderCalculatorTest {

    private val zone = ZoneId.of("Europe/Rome")

    private fun epochAt(date: LocalDate, hour: Int, minute: Int): Long =
        ZonedDateTime.of(date, LocalTime.of(hour, minute), zone).toInstant().toEpochMilli()

    @Test
    fun overnightQuietHoursMatchLateNightAndEarlyMorningOnly() {
        assertTrue(WellnessReminderCalculator.isWithinQuietHours(22, 22, 8))
        assertTrue(WellnessReminderCalculator.isWithinQuietHours(3, 22, 8))
        assertTrue(WellnessReminderCalculator.isWithinQuietHours(7, 22, 8))
        assertFalse(WellnessReminderCalculator.isWithinQuietHours(8, 22, 8))
        assertFalse(WellnessReminderCalculator.isWithinQuietHours(15, 22, 8))
        assertFalse(WellnessReminderCalculator.isWithinQuietHours(21, 22, 8))
    }

    @Test
    fun nextTriggerAdvancesPastQuietHoursToMorning() {
        val monday = LocalDate.of(2026, 12, 28)
        val reminder = WellnessReminder(
            id = 1L,
            title = "Water",
            message = "Drink",
            icon = WellnessReminderIcon.WATER,
            intervalMinutes = 45,
            enabled = true,
            quietStartHour = 22,
            quietEndHour = 8
        )

        // Daytime: exact +45m
        val dayNow = epochAt(monday, 14, 15)
        assertEquals(
            epochAt(monday, 15, 0),
            WellnessReminderCalculator.computeNextTriggerEpochMs(reminder, dayNow, zone)
        )

        // Late evening: 21:30 + 45m = 22:15 (quiet) -> shifted to Tuesday 08:00
        val nightNow = epochAt(monday, 21, 30)
        assertEquals(
            epochAt(monday.plusDays(1), 8, 0),
            WellnessReminderCalculator.computeNextTriggerEpochMs(reminder, nightNow, zone)
        )
    }

    @Test
    fun shouldDeliverHonorsEnabledQuietHoursAndFocusOnlyGating() {
        val monday = LocalDate.of(2026, 12, 28)
        val base = WellnessReminder(
            id = 2L,
            title = "Eyes",
            message = "20-20-20",
            icon = WellnessReminderIcon.EYES,
            intervalMinutes = 20,
            enabled = true,
            onlyDuringFocus = true,
            quietStartHour = 22,
            quietEndHour = 8
        )

        assertFalse(WellnessReminderCalculator.shouldDeliverNow(base, isAnyBlockActive = false, epochAt(monday, 15, 0), zone))
        assertTrue(WellnessReminderCalculator.shouldDeliverNow(base, isAnyBlockActive = true, epochAt(monday, 15, 0), zone))
        assertFalse(WellnessReminderCalculator.shouldDeliverNow(base, isAnyBlockActive = true, epochAt(monday, 23, 0), zone))
        assertFalse(WellnessReminderCalculator.shouldDeliverNow(base.copy(enabled = false), isAnyBlockActive = true, epochAt(monday, 15, 0), zone))
    }
}
