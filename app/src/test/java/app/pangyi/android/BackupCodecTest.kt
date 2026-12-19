package app.pangyi.android

import app.pangyi.android.core.AppFontScalePreference
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppThemePreference
import app.pangyi.android.core.EbbinghausIntensity
import app.pangyi.android.core.PangyiBackupCodec
import app.pangyi.android.core.SavedVocabItem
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
}
