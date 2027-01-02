package app.pangyi.android

import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.CrossPlatformSyncBridge
import app.pangyi.android.core.PangyiBackupCodec
import app.pangyi.android.core.PangyiUnifiedSyncV2
import app.pangyi.android.core.SavedVocabItem
import app.pangyi.android.core.SyncExamScoreV2
import app.pangyi.android.core.SyncReadingNoteV2
import app.pangyi.android.core.SyncReadingProgressV2
import app.pangyi.android.core.SyncSentenceEntryV2
import app.pangyi.android.core.SyncTombstoneEntry
import app.pangyi.android.core.SyncTombstonesV2
import app.pangyi.android.core.SyncVocabEntryV2
import app.pangyi.android.core.SyncWordbookProgressV2
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CrossPlatformSyncBridgeTest {

    @Test
    fun parsesLegacyIosBackupAndMergesWithoutDuplicates() {
        val today = LocalDate.of(2026, 12, 20).toEpochDay()
        val localPrefs = AppPreferences(
            savedVocab = listOf(
                SavedVocabItem(
                    id = "w_privet",
                    lemma = "привет",
                    stress = "приве́т",
                    gloss = "你好",
                    stage = 2,
                    nextReviewEpochDay = today + 2
                )
            ),
            studyHeatmap = mapOf(today to 2)
        )
        val iosJson = """
            {
              "schemaVersion": 1,
              "items": [
                {"id": "word:привет", "russianText": "привет", "stressedText": "приве́т", "lemma": "привет", "chineseMeaning": "你好"},
                {"id": "word:книга", "russianText": "книга", "stressedText": "кни́га", "lemma": "книга", "chineseMeaning": "书"}
              ],
              "checkInDates": ["2026-12-19", "2026-12-20"],
              "lookupHistory": [{"query": "университет"}]
            }
        """.trimIndent()

        val result = CrossPlatformSyncBridge.parseAndMerge(iosJson, localPrefs, today).getOrThrow()
        assertEquals("ios", result.detectedFormat)
        assertEquals(2, result.mergedVocab.size)
        assertEquals(1, result.addedVocabCount)
        assertEquals(1, result.addedCheckInDays)
        assertTrue(result.mergedRecentSearches.contains("университет"))
    }

    @Test
    fun parsesLegacyAndroidBackupAndMerges() {
        val today = LocalDate.of(2026, 12, 20).toEpochDay()
        val remotePrefs = AppPreferences(
            savedVocab = listOf(
                SavedVocabItem("w_mir", "мир", "ми́р", "世界/和平", 1, today + 1)
            ),
            studyHeatmap = mapOf(today - 1 to 3),
            examWrongIds = listOf("exam_q1")
        )
        val raw = PangyiBackupCodec.encode(remotePrefs)
        val localPrefs = AppPreferences(examWrongIds = listOf("exam_q2"))

        val result = CrossPlatformSyncBridge.parseAndMerge(raw, localPrefs, today).getOrThrow()
        assertEquals("android", result.detectedFormat)
        assertEquals(1, result.mergedVocab.size)
        assertEquals(setOf("exam_q1", "exam_q2"), result.mergedExamWrongIds.toSet())
    }

    @Test
    fun unifiedV2MergesAll8DomainsAndHonorsTombstones() {
        val today = LocalDate.of(2026, 12, 20).toEpochDay()
        val localPrefs = AppPreferences(
            savedVocab = listOf(
                SavedVocabItem("w_keep", "книга", "кни́га", "书", stage = 1, nextReviewEpochDay = today + 1),
                SavedVocabItem("w_deleted_on_ios", "стол", "сто́л", "桌子", stage = 0, nextReviewEpochDay = today)
            ),
            focusTotalSeconds = 1200,
            unlockedAchievements = listOf("first_checkin")
        )

        val remoteV2 = PangyiUnifiedSyncV2(
            schemaVersion = 2,
            platform = "ios",
            generatedAtISO = "2026-12-20T08:00:00Z",
            savedWords = listOf(
                SyncVocabEntryV2("w_keep", "книга", "кни́га", "书", stage = 4, nextReviewEpochDay = today + 7, updatedAtISO = "2026-12-20T08:00:00Z"),
                SyncVocabEntryV2("w_ios_new", "море", "мо́ре", "大海", stage = 2, nextReviewEpochDay = today + 2, updatedAtISO = "2026-12-20T08:00:00Z")
            ),
            favoriteSentences = listOf(
                SyncSentenceEntryV2("s1", "Я люблю русский язык.", "Я люблю́ ру́сский язы́к.", "我喜欢俄语。", updatedAtISO = "2026-12-20T08:00:00Z")
            ),
            wordbookProgress = mapOf(
                "cet4_core" to SyncWordbookProgressV2("cet4_core", learnedIds = listOf("w1", "w2"), masteredIds = listOf("w1"), lastIndex = 2, updatedAtISO = "2026-12-20T08:00:00Z")
            ),
            examScores = listOf(
                SyncExamScoreV2("trki_a1_01", score = 92, total = 100, completedAtISO = "2026-12-20T07:30:00Z")
            ),
            readingProgress = mapOf(
                "art_baikal" to SyncReadingProgressV2("art_baikal", percent = 85, completed = false, updatedAtISO = "2026-12-20T08:00:00Z")
            ),
            readingNotes = listOf(
                SyncReadingNoteV2("n1", "art_baikal", "Байкал", "世界最深淡水湖", updatedAtISO = "2026-12-20T08:00:00Z")
            ),
            focusTotalSeconds = 3600,
            unlockedAchievements = listOf("baikal_station"),
            tombstones = SyncTombstonesV2(
                vocab = listOf(SyncTombstoneEntry("w_deleted_on_ios", "2026-12-20T07:50:00Z"))
            )
        )

        val encoded = Json { encodeDefaults = true }.encodeToString(remoteV2)
        val outcome = CrossPlatformSyncBridge.parseAndMerge(encoded, localPrefs, today).getOrThrow()

        assertEquals("unified-v2", outcome.detectedFormat)
        assertEquals(1, outcome.deletedVocabCount)
        assertFalse(outcome.mergedVocab.any { it.id == "w_deleted_on_ios" })
        assertTrue(outcome.mergedVocab.any { it.id == "w_ios_new" })
        // Conflict resolution: higher SRS stage wins (4 > 1)
        assertEquals(4, outcome.mergedVocab.first { it.id == "w_keep" }.stage)
        assertEquals(1, outcome.mergedSentences.size)
        assertEquals(2, outcome.mergedWordbookProgress["cet4_core"]?.learnedIds?.size)
        assertEquals(1, outcome.mergedExamScores.size)
        assertEquals(85, outcome.mergedReadingProgress["art_baikal"]?.percent)
        assertEquals(1, outcome.mergedReadingNotes.size)
        assertEquals(3600, outcome.mergedFocusTotalSeconds)
        assertEquals(setOf("first_checkin", "baikal_station"), outcome.mergedAchievements.toSet())
    }

    @Test
    fun unifiedV2ParsesMixedEpochAndIsoHeatmapKeysAndIgnoresUnstampedRemoteGoals() {
        val today = LocalDate.of(2026, 12, 20).toEpochDay()
        val prevDay = LocalDate.of(2026, 12, 19).toEpochDay()
        val localPrefs = AppPreferences(dailyReviewGoal = 30)

        val remoteJson = """
            {
              "schemaVersion": 2,
              "platform": "ios",
              "savedWords": [],
              "studyHeatmap": {
                "$today": 4,
                "2026-12-19": 6,
                "bad-key": 99
              },
              "goals": {
                "dailyReviewGoal": 15,
                "updatedAtISO": ""
              }
            }
        """.trimIndent()

        val outcome = CrossPlatformSyncBridge.parseAndMerge(remoteJson, localPrefs, today).getOrThrow()
        assertEquals(4, outcome.mergedHeatmap[today])
        assertEquals(6, outcome.mergedHeatmap[prevDay])
        assertEquals(2, outcome.addedCheckInDays)
        assertEquals(null, outcome.mergedDailyReviewGoal)
        assertEquals(null, outcome.mergedEbbinghausIntensity)
    }

    @Test
    fun unifiedV2MapsIosEbbinghausIntensityAndClampsRemoteStages() {
        val today = LocalDate.of(2026, 12, 20).toEpochDay()
        val localPrefs = AppPreferences(dailyReviewGoal = 15)

        val remoteJson = """
            {
              "schemaVersion": 2,
              "platform": "ios",
              "savedWords": [
                {"id": "w1", "lemma": "дом", "stress": "до́м", "gloss": "家", "stage": 99, "nextReviewEpochDay": -5, "correctCount": -2, "wrongCount": -1}
              ],
              "goals": {
                "dailyReviewGoal": 25,
                "ebbinghausIntensity": "GENTLE",
                "updatedAtISO": "2026-12-20T10:00:00Z"
              }
            }
        """.trimIndent()

        val outcome = CrossPlatformSyncBridge.parseAndMerge(remoteJson, localPrefs, today).getOrThrow()
        assertEquals(25, outcome.mergedDailyReviewGoal)
        assertEquals(app.pangyi.android.core.EbbinghausIntensity.RELAXED, outcome.mergedEbbinghausIntensity)
        assertEquals(7, outcome.mergedVocab.first().stage)
        assertEquals(0, outcome.mergedVocab.first().correctCount)
        assertEquals(app.pangyi.android.core.EbbinghausIntensity.INTENSIVE, CrossPlatformSyncBridge.parseEbbinghausIntensity("SPRINT"))
        assertEquals(app.pangyi.android.core.EbbinghausIntensity.RELAXED, CrossPlatformSyncBridge.parseEbbinghausIntensity("gentle"))
        assertEquals(null, CrossPlatformSyncBridge.parseEbbinghausIntensity("UNKNOWN"))
    }
}
