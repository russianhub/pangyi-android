package app.pangyi.android

import app.pangyi.android.core.CoreLexiconEntry
import app.pangyi.android.core.EbbinghausEngine
import app.pangyi.android.core.EbbinghausIntensity
import app.pangyi.android.core.SavedVocabItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class EbbinghausEngineTest {

    @Test
    fun nextReviewDay_advancesOnRememberAndResetsOnForget() {
        val (nextStage, nextDay) = EbbinghausEngine.nextReviewDay(
            currentStage = 0,
            remembered = true,
            intensity = EbbinghausIntensity.STANDARD,
            todayEpochDay = 20000L
        )
        assertEquals(1, nextStage)
        assertEquals(20001L, nextDay)

        val (resetStage, resetDay) = EbbinghausEngine.nextReviewDay(
            currentStage = 4,
            remembered = false,
            intensity = EbbinghausIntensity.STANDARD,
            todayEpochDay = 20000L
        )
        assertEquals(0, resetStage)
        assertEquals(20000L, resetDay)
    }

    @Test
    fun build84DayHeatmap_returnsExact84Cells() {
        val cells = EbbinghausEngine.build84DayHeatmap(
            heatmap = mapOf(20000L to 10, 19999L to 2),
            todayEpochDay = 20000L
        )
        assertEquals(84, cells.size)
        assertEquals(3, cells.last().level)
        assertEquals(1, cells[82].level)
    }

    @Test
    fun computeDashboardStats_countsStreakAndDueItems() {
        val vocab = listOf(
            SavedVocabItem("1", "утро", "у́тро", "早晨", stage = 1, nextReviewEpochDay = 20000L),
            SavedVocabItem("2", "мир", "мир", "和平", stage = 6, nextReviewEpochDay = 20030L)
        )
        val heatmap = mapOf(20000L to 5, 19999L to 3, 19998L to 1)
        val stats = EbbinghausEngine.computeDashboardStats(vocab, heatmap, todayEpochDay = 20000L)
        assertEquals(1, stats.dueTodayCount)
        assertEquals(1, stats.masteredCount)
        assertEquals(3, stats.streakDays)
    }

    @Test
    fun dailySpotlight_isDeterministicForDay() {
        val entries = listOf(
            CoreLexiconEntry("1", "мир", "мир", "名词", "世界"),
            CoreLexiconEntry("2", "дом", "дом", "名词", "房子")
        )
        val a = EbbinghausEngine.dailySpotlight(entries, 20000L)
        val b = EbbinghausEngine.dailySpotlight(entries, 20000L)
        assertNotNull(a)
        assertEquals(a, b)
    }
}
