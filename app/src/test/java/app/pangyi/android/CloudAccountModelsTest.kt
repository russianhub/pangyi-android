package app.pangyi.android

import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.CloudAuthResponse
import app.pangyi.android.core.CloudLeaderboardResponse
import app.pangyi.android.core.CloudLeaderboardSubmitResponse
import app.pangyi.android.core.CloudScoreCalculator
import app.pangyi.android.core.CloudSyncPullResponse
import app.pangyi.android.core.CloudSyncPushResponse
import app.pangyi.android.core.SavedVocabItem
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudAccountModelsTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun scoreFormulaMatchesIosExactly() {
        val today = 20_500L
        val prefs = AppPreferences(
            savedVocab = listOf(
                SavedVocabItem(id = "1", lemma = "мир", stress = "ми́р", gloss = "和平", stage = 1, nextReviewEpochDay = today),
                SavedVocabItem(id = "2", lemma = "дом", stress = "до́м", gloss = "家", stage = 2, nextReviewEpochDay = today + 1)
            ),
            studyHeatmap = mapOf(
                today to 4,
                today - 1 to 2,
                today - 10 to 3
            )
        )
        // savedWords = 2 (*10 = 20)
        // checkInDays = 3 (*25 = 75)
        // weekActivities = 4 + 2 = 6 (*5 = 30)  (today - 10 is outside last 7 days)
        // total = 125
        val summary = CloudScoreCalculator.compute(prefs, todayEpochDay = today)
        assertEquals(2, summary.savedWords)
        assertEquals(3, summary.checkInDays)
        assertEquals(2, summary.streakDays)
        assertEquals(6, summary.weekActivities)
        assertEquals(125, summary.score)
    }

    @Test
    fun decodesCrossPlatformWorkerResponses() {
        val authRaw = """
            {
              "token": "abc123",
              "user": {
                "id": "u_1",
                "username": "ivan_ru",
                "displayName": "Ivan",
                "platform": "ios",
                "createdAt": "2026-12-19T00:00:00Z"
              }
            }
        """.trimIndent()
        val auth = json.decodeFromString<CloudAuthResponse>(authRaw)
        assertEquals("abc123", auth.token)
        assertEquals("ios", auth.user.platform)

        val boardRaw = """
            {
              "entries": [
                {
                  "rank": 1,
                  "userId": "u_ios",
                  "displayName": "Anna iOS",
                  "platform": "ios",
                  "score": 820,
                  "savedWords": 40,
                  "checkInDays": 12,
                  "streakDays": 6,
                  "updatedAt": "2026-12-19T01:00:00Z",
                  "isCurrentUser": false
                },
                {
                  "rank": 2,
                  "userId": "u_and",
                  "displayName": "Alex Android",
                  "platform": "android",
                  "score": 610,
                  "savedWords": 30,
                  "checkInDays": 10,
                  "streakDays": 5,
                  "updatedAt": "2026-12-19T01:05:00Z",
                  "isCurrentUser": true
                }
              ],
              "myRank": null
            }
        """.trimIndent()
        val board = json.decodeFromString<CloudLeaderboardResponse>(boardRaw)
        assertEquals(2, board.entries.size)
        assertEquals("ios", board.entries[0].platform)
        assertTrue(board.entries[1].isCurrentUser)

        val submit = json.decodeFromString<CloudLeaderboardSubmitResponse>(
            """{"ok":true,"rank":2,"score":610,"savedWords":30,"checkInDays":10,"streakDays":5,"updatedAt":"2026-12-19T01:05:00Z"}"""
        )
        assertTrue(submit.ok)
        assertEquals(2, submit.rank)

        val push = json.decodeFromString<CloudSyncPushResponse>(
            """{"ok":true,"updatedAt":"2026-12-19T01:10:00Z","schemaVersion":1}"""
        )
        assertTrue(push.ok)

        val pull = json.decodeFromString<CloudSyncPullResponse>(
            """{"found":true,"payloadJson":"{}","schemaVersion":1,"platform":"ios","updatedAt":"2026-12-19T01:10:00Z"}"""
        )
        assertTrue(pull.found)
        assertEquals("ios", pull.platform)
    }
}
