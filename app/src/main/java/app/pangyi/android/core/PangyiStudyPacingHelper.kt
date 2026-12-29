package app.pangyi.android.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure Kotlin offline adaptive study pacing helper (mirrors backend & iOS).
 */
object PangyiStudyPacingHelper {
    data class BacklogPlan(val dailyCap: Int, val dailyCounts: List<Int>, val overflowCount: Int)
    data class StreakResult(val streak: Int, val freezesUsed: Int)
    data class RhythmResult(val paceLabel: String, val score: Int)

    fun smoothReviewBacklog(dueDays: List<Int>, dailyCap: Int = 30, horizonDays: Int = 7): BacklogPlan {
        val cap = max(1, dailyCap)
        val horizon = max(1, horizonDays)
        val counts = IntArray(horizon)
        var overflow = 0

        for (due in dueDays.sorted()) {
            val startIdx = max(0, min(horizon - 1, due - 1))
            var placed = false
            for (d in startIdx until horizon) {
                if (counts[d] < cap) {
                    counts[d] += 1
                    placed = true
                    break
                }
            }
            if (!placed) overflow += 1
        }
        return BacklogPlan(cap, counts.toList(), overflow)
    }

    fun evaluateStreakWithFreeze(activeEpochDays: List<Int>, freezeTokens: Int): StreakResult {
        val sorted = activeEpochDays.distinct().sorted()
        if (sorted.isEmpty()) return StreakResult(0, 0)
        var streak = 1
        var used = 0
        var remaining = max(0, freezeTokens)
        for (i in sorted.lastIndex downTo 1) {
            val diff = sorted[i] - sorted[i - 1]
            if (diff == 1) {
                streak += 1
            } else if (diff == 2 && remaining > 0) {
                remaining -= 1
                used += 1
                streak += 1
            } else {
                break
            }
        }
        return StreakResult(streak, used)
    }

    fun shadowingPaceScore(targetDurationMs: Int, actualDurationMs: Int): RhythmResult {
        val target = max(1, targetDurationMs).toDouble()
        val actual = max(1, actualDurationMs).toDouble()
        val ratio = actual / target
        val label = when {
            ratio < 0.8 -> "too_fast"
            ratio > 1.25 -> "too_slow"
            else -> "good"
        }
        val score = max(0, ((1.0 - min(1.0, abs(1.0 - ratio))) * 100.0).roundToInt())
        return RhythmResult(label, score)
    }

    fun weightedMasteryScore(accuracy: Double, retentionRate: Double, speedFactor: Double): Int {
        val a = accuracy.coerceIn(0.0, 1.0)
        val r = retentionRate.coerceIn(0.0, 1.0)
        val s = speedFactor.coerceIn(0.5, 1.0)
        return ((a * 0.45 + r * 0.40 + s * 0.15) * 100.0).roundToInt()
    }
}
