package app.pangyi.android

import app.pangyi.android.core.AppFontScalePreference
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppThemePreference
import app.pangyi.android.core.EbbinghausIntensity
import app.pangyi.android.core.PangyiBackupCodec
import app.pangyi.android.core.SavedVocabItem
import app.pangyi.android.widget.PangyiDailyWidgetProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {

    @Test
    fun backupRoundTripPreservesAllLearningState() {
        val original = AppPreferences(
            theme = AppThemePreference.DARK,
            dynamicColor = true,
            showStressHighlights = true,
            fontScale = AppFontScalePreference.LARGE,
            speechRate = 0.85,
            autoSpeakOnFlip = false,
            hapticsEnabled = true,
            ebbinghausIntensity = EbbinghausIntensity.INTENSIVE,
            dailyReviewGoal = 30,
            savedVocab = listOf(
                SavedVocabItem(
                    id = "ru-1",
                    lemma = "привет",
                    stress = "приве́т",
                    gloss = "你好",
                    stage = 3,
                    nextReviewEpochDay = 20000L,
                    correctCount = 4,
                    wrongCount = 1
                )
            ),
            studyHeatmap = mapOf(20000L to 12, 20001L to 25),
            recentSearches = listOf("университет", "спасибо"),
            examWrongIds = listOf("gk-2023-01", "t4-2022-05")
        )

        val encoded = PangyiBackupCodec.encode(original)
        val decodedRes = PangyiBackupCodec.decode(encoded)
        assertTrue(decodedRes.isSuccess)

        val payload = decodedRes.getOrThrow()
        assertEquals(1, payload.schemaVersion)
        assertEquals(AppThemePreference.DARK.name, payload.theme)
        assertEquals(30, payload.dailyReviewGoal)
        assertEquals(1, payload.savedVocab.size)
        assertEquals("приве́т", payload.savedVocab.first().stress)
        assertEquals(25, payload.studyHeatmap[20001L])
        assertEquals(listOf("университет", "спасибо"), payload.recentSearches)
        assertEquals(listOf("gk-2023-01", "t4-2022-05"), payload.examWrongIds)
    }

    @Test
    fun malformedJsonFailsGracefully() {
        val res = PangyiBackupCodec.decode("{not-valid-json")
        assertTrue(res.isFailure)
    }

    @Test
    fun rejectsOversizedAndUnsupportedSchemaBackups() {
        val oversized = "{\"schemaVersion\":1,\"recentSearches\":[\"" + "a".repeat(PangyiBackupCodec.MAX_BACKUP_BYTES + 64) + "\"]}"
        val sizeRes = PangyiBackupCodec.decode(oversized)
        assertTrue(sizeRes.isFailure)
        assertTrue(sizeRes.exceptionOrNull()?.message?.contains("2 MiB") == true)

        assertTrue(PangyiBackupCodec.decode("""{"schemaVersion":0}""").isFailure)
        assertTrue(PangyiBackupCodec.decode("""{"schemaVersion":99}""").isFailure)
        assertTrue(PangyiBackupCodec.decode("   ").isFailure)
    }

    @Test
    fun sanitizesOutOfBoundsAndCorruptedBackupFields() {
        val manyRecent = (1..80).joinToString(",") { "\"q$it\"" }
        val dirtyJson = """
            {
              "schemaVersion": 1,
              "speechRate": 9.9,
              "dailyReviewGoal": -5,
              "savedVocab": [
                {"id": "", "lemma": "   ", "stress": "", "gloss": "empty"},
                {"id": "  ", "lemma": "  дом  ", "stress": "", "gloss": " 家 ", "stage": 99, "nextReviewEpochDay": -10, "correctCount": -3, "wrongCount": -1}
              ],
              "studyHeatmap": {"-5": 10, "20000": 0, "20001": -2, "20002": 7},
              "recentSearches": ["", "  привет  ", "привет", $manyRecent],
              "examWrongIds": ["", "  q1 ", "q1"]
            }
        """.trimIndent()

        val payload = PangyiBackupCodec.decode(dirtyJson).getOrThrow()
        assertEquals(1.15, payload.speechRate, 0.0001)
        assertEquals(5, payload.dailyReviewGoal)
        assertEquals(1, payload.savedVocab.size)
        val item = payload.savedVocab.first()
        assertEquals("дом", item.id)
        assertEquals("дом", item.lemma)
        assertEquals("дом", item.stress)
        assertEquals("家", item.gloss)
        assertEquals(7, item.stage)
        assertEquals(0L, item.nextReviewEpochDay)
        assertEquals(0, item.correctCount)
        assertEquals(0, item.wrongCount)
        assertEquals(mapOf(20002L to 7), payload.studyHeatmap)
        assertEquals(PangyiBackupCodec.MAX_RECENT_SEARCHES, payload.recentSearches.size)
        assertEquals("привет", payload.recentSearches.first())
        assertEquals(listOf("q1"), payload.examWrongIds)
    }

    @Test
    fun widgetOffsetResetsOnNewDayAndWrapsModuloCycle() {
        assertEquals(0, PangyiDailyWidgetProvider.resolveEffectiveOffset(savedEpochDay = 100L, savedOffset = 5, todayEpochDay = 101L, cycleSize = 24))
        assertEquals(5, PangyiDailyWidgetProvider.resolveEffectiveOffset(savedEpochDay = 100L, savedOffset = 5, todayEpochDay = 100L, cycleSize = 24))
        assertEquals(23, PangyiDailyWidgetProvider.resolveEffectiveOffset(savedEpochDay = 100L, savedOffset = -1, todayEpochDay = 100L, cycleSize = 24))
        assertEquals(0, PangyiDailyWidgetProvider.resolveNextOffset(savedEpochDay = 100L, savedOffset = 23, todayEpochDay = 100L, cycleSize = 24))
        assertEquals(1, PangyiDailyWidgetProvider.resolveNextOffset(savedEpochDay = 100L, savedOffset = 15, todayEpochDay = 101L, cycleSize = 24))
    }
}
