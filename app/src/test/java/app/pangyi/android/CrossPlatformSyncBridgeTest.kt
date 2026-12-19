package app.pangyi.android

import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.CrossPlatformSyncBridge
import app.pangyi.android.core.PangyiBackupCodec
import app.pangyi.android.core.SavedVocabItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CrossPlatformSyncBridgeTest {

    @Test
    fun mergesIosLocalBackupBundleIntoAndroidWithoutOverwritingLocal() {
        val today = LocalDate.of(2026, 12, 19).toEpochDay()
        val localPrefs = AppPreferences(
            savedVocab = listOf(
                SavedVocabItem(
                    id = "and_1",
                    lemma = "дом",
                    stress = "до́м",
                    gloss = "家",
                    stage = 3,
                    nextReviewEpochDay = today + 4
                )
            ),
            studyHeatmap = mapOf(today to 5),
            recentSearches = listOf("дом")
        )

        val iosJson = """
            {
              "schemaVersion": 5,
              "version": 1,
              "deviceOnly": true,
              "generatedAtISO": "2026-12-19T12:00:00Z",
              "items": [
                {
                  "id": "ios_w1",
                  "kind": "word",
                  "russianText": "университет",
                  "stressedText": "университе́т",
                  "lemma": "университет",
                  "chineseMeaning": "大学"
                },
                {
                  "id": "ios_dup",
                  "kind": "word",
                  "russianText": "дом",
                  "stressedText": "до́м",
                  "lemma": "дом",
                  "chineseMeaning": "房子"
                }
              ],
              "checkInDates": ["2026-12-18", "2026-12-19"],
              "lookupHistory": [{"query": "спасибо"}, {"query": "дом"}]
            }
        """.trimIndent()

        val result = CrossPlatformSyncBridge.parseAndMerge(iosJson, localPrefs, today).getOrThrow()
        assertEquals("ios", result.detectedFormat)
        assertEquals(1, result.addedVocabCount) // дом deduplicated, университет added
        assertEquals(2, result.mergedVocab.size)
        assertTrue(result.mergedVocab.any { it.lemma == "университет" && it.stress == "университе́т" && it.gloss == "大学" })
        assertEquals(1, result.addedCheckInDays) // 2026-12-18 added, 2026-12-19 kept at max(5,1)=5
        assertEquals(5, result.mergedHeatmap[today])
        assertEquals(1, result.mergedHeatmap[LocalDate.of(2026, 12, 18).toEpochDay()])
        assertTrue("спасибо" in result.mergedRecentSearches)
    }

    @Test
    fun mergesAndroidBackupPayloadIncrementally() {
        val today = LocalDate.of(2026, 12, 19).toEpochDay()
        val localPrefs = AppPreferences(
            savedVocab = listOf(
                SavedVocabItem("a1", "мир", "ми́р", "和平", stage = 2, nextReviewEpochDay = today)
            ),
            studyHeatmap = mapOf(today to 2)
        )
        val remotePrefs = AppPreferences(
            savedVocab = listOf(
                SavedVocabItem("a2", "книга", "кни́га", "书", stage = 1, nextReviewEpochDay = today)
            ),
            studyHeatmap = mapOf(today to 6, today - 1 to 3),
            examWrongIds = listOf("q_01")
        )
        val raw = PangyiBackupCodec.encode(remotePrefs)
        val result = CrossPlatformSyncBridge.parseAndMerge(raw, localPrefs, today).getOrThrow()
        assertEquals("android", result.detectedFormat)
        assertEquals(1, result.addedVocabCount)
        assertEquals(2, result.mergedVocab.size)
        assertEquals(1, result.addedCheckInDays)
        assertEquals(6, result.mergedHeatmap[today])
        assertEquals(listOf("q_01"), result.mergedExamWrongIds)
    }
}
