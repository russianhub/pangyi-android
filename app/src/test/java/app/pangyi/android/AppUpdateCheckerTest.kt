package app.pangyi.android

import app.pangyi.android.core.AppUpdateCheckOutcome
import app.pangyi.android.core.AppUpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    private val sampleFeedJson = """
        {
          "versionCode": 30,
          "versionName": "3.9.3",
          "publishedAt": "2026-12-25T00:00:00Z",
          "downloadUrl": "https://github.com/russianhub/pangyi-android/releases/latest/download/Pangyi-Android-Flagship.apk",
          "releasePageUrl": "https://github.com/russianhub/pangyi-android/releases/tag/v3.9.3",
          "sha256": "8b10f28402205ad2162838259e5cf6eb78bb1c09ff8510df04994a3b8acb13ad",
          "highlightsZh": ["零成本双层 AI 翻译缓存", "智能粘贴自动提取兑换码"],
          "highlightsRu": ["Двухуровневый кэш перевода", "Умная вставка кода активации"]
        }
    """.trimIndent()

    @Test
    fun detectsNewerVersionCodeAndFormatsShortSha() {
        val feed = AppUpdateChecker.parseFeed(sampleFeedJson)
        val outcome = AppUpdateChecker.evaluate(feed, currentVersionCode = 29, currentVersionName = "3.9.2-pro-flagship")
        assertTrue(outcome is AppUpdateCheckOutcome.UpdateAvailable)
        val available = outcome as AppUpdateCheckOutcome.UpdateAvailable
        assertEquals("3.9.3", available.release.versionName)
        assertEquals("8b10f284…8acb13ad", available.release.shortSha256)
        assertTrue(available.release.safeDownloadUrl.startsWith("https://"))
    }

    @Test
    fun reportsUpToDateWhenVersionCodeMatchesOrExceedsRemote() {
        val feed = AppUpdateChecker.parseFeed(sampleFeedJson)
        val same = AppUpdateChecker.evaluate(feed, currentVersionCode = 30, currentVersionName = "3.9.3")
        assertTrue(same is AppUpdateCheckOutcome.UpToDate)
        val newerLocal = AppUpdateChecker.evaluate(feed, currentVersionCode = 31, currentVersionName = "3.9.4")
        assertTrue(newerLocal is AppUpdateCheckOutcome.UpToDate)
    }

    @Test
    fun rejectsInsecureHttpDownloadUrl() {
        val insecureJson = """
            {
              "versionCode": 99,
              "versionName": "9.9.9",
              "downloadUrl": "http://evil.example.com/app.apk",
              "releasePageUrl": "http://evil.example.com/release"
            }
        """.trimIndent()
        val feed = AppUpdateChecker.parseFeed(insecureJson)
        val outcome = AppUpdateChecker.evaluate(feed, currentVersionCode = 29, currentVersionName = "3.9.2")
        assertTrue(outcome is AppUpdateCheckOutcome.UpToDate)
    }
}
