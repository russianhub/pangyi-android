package app.pangyi.android

import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.ArenaUserProfile
import app.pangyi.android.core.CloudLeaderboardSubmitResponse
import app.pangyi.android.core.SyncProfileV2
import app.pangyi.android.core.CloudAuthResponse
import app.pangyi.android.core.CloudLeaderboardEntry
import app.pangyi.android.core.CloudLeaderboardResponse
import app.pangyi.android.core.CloudScoreCalculator
import app.pangyi.android.core.CloudSyncPullResponse
import app.pangyi.android.core.CloudSyncPushResponse
import app.pangyi.android.core.LeaderboardPlatformFilter
import app.pangyi.android.core.LocalScoreSummary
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
        val summary = CloudScoreCalculator.compute(prefs, todayEpochDay = today)
        assertEquals(2, summary.savedWords)
        assertEquals(3, summary.checkInDays)
        assertEquals(2, summary.streakDays)
        assertEquals(6, summary.weekActivities)
        assertEquals(125, summary.score)
    }

    @Test
    fun platformFilterAndShareTextWork() {
        val entries = listOf(
            CloudLeaderboardEntry(1, "u1", "Anna", "ios", 900, 40, 12, 6, "2026-12-19T00:00:00Z", false),
            CloudLeaderboardEntry(2, "u2", "Alex", "android", 700, 30, 10, 5, "2026-12-19T00:00:00Z", true),
            CloudLeaderboardEntry(3, "u3", "Masha", "ios", 500, 20, 8, 3, "2026-12-19T00:00:00Z", false)
        )
        assertEquals(3, CloudScoreCalculator.filterLeaderboard(entries, LeaderboardPlatformFilter.ALL).size)
        assertEquals(2, CloudScoreCalculator.filterLeaderboard(entries, LeaderboardPlatformFilter.IOS).size)
        assertEquals(1, CloudScoreCalculator.filterLeaderboard(entries, LeaderboardPlatformFilter.ANDROID).size)

        val share = CloudScoreCalculator.buildShareAchievementText(
            displayName = "Alex",
            summary = LocalScoreSummary(score = 700, savedWords = 30, checkInDays = 10, streakDays = 5, weekActivities = 20),
            globalRank = 2
        )
        assertTrue(share.contains("第 2 名"))
        assertTrue(share.contains("700 分"))
        assertTrue(share.contains("Alex"))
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

    @Test
    fun leaderboardPrivacyDefaultsFailClosed() {
        val json = Json { ignoreUnknownKeys = true }
        val prefs = AppPreferences()
        assertEquals(false, prefs.cloudLeaderboardPublic)
        assertEquals(true, SyncProfileV2().isAnonymousOnBoard)

        val defaultProfile = ArenaUserProfile(id = "u_1", username = "u1", displayName = "测试")
        assertEquals(false, defaultProfile.isLeaderboardPublic)
        assertEquals(true, defaultProfile.isAnonymousOnBoard)

        // Legacy server payload without leaderboardPublic field must fail closed (false)
        val legacy = json.decodeFromString<ArenaUserProfile>(
            """{"id":"u_old","username":"old","displayName":"老用户","isAnonymousOnBoard":false}"""
        )
        assertEquals(false, legacy.isLeaderboardPublic)

        // Hidden user submit response with null rank must decode cleanly
        val hiddenSubmit = json.decodeFromString<CloudLeaderboardSubmitResponse>(
            """{"ok":true,"leaderboardPublic":false,"rank":null,"score":150,"savedWords":5,"checkInDays":2,"streakDays":2,"updatedAt":"2026-12-20T00:00:00Z"}"""
        )
        assertEquals(true, hiddenSubmit.ok)
        assertEquals(null, hiddenSubmit.rank)
        assertEquals(false, hiddenSubmit.leaderboardPublic)
    }

    @Test
    fun cloudApiSecurityGuardEnforcesHttpsNoUserInfoAndBoundedReads() {
        assertEquals(
            "https://pangyi-ios-api.knm376870.workers.dev",
            app.pangyi.android.core.CloudApiSecurityGuard.normalizeSecureBaseUrl("  https://pangyi-ios-api.knm376870.workers.dev/  ")
        )
        assertEquals(
            "https://pangyi-ios-api.knm376870.workers.dev",
            app.pangyi.android.core.CloudApiSecurityGuard.normalizeSecureBaseUrl("   ")
        )
        assertEquals(null, app.pangyi.android.core.CloudApiSecurityGuard.normalizeSecureBaseUrl("http://pangyi-ios-api.knm376870.workers.dev"))
        assertEquals(null, app.pangyi.android.core.CloudApiSecurityGuard.normalizeSecureBaseUrl("https://user:pass@pangyi-ios-api.knm376870.workers.dev"))
        assertEquals(null, app.pangyi.android.core.CloudApiSecurityGuard.normalizeSecureBaseUrl("https://pangyi-ios-api.knm376870.workers.dev?foo=bar"))
        assertEquals(null, app.pangyi.android.core.CloudApiSecurityGuard.normalizeSecureBaseUrl("https://pangyi-ios-api.knm376870.workers.dev#frag"))
        assertEquals(null, app.pangyi.android.core.CloudApiSecurityGuard.normalizeSecureBaseUrl("file:///etc/passwd"))

        val okBytes = "hello".toByteArray(Charsets.UTF_8)
        assertEquals(
            "hello",
            app.pangyi.android.core.CloudApiSecurityGuard.readUtf8Bounded(okBytes.inputStream(), maxBytes = 16)
        )
        val tooBig = runCatching {
            app.pangyi.android.core.CloudApiSecurityGuard.readUtf8Bounded("0123456789".toByteArray().inputStream(), maxBytes = 4)
        }
        assertTrue(tooBig.isFailure)

        assertEquals("1 ч 30 мин", app.pangyi.android.core.StudyArenaFallbackBuilder.formatDuration(5400, ru = true))
        assertEquals("45 мин", app.pangyi.android.core.StudyArenaFallbackBuilder.formatDuration(2700, ru = true))
    }
}
