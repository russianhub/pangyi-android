package app.pangyi.android.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PangyiStudyPacingTest {
    @Test
    fun smoothReviewBacklogCapsDailyLoad() {
        val plan = PangyiStudyPacingHelper.smoothReviewBacklog(
            dueDays = List(12) { 1 },
            dailyCap = 5,
            horizonDays = 3
        )
        assertEquals(listOf(5, 5, 2), plan.dailyCounts)
        assertEquals(0, plan.overflowCount)
    }

    @Test
    fun streakFreezeRhythmAndMasteryWork() {
        val streak = PangyiStudyPacingHelper.evaluateStreakWithFreeze(listOf(100, 102, 103), 1)
        assertEquals(3, streak.streak)
        assertEquals(1, streak.freezesUsed)

        val rhythm = PangyiStudyPacingHelper.shadowingPaceScore(2000, 2050)
        assertEquals("good", rhythm.paceLabel)
        assertTrue(rhythm.score >= 95)

        val mastery = PangyiStudyPacingHelper.weightedMasteryScore(0.9, 0.85, 0.9)
        assertTrue(mastery >= 80)
    }
}
