package app.pangyi.android.core

import java.time.LocalDate

data class EbbinghausDashboardStats(
    val dueTodayCount: Int,
    val learningCount: Int,
    val masteredCount: Int,
    val totalSavedCount: Int,
    val streakDays: Int,
    val rankTitleZh: String
)

data class HeatmapDayCell(
    val epochDay: Long,
    val count: Int,
    val level: Int // 0..4 intensity
)

object EbbinghausEngine {

    fun nextReviewDay(
        currentStage: Int,
        remembered: Boolean,
        intensity: EbbinghausIntensity,
        todayEpochDay: Long
    ): Pair<Int, Long> {
        val intervals = intensity.intervalsDays
        return if (remembered) {
            val nextStage = (currentStage + 1).coerceAtMost(intervals.size)
            val delta = intervals[(nextStage - 1).coerceIn(0, intervals.lastIndex)]
            nextStage to (todayEpochDay + delta)
        } else {
            0 to todayEpochDay
        }
    }

    fun computeDashboardStats(
        vocab: List<SavedVocabItem>,
        heatmap: Map<Long, Int>,
        todayEpochDay: Long = LocalDate.now().toEpochDay()
    ): EbbinghausDashboardStats {
        val due = vocab.count { it.nextReviewEpochDay <= todayEpochDay && it.stage < 6 }
        val mastered = vocab.count { it.stage >= 6 }
        val learning = (vocab.size - mastered).coerceAtLeast(0)

        var streak = 0
        var cursor = todayEpochDay
        while ((heatmap[cursor] ?: 0) > 0) {
            streak++
            cursor--
        }

        val totalActions = heatmap.values.sum()
        val rank = when {
            totalActions >= 500 -> "俄语大师 · C1"
            totalActions >= 200 -> "高阶精进 · B2"
            totalActions >= 80 -> "流利进阶 · B1"
            totalActions >= 25 -> "稳步入门 · A2"
            else -> "俄语启航 · A1"
        }

        return EbbinghausDashboardStats(
            dueTodayCount = due,
            learningCount = learning,
            masteredCount = mastered,
            totalSavedCount = vocab.size,
            streakDays = streak,
            rankTitleZh = rank
        )
    }

    /**
     * Generates a 12-week (84-day) learning heatmap grid ending on [todayEpochDay].
     */
    fun build84DayHeatmap(
        heatmap: Map<Long, Int>,
        todayEpochDay: Long = LocalDate.now().toEpochDay()
    ): List<HeatmapDayCell> {
        val start = todayEpochDay - 83L
        return (0 until 84).map { offset ->
            val day = start + offset
            val count = heatmap[day] ?: 0
            val level = when {
                count <= 0 -> 0
                count <= 3 -> 1
                count <= 8 -> 2
                count <= 15 -> 3
                else -> 4
            }
            HeatmapDayCell(day, count, level)
        }
    }

    /**
     * Deterministic daily spotlight word based on epoch day.
     */
    fun dailySpotlight(
        entries: List<CoreLexiconEntry>,
        todayEpochDay: Long = LocalDate.now().toEpochDay()
    ): CoreLexiconEntry? {
        if (entries.isEmpty()) return null
        val index = ((todayEpochDay % entries.size) + entries.size).toInt() % entries.size
        return entries[index]
    }
}
