package com.soglia.app.domain.engine

import com.soglia.app.core.model.FocusScoreBreakdown
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure Kotlin deterministic Focus Score (0..100).
 * Formula shown transparently to the user inside Analytics:
 *   base = 50
 *   focusBonus = min(35, round(focusedMinutes / 180 * 35))
 *   streakBonus = min(15, streakDays * 3)
 *   distractionPenalty = min(50, round(distractingMinutes / 150 * 50))
 *   score = clamp(base + focusBonus + streakBonus - distractionPenalty, 0, 100)
 */
object FocusScoreCalculator {

    const val BASE_SCORE = 50
    const val MAX_FOCUS_BONUS = 35
    const val MAX_STREAK_BONUS = 15
    const val MAX_DISTRACTION_PENALTY = 50
    const val FOCUS_TARGET_MINUTES = 180.0
    const val DISTRACTION_CAP_MINUTES = 150.0

    fun calculate(
        focusedMinutes: Int,
        distractingMinutes: Int,
        streakDays: Int
    ): FocusScoreBreakdown {
        val safeFocused = focusedMinutes.coerceAtLeast(0)
        val safeDistracting = distractingMinutes.coerceAtLeast(0)
        val safeStreak = streakDays.coerceAtLeast(0)

        val focusBonus = min(
            MAX_FOCUS_BONUS,
            ((safeFocused / FOCUS_TARGET_MINUTES) * MAX_FOCUS_BONUS).roundToInt()
        )
        val streakBonus = min(MAX_STREAK_BONUS, safeStreak * 3)
        val distractionPenalty = min(
            MAX_DISTRACTION_PENALTY,
            ((safeDistracting / DISTRACTION_CAP_MINUTES) * MAX_DISTRACTION_PENALTY).roundToInt()
        )

        val score = (BASE_SCORE + focusBonus + streakBonus - distractionPenalty).coerceIn(0, 100)
        return FocusScoreBreakdown(
            score = score,
            baseScore = BASE_SCORE,
            focusBonus = focusBonus,
            streakBonus = streakBonus,
            distractionPenalty = distractionPenalty,
            focusedMinutes = safeFocused,
            distractingMinutes = safeDistracting,
            streakDays = safeStreak
        )
    }
}
