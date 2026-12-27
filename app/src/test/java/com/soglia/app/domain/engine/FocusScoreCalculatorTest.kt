package com.soglia.app.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class FocusScoreCalculatorTest {

    @Test
    fun baselineNeutralScoreIs50() {
        val result = FocusScoreCalculator.calculate(
            focusedMinutes = 0,
            distractingMinutes = 0,
            streakDays = 0
        )
        assertEquals(50, result.score)
        assertEquals(50, result.baseScore)
        assertEquals(0, result.focusBonus)
        assertEquals(0, result.streakBonus)
        assertEquals(0, result.distractionPenalty)
    }

    @Test
    fun maximumScoreClampsTo100() {
        val result = FocusScoreCalculator.calculate(
            focusedMinutes = 300,
            distractingMinutes = 0,
            streakDays = 10
        )
        assertEquals(100, result.score)
        assertEquals(35, result.focusBonus)
        assertEquals(15, result.streakBonus)
        assertEquals(0, result.distractionPenalty)
    }

    @Test
    fun heavyDistractionDropsScoreToZero() {
        val result = FocusScoreCalculator.calculate(
            focusedMinutes = 0,
            distractingMinutes = 240,
            streakDays = 0
        )
        assertEquals(0, result.score)
        assertEquals(50, result.distractionPenalty)
    }

    @Test
    fun balancedDayComputesExactDeterministicScore() {
        val result = FocusScoreCalculator.calculate(
            focusedMinutes = 90,   // half of 180 -> round(17.5) = 18
            distractingMinutes = 30, // 30/150 * 50 = 10
            streakDays = 2         // 2 * 3 = 6
        )
        assertEquals(18, result.focusBonus)
        assertEquals(6, result.streakBonus)
        assertEquals(10, result.distractionPenalty)
        assertEquals(50 + 18 + 6 - 10, result.score)
    }
}
